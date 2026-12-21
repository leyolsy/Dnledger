package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.service.StudentStatementPdfService
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppLogger
import com.dnledger.dnledger.ui.components.EmptyTransactions
import com.dnledger.dnledger.ui.components.ErrorState
import com.dnledger.dnledger.ui.components.TransactionListSkeleton
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.feedback.CollectUiEffects
import com.dnledger.dnledger.ui.feedback.SuccessOverlayState
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.launch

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
    val spacing = MaterialTheme.spacing

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var fetchedStudent by remember { mutableStateOf<Student?>(null) }
    var loadError by remember { mutableStateOf(false) }

    val student = remember(uiState.students, fetchedStudent, studentId) {
        uiState.students.firstOrNull { it.id == studentId } ?: fetchedStudent
    }
    val streamedTransactions by remember(studentId) {
        viewModel.observeTransactions(studentId)
    }.collectAsStateWithLifecycle(initialValue = null)
    val transactions = streamedTransactions ?: emptyList()
    val isLoading = student == null || streamedTransactions == null

    var isExportingPdf by remember { mutableStateOf(false) }
    var recordRequest by remember { mutableStateOf<RecordMoneyRequest?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    var overdraw by remember { mutableStateOf<OverdrawState?>(null) }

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

    fun confirmArchive(current: Student, balance: PaiseBalance) {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val confirmed = confirm.show(
                title = context.getString(R.string.students_archive_title),
                message = context.getString(
                    R.string.students_archive_message,
                    current.name,
                    AppCurrency.formatPaiseUnsigned(balance.paise),
                ),
                confirmLabel = context.getString(R.string.action_archive),
            )
            if (confirmed) {
                viewModel.archiveStudent(current.id)
                onBack()
            }
        }
    }

    fun confirmDelete(current: Student) {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val confirmed = confirm.show(
                title = context.getString(R.string.students_delete_title),
                message = context.getString(R.string.students_delete_detail_message, current.name),
                confirmLabel = context.getString(R.string.action_delete),
                isDestructive = true,
            )
            if (confirmed) {
                viewModel.deleteStudent(current.id)
                onBack()
            }
        }
    }

    fun confirmVoid(tx: Transaction) {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val lowerType = tx.type.label.lowercase(Locale.ROOT)
            val amountStr = AppCurrency.formatPaiseUnsigned(tx.amountPaise)
            val confirmed = confirm.show(
                title = context.getString(R.string.detail_void_title),
                message = context.getString(R.string.detail_void_message, lowerType, amountStr),
                confirmLabel = context.getString(R.string.action_void),
                isDestructive = true,
            )
            if (confirmed) {
                viewModel.voidTransaction(tx.id)
                val absAmount = AppCurrency.formatPaiseUnsigned(abs(tx.amountPaise))
                val result = snackbarHostState.showInstant(
                    message = context.getString(R.string.detail_voided_snackbar, lowerType, absAmount),
                    actionLabel = context.getString(R.string.action_undo),
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.unvoidTransaction(tx.id)
                }
            }
        }
    }

    fun confirmUnvoid(tx: Transaction) {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val lowerType = tx.type.label.lowercase(Locale.ROOT)
            val absAmount = AppCurrency.formatPaiseUnsigned(abs(tx.amountPaise))
            val confirmed = confirm.show(
                title = context.getString(R.string.detail_restore_title),
                message = context.getString(R.string.detail_restore_message, lowerType, absAmount),
                confirmLabel = context.getString(R.string.action_restore),
            )
            if (confirmed) {
                viewModel.unvoidTransaction(tx.id)
                snackbarHostState.showInstant(
                    message = context.getString(R.string.detail_restored_snackbar),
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
                AppLogger.pdf("Exporting student payment statement for ${current.id.take(8)}")
                val pdfBytes = StudentStatementPdfService.generateStatement(
                    context = context,
                    student = current,
                    balance = viewModel.cachedBalance(current.id),
                    transactions = transactions,
                )
                val safeName = Regex("[^a-zA-Z0-9_-]").replace(current.name, "_")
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

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Text(
                        text = current?.name ?: "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = AppIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (current != null) {
                        IconButton(onClick = { openAddSheet(current, TransactionType.ADJUSTMENT) }) {
                            Icon(
                                imageVector = AppIcons.SlidersHorizontal,
                                contentDescription = stringResource(R.string.detail_fix_balance),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = { exportPdfStatement(current) },
                            enabled = !isExportingPdf,
                        ) {
                            if (isExportingPdf) {
                                Box(modifier = Modifier.size(18.dp)) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = AppIcons.FileText,
                                    contentDescription = stringResource(R.string.detail_statement_pdf),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(onClick = { showShareSheet = true }) {
                            Icon(
                                imageVector = AppIcons.Share2,
                                contentDescription = stringResource(R.string.action_share),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (balance.paise != 0) {
                            IconButton(onClick = { confirmArchive(current, balance) }) {
                                Icon(
                                    imageVector = AppIcons.Archive,
                                    contentDescription = stringResource(R.string.detail_archive_student),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            IconButton(onClick = { confirmDelete(current) }) {
                                Icon(
                                    imageVector = AppIcons.Trash2,
                                    contentDescription = stringResource(R.string.detail_delete_student),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                },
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
        Column(modifier = Modifier.padding(padding)) {
            if (current != null) {
                CustodySummaryBar(
                    student = current,
                    balance = balance,
                    custodyTotal = uiState.custodyTotal,
                )
            }
            when {
                loadError && current == null -> ErrorState(
                    message = stringResource(R.string.detail_not_found),
                    onRetry = ::loadStudent,
                )
                isLoading -> TransactionListSkeleton(modifier = Modifier.fillMaxSize())
                transactions.isEmpty() -> EmptyTransactions()
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        items(transactions, key = { it.id }) { tx ->
                            val handler = if (tx.isVoided) {
                                { confirmUnvoid(tx) }
                            } else {
                                { confirmVoid(tx) }
                            }
                            TransactionTile(
                                transaction = tx,
                                modifier = Modifier.animateItem(),
                                showTime = true,
                                onTap = handler,
                                onLongPress = handler,
                            )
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
