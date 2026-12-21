package com.dnledger.dnledger.ui.features.ledger

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.components.ErrorState
import com.dnledger.dnledger.ui.components.StudentListSkeleton
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.Newsreader
import com.dnledger.dnledger.ui.theme.spacing
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentListScreen(
    container: AppContainer,
    onOpenStudentDetail: (String) -> Unit,
    onAddStudent: () -> Unit,
) {
    val uiState by container.studentsViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val confirm = rememberConfirmDialog()

    var searchText by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var sortOrder by rememberSaveable { mutableStateOf(StudentSortOrder.RECENTLY_ACTIVE) }
    var filter by rememberSaveable { mutableStateOf(StudentFilter.ALL) }
    var showTagSummary by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(searchText) {
        delay(300L)
        query = searchText.trim().lowercase(Locale.ROOT)
    }

    BackHandler(enabled = searchText.isNotEmpty() || filter != StudentFilter.ALL) {
        searchText = ""
        query = ""
        filter = StudentFilter.ALL
    }

    StudentListContent(
        students = uiState.students,
        balances = uiState.balances,
        isLoading = uiState.isLoading,
        errorMessage = uiState.errorMessage,
        searchText = searchText,
        query = query,
        sortOrder = sortOrder,
        snackbarHostState = snackbarHostState,
        onSearchTextChange = { searchText = it },
        onClearSearch = {
            searchText = ""
            query = ""
        },
        onSortOrderChange = { sortOrder = it },
        onOpenTagSummary = { showTagSummary = true },
        onOpenStudentDetail = { student ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenStudentDetail(student.id)
        },
        onAddStudent = onAddStudent,
        onConfirmSwipe = { student, balance ->
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (balance.paise != 0) {
                confirm.show(
                    title = context.getString(R.string.students_archive_title),
                    message = context.getString(
                        R.string.students_archive_message,
                        student.name,
                        AppCurrency.formatPaiseUnsigned(balance.paise),
                    ),
                    confirmLabel = context.getString(R.string.action_archive),
                )
            } else {
                confirm.show(
                    title = context.getString(R.string.students_delete_title),
                    message = context.getString(R.string.students_delete_message, student.name),
                    confirmLabel = context.getString(R.string.action_delete),
                    isDestructive = true,
                )
            }
        },
        onSwiped = { student, hasBalance ->
            scope.launch {
                if (hasBalance) {
                    container.studentsViewModel.archiveStudent(student.id)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val result = snackbarHostState.showInstant(
                        message = context.getString(R.string.students_archived_snackbar, student.name),
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        container.studentsViewModel.restoreStudent(student.id)
                    }
                } else {
                    container.studentsViewModel.deleteStudent(student.id)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    snackbarHostState.showInstant(
                        message = context.getString(R.string.students_deleted_snackbar, student.name),
                    )
                }
            }
        },
        onRetry = {
            searchText = ""
            query = ""
            sortOrder = StudentSortOrder.RECENTLY_ACTIVE
            filter = StudentFilter.ALL
            container.studentsViewModel.load()
        },
        filter = filter,
        onFilterChange = { filter = it },
    )

    if (showTagSummary) {
        ModalBottomSheet(onDismissRequest = { showTagSummary = false }) {
            TagSummaryContent(
                viewModel = container.studentsViewModel,
                initialTag = null,
                onDismiss = { showTagSummary = false },
                onOpenStudentDetail = onOpenStudentDetail,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentListContent(
    students: List<Student>,
    balances: Map<String, PaiseBalance>,
    isLoading: Boolean,
    errorMessage: String?,
    searchText: String,
    query: String,
    sortOrder: StudentSortOrder,
    snackbarHostState: SnackbarHostState,
    onSearchTextChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSortOrderChange: (StudentSortOrder) -> Unit,
    onOpenTagSummary: () -> Unit,
    onOpenStudentDetail: (Student) -> Unit,
    onAddStudent: () -> Unit,
    onConfirmSwipe: suspend (Student, PaiseBalance) -> Boolean,
    onSwiped: (Student, Boolean) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    filter: StudentFilter = StudentFilter.ALL,
    onFilterChange: (StudentFilter) -> Unit = {},
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current

    val totalStudents = students.size
    val withBalanceCount = remember(students, balances) {
        students.count { (balances[it.id]?.paise ?: 0) > 0 }
    }
    val settledCount = remember(students, balances) {
        students.count { (balances[it.id]?.paise ?: 0) == 0 }
    }
    val overdrawnCount = remember(students, balances) {
        students.count { (balances[it.id]?.paise ?: 0) < 0 }
    }

    Scaffold(
        modifier = modifier,
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorScheme.background,
                    scrolledContainerColor = colorScheme.background,
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.students_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = Newsreader,
                                fontSize = 28.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-0.3).sp,
                                color = colorScheme.onSurface,
                            ),
                        )
                        if (students.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    R.string.students_subtitle,
                                    totalStudents,
                                    withBalanceCount,
                                ),
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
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
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    StudentSortMenu(
                        current = sortOrder,
                        onSelect = onSortOrderChange,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (students.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddStudent()
                    },
                    modifier = Modifier
                        .padding(bottom = spacing.bottomNavFabClearance)
                        .size(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Plus,
                        contentDescription = stringResource(R.string.students_add),
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .fillMaxSize(),
        ) {
            Spacer(modifier = Modifier.height(spacing.sm))
            StudentSearchField(
                value = searchText,
                onValueChange = onSearchTextChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md),
            )
            if (students.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                StudentFilterRow(
                    currentFilter = filter,
                    totalCount = totalStudents,
                    withBalanceCount = withBalanceCount,
                    settledCount = settledCount,
                    overdrawnCount = overdrawnCount,
                    onFilterChange = onFilterChange,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    isLoading -> StudentListSkeleton()
                    errorMessage != null -> ErrorState(
                        message = stringResource(R.string.students_error_load),
                        onRetry = onRetry,
                    )
                    students.isEmpty() -> EmptyStudents(onAdd = onAddStudent)
                    else -> {
                        val filtered = filterAndSortStudents(
                            students = students,
                            balances = balances,
                            query = query,
                            sortOrder = sortOrder,
                            filter = filter,
                        )
                        if (filtered.isEmpty()) {
                            val label = query.ifEmpty { stringResource(filter.labelRes) }
                            StudentListNoResults(
                                query = label,
                                onClear = {
                                    onClearSearch()
                                    onFilterChange(StudentFilter.ALL)
                                },
                                onAdd = onAddStudent,
                            )
                        } else {
                            val isFiltered = query.isNotEmpty() || filter != StudentFilter.ALL
                            StudentListView(
                                students = filtered,
                                balances = balances,
                                totalStudents = totalStudents,
                                onClearSearch = onClearSearch,
                                onResetFilter = { onFilterChange(StudentFilter.ALL) },
                                isFiltered = isFiltered,
                                onOpenStudentDetail = onOpenStudentDetail,
                                onConfirmSwipe = onConfirmSwipe,
                                onSwiped = onSwiped,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentListView(
    students: List<Student>,
    balances: Map<String, PaiseBalance>,
    totalStudents: Int,
    onClearSearch: () -> Unit,
    onResetFilter: () -> Unit,
    isFiltered: Boolean,
    onOpenStudentDetail: (Student) -> Unit,
    onConfirmSwipe: suspend (Student, PaiseBalance) -> Boolean,
    onSwiped: (Student, Boolean) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val cardRadius = spacing.radiusMd
    var staggerEnabled by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(600L)
        staggerEnabled = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = spacing.bottomNavContentClearance),
    ) {
        if (isFiltered) {
            item(key = "filter_status_indicator") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.students_showing_of, students.size, totalStudents),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(
                        onClick = {
                            onClearSearch()
                            onResetFilter()
                        },
                        contentPadding = PaddingValues(horizontal = spacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.action_reset_filter),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
        } else {
            item(key = "all_students_section_header") {
                Text(
                    text = stringResource(R.string.students_section_all).uppercase(Locale.ROOT),
                    modifier = Modifier
                        .animateItem()
                        .padding(
                            start = spacing.md + spacing.xs,
                            end = spacing.md,
                            top = spacing.xs,
                            bottom = spacing.sm,
                        )
                        .semantics { heading() },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    ),
                )
            }
        }
        itemsIndexed(
            items = students,
            key = { _, student -> student.id },
        ) { index, student ->
            val balance = balances[student.id] ?: PaiseBalance(0)
            val isFirst = index == 0
            val isLast = index == students.lastIndex
            val itemShape = RoundedCornerShape(
                topStart = if (isFirst) cardRadius else 0.dp,
                topEnd = if (isFirst) cardRadius else 0.dp,
                bottomStart = if (isLast) cardRadius else 0.dp,
                bottomEnd = if (isLast) cardRadius else 0.dp,
            )

            Box(
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.md)
                    .groupedCardBorder(
                        isFirst = isFirst,
                        isLast = isLast,
                        color = colorScheme.outlineVariant,
                        strokeWidth = 1.dp,
                        radius = cardRadius,
                    ),
            ) {
                StudentSwipeTile(
                    student = student,
                    balance = balance,
                    confirmSwipe = { onConfirmSwipe(student, balance) },
                    onSwiped = { onSwiped(student, balance.paise != 0) },
                    shape = itemShape,
                ) {
                    StaggeredEntrance(
                        index = index,
                        enabled = staggerEnabled,
                    ) {
                        Column {
                            StudentTile(
                                student = student,
                                balance = balance,
                                onTap = { onOpenStudentDetail(student) },
                            )
                            if (!isLast) {
                                HorizontalDivider(
                                    color = colorScheme.outlineVariant.copy(alpha = 0.55f),
                                    thickness = 1.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.groupedCardBorder(
    isFirst: Boolean,
    isLast: Boolean,
    color: Color,
    strokeWidth: Dp,
    radius: Dp,
): Modifier = drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    val half = strokePx / 2f
    val r = radius.toPx()
    val w = size.width
    val h = size.height

    val path = Path().apply {
        when {
            isFirst && isLast -> {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = half,
                        top = half,
                        right = w - half,
                        bottom = h - half,
                        radiusX = r,
                        radiusY = r,
                    ),
                )
            }
            isFirst -> {
                moveTo(half, h)
                lineTo(half, r)
                arcTo(
                    rect = Rect(half, half, r * 2f - half, r * 2f - half),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                )
                lineTo(w - r, half)
                arcTo(
                    rect = Rect(w - r * 2f + half, half, w - half, r * 2f - half),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                )
                lineTo(w - half, h)
            }
            isLast -> {
                moveTo(half, 0f)
                lineTo(half, h - r)
                arcTo(
                    rect = Rect(half, h - r * 2f + half, r * 2f - half, h - half),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false,
                )
                lineTo(w - r, h - half)
                arcTo(
                    rect = Rect(w - r * 2f + half, h - r * 2f + half, w - half, h - half),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false,
                )
                lineTo(w - half, 0f)
            }
            else -> {
                moveTo(half, 0f)
                lineTo(half, h)
                moveTo(w - half, 0f)
                lineTo(w - half, h)
            }
        }
    }
    drawPath(path = path, color = color, style = Stroke(width = strokePx))
}

private fun previewStudent(id: String, name: String, createdAtEpochMillis: Long): Student {
    val instant = Instant.ofEpochMilli(createdAtEpochMillis)
    return Student(
        id = id,
        name = name,
        createdAt = instant,
        updatedAt = instant,
    )
}

@Preview
@Composable
private fun StudentListEmptyPreview() {
    DNledgerTheme {
        StudentListContent(
            students = emptyList(),
            balances = emptyMap(),
            isLoading = false,
            errorMessage = null,
            searchText = "",
            query = "",
            sortOrder = StudentSortOrder.RECENTLY_ACTIVE,
            snackbarHostState = SnackbarHostState(),
            onSearchTextChange = {},
            onClearSearch = {},
            onSortOrderChange = {},
            onOpenTagSummary = {},
            onOpenStudentDetail = {},
            onAddStudent = {},
            onConfirmSwipe = { _, _ -> false },
            onSwiped = { _, _ -> },
            onRetry = {},
        )
    }
}

@Preview
@Composable
private fun StudentListErrorPreview() {
    DNledgerTheme {
        StudentListContent(
            students = emptyList(),
            balances = emptyMap(),
            isLoading = false,
            errorMessage = "Database unavailable",
            searchText = "",
            query = "",
            sortOrder = StudentSortOrder.RECENTLY_ACTIVE,
            snackbarHostState = SnackbarHostState(),
            onSearchTextChange = {},
            onClearSearch = {},
            onSortOrderChange = {},
            onOpenTagSummary = {},
            onOpenStudentDetail = {},
            onAddStudent = {},
            onConfirmSwipe = { _, _ -> false },
            onSwiped = { _, _ -> },
            onRetry = {},
        )
    }
}

@Preview
@Composable
private fun StudentListPopulatedPreview() {
    val now = 1700000000000L
    val students = listOf(
        previewStudent("1", "Aarav Sharma", now),
        previewStudent("2", "Diya Patel", now - 3600000L),
        previewStudent("3", "Kabir Verma", now - 7200000L),
    )
    DNledgerTheme {
        StudentListContent(
            students = students,
            balances = mapOf(
                "1" to PaiseBalance(250000),
                "2" to PaiseBalance(120000),
                "3" to PaiseBalance(0),
            ),
            isLoading = false,
            errorMessage = null,
            searchText = "",
            query = "",
            sortOrder = StudentSortOrder.RECENTLY_ACTIVE,
            snackbarHostState = SnackbarHostState(),
            onSearchTextChange = {},
            onClearSearch = {},
            onSortOrderChange = {},
            onOpenTagSummary = {},
            onOpenStudentDetail = {},
            onAddStudent = {},
            onConfirmSwipe = { _, _ -> false },
            onSwiped = { _, _ -> },
            onRetry = {},
        )
    }
}
