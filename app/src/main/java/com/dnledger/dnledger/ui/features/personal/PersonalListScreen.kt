package com.dnledger.dnledger.ui.features.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalStatus
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.components.ErrorState
import com.dnledger.dnledger.ui.components.PersonalListSkeleton
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.theme.spacing
import kotlinx.coroutines.launch

private enum class PersonalBalanceFilter(val labelRes: Int) {
    ALL(R.string.personal_filter_all),
    OWED(R.string.personal_filter_owed),
    OWE(R.string.personal_filter_owe),
}

@Composable
fun PersonalListScreen(
    container: AppContainer,
    rootSnackbar: SnackbarHostState,
) {
    val state by container.personalViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var showArchived by rememberSaveable { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf(PersonalBalanceFilter.ALL) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var openedItem by remember { mutableStateOf<PersonalItem?>(null) }

    if (showAddSheet) {
        AddPersonalItemSheetHost(
            rootSnackbar = rootSnackbar,
            onAdd = { direction, personName, paise, note, dueDate ->
                container.personalViewModel.add(
                    personName = personName,
                    direction = direction,
                    originalAmountPaise = paise,
                    note = note,
                    dueDate = dueDate,
                )
            },
            onSaved = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    rootSnackbar.showInstant(
                        message = context.getString(R.string.personal_saved_snackbar),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { showAddSheet = false },
        )
    }

    val currentItem = openedItem
    if (currentItem != null) {
        val remaining = container.personalViewModel.remainingFor(
            id = currentItem.id,
            fallback = currentItem.originalAmountPaise,
        )
        PersonalDetailSheetHost(
            item = currentItem,
            remainingPaise = remaining,
            onRepay = { amountPaise, note ->
                container.personalViewModel.repay(currentItem.id, amountPaise, note)
            },
            onArchive = {
                container.personalViewModel.archive(currentItem.id)
            },
            onRepaymentSaved = { repaymentId, amountPaise ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    val result = rootSnackbar.showInstant(
                        message = context.getString(
                            R.string.personal_repayment_snackbar,
                            AppCurrency.formatPaiseUnsigned(amountPaise),
                        ),
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        container.personalViewModel.undoRepayment(repaymentId, currentItem.id)
                    }
                }
            },
            onDismiss = { openedItem = null },
        )
    }

    val filteredCount = filterPersonalItems(state.items, showArchived).size

    PersonalListScaffold(
        state = state,
        showArchived = showArchived,
        selectedFilter = selectedFilter,
        filteredCount = filteredCount,
        onToggleArchived = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showArchived = !showArchived
            selectedFilter = PersonalBalanceFilter.ALL
        },
        onSelectFilter = { filter ->
            if (selectedFilter != filter) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedFilter = filter
            }
        },
        onRetry = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            container.personalViewModel.load()
        },
        onAdd = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showAddSheet = true
        },
        onOpenItem = { item ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            openedItem = item
        },
    )
}

