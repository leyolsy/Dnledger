package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.service.StudentStatementPdfService
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.domain.util.AppLogger
import com.dnledger.dnledger.ui.components.EmptyTransactions
import com.dnledger.dnledger.ui.components.ErrorState
import com.dnledger.dnledger.ui.components.TransactionListSkeleton
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.feedback.CollectUiEffects
import com.dnledger.dnledger.ui.feedback.SuccessOverlayState
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class DetailTxFilter(val labelRes: Int) {
    ALL(R.string.action_all),
    IN(R.string.home_filter_in),
    OUT(R.string.home_filter_out),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDetailScreen(
    studentId: String,
    container: AppContainer,
    overlay: SuccessOverlayState,
    onBack: () -> Unit,
) {
    val viewModel = container.studentsViewModel
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val confirm = rememberConfirmDialog()
    val palette = rememberLedgerPalette()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var fetchedStudent by remember { mutableStateOf<Student?>(null) }
    var loadError by remember { mutableStateOf(false) }

    val student = remember(uiState.students, fetchedStudent, studentId) {
        uiState.students.firstOrNull { it.id == studentId } ?: fetchedStudent
    }
    val streamedTransactions by remember(studentId) {
        viewModel.observeTransactions(studentId)
    }.collectAsStateWithLifecycle(initialValue = null)
    val studentTagViews by remember(studentId) {
        viewModel.observeTagViewsForStudent(studentId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val allTagMembers by viewModel.observeAllTagMembers().collectAsStateWithLifecycle(initialValue = emptyList())
    val allTagSubtractions by viewModel.observeAllTagSubtractions().collectAsStateWithLifecycle(initialValue = emptyList())
    val tagsByTransaction = remember(studentTagViews) {
        studentTagViews.filter { it.amountPaise > 0 }.groupBy { it.transactionId }
    }
    val tagHintByTransaction = remember(studentTagViews, allTagMembers, allTagSubtractions) {
        val subsByTag = allTagSubtractions.groupBy { it.tagId }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
        val membersByTag = allTagMembers.groupBy { it.tagId }
        val hintsByTx = mutableMapOf<String, MutableList<String>>()
        for ((tagId, totalSub) in subsByTag) {
            if (totalSub <= 0) continue
            val tagMembers = membersByTag[tagId] ?: continue
            val breakdowns = com.dnledger.dnledger.domain.model.computeTagBreakdowns(tagMembers, totalSub)
            for (bd in breakdowns) {
                if (bd.member.studentId == studentId && bd.subtractedSharePaise > 0) {
                    val leftStr = AppCurrency.formatPaiseUnsigned(bd.remainingPaise)
                    hintsByTx.getOrPut(bd.member.transactionId) { mutableListOf() }
                        .add("$leftStr left in #${bd.member.tagName}")
                }
            }
        }
        hintsByTx.mapValues { (_, parts) -> parts.joinToString(" · ") }
    }
    val transactions = streamedTransactions ?: emptyList()
    val isLoading = student == null || streamedTransactions == null

    var isExportingPdf by remember { mutableStateOf(false) }
    var recordRequest by remember { mutableStateOf<RecordMoneyRequest?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    var overdraw by remember { mutableStateOf<OverdrawState?>(null) }
    var managingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var openTagSheetId by remember { mutableStateOf<String?>(null) }
    var selectedFilter by rememberSaveable { mutableStateOf(DetailTxFilter.ALL) }
    var staggerEnabled by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(600L)
        staggerEnabled = false
    }

    fun loadStudent() {
        loadError = false
        scope.launch {
            try {
                val loaded = viewModel.getStudent(studentId)
                if (loaded == null) {
                    onBack()
                } else {
                    fetchedStudent = loaded
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                loadError = true
            }
        }
    }

    LaunchedEffect(studentId) {
        if (student == null) {
            loadStudent()
        }
    }

    fun openAddSheet(
        current: Student,
        type: TransactionType,
        initialAmountPaise: Int? = null,
    ) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        recordRequest = RecordMoneyRequest(
            fixedStudent = current,
            type = type,
            allowTypeChange = false,
            initialAmountPaise = initialAmountPaise,
        )
    }

    fun confirmDelete(current: Student) {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val balancePaise = viewModel.cachedBalance(current.id).paise
            val txCount = runCatching { viewModel.countTransactionsForStudent(current.id) }.getOrDefault(transactions.size)
            val tagCount = runCatching { viewModel.countTagAllocationsForStudent(current.id) }.getOrDefault(studentTagViews.size)
            val detailParts = buildList {
                if (balancePaise != 0) add("Balance ${AppCurrency.formatPaise(balancePaise)}")
                if (txCount > 0) add("$txCount ${if (txCount == 1) "entry" else "entries"}")
                if (tagCount > 0) add("$tagCount ${if (tagCount == 1) "tagged" else "tagged"}")
            }.joinToString(" · ").ifEmpty { null }
            val confirmed = confirm.show(
                title = context.getString(R.string.students_delete_title),
                message = "Permanently delete ${current.name}? All their entries and tagged amounts will be removed.",
                confirmLabel = context.getString(R.string.action_delete),
                isDestructive = true,
                detailLabel = detailParts,
            )
            if (confirmed) {
                viewModel.deleteStudent(current.id)
                onBack()
            }
        }
    }

    fun confirmDeleteTransaction(tx: Transaction) {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val lowerType = tx.type.label.lowercase(Locale.ROOT)
            val amountStr = AppCurrency.formatPaiseUnsigned(abs(tx.amountPaise))
            val tagList = tagsByTransaction[tx.id].orEmpty()
            val detailParts = buildList {
                add("${tx.type.label} · $amountStr")
                if (tagList.isNotEmpty()) {
                    add(tagList.joinToString(", ") { "#${it.tagName}" })
                }
            }.joinToString(" · ")
            val confirmed = confirm.show(
                title = "Delete transaction?",
                message = if (tagList.isNotEmpty()) {
                    "Delete this $lowerType of $amountStr? Its attached tag amounts will also be removed."
                } else {
                    "Delete this $lowerType of $amountStr? This permanently updates the balance."
                },
                confirmLabel = context.getString(R.string.action_delete),
                isDestructive = true,
                detailLabel = detailParts,
            )
            if (confirmed) {
                viewModel.deleteTransaction(tx.id)
                snackbarHostState.showInstant(
                    message = "Deleted $lowerType of $amountStr",
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    fun exportPdfStatement(current: Student) {
        if (isExportingPdf) return
        isExportingPdf = true
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            try {
                // Always fetch authoritative student, balance, transactions, and tags directly from Room
                // so PDFs are never generated with an empty/stale Flow snapshot.
                val freshStudent = viewModel.getStudent(current.id) ?: current
                val freshTransactions = viewModel.getTransactions(current.id)
                val freshBalance = viewModel.getBalance(current.id)
                val freshTags = viewModel.getTagViewsForStudent(current.id).groupBy { it.transactionId }
                AppLogger.pdf(
                    "Exporting statement for ${freshStudent.id.take(8)}: total=${freshTransactions.size}",
                )
                val pdfBytes = StudentStatementPdfService.generateStatement(
                    context = context,
                    student = freshStudent,
                    balance = freshBalance,
                    transactions = freshTransactions,
                    tagsByTransaction = freshTags,
                )
                val safeName = Regex("[^a-zA-Z0-9_-]").replace(freshStudent.name, "_")
                val today = LocalDate.now(ZoneId.systemDefault()).toString()
                StudentStatementPdfService.printStatementPdf(
                    context = context,
                    documentName = "statement-$safeName-$today.pdf",
                    bytes = pdfBytes,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.error("Failed to generate statement PDF", error = e)
                snackbarHostState.showInstant(
                    message = context.getString(R.string.detail_pdf_failed_reason, e.message ?: ""),
                )
            } finally {
                isExportingPdf = false
            }
        }
    }

    CollectUiEffects(
        effects = viewModel.effects,
        snackbarHostState = snackbarHostState,
        overlay = overlay,
        onOverdraw = { _, availablePaise ->
            val current = student ?: return@CollectUiEffects
            if (overdraw == null) {
                overdraw = OverdrawState(current, availablePaise, null)
            }
        },
    )

    LaunchedEffect(overdraw) {
        if (overdraw != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val current = student
    val balance = current?.let { uiState.balanceOf(it.id) } ?: PaiseBalance(0)
    val tagDeductedPaise = current?.let { uiState.tagDeductionOf(it.id) } ?: 0
    val positiveCustodyTotalPaise = remember(uiState.balances) {
        uiState.balances.values.filter { it.paise > 0 }.sumOf { it.paise.toLong() }
    }
    val totalInPaise = remember(transactions) {
        transactions
            .filter { it.signedAmountPaise > 0 }
            .sumOf { it.signedAmountPaise.toLong() }
    }
    val totalOutPaise = remember(transactions, tagDeductedPaise) {
        transactions
            .filter { it.signedAmountPaise < 0 }
            .sumOf { abs(it.signedAmountPaise).toLong() } + tagDeductedPaise.toLong()
    }
    val filteredTransactions = remember(transactions, selectedFilter) {
        when (selectedFilter) {
            DetailTxFilter.ALL -> transactions
            DetailTxFilter.IN -> transactions.filter { it.signedAmountPaise > 0 }
            DetailTxFilter.OUT -> transactions.filter { it.signedAmountPaise < 0 }
        }
    }
    val groupedByDate = remember(filteredTransactions) {
        buildList<Pair<String, MutableList<Transaction>>> {
            for (tx in filteredTransactions) {
                val label = AppDate.formatFull(tx.date)
                val last = lastOrNull()
                if (last != null && last.first == label) {
                    last.second.add(tx)
                } else {
                    add(label to mutableListOf(tx))
                }
            }
        }
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            StudentDetailTopBar(
                student = current,
                entryCount = if (isLoading) null else transactions.size,
                isExportingPdf = isExportingPdf,
                onBack = onBack,
                onShare = { showShareSheet = true },
                onFixBalance = { current?.let { openAddSheet(it, TransactionType.ADJUSTMENT) } },
                onExportPdf = { current?.let(::exportPdfStatement) },
                onDelete = { current?.let(::confirmDelete) },
            )
        },
        bottomBar = {
            if (current != null) {
                StudentActionBar(
                    onReceived = { openAddSheet(current, TransactionType.RECEIVED) },
                    onReturned = { openAddSheet(current, TransactionType.GIVEN) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .fillMaxSize()
                .background(palette.background),
        ) {
            when {
                loadError && current == null -> ErrorState(
                    message = stringResource(R.string.detail_not_found),
                    onRetry = ::loadStudent,
                )
                isLoading -> TransactionListSkeleton(modifier = Modifier.fillMaxSize())
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    ) {
                        if (current != null) {
                            item(key = "detail-summary") {
                                CustodySummaryBar(
                                    student = current,
                                    balance = balance,
                                    custodyTotal = uiState.custodyTotal,
                                    totalInPaise = totalInPaise,
                                    totalOutPaise = totalOutPaise,
                                    positiveCustodyTotalPaise = positiveCustodyTotalPaise,
                                    tagDeductedPaise = tagDeductedPaise,
                                )
                            }
                        }

                        item(key = "detail-history-head") {
                            DetailHistoryHeader(
                                totalCount = transactions.size,
                                selectedFilter = selectedFilter,
                                showFilterChips = transactions.isNotEmpty(),
                                onSelectFilter = { selectedFilter = it },
                            )
                        }

                        item(key = "detail-history-card") {
                            val cardShape = RoundedCornerShape(18.dp)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = cardShape,
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.line),
                                tonalElevation = 0.dp,
                            ) {
                                Column(modifier = Modifier.clip(cardShape)) {
                                    when {
                                        transactions.isEmpty() -> EmptyTransactions(
                                            title = stringResource(R.string.detail_empty_title),
                                            message = stringResource(R.string.detail_empty_hint),
                                        )
                                        groupedByDate.isEmpty() -> EmptyTransactions(
                                            title = stringResource(R.string.detail_empty_filtered_title),
                                            message = stringResource(R.string.detail_empty_filtered_hint),
                                        )
                                        else -> {
                                            var runningIndex = 0
                                            groupedByDate.forEachIndexed { groupIndex, (dateLabel, groupItems) ->
                                                if (groupIndex > 0) {
                                                    HorizontalDivider(
                                                        thickness = 1.dp,
                                                        color = palette.line,
                                                    )
                                                }
                                                val netPaise = groupItems
                                                    .sumOf { it.signedAmountPaise }
                                                val countLabel = if (groupItems.size == 1) {
                                                    stringResource(R.string.home_entry_count_one)
                                                } else {
                                                    stringResource(R.string.home_entry_count_other, groupItems.size)
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(palette.dayBg)
                                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = dateLabel,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = HankenGrotesk,
                                                            color = palette.ink,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Medium,
                                                        ),
                                                    )
                                                    Text(
                                                        text = "$countLabel · ${AppCurrency.formatPaise(netPaise)}",
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = HankenGrotesk,
                                                            color = palette.muted,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Normal,
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                    )
                                                }
                                                HorizontalDivider(
                                                    thickness = 1.dp,
                                                    color = palette.line,
                                                )

                                                groupItems.forEachIndexed { idx, tx ->
                                                    if (idx > 0) {
                                                        HorizontalDivider(
                                                            thickness = 1.dp,
                                                            color = palette.line,
                                                        )
                                                    }
                                                    val txTags = tagsByTransaction[tx.id].orEmpty()
                                                    StaggeredEntrance(
                                                        index = runningIndex++,
                                                        enabled = staggerEnabled,
                                                    ) {
                                                        TransactionTile(
                                                            transaction = tx,
                                                            tags = txTags,
                                                            tagHint = tagHintByTransaction[tx.id],
                                                            showTime = true,
                                                            dayGrouped = true,
                                                            onTap = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                managingTransaction = tx
                                                            },
                                                            onLongPress = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                managingTransaction = tx
                                                            },
                                                            onTagTap = { tagId ->
                                                                openTagSheetId = tagId
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (filteredTransactions.isNotEmpty()) {
                            item(key = "detail-history-hint") {
                                Text(
                                    text = stringResource(R.string.detail_history_hint),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                        .padding(top = 10.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.muted,
                                        fontSize = 12.sp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareSheet && current != null) {
        ModalBottomSheet(onDismissRequest = { showShareSheet = false }) {
            DetailShareContent(
                student = current,
                balance = balance,
                transactions = transactions,
                onLoadStatementData = {
                    val freshStudent = viewModel.getStudent(current.id) ?: current
                    val freshTransactions = viewModel.getTransactions(current.id)
                    val freshBalance = viewModel.getBalance(current.id)
                    Triple(freshStudent, freshBalance, freshTransactions)
                },
                onDismiss = { showShareSheet = false },
                onLaunchFailed = {
                    scope.launch {
                        snackbarHostState.showInstant(context.getString(R.string.error_open_failed))
                    }
                },
                onCopied = {
                    scope.launch {
                        snackbarHostState.showInstant(
                            message = context.getString(R.string.action_copied_clipboard),
                            duration = SnackbarDuration.Short,
                        )
                    }
                },
                onPdfFailed = {
                    scope.launch {
                        snackbarHostState.showInstant(context.getString(R.string.detail_pdf_failed))
                    }
                },
            )
        }
    }

    val activeManagedTx = managingTransaction?.let { open ->
        transactions.firstOrNull { it.id == open.id }
    }
    if (activeManagedTx != null && current != null) {
        TransactionManageSheetHost(
            transaction = activeManagedTx,
            studentName = current.name,
            assignedTags = tagsByTransaction[activeManagedTx.id].orEmpty(),
            viewModel = viewModel,
            onDismiss = { managingTransaction = null },
            onOpenTag = { tagId -> openTagSheetId = tagId },
            onRequestDelete = { tx -> confirmDeleteTransaction(tx) },
            onFeedback = { msg ->
                scope.launch {
                    snackbarHostState.showInstant(message = msg, duration = SnackbarDuration.Short)
                }
            },
        )
    }

    val activeTagSheetId = openTagSheetId
    if (activeTagSheetId != null) {
        ModalBottomSheet(
            onDismissRequest = { openTagSheetId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.background,
        ) {
            TagSummaryContent(
                viewModel = viewModel,
                initialTag = null,
                initialTagId = activeTagSheetId,
                onDismiss = { openTagSheetId = null },
                onOpenStudentDetail = {
                    openTagSheetId = null
                },
            )
        }
    }

    TransactionEntryCoordinator(
        request = recordRequest,
        overdraw = overdraw,
        studentsForPicker = null,
        viewModel = viewModel,
        snackbarHostState = snackbarHostState,
        onDismissRequest = { recordRequest = null },
        onRequestAdjustBalance = { s, attemptedPaise ->
            openAddSheet(s, TransactionType.ADJUSTMENT, attemptedPaise)
        },
        onOverdrawDetected = { overdraw = it },
        onDismissOverdraw = { overdraw = null },
        onTransactionLogged = {
            current?.let { s ->
                overlay.show(context.getString(R.string.detail_logged_overlay, s.name))
            }
        },
    )
}

@Composable
private fun StudentDetailTopBar(
    student: Student?,
    entryCount: Int?,
    isExportingPdf: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onFixBalance: () -> Unit,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = rememberLedgerPalette()
    var menuExpanded by remember { mutableStateOf(false) }

    val subtitleText = remember(student, entryCount) {
        buildList {
            student?.className?.takeIf { it.isNotBlank() }?.let(::add)
            student?.rollNumber?.takeIf { it.isNotBlank() }?.let { add("Roll #$it") }
            if (entryCount != null) {
                add(if (entryCount == 1) "1 entry" else "$entryCount entries")
            }
        }.joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderSquareIconButton(
            icon = AppIcons.ArrowLeft,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = student?.name ?: "",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.ink,
                    fontSize = 21.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.42).sp,
                ),
            )
            if (subtitleText.isNotEmpty()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }

        if (student != null) {
            Spacer(modifier = Modifier.width(8.dp))
            HeaderSquareIconButton(
                icon = AppIcons.Share2,
                contentDescription = stringResource(R.string.action_share),
                onClick = onShare,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Box {
                val moreDesc = stringResource(R.string.detail_more_options)
                val buttonShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(buttonShape)
                        .semantics {
                            role = Role.Button
                            contentDescription = moreDesc
                        }
                        .clickable(enabled = !isExportingPdf) { menuExpanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(buttonShape)
                            .background(palette.surface)
                            .border(1.dp, palette.line, buttonShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isExportingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = palette.green,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = AppIcons.MoreVertical,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                                tint = palette.ink,
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.surface,
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.SlidersHorizontal,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = palette.ink,
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.detail_fix_balance),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.ink,
                                    fontSize = 14.sp,
                                ),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onFixBalance()
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.FileText,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = palette.ink,
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.detail_statement_pdf),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.ink,
                                    fontSize = 14.sp,
                                ),
                            )
                        },
                        enabled = !isExportingPdf,
                        onClick = {
                            menuExpanded = false
                            onExportPdf()
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        thickness = 1.dp,
                        color = palette.line,
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.Trash2,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = palette.danger,
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.detail_delete_student),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.danger,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderSquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val palette = rememberLedgerPalette()
    val buttonShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(buttonShape)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(buttonShape)
                .background(palette.surface)
                .border(1.dp, palette.line, buttonShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = palette.ink,
            )
        }
    }
}

@Composable
private fun DetailHistoryHeader(
    totalCount: Int,
    selectedFilter: DetailTxFilter,
    showFilterChips: Boolean,
    onSelectFilter: (DetailTxFilter) -> Unit,
) {
    val palette = rememberLedgerPalette()
    val filterDesc = stringResource(R.string.home_filter_activity)
    val sectionLabel = if (totalCount > 0) {
        stringResource(R.string.detail_history_section_count, totalCount)
    } else {
        stringResource(R.string.detail_history_section)
    }.uppercase(Locale.ROOT)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 22.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = sectionLabel,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                color = palette.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.78.sp,
                fontFeatureSettings = "tnum",
            ),
        )
        if (showFilterChips) {
            Row(
                modifier = Modifier
                    .selectableGroup()
                    .semantics { contentDescription = filterDesc },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailTxFilter.entries.forEach { filter ->
                    val isSelected = selectedFilter == filter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (isSelected) palette.ink else palette.surface)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) palette.ink else palette.line,
                                shape = RoundedCornerShape(99.dp),
                            )
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            }
                            .clickable { onSelectFilter(filter) }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(filter.labelRes),
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = if (isSelected) palette.onInk else palette.muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}
