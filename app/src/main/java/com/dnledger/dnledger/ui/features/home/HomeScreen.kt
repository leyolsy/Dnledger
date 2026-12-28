package com.dnledger.dnledger.ui.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.service.SummaryPdfService
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.ui.components.DashboardSkeleton
import com.dnledger.dnledger.ui.components.ErrorState
import com.dnledger.dnledger.ui.features.home.widgets.ActivityFilter
import com.dnledger.dnledger.ui.features.home.widgets.PersonalSummaryCard
import com.dnledger.dnledger.ui.features.home.widgets.RecentActivitySection
import com.dnledger.dnledger.ui.features.home.widgets.StudentRosterSnippet
import com.dnledger.dnledger.ui.features.home.widgets.SummaryCard
import com.dnledger.dnledger.ui.features.ledger.OverdrawState
import com.dnledger.dnledger.ui.features.ledger.RecordMoneyRequest
import com.dnledger.dnledger.ui.features.ledger.TagSummaryContent
import com.dnledger.dnledger.ui.features.ledger.TransactionEntryCoordinator
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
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
        studentBalances = studentsState.balances,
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
        val homePalette = rememberHomePalette()
        ModalBottomSheet(
            onDismissRequest = { showTagSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = homePalette.background,
        ) {
            TagSummaryContent(
                viewModel = container.studentsViewModel,
                initialTag = null,
                initialTagId = tagSheetInitialTag,
                onDismiss = { showTagSheet = false },
                onOpenStudentDetail = { id ->
                    showTagSheet = false
                    onOpenStudentDetail(id)
                },
            )
        }
    }
}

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
    val palette = rememberHomePalette()

    Scaffold(
        modifier = modifier,
        containerColor = palette.background,
        topBar = {
            HomeHeader(
                isExportingPdf = isExportingPdf,
                onOpenTagSummary = onOpenTagSummary,
                onExportPdf = onExportPdf,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(padding),
        ) {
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
private fun HomeHeader(
    isExportingPdf: Boolean,
    onOpenTagSummary: () -> Unit,
    onExportPdf: () -> Unit,
) {
    val palette = rememberHomePalette()
    val dateLabel = remember {
        SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.heroContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.ShieldCheck,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color.White,
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.36).sp,
                        color = palette.ink,
                    ),
                )
                Text(
                    text = dateLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        color = palette.muted,
                    ),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderIconButton(
                icon = AppIcons.Tag,
                contentDescription = stringResource(R.string.home_tags_summary),
                onClick = onOpenTagSummary,
            )
            HeaderIconButton(
                icon = AppIcons.FileText,
                contentDescription = stringResource(R.string.home_summary_pdf),
                enabled = !isExportingPdf,
                isLoading = isExportingPdf,
                onClick = onExportPdf,
            )
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    val palette = rememberHomePalette()
    val buttonShape = RoundedCornerShape(12.dp)

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(buttonShape)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(enabled = enabled, onClick = onClick),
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
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.green,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = palette.ink,
                )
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
    var activityFilter by rememberSaveable { mutableStateOf(ActivityFilter.ALL) }
    val allocationBalances = remember(state.studentBalances) {
        state.studentBalances.values.map { it.paise }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = spacing.bottomNavContentClearance),
    ) {
        item(key = "home-summary") {
            SummaryCard(
                custodyTotal = state.custodyTotal.paise,
                studentCount = state.studentCount,
                allocationBalances = allocationBalances,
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
                totalStudentCount = state.studentCount,
                onViewAll = onNavigateToStudents,
                onStudentTap = { id -> onOpenStudentDetail(id) },
            )
        }
        item(key = "home-recent") {
            RecentActivitySection(
                transactions = state.recentTransactions,
                tagsByTransaction = state.tagsByTransaction,
                studentNames = state.studentNames,
                selectedFilter = activityFilter,
                onSelectFilter = { activityFilter = it },
                onTransactionTap = onOpenStudentDetail,
                onTagTap = onTagTap,
            )
        }
    }
}