@Composable
private fun PersonalListScaffold(
    state: PersonalUiState,
    showArchived: Boolean,
    selectedFilter: PersonalBalanceFilter,
    filteredCount: Int,
    onToggleArchived: () -> Unit,
    onSelectFilter: (PersonalBalanceFilter) -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onOpenItem: (PersonalItem) -> Unit,
) {
    val palette = rememberPersonalPalette()
    val spacing = MaterialTheme.spacing
    val fabShape = RoundedCornerShape(16.dp)

    Scaffold(
        containerColor = palette.background,
        topBar = {
            PersonalTopBar(
                showArchived = showArchived,
                itemCount = filteredCount,
                onToggleArchived = onToggleArchived,
            )
        },
        floatingActionButton = {
            if (filteredCount > 0) {
                ExtendedFloatingActionButton(
                    onClick = onAdd,
                    modifier = Modifier.padding(bottom = spacing.bottomNavFabClearance),
                    shape = fabShape,
                    containerColor = palette.fabContainer,
                    contentColor = palette.fabContent,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 10.dp,
                    ),
                    icon = {
                        Icon(
                            imageVector = AppIcons.Plus,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.personal_new_iou),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = HankenGrotesk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    },
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(padding),
        ) {
            PersonalListBody(
                state = state,
                showArchived = showArchived,
                selectedFilter = selectedFilter,
                onSelectFilter = onSelectFilter,
                onRetry = onRetry,
                onAdd = onAdd,
                onOpenItem = onOpenItem,
            )
        }
    }
}

@Composable
private fun PersonalTopBar(
    showArchived: Boolean,
    itemCount: Int,
    onToggleArchived: () -> Unit,
) {
    val palette = rememberPersonalPalette()
    val archiveDescription = stringResource(
        if (showArchived) R.string.personal_show_active else R.string.personal_show_archived,
    )
    val subtitleText = when {
        showArchived && itemCount == 1 -> stringResource(R.string.personal_archived_balances_one, 1)
        showArchived -> stringResource(R.string.personal_archived_balances_other, itemCount)
        itemCount == 1 -> stringResource(R.string.personal_open_balances_one, 1)
        else -> stringResource(R.string.personal_open_balances_other, itemCount)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.personal_title),
                modifier = Modifier.semantics { heading() },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.title,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
        }

        val btnShape = RoundedCornerShape(12.dp)
        val btnBg = if (showArchived) palette.owesMeAvatarBg else palette.surface
        val btnBorder = if (showArchived) palette.owesMeAccent.copy(alpha = 0.25f) else palette.border
        val btnTint = if (showArchived) palette.owesMeAccent else palette.iconMuted

        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = archiveDescription }
                .clip(btnShape)
                .clickable(role = Role.Button, onClick = onToggleArchived),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(btnBg, btnShape)
                    .border(1.dp, btnBorder, btnShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (showArchived) AppIcons.ArchiveRestore else AppIcons.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = btnTint,
                )
            }
        }
    }
}

