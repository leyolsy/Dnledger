package com.dnledger.dnledger.ui.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.service.SummaryPdfService
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.components.DashboardSkeleton
import com.dnledger.dnledger.ui.components.EmptyTransactions
import com.dnledger.dnledger.ui.components.ErrorState
import com.dnledger.dnledger.ui.features.home.widgets.PersonalSummaryCard
import com.dnledger.dnledger.ui.features.home.widgets.StudentRosterSnippet
import com.dnledger.dnledger.ui.features.home.widgets.SummaryCard
import com.dnledger.dnledger.ui.features.ledger.OverdrawState
import com.dnledger.dnledger.ui.features.ledger.RecordMoneyRequest
import com.dnledger.dnledger.ui.features.ledger.TagSummaryContent
import com.dnledger.dnledger.ui.features.ledger.TransactionEntryCoordinator
import com.dnledger.dnledger.ui.features.ledger.TransactionTile
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.Newsreader
import com.dnledger.dnledger.ui.theme.spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    rootSnackbar: SnackbarHostState,
    pendingRecordStudentId: String?,
    onPendingRecordStudentConsumed: () -> Unit,
    onNavigateToPersonal: () -> Unit,
    onNavigateToStudents: () -> Unit,
    onOpenAddStudentForRecord: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val dashboardState by container.dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val studentsState by container.studentsViewModel.uiState.collectAsStateWithLifecycle()

    var isExportingPdf by remember { mutableStateOf(false) }
    var recordRequest by remember { mutableStateOf<RecordMoneyRequest?>(null) }
    var overdraw by remember { mutableStateOf<OverdrawState?>(null) }
    var showTagSheet by remember { mutableStateOf(false) }
    var tagSheetInitialTag by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingRecordStudentId) {
        val createdId = pendingRecordStudentId ?: return@LaunchedEffect
        val seen = withTimeoutOrNull(10_000L) {
            container.studentsViewModel.uiState.first { s ->
                s.students.any { it.id == createdId }
            }
        }
        if (seen != null) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            recordRequest = RecordMoneyRequest(
                fixedStudent = null,
                type = TransactionType.RECEIVED,
                allowTypeChange = true,
                initialAmountPaise = null,
            )
        }
        onPendingRecordStudentConsumed()
    }

    HomeScreenContent(
        state = dashboardState,
        onOpenTagSummary = {
            tagSheetInitialTag = null
            showTagSheet = true
        },
        isExportingPdf = isExportingPdf,
        onExportPdf = {
            if (!isExportingPdf) {
                isExportingPdf = true
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                coroutineScope.launch {
                    try {
                        val reportData = container.dashboardViewModel.getSummaryReportData()
                        val pdfBytes = SummaryPdfService.generateSummaryReport(context, reportData)
                        val fileName = "dnledger-summary-${
                            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        }.pdf"
                        SummaryPdfService.printSummaryReport(context, fileName, pdfBytes)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        rootSnackbar.showInstant(
                            context.getString(R.string.home_pdf_error, e.message ?: ""),
                        )
                    } finally {
                        isExportingPdf = false
                    }
                }
            }
        },
        onRetry = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            container.dashboardViewModel.load()
        },
        onRecordMoney = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (studentsState.students.isEmpty()) {
                onOpenAddStudentForRecord()
            } else {
                recordRequest = RecordMoneyRequest(
                    fixedStudent = null,
                    type = TransactionType.RECEIVED,
                    allowTypeChange = true,
                    initialAmountPaise = null,
                )
            }
        },
        onNavigateToPersonal = onNavigateToPersonal,
        onNavigateToStudents = onNavigateToStudents,
        onOpenStudentDetail = onOpenStudentDetail,
        onTagTap = { tag ->
            tagSheetInitialTag = tag
            showTagSheet = true
        },
        onDisburse = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (studentsState.students.isEmpty()) {
                onOpenAddStudentForRecord()
            } else {
                recordRequest = RecordMoneyRequest(
                    fixedStudent = null,
                    type = TransactionType.GIVEN,
                    allowTypeChange = true,
                    initialAmountPaise = null,
                )
            }
        },
    )

    TransactionEntryCoordinator(
        request = recordRequest,
        overdraw = overdraw,
        studentsForPicker = studentsState.students,
        viewModel = container.studentsViewModel,
        snackbarHostState = rootSnackbar,
        onDismissRequest = { recordRequest = null },
        onRequestAdjustBalance = { student, attemptedPaise ->
            recordRequest = RecordMoneyRequest(
                fixedStudent = student,
                type = TransactionType.ADJUSTMENT,
                allowTypeChange = false,
                initialAmountPaise = attemptedPaise,
            )
        },
        onOverdrawDetected = { overdraw = it },
        onDismissOverdraw = { overdraw = null },
    )

    if (showTagSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTagSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            TagSummaryContent(
                viewModel = container.studentsViewModel,
                initialTag = tagSheetInitialTag,
                onDismiss = { showTagSheet = false },
                onOpenStudentDetail = { id ->
                    showTagSheet = false
                    onOpenStudentDetail(id)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenContent(
    state: DashboardUiState,
    onOpenTagSummary: () -> Unit,
    isExportingPdf: Boolean,
    onExportPdf: () -> Unit,
    onRetry: () -> Unit,
    onRecordMoney: () -> Unit,
    onNavigateToPersonal: () -> Unit,
    onNavigateToStudents: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
    onTagTap: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDisburse: (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val spacing = MaterialTheme.spacing

    Scaffold(
        modifier = modifier,
        containerColor = colorScheme.background,
        topBar = {
            Column(modifier = Modifier.background(colorScheme.background)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colorScheme.background,
                        scrolledContainerColor = colorScheme.background,
                    ),
                    title = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = AppIcons.ShieldCheck,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = Newsreader,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = (-0.2).sp,
                                    color = colorScheme.onSurface,
                                ),
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onOpenTagSummary,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = AppIcons.Tags,
                                contentDescription = stringResource(R.string.home_tags_summary),
                                modifier = Modifier.size(20.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onExportPdf,
                            enabled = !isExportingPdf,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            if (isExportingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = AppIcons.FileText,
                                    contentDescription = stringResource(R.string.home_summary_pdf),
                                    modifier = Modifier.size(20.dp),
                                    tint = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                )
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant,
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        DashboardSkeleton()
                    }
                }

                state.errorMessage != null -> {
                    ErrorState(
                        message = stringResource(R.string.home_error_load),
                        onRetry = onRetry,
                    )
                }

                else -> {
                    HomeDashboard(
                        state = state,
                        onRecordMoney = onRecordMoney,
                        onDisburse = onDisburse,
                        onNavigateToPersonal = onNavigateToPersonal,
                        onNavigateToStudents = onNavigateToStudents,
                        onOpenStudentDetail = onOpenStudentDetail,
                        onTagTap = onTagTap,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeDashboard(
    state: DashboardUiState,
    onRecordMoney: () -> Unit,
    onDisburse: (() -> Unit)?,
    onNavigateToPersonal: () -> Unit,
    onNavigateToStudents: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
    onTagTap: (String) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = spacing.bottomNavContentClearance),
    ) {
        item(key = "home-summary") {
            SummaryCard(
                custodyTotal = state.custodyTotal.paise,
                studentCount = state.studentCount,
                onRecordMoney = onRecordMoney,
                onDisburse = onDisburse,
            )
        }
        item(key = "home-personal") {
            PersonalSummaryCard(
                personalCount = state.personalCount,
                owesMeTotal = state.owesMeTotal,
                iOweTotal = state.iOweTotal,
                reminders = state.topPersonalReminders,
                onTap = onNavigateToPersonal,
            )
        }
        item(key = "home-students") {
            StudentRosterSnippet(
                students = state.topStudents,
                balances = state.studentBalances,
                onViewAll = onNavigateToStudents,
                onStudentTap = { id -> onOpenStudentDetail(id) },
            )
        }
        recentTransactions(
            transactions = state.recentTransactions,
            studentNames = state.studentNames,
            onTagTap = onTagTap,
        )
    }
}

private fun LazyListScope.recentTransactions(
    transactions: List<Transaction>,
    studentNames: Map<String, String>,
    onTagTap: ((String) -> Unit)?,
) {
    item(key = "recent-header") {
        val spacing = MaterialTheme.spacing
        val colorScheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md)
                .padding(top = 18.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_recent_activity),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = Newsreader,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.25).sp,
                    color = colorScheme.onSurface,
                ),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = colorScheme.outlineVariant,
                        shape = RoundedCornerShape(6.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_all),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }

    if (transactions.isEmpty()) {
        item(key = "recent-empty") {
            val spacing = MaterialTheme.spacing
            val colorScheme = MaterialTheme.colorScheme
            val cardShape = RoundedCornerShape(spacing.radiusMd)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md, vertical = spacing.xs)
                    .clip(cardShape)
                    .background(colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = colorScheme.outlineVariant,
                        shape = cardShape,
                    ),
            ) {
                EmptyTransactions()
            }
        }
    } else {
        val groupedByDate = buildList<Pair<String, MutableList<Transaction>>> {
            for (tx in transactions) {
                val label = AppDate.formatShort(tx.date)
                val last = lastOrNull()
                if (last != null && last.first == label) {
                    last.second.add(tx)
                } else {
                    add(label to mutableListOf(tx))
                }
            }
        }
        item(key = "recent-card-container") {
            val spacing = MaterialTheme.spacing
            val colorScheme = MaterialTheme.colorScheme
            val cardShape = RoundedCornerShape(spacing.radiusMd)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md, vertical = spacing.xs)
                    .clip(cardShape)
                    .background(colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = colorScheme.outlineVariant,
                        shape = cardShape,
                    ),
            ) {
                Column {
                    groupedByDate.forEachIndexed { groupIndex, (dateLabel, groupItems) ->
                        if (groupIndex > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colorScheme.outlineVariant,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colorScheme.surfaceContainerLow)
                                .padding(horizontal = spacing.md, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = dateLabel.uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.1.sp,
                                ),
                            )
                            Text(
                                text = if (groupItems.size == 1) {
                                    "1 entry"
                                } else {
                                    "${groupItems.size} entries"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Normal,
                                ),
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colorScheme.outlineVariant.copy(alpha = 0.7f),
                        )
                        groupItems.forEachIndexed { index, transaction ->
                            if (index > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colorScheme.surfaceContainerHigh,
                                )
                            }
                            TransactionTile(
                                transaction = transaction,
                                studentName = studentNames[transaction.studentId],
                                showDate = false,
                                inlineNote = true,
                                squareBadge = true,
                                onTagTap = onTagTap,
                            )
                        }
                    }
                }
            }
        }
    }
}
