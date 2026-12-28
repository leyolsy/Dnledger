package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.InsufficientBalanceException
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.PaymentMode
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionTagView
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppLogger
import com.dnledger.dnledger.ui.components.AmountInput
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.components.DialogTone
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.spacing
import java.time.Instant
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlinx.coroutines.launch

data class AddTransactionDraft(
    val type: TransactionType,
    val amountPaise: Int,
    val note: String?,
    val source: String?,
    val date: Instant,
    val tag: String?,
    val tagAmountPaise: Int? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheetHost(
    student: Student?,
    type: TransactionType,
    onSubmit: suspend (Student, AddTransactionDraft) -> Transaction,
    loadTags: suspend () -> List<String>,
    onDismiss: () -> Unit,
    onSaved: (Transaction) -> Unit,
    onOverdraw: (student: Student, availablePaise: Int, attemptedPaise: Int?) -> Unit,
    onError: () -> Unit,
    allowTypeChange: Boolean = false,
    initialAmountPaise: Int? = null,
    students: List<Student>? = null,
    studentBalances: Map<String, PaiseBalance> = emptyMap(),
    loadStudentActiveTags: suspend (String) -> List<TransactionTagView> = { emptyList() },
    getStudentBalance: suspend (String) -> Int = { Int.MAX_VALUE },
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        AddTransactionContent(
            student = student,
            students = students,
            studentBalances = studentBalances,
            type = type,
            allowTypeChange = allowTypeChange,
            initialAmountPaise = initialAmountPaise,
            onSubmit = onSubmit,
            loadTags = loadTags,
            loadStudentActiveTags = loadStudentActiveTags,
            getStudentBalance = getStudentBalance,
            onDismiss = onDismiss,
            onSaved = onSaved,
            onOverdraw = onOverdraw,
            onError = onError,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTransactionContent(
    student: Student?,
    students: List<Student>?,
    type: TransactionType,
    allowTypeChange: Boolean,
    initialAmountPaise: Int?,
    onSubmit: suspend (Student, AddTransactionDraft) -> Transaction,
    loadTags: suspend () -> List<String>,
    onDismiss: () -> Unit,
    onSaved: (Transaction) -> Unit,
    onOverdraw: (student: Student, availablePaise: Int, attemptedPaise: Int?) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier,
    studentBalances: Map<String, PaiseBalance> = emptyMap(),
    loadStudentActiveTags: suspend (String) -> List<TransactionTagView> = { emptyList() },
    getStudentBalance: suspend (String) -> Int = { Int.MAX_VALUE },
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var selectedType by remember(type) { mutableStateOf(type) }
    var selectedStudent by remember(student) {
        mutableStateOf(student)
    }
    var adjustmentPositive by remember { mutableStateOf(true) }
    var showExtraDetails by remember { mutableStateOf(false) }
    var paymentMode by remember { mutableStateOf(PaymentMode.ONLINE) }
    var availableTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedDate by remember { mutableStateOf(Instant.now()) }
    var isLoading by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var noteError by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    val initialAmountText = remember(initialAmountPaise) {
        if (initialAmountPaise != null && initialAmountPaise > 0) {
            if (initialAmountPaise % 100 == 0) {
                (initialAmountPaise / 100).toString()
            } else {
                "${initialAmountPaise / 100}.${(initialAmountPaise % 100).toString().padStart(2, '0')}"
            }
        } else {
            ""
        }
    }
    val confirm = rememberConfirmDialog()
    var amount by remember(initialAmountPaise) { mutableStateOf(TextFieldValue(initialAmountText)) }
    var note by remember { mutableStateOf(TextFieldValue()) }
    var tag by remember { mutableStateOf(TextFieldValue()) }
    var tagAmount by remember { mutableStateOf(TextFieldValue()) }
    var studentActiveTags by remember { mutableStateOf<List<TransactionTagView>>(emptyList()) }
    var currentStudentBalancePaise by remember { mutableStateOf(Int.MAX_VALUE) }

    val isReturnMode = selectedType == TransactionType.GIVEN || selectedType == TransactionType.RETURNED_TO_STUDENT

    LaunchedEffect(Unit) {
        try {
            availableTags = loadTags()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.debug("Failed to load tag suggestions", error = e)
        }
    }

    LaunchedEffect(selectedStudent?.id, selectedType) {
        val sid = selectedStudent?.id
        if (sid != null) {
            studentActiveTags = runCatching { loadStudentActiveTags(sid) }.getOrDefault(emptyList())
            currentStudentBalancePaise = runCatching { getStudentBalance(sid) }.getOrDefault(Int.MAX_VALUE)
        } else {
            studentActiveTags = emptyList()
            currentStudentBalancePaise = Int.MAX_VALUE
        }
    }

    fun performSave(
        saveStudent: Student,
        finalAmountPaise: Int,
        rawPaise: Int,
        cleanTag: String?,
        parsedTagAmount: Int?,
    ) {
        formError = null
        amountError = null
        noteError = null
        isLoading = true

        scope.launch {
            try {
                val source = if (selectedType == TransactionType.RECEIVED) paymentMode.dbValue else null
                val draft = AddTransactionDraft(
                    type = selectedType,
                    amountPaise = finalAmountPaise,
                    note = note.text.trim().ifEmpty { null },
                    source = source,
                    date = selectedDate,
                    tag = cleanTag,
                    tagAmountPaise = parsedTagAmount,
                )
                val saved = onSubmit(saveStudent, draft)
                onSaved(saved)
                onDismiss()
            } catch (e: InsufficientBalanceException) {
                onDismiss()
                onOverdraw(saveStudent, e.availablePaise, rawPaise)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                formError = context.getString(R.string.error_log_amount)
                onError()
            } finally {
                isLoading = false
            }
        }
    }

    fun save() {
        val saveStudent = selectedStudent
        if (saveStudent == null) {
            formError = context.getString(R.string.tx_error_missing_student)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        val parsed = runCatching { AppCurrency.parseRupeesToPaise(amount.text) }
        if (parsed.isFailure) {
            amountError = parsed.exceptionOrNull()?.message
                ?: context.getString(R.string.tx_error_invalid_amount)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        val rawPaise = parsed.getOrNull()
        if (rawPaise == null || rawPaise <= 0) {
            amountError = context.getString(R.string.tx_error_zero_amount)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        if (selectedType == TransactionType.ADJUSTMENT && note.text.isBlank()) {
            noteError = context.getString(R.string.tx_error_adjustment_reason)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }

        // Hard stop: never allow returning more than the student's main balance.
        if (isReturnMode && currentStudentBalancePaise != Int.MAX_VALUE && rawPaise > currentStudentBalancePaise) {
            amountError = "Cannot return ${AppCurrency.formatPaiseUnsigned(rawPaise)} — ${saveStudent.name} only has ${AppCurrency.formatPaiseUnsigned(currentStudentBalancePaise)}."
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }

        val finalAmountPaise =
            if (selectedType == TransactionType.ADJUSTMENT && !adjustmentPositive) {
                -rawPaise
            } else {
                rawPaise
            }

        val rawTag = tag.text.trim().ifEmpty { null }
        val strippedTag = rawTag?.replace(Regex("^#+"), "")?.trim()
        val cleanTag = if (!strippedTag.isNullOrEmpty()) strippedTag else null
        val parsedTagAmount = if (!isReturnMode && cleanTag != null && tagAmount.text.isNotBlank()) {
            runCatching { AppCurrency.parseRupeesToPaise(tagAmount.text) }.getOrNull()
                ?.takeIf { it > 0 && it <= kotlin.math.abs(finalAmountPaise) }
        } else {
            null
        }

        val matchedActiveTag = if (isReturnMode && cleanTag != null) {
            studentActiveTags.firstOrNull { it.tagName.equals(cleanTag, ignoreCase = true) }
        } else null

        if (matchedActiveTag != null && rawPaise > matchedActiveTag.amountPaise) {
            val extraFromMain = rawPaise - matchedActiveTag.amountPaise
            val newMain = (currentStudentBalancePaise - rawPaise).coerceAtLeast(0)
            scope.launch {
                val confirmed = confirm.show(
                    title = "Clear #${matchedActiveTag.tagName}?",
                    message = "${saveStudent.name} has ${AppCurrency.formatPaiseUnsigned(matchedActiveTag.amountPaise)} in #${matchedActiveTag.tagName}. " +
                        "Returning ${AppCurrency.formatPaiseUnsigned(rawPaise)} will clear #${matchedActiveTag.tagName} (moving to Settled) " +
                        "and take ${AppCurrency.formatPaiseUnsigned(extraFromMain)} from the main balance.",
                    confirmLabel = "Return ${AppCurrency.formatPaiseUnsigned(rawPaise)}",
                    tone = DialogTone.WARNING,
                    detailLabel = "#${matchedActiveTag.tagName}: ${AppCurrency.formatPaiseUnsigned(matchedActiveTag.amountPaise)} → ₹0 · Main: ${AppCurrency.formatPaiseUnsigned(currentStudentBalancePaise)} → ${AppCurrency.formatPaiseUnsigned(newMain)}",
                )
                if (confirmed) {
                    performSave(saveStudent, finalAmountPaise, rawPaise, matchedActiveTag.tagName, null)
                }
            }
            return
        }

        performSave(saveStudent, finalAmountPaise, rawPaise, cleanTag, parsedTagAmount)
    }

    val studentLabel = selectedStudent?.name ?: stringResource(R.string.tx_default_student)
    val headingText = when (selectedType) {
        TransactionType.RECEIVED -> stringResource(R.string.tx_heading_received, studentLabel)
        TransactionType.GIVEN -> stringResource(R.string.tx_heading_returned, studentLabel)
        TransactionType.RETURNED_TO_TEACHER -> stringResource(R.string.tx_heading_student_returned, studentLabel)
        TransactionType.RETURNED_TO_STUDENT -> stringResource(R.string.tx_heading_returned, studentLabel)
        TransactionType.ADJUSTMENT -> stringResource(R.string.tx_heading_adjustment, studentLabel)
    }
    val submitLabel = when (selectedType) {
        TransactionType.RECEIVED -> stringResource(R.string.tx_submit_received)
        TransactionType.GIVEN, TransactionType.RETURNED_TO_STUDENT -> stringResource(R.string.tx_submit_returned)
        TransactionType.RETURNED_TO_TEACHER -> stringResource(R.string.tx_submit_student_returned)
        TransactionType.ADJUSTMENT -> stringResource(R.string.tx_submit_adjustment)
    }
    val palette = rememberLedgerPalette()
    val accentColor = when (selectedType) {
        TransactionType.RECEIVED, TransactionType.RETURNED_TO_TEACHER -> palette.green
        TransactionType.GIVEN, TransactionType.RETURNED_TO_STUDENT -> palette.amber
        TransactionType.ADJUSTMENT -> palette.ink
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
            text = headingText,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(spacing.md))

        if (student == null && !students.isNullOrEmpty()) {
            StudentSelector(
                students = students,
                selected = selectedStudent,
                onSelected = {
                    selectedStudent = it
                    if (formError != null) formError = null
                },
                balances = studentBalances,
            )
            Spacer(modifier = Modifier.height(spacing.md))
        }

        if (allowTypeChange) {
            TransactionTypeChipsRow(
                selectedType = selectedType,
                onTypeChanged = { selectedType = it },
            )
            Spacer(modifier = Modifier.height(spacing.md))
        }

        if (selectedType == TransactionType.ADJUSTMENT) {
            AdjustmentSignToggle(
                isPositive = adjustmentPositive,
                onSignChanged = { adjustmentPositive = it },
            )
            Spacer(modifier = Modifier.height(spacing.md))
        }

        AmountInput(
            value = amount,
            onValueChange = {
                amount = it
                if (amountError != null) {
                    amountError = null
                }
            },
            errorText = amountError,
        )

        if (selectedType == TransactionType.RECEIVED) {
            Spacer(modifier = Modifier.height(spacing.md))
            PaymentModeChipsRow(
                mode = paymentMode,
                onChanged = { paymentMode = it },
            )
        }

        Spacer(modifier = Modifier.height(spacing.md))

        val isAdjustment = selectedType == TransactionType.ADJUSTMENT
        TextField(
            value = note,
            onValueChange = {
                note = it
                if (noteError != null) {
                    noteError = null
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(
                    stringResource(
                        if (isAdjustment) R.string.tx_note_label_adjustment else R.string.tx_note_label_optional,
                    ),
                )
            },
            placeholder = {
                Text(
                    stringResource(
                        if (isAdjustment) R.string.tx_note_hint_adjustment else R.string.tx_note_hint_optional,
                    ),
                )
            },
            supportingText = noteError?.let { err -> { Text(text = err) } },
            isError = noteError != null,
        )

        Spacer(modifier = Modifier.height(spacing.sm))

        if (isReturnMode) {
            if (studentActiveTags.isNotEmpty()) {
                Text(
                    text = "Deduct from tag (optional)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    for (tv in studentActiveTags) {
                        val isSelected = tag.text.trim().equals(tv.tagName, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                tag = TextFieldValue(if (isSelected) "" else tv.tagName)
                            },
                            label = {
                                Text(
                                    text = "#${tv.tagName} · ${AppCurrency.formatPaiseUnsigned(tv.amountPaise)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isSelected) {
                                            colorScheme.onPrimaryContainer
                                        } else {
                                            colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            },
                            leadingIcon = {},
                        )
                    }
                }
            }
        } else {
            TextField(
                value = tag,
                onValueChange = { tag = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.tx_tag_label)) },
                leadingIcon = {
                    Icon(
                        imageVector = AppIcons.Tag,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (tag.text.isNotEmpty()) {
                        IconButton(onClick = { tag = TextFieldValue() }) {
                            Icon(
                                imageVector = AppIcons.X,
                                contentDescription = stringResource(R.string.tx_clear_tag),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )

            if (availableTags.isNotEmpty()) {
                val tagFilter = tag.text.trim().removePrefix("#").lowercase(Locale.ROOT)
                val matchingTags = if (tagFilter.isEmpty()) availableTags else availableTags.filter {
                    it.lowercase(Locale.ROOT).contains(tagFilter)
                }
                if (matchingTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        for (suggestion in matchingTags) {
                            val isSelected = tag.text.trim().lowercase(Locale.ROOT) ==
                                suggestion.lowercase(Locale.ROOT)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    tag = TextFieldValue(if (isSelected) "" else suggestion)
                                    if (isSelected) tagAmount = TextFieldValue()
                                },
                                label = {
                                    Text(
                                        text = "#$suggestion",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isSelected) {
                                                colorScheme.onPrimaryContainer
                                            } else {
                                                colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                    )
                                },
                                leadingIcon = {},
                            )
                        }
                    }
                }
            }

            if (tag.text.trim().removePrefix("#").isNotEmpty()) {
                Spacer(modifier = Modifier.height(spacing.xs))
                TextField(
                    value = tagAmount,
                    onValueChange = { tagAmount = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Tag amount (optional, defaults to full)") },
                    prefix = { Text("₹ ") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.sm))

        ExtraDetailsSection(
            isExpanded = showExtraDetails,
            onToggle = { showExtraDetails = !showExtraDetails },
            selectedDate = selectedDate,
            onDatePicked = { selectedDate = it },
        )

        formError?.let { err ->
            Spacer(modifier = Modifier.height(spacing.md))
            Text(
                text = err,
                color = colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(modifier = Modifier.height(spacing.lg))

        AppButton(
            label = submitLabel,
            onPressed = if (isLoading) null else ::save,
            isLoading = isLoading,
            backgroundColor = accentColor,
        )
    }
}

private fun previewStudent(): Student {
    val now = Instant.now()
    return Student(
        id = "s1",
        name = "Aarav Sharma",
        createdAt = now,
        updatedAt = now,
    )
}

@Preview
@Composable
private fun AddTransactionContentReceivedPreview() {
    DNledgerTheme {
        AddTransactionContent(
            student = previewStudent(),
            students = null,
            type = TransactionType.RECEIVED,
            allowTypeChange = false,
            initialAmountPaise = null,
            onSubmit = { _, draft ->
                val now = Instant.now()
                Transaction(
                    id = "t1",
                    studentId = "s1",
                    type = draft.type,
                    amountPaise = draft.amountPaise,
                    date = draft.date,
                    createdAt = now,
                )
            },
            loadTags = { emptyList() },
            onDismiss = {},
            onSaved = {},
            onOverdraw = { _, _, _ -> },
            onError = {},
        )
    }
}

@Preview
@Composable
private fun AddTransactionContentAdjustmentPreview() {
    DNledgerTheme {
        AddTransactionContent(
            student = previewStudent(),
            students = null,
            type = TransactionType.ADJUSTMENT,
            allowTypeChange = false,
            initialAmountPaise = null,
            onSubmit = { _, draft ->
                val now = Instant.now()
                Transaction(
                    id = "t1",
                    studentId = "s1",
                    type = draft.type,
                    amountPaise = draft.amountPaise,
                    date = draft.date,
                    createdAt = now,
                )
            },
            loadTags = { emptyList() },
            onDismiss = {},
            onSaved = {},
            onOverdraw = { _, _, _ -> },
            onError = {},
        )
    }
}
