package com.dnledger.dnledger.ui.features.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.components.AmountInput
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.components.AppTextField
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPersonalItemSheetHost(
    rootSnackbar: SnackbarHostState,
    onAdd: suspend (
        direction: PersonalDirection,
        personName: String,
        paise: Int,
        note: String?,
        dueDate: Instant?,
    ) -> Unit,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        AddPersonalItemContent(
            rootSnackbar = rootSnackbar,
            onAdd = onAdd,
            onDismiss = onDismiss,
            onSaved = onSaved,
        )
    }
}

@Composable
fun AddPersonalItemContent(
    rootSnackbar: SnackbarHostState,
    onAdd: suspend (
        direction: PersonalDirection,
        personName: String,
        paise: Int,
        note: String?,
        dueDate: Instant?,
    ) -> Unit,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var direction by remember { mutableStateOf(PersonalDirection.OWES_ME) }
    var name by remember { mutableStateOf(TextFieldValue()) }
    var amount by remember { mutableStateOf(TextFieldValue()) }
    var note by remember { mutableStateOf(TextFieldValue()) }
    var dueDate by remember { mutableStateOf<Instant?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    fun save() {
        val trimmedName = name.text.trim()
        if (trimmedName.isEmpty()) {
            nameError = context.getString(R.string.personal_name_required)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        val paiseResult = runCatching { AppCurrency.parseRupeesToPaise(amount.text) }
        if (paiseResult.isFailure) {
            amountError = paiseResult.exceptionOrNull()?.message
                ?: context.getString(R.string.tx_error_invalid_amount)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        val paise = paiseResult.getOrNull()
        if (paise == null || paise <= 0) {
            amountError = context.getString(R.string.tx_error_zero_amount)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        nameError = null
        amountError = null
        saveError = null
        isLoading = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            try {
                onAdd(
                    direction,
                    trimmedName,
                    paise,
                    note.text.trim().ifEmpty { null },
                    dueDate,
                )
                onSaved()
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                saveError = context.getString(R.string.personal_save_error)
            } finally {
                isLoading = false
            }
        }
    }

    val palette = rememberPersonalPalette()
    val accentColor = if (direction == PersonalDirection.OWES_ME) {
        palette.owesMeAccent
    } else {
        palette.iOweAccent
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.md)
            .padding(bottom = spacing.lg),
    ) {
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = stringResource(R.string.personal_record_iou),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(modifier = Modifier.height(spacing.md))

        Row {
            DirectionCard(
                label = stringResource(R.string.personal_owes_you),
                subtitle = stringResource(R.string.personal_owes_you_subtitle),
                icon = AppIcons.ArrowDownLeft,
                selected = direction == PersonalDirection.OWES_ME,
                selectedColor = palette.owesMeAccent,
                onTap = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    direction = PersonalDirection.OWES_ME
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(spacing.sm))
            DirectionCard(
                label = stringResource(R.string.personal_you_owe),
                subtitle = stringResource(R.string.personal_you_owe_subtitle),
                icon = AppIcons.ArrowUpRight,
                selected = direction == PersonalDirection.I_OWE,
                selectedColor = palette.iOweAccent,
                onTap = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    direction = PersonalDirection.I_OWE
                },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(spacing.md))
        AppTextField(
            label = stringResource(R.string.personal_name_label),
            value = name,
            onValueChange = { incoming ->
                name = incoming
                if (nameError != null) nameError = null
            },
            hint = stringResource(R.string.personal_name_hint),
            required = true,
            errorText = nameError,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        AmountInput(
            value = amount,
            onValueChange = { incoming ->
                amount = incoming
                if (amountError != null) {
                    amountError = null
                }
            },
            errorText = amountError,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        AppTextField(
            label = stringResource(R.string.tx_note_label_optional),
            value = note,
            onValueChange = { note = it },
            hint = stringResource(R.string.personal_note_hint),
        )
        Spacer(modifier = Modifier.height(spacing.sm))

        Row(
            modifier = Modifier
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showDatePicker = true
                }
                .heightIn(min = 48.dp)
                .padding(vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = AppIcons.Calendar,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(spacing.md))
            val currentDueDate = dueDate
            Text(
                text = if (currentDueDate == null) {
                    stringResource(R.string.personal_due_date_empty)
                } else {
                    stringResource(R.string.personal_due_date_set, AppDate.formatFull(currentDueDate))
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (currentDueDate == null) {
                        colorScheme.onSurfaceVariant
                    } else {
                        colorScheme.onSurface
                    },
                ),
            )
            if (currentDueDate != null) {
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { dueDate = null }) {
                    Icon(
                        imageVector = AppIcons.X,
                        contentDescription = stringResource(R.string.personal_clear_due_date),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        saveError?.let { err ->
            Spacer(modifier = Modifier.height(spacing.sm))
            Text(
                text = err,
                color = colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(modifier = Modifier.height(spacing.lg))
        AppButton(
            label = stringResource(R.string.personal_save_iou),
            onPressed = if (isLoading) null else ::save,
            isLoading = isLoading,
            backgroundColor = accentColor,
        )
    }

    if (showDatePicker) {
        DueDatePicker(
            initialDate = dueDate,
            onPicked = { dueDate = it },
            onDismiss = { showDatePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDatePicker(
    initialDate: Instant?,
    onPicked: (Instant) -> Unit,
    onDismiss: () -> Unit,
) {
    val zoneId = ZoneId.systemDefault()
    val today = LocalDate.now(zoneId)
    val initialLocal = initialDate?.atZone(zoneId)?.toLocalDate() ?: today.plusDays(7L)
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialLocal.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            private val firstUtc = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            private val lastUtc = today.plusDays(1095L).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis in firstUtc..lastUtc
        },
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .atStartOfDay(zoneId)
                            .toInstant()
                        onPicked(picked)
                    }
                },
            ) {
                Text(text = "OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
private fun DirectionCard(
    label: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    selectedColor: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(spacing.radiusSm)

    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) selectedColor.copy(alpha = 0.08f) else colorScheme.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) selectedColor else colorScheme.outlineVariant,
                shape = shape,
            )
            .clickable { onTap() }
            .padding(spacing.sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (selected) selectedColor else colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = if (selected) selectedColor else colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Text(
            text = subtitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                color = colorScheme.onSurfaceVariant,
            ),
        )
    }
}
