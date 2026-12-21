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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
        filteredCount = filteredCount,
        onToggleArchived = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showArchived = !showArchived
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
    filteredCount: Int,
    onToggleArchived: () -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onOpenItem: (PersonalItem) -> Unit,
) {
    val palette = rememberPersonalPalette()
    val spacing = MaterialTheme.spacing

    Scaffold(
        containerColor = palette.background,
        topBar = {
            PersonalTopBar(
                showArchived = showArchived,
                onToggleArchived = onToggleArchived,
            )
        },
        floatingActionButton = {
            if (filteredCount > 0) {
                FloatingActionButton(
                    onClick = onAdd,
                    modifier = Modifier
                        .padding(bottom = spacing.bottomNavFabClearance)
                        .size(58.dp),
                    shape = CircleShape,
                    containerColor = palette.fabContainer,
                    contentColor = palette.fabContent,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 4.dp,
                        pressedElevation = 6.dp,
                    ),
                ) {
                    Icon(
                        imageVector = AppIcons.Plus,
                        contentDescription = stringResource(R.string.personal_add_iou),
                        modifier = Modifier.size(26.dp),
                    )
                }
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
    onToggleArchived: () -> Unit,
) {
    val palette = rememberPersonalPalette()
    val archiveDescription = stringResource(
        if (showArchived) R.string.personal_show_active else R.string.personal_show_archived,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.personal_title),
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = HankenGrotesk,
                color = palette.title,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
        )

        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = archiveDescription }
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onToggleArchived),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(palette.surface, CircleShape)
                    .border(1.dp, palette.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (showArchived) AppIcons.ArchiveRestore else AppIcons.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = palette.iconMuted,
                )
            }
        }
    }
}

@Composable
private fun PersonalListBody(
    state: PersonalUiState,
    showArchived: Boolean,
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

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = spacing.md,
                        top = 10.dp,
                        end = spacing.md,
                        bottom = spacing.bottomNavContentClearance,
                    ),
                ) {
                    if (!showArchived) {
                        item(key = "personal-summary") {
                            PersonalBalanceSummaryCard(
                                owesMeTotalPaise = owesMeTotal,
                                iOweTotalPaise = iOweTotal,
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                        }
                    }

                    if (owesMe.isNotEmpty()) {
                        item(key = "section-owes-me") {
                            PersonalSectionHeader(
                                title = stringResource(R.string.personal_section_owes_me),
                                count = owesMe.size,
                                totalPaise = owesMeTotal,
                                color = palette.owesMeAccent,
                                badgeBackground = palette.owesMeBadgeBg,
                            )
                        }
                        items(items = owesMe, key = { it.id }) { item ->
                            val remaining = state.remaining[item.id] ?: item.originalAmountPaise
                            PersonalItemCard(
                                item = item,
                                remainingPaise = remaining,
                                onTap = { onOpenItem(item) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (iOwe.isNotEmpty()) {
                            item(key = "section-spacer") {
                                Spacer(modifier = Modifier.height(22.dp))
                            }
                        }
                    }

                    if (iOwe.isNotEmpty()) {
                        item(key = "section-i-owe") {
                            PersonalSectionHeader(
                                title = stringResource(R.string.personal_section_i_owe),
                                count = iOwe.size,
                                totalPaise = iOweTotal,
                                color = palette.iOweAccent,
                                badgeBackground = palette.iOweBadgeBg,
                            )
                        }
                        items(items = iOwe, key = { it.id }) { item ->
                            val remaining = state.remaining[item.id] ?: item.originalAmountPaise
                            PersonalItemCard(
                                item = item,
                                remainingPaise = remaining,
                                onTap = { onOpenItem(item) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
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
                tint = palette.iconMuted,
            )
        }
        Spacer(modifier = Modifier.height(spacing.md))
        Text(
            text = stringResource(
                if (isArchived) R.string.personal_empty_archived_title else R.string.personal_empty_active_title,
            ),
            style = MaterialTheme.typography.titleLarge.copy(
                color = palette.textPrimary,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = stringResource(
                if (isArchived) R.string.personal_empty_archived_body else R.string.personal_empty_active_body,
            ),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = palette.textSecondary,
            ),
        )
        if (!isArchived) {
            Spacer(modifier = Modifier.height(spacing.lg))
            AppButton(
                label = stringResource(R.string.personal_add_iou),
                onPressed = onAdd,
                icon = AppIcons.Plus,
                backgroundColor = palette.fabContainer,
            )
        }
    }
}
