package com.dnledger.dnledger.ui.features.personal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.service.ShareService
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import com.dnledger.dnledger.domain.model.PersonalStatus
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import java.util.concurrent.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalDetailSheetHost(
    item: PersonalItem,
    remainingPaise: Int,
    onRepay: suspend (amountPaise: Int, note: String?) -> PersonalRepayment,
    onDelete: suspend () -> Unit,
    onRepaymentSaved: (repaymentId: String, amountPaise: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        PersonalDetailContent(
            item = item,
            remainingPaise = remainingPaise,
            onRepay = onRepay,
            onDelete = onDelete,
            onShare = { message -> ShareService.shareText(context, message) },
            onRepaymentSaved = onRepaymentSaved,
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun PersonalDetailContent(
    item: PersonalItem,
    remainingPaise: Int,
    onRepay: suspend (amountPaise: Int, note: String?) -> PersonalRepayment,
    onDelete: suspend () -> Unit,
    onShare: (String) -> Unit,
    onRepaymentSaved: (repaymentId: String, amountPaise: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val confirm = rememberConfirmDialog()

    var showRepayForm by remember { mutableStateOf(false) }
    var repayAmount by remember { mutableStateOf(TextFieldValue()) }
    var repayNote by remember { mutableStateOf(TextFieldValue()) }
    var repayError by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val palette = rememberPersonalPalette()
    val owesMe = item.direction == PersonalDirection.OWES_ME
    val accentColor = if (owesMe) palette.owesMeAccent else palette.iOweAccent
    val originalPaise = item.originalAmountPaise
    val repaidPaise = originalPaise - remainingPaise
    val progress = if (originalPaise > 0) {
        (repaidPaise.toFloat() / originalPaise.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }

    fun submitRepayment() {
        val parsedPaise = runCatching {
            AppCurrency.parseRupeesToPaise(repayAmount.text)
        }.getOrDefault(0)
        when {
            parsedPaise <= 0 -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                repayError = context.getString(R.string.tx_error_zero_amount)
            }

            parsedPaise > remainingPaise -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                repayError = context.getString(
                    R.string.personal_repayment_exceeds,
                    AppCurrency.formatPaiseUnsigned(remainingPaise),
                )
            }

            else -> {
                repayError = null
                isLoading = true
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    try {
                        val trimmedNote = repayNote.text.trim().ifEmpty { null }
                        val saved = onRepay(parsedPaise, trimmedNote)
                        onRepaymentSaved(saved.id, parsedPaise)
                        onDismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        repayError = context.getString(R.string.personal_repayment_error)
                    } finally {
                        isLoading = false
                    }
                }
            }
        }
    }

    fun deleteItem() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            val confirmed = confirm.show(
                title = "Delete IOU?",
                message = "Permanently delete the IOU for ${item.personName} and all its repayments?",
                confirmLabel = context.getString(R.string.action_delete),
                isDestructive = true,
                detailLabel = "${item.personName} · Remaining ${AppCurrency.formatPaiseUnsigned(remainingPaise)}",
            )
            if (confirmed) {
                onDelete()
                onDismiss()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.md)
            .padding(bottom = spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.personName,
                    modifier = Modifier.semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(modifier = Modifier.height(spacing.xxs))
                Row {
                    StatusChip(
                        text = item.direction.label,
                        color = accentColor,
                    )
                    if (item.status == PersonalStatus.PAID) {
                        Spacer(modifier = Modifier.width(spacing.xs))
                        StatusChip(
                            text = stringResource(R.string.personal_settled_chip),
                            color = colorScheme.tertiary,
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val verb = context.getString(
                        if (owesMe) R.string.personal_share_verb_owes_me else R.string.personal_share_verb_i_owe,
                    )
                    onShare(
                        context.getString(
                            R.string.personal_share_message,
                            item.personName,
                            verb,
                            AppCurrency.formatPaiseUnsigned(remainingPaise),
                            AppCurrency.formatPaiseUnsigned(item.originalAmountPaise),
                        ),
                    )
                },
            ) {
                Icon(
                    imageVector = AppIcons.Share2,
                    contentDescription = stringResource(R.string.personal_share_iou),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = ::deleteItem) {
                Icon(
                    imageVector = AppIcons.Trash2,
                    contentDescription = "Delete IOU",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.lg))
        BalanceHero(
            remainingPaise = remainingPaise,
            originalPaise = originalPaise,
            repaidPaise = repaidPaise,
            progress = progress,
            accentColor = accentColor,
        )

        val note = item.note
        if (!note.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(spacing.md))
            Row {
                Icon(
                    imageVector = AppIcons.FileText,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(spacing.xs))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurfaceVariant),
                )
            }
        }

        val dueDate = item.dueDate
        if (dueDate != null) {
            Spacer(modifier = Modifier.height(spacing.xs))
            Row {
                Icon(
                    imageVector = AppIcons.Calendar,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(spacing.xs))
                Text(
                    text = stringResource(R.string.personal_due_date_set, AppDate.formatFull(dueDate)),
                    style = MaterialTheme.typography.bodySmall.copy(color = colorScheme.onSurfaceVariant),
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.lg))
        if (!showRepayForm && remainingPaise > 0) {
            AppButton(
                label = stringResource(R.string.personal_record_repayment),
                onPressed = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showRepayForm = true
                },
                icon = AppIcons.Coins,
                backgroundColor = accentColor,
            )
        } else if (showRepayForm && remainingPaise > 0) {
            RepaymentForm(
                repayAmount = repayAmount,
                repayNote = repayNote,
                repayError = repayError,
                isLoading = isLoading,
                accentColor = accentColor,
                onAmountChange = { incoming ->
                    repayAmount = incoming
                    if (repayError != null) {
                        repayError = null
                    }
                },
                onNoteChange = { repayNote = it },
                onCancel = { showRepayForm = false },
                onSave = ::submitRepayment,
            )
        }
    }
}