@Composable
private fun PersonalFilterTabs(
    selectedFilter: PersonalBalanceFilter,
    onSelectFilter: (PersonalBalanceFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberPersonalPalette()
    val trackShape = RoundedCornerShape(14.dp)
    val pillShape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.tabTrack, trackShape)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonalBalanceFilter.entries.forEach { filter ->
            val isSelected = selectedFilter == filter
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (isSelected) {
                            Modifier.shadow(
                                elevation = 1.dp,
                                shape = pillShape,
                                ambientColor = Color.Black.copy(alpha = 0.06f),
                                spotColor = Color.Black.copy(alpha = 0.06f),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clip(pillShape)
                    .background(if (isSelected) palette.tabSelectedSurface else Color.Transparent)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                    }
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 6.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(filter.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = if (isSelected) palette.textPrimary else palette.textMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun PersonalListBody(
    state: PersonalUiState,
    showArchived: Boolean,
    selectedFilter: PersonalBalanceFilter,
    onSelectFilter: (PersonalBalanceFilter) -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onOpenItem: (PersonalItem) -> Unit,
) {
    val palette = rememberPersonalPalette()
    val spacing = MaterialTheme.spacing

    when {
        state.errorMessage != null && state.items.isEmpty() -> {
            ErrorState(
                message = stringResource(R.string.personal_error_load),
                onRetry = onRetry,
            )
        }

        state.isLoading && state.items.isEmpty() -> {
            PersonalListSkeleton()
        }

        else -> {
            val filtered = filterPersonalItems(state.items, showArchived)
            if (filtered.isEmpty()) {
                EmptyPersonalView(
                    isArchived = showArchived,
                    onAdd = onAdd,
                )
            } else {
                val owesMe = filtered.filter { it.direction == PersonalDirection.OWES_ME }
                val iOwe = filtered.filter { it.direction == PersonalDirection.I_OWE }
                val owesMeTotal = owesMe.sumOf { state.remaining[it.id] ?: it.originalAmountPaise }
                val iOweTotal = iOwe.sumOf { state.remaining[it.id] ?: it.originalAmountPaise }

                val showOwesSection = selectedFilter != PersonalBalanceFilter.OWE && owesMe.isNotEmpty()
                val showOweSection = selectedFilter != PersonalBalanceFilter.OWED && iOwe.isNotEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = spacing.md,
                        top = 8.dp,
                        end = spacing.md,
                        bottom = spacing.bottomNavContentClearance + 56.dp,
                    ),
                ) {
                    if (!showArchived) {
                        item(key = "personal-summary") {
                            PersonalBalanceSummaryCard(
                                owesMeTotalPaise = owesMeTotal,
                                iOweTotalPaise = iOweTotal,
                            )
                        }
                    }

                    item(key = "personal-filter-tabs") {
                        Spacer(modifier = Modifier.height(if (showArchived) 4.dp else 20.dp))
                        PersonalFilterTabs(
                            selectedFilter = selectedFilter,
                            onSelectFilter = onSelectFilter,
                        )
                    }

                    if (showOwesSection) {
                        item(key = "section-owes-me") {
                            Spacer(modifier = Modifier.height(20.dp))
                            PersonalSectionHeader(
                                title = stringResource(R.string.personal_section_owes_me),
                                count = owesMe.size,
                                totalPaise = owesMeTotal,
                                color = palette.owesMeAccent,
                            )
                            PersonalSectionCard(
                                items = owesMe,
                                remainingMap = state.remaining,
                                sectionTotalPaise = owesMeTotal,
                                onOpenItem = onOpenItem,
                            )
                        }
                    }

                    if (showOweSection) {
                        item(key = "section-i-owe") {
                            Spacer(modifier = Modifier.height(20.dp))
                            PersonalSectionHeader(
                                title = stringResource(R.string.personal_section_i_owe),
                                count = iOwe.size,
                                totalPaise = iOweTotal,
                                color = palette.iOweAccent,
                            )
                            PersonalSectionCard(
                                items = iOwe,
                                remainingMap = state.remaining,
                                sectionTotalPaise = iOweTotal,
                                onOpenItem = onOpenItem,
                            )
                        }
                    }

                    if (!showOwesSection && !showOweSection) {
                        item(key = "section-empty-filter") {
                            Spacer(modifier = Modifier.height(20.dp))
                            EmptyFilterCard(filter = selectedFilter)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFilterCard(filter: PersonalBalanceFilter) {
    val palette = rememberPersonalPalette()
    val shape = RoundedCornerShape(18.dp)
    val bodyRes = if (filter == PersonalBalanceFilter.OWED) {
        R.string.personal_empty_filter_body_owed
    } else {
        R.string.personal_empty_filter_body_owe
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface, shape)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.personal_empty_filter_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = HankenGrotesk,
                color = palette.textPrimary,
                fontWeight = FontWeight.Medium,
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(bodyRes),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = HankenGrotesk,
                color = palette.textMuted,
                fontSize = 13.sp,
            ),
        )
    }
}

internal fun filterPersonalItems(
    items: List<PersonalItem>,
    showArchived: Boolean,
): List<PersonalItem> = items.filter { item ->
    val isSettledOrArchived =
        item.status == PersonalStatus.ARCHIVED || item.status == PersonalStatus.PAID
    isSettledOrArchived == showArchived
}

@Composable
private fun EmptyPersonalView(
    isArchived: Boolean,
    onAdd: () -> Unit,
) {
    val palette = rememberPersonalPalette()
    val spacing = MaterialTheme.spacing

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(palette.surface, CircleShape)
                .border(1.dp, palette.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Wallet,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = palette.textMuted,
            )
        }
        Spacer(modifier = Modifier.height(spacing.md))
        Text(
            text = stringResource(
                if (isArchived) R.string.personal_empty_archived_title else R.string.personal_empty_active_title,
            ),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = HankenGrotesk,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = stringResource(
                if (isArchived) R.string.personal_empty_archived_body else R.string.personal_empty_active_body,
            ),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = palette.textSecondary,
            ),
        )
        if (!isArchived) {
            Spacer(modifier = Modifier.height(spacing.lg))
            AppButton(
                label = stringResource(R.string.personal_new_iou),
                onPressed = onAdd,
                icon = AppIcons.Plus,
                backgroundColor = palette.fabContainer,
            )
        }
    }
}
