package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.data.repository.TagRepository
import com.dnledger.dnledger.domain.model.TagAllocation
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionTagView
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.components.DialogTone
import com.dnledger.dnledger.ui.components.DnDialogActionRow
import com.dnledger.dnledger.ui.components.DnDialogContainer
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionManageSheetHost(
    transaction: Transaction,
    studentName: String,
    assignedTags: List<TransactionTagView>,
    viewModel: StudentsViewModel,
    onDismiss: () -> Unit,
    onOpenTag: (String) -> Unit,
    onRequestDelete: (Transaction) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = rememberLedgerPalette()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val allTags by viewModel.observeAllTags().collectAsStateWithLifecycle(initialValue = emptyList())
    val maxTxPaise = abs(transaction.amountPaise)
    val totalTaggedPaise = remember(assignedTags) { assignedTags.sumOf { it.amountPaise } }
    val untaggedPaise = (maxTxPaise - totalTaggedPaise).coerceAtLeast(0)

    var tagNameInput by remember { mutableStateOf("") }
    var amountInput by remember(untaggedPaise) {
        mutableStateOf(if (untaggedPaise > 0) paiseToPlainRupees(untaggedPaise) else "")
    }
    var existingStudentAlloc by remember { mutableStateOf<TagAllocation?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var editingTag by remember { mutableStateOf<TransactionTagView?>(null) }
    var editingAmountInput by remember { mutableStateOf("") }
    var editingError by remember { mutableStateOf<String?>(null) }

    val cleanedTagInput = remember(tagNameInput) { TagRepository.cleanTagName(tagNameInput) }
    val matchingOnSameTx = remember(assignedTags, cleanedTagInput) {
        if (cleanedTagInput == null) null
        else assignedTags.firstOrNull { it.tagName.equals(cleanedTagInput, ignoreCase = true) }
    }

    LaunchedEffect(cleanedTagInput, transaction.studentId) {
        existingStudentAlloc = if (cleanedTagInput != null) {
            runCatching {
                viewModel.findAllocationForStudentAndTagName(transaction.studentId, cleanedTagInput)
            }.getOrNull()
        } else {
            null
        }
    }

    val existingOnOtherTx = existingStudentAlloc?.takeIf { it.transactionId != transaction.id }
    val availableForInputTag = remember(maxTxPaise, assignedTags, matchingOnSameTx) {
        val other = assignedTags.filter { it.allocationId != matchingOnSameTx?.allocationId }.sumOf { it.amountPaise }
        (maxTxPaise - other).coerceAtLeast(0)
    }

    val filteredSuggestions = remember(allTags, tagNameInput) {
        val q = tagNameInput.trim().removePrefix("#").lowercase(Locale.ROOT)
        if (q.isEmpty()) allTags
        else allTags.filter { it.name.lowercase(Locale.ROOT).contains(q) }
    }

    val isCredit = transaction.isCredit
    val accent = if (isCredit) palette.green else palette.amber
    val accentSoft = if (isCredit) palette.greenSoft else palette.amberSoft

    fun submitTag() {
        val cleanName = TagRepository.cleanTagName(tagNameInput)
        if (cleanName == null) {
            errorMessage = "Enter or pick a tag name."
            return
        }
        val parsedPaise = runCatching { AppCurrency.parseRupeesToPaise(amountInput) }.getOrNull()
        if (parsedPaise == null || parsedPaise <= 0) {
            errorMessage = "Enter a valid amount greater than ₹0."
            return
        }
        if (parsedPaise > availableForInputTag) {
            errorMessage = "Only ${AppCurrency.formatPaiseUnsigned(availableForInputTag)} available on this entry."
            return
        }
        isSaving = true
        errorMessage = null
        scope.launch {
            try {
                val isUpdate = existingStudentAlloc != null
                viewModel.assignOrUpdateTag(transaction, cleanName, parsedPaise)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                tagNameInput = ""
                onFeedback(
                    if (isUpdate) "Updated #$cleanName to ${AppCurrency.formatPaiseUnsigned(parsedPaise)}"
                    else "Tagged ${AppCurrency.formatPaiseUnsigned(parsedPaise)} as #$cleanName",
                )
            } catch (e: Exception) {
                errorMessage = e.message ?: "Could not save tag."
            } finally {
                isSaving = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isCredit) AppIcons.ArrowDownLeft else AppIcons.ArrowUpRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = accent,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transaction.type.label,
                        modifier = Modifier.semantics { heading() },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.ink,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    val meta = buildList {
                        add(studentName)
                        add(AppDate.formatWithTime(transaction.date))
                        transaction.paymentMode?.let { add(it.label) }
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.muted,
                            fontSize = 12.sp,
                        ),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = AppCurrency.formatPaise(transaction.signedAmountPaise),
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = accent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }

            transaction.note?.takeIf { it.isNotBlank() }?.let { note ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = note,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 13.sp,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Split bar summary card: Tagged vs Untagged
            val cardShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(1.dp, palette.line, cardShape)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TAGGED SPLIT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.muted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.7.sp,
                        ),
                    )
                    Text(
                        text = "${AppCurrency.formatPaiseUnsigned(totalTaggedPaise)} of ${AppCurrency.formatPaiseUnsigned(maxTxPaise)}",
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val fraction = if (maxTxPaise > 0) {
                    (totalTaggedPaise.toFloat() / maxTxPaise.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.shareTrack),
                ) {
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(accent),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Tagged ${AppCurrency.formatPaiseUnsigned(totalTaggedPaise)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = if (totalTaggedPaise > 0) accent else palette.muted,
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = "Untagged ${AppCurrency.formatPaiseUnsigned(untaggedPaise)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.muted,
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }

            // Assigned Tags grouped card
            if (assignedTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "ASSIGNED TAGS",
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.72.sp,
                    ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.surface)
                        .border(1.dp, palette.line, cardShape),
                ) {
                    assignedTags.forEachIndexed { idx, tagView ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = palette.line)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 60.dp)
                                .clickable {
                                    onDismiss()
                                    onOpenTag(tagView.tagId)
                                }
                                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.greenSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Tag,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = palette.green,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${tagView.tagName}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.ink,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                                Text(
                                    text = AppCurrency.formatPaiseUnsigned(tagView.amountPaise),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.green,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .semantics { role = Role.Button }
                                    .clickable {
                                        editingTag = tagView
                                        editingAmountInput = paiseToPlainRupees(tagView.amountPaise)
                                        editingError = null
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.SlidersHorizontal,
                                    contentDescription = "Edit #${tagView.tagName} amount",
                                    modifier = Modifier.size(17.dp),
                                    tint = palette.ink,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .semantics { role = Role.Button }
                                    .clickable {
                                        scope.launch {
                                            viewModel.removeTagAllocation(tagView.allocationId)
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onFeedback("Removed #${tagView.tagName}")
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.X,
                                    contentDescription = "Remove #${tagView.tagName}",
                                    modifier = Modifier.size(17.dp),
                                    tint = palette.muted,
                                )
                            }
                        }
                    }
                }
            }

            // Assign / Update tag card
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = if (matchingOnSameTx != null || existingOnOtherTx != null) "UPDATE TAG" else "ASSIGN TAG",
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.72.sp,
                ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(1.dp, palette.line, cardShape)
                    .padding(16.dp),
            ) {
                OutlinedTextField(
                    value = tagNameInput,
                    onValueChange = {
                        tagNameInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("Tag name (e.g. Tour, Exam)") },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Tag,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = palette.muted,
                        )
                    },
                    trailingIcon = {
                        if (tagNameInput.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable { tagNameInput = "" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.X,
                                    contentDescription = "Clear tag name",
                                    modifier = Modifier.size(16.dp),
                                    tint = palette.muted,
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.green,
                        unfocusedBorderColor = palette.line,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                    ),
                )

                if (filteredSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (tag in filteredSuggestions) {
                            val isSelected = cleanedTagInput?.equals(tag.name, ignoreCase = true) == true
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (isSelected) palette.ink else palette.surface)
                                    .border(
                                        1.dp,
                                        if (isSelected) palette.ink else palette.line,
                                        RoundedCornerShape(99.dp),
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        tagNameInput = tag.name
                                        val existingSame = assignedTags.firstOrNull {
                                            it.tagName.equals(tag.name, ignoreCase = true)
                                        }
                                        if (existingSame != null) {
                                            amountInput = paiseToPlainRupees(existingSame.amountPaise)
                                        } else if (untaggedPaise > 0) {
                                            amountInput = paiseToPlainRupees(untaggedPaise)
                                        }
                                        errorMessage = null
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = "#${tag.name}",
                                    maxLines = 1,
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

                AnimatedVisibility(visible = existingOnOtherTx != null || matchingOnSameTx != null) {
                    val notice = when {
                        existingOnOtherTx != null ->
                            "$studentName already has #${cleanedTagInput ?: ""} (${AppCurrency.formatPaiseUnsigned(existingOnOtherTx.amountPaise)}) on another entry. Saving updates that single entry."
                        matchingOnSameTx != null ->
                            "$studentName already has #${matchingOnSameTx.tagName} (${AppCurrency.formatPaiseUnsigned(matchingOnSameTx.amountPaise)}) here. Saving updates it."
                        else -> ""
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.amberSoft)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.amber,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = {
                        Text("Amount for tag (max ${AppCurrency.formatPaiseUnsigned(availableForInputTag)})")
                    },
                    prefix = {
                        Text(
                            text = "₹ ",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.muted,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.green,
                        unfocusedBorderColor = palette.line,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                    ),
                )

                if (availableForInputTag > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val halfPaise = availableForInputTag / 2
                        if (halfPaise > 0) {
                            QuickAmountChip(
                                label = "Half (${AppCurrency.formatPaiseUnsigned(halfPaise)})",
                                onClick = {
                                    amountInput = paiseToPlainRupees(halfPaise)
                                    errorMessage = null
                                },
                            )
                        }
                        QuickAmountChip(
                            label = if (matchingOnSameTx == null && totalTaggedPaise > 0) {
                                "Remaining (${AppCurrency.formatPaiseUnsigned(availableForInputTag)})"
                            } else {
                                "Full (${AppCurrency.formatPaiseUnsigned(availableForInputTag)})"
                            },
                            onClick = {
                                amountInput = paiseToPlainRupees(availableForInputTag)
                                errorMessage = null
                            },
                        )
                    }
                }

                errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.danger,
                            fontSize = 12.5.sp,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                val btnEnabled = !isSaving && cleanedTagInput != null && availableForInputTag > 0
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (btnEnabled) palette.green else palette.shareTrack)
                        .semantics { role = Role.Button }
                        .clickable(enabled = btnEnabled, onClick = ::submitTag),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (existingStudentAlloc != null) "Update tag entry" else "Assign tag",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = HankenGrotesk,
                            color = if (btnEnabled) palette.onGreen else palette.muted,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            // Destructive Delete Transaction row
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.dangerSoft)
                    .border(1.dp, palette.danger.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                    .semantics { role = Role.Button }
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDismiss()
                        onRequestDelete(transaction)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Trash2,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.danger,
                    )
                    Text(
                        text = "Delete transaction",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.danger,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
        }
    }

    // Mini dialog for editing an existing assigned tag's amount in place
    val activeEdit = editingTag
    if (activeEdit != null) {
        val otherSum = assignedTags.filter { it.allocationId != activeEdit.allocationId }.sumOf { it.amountPaise }
        val maxForEdit = (maxTxPaise - otherSum).coerceAtLeast(0)
        DnDialogContainer(
            title = "Edit #${activeEdit.tagName}",
            subtitle = "$studentName · max ${AppCurrency.formatPaiseUnsigned(maxForEdit)}",
            icon = AppIcons.Tag,
            tone = DialogTone.NORMAL,
            onDismissRequest = { editingTag = null },
        ) {
            OutlinedTextField(
                value = editingAmountInput,
                onValueChange = {
                    editingAmountInput = it
                    editingError = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Tagged amount") },
                prefix = { Text("₹ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.green,
                    unfocusedBorderColor = palette.line,
                ),
            )
            editingError?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.danger,
                        fontSize = 12.sp,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            DnDialogActionRow(
                cancelLabel = "Cancel",
                confirmLabel = "Save",
                onCancel = { editingTag = null },
                onConfirm = {
                    val parsed = runCatching { AppCurrency.parseRupeesToPaise(editingAmountInput) }.getOrNull()
                    when {
                        parsed == null || parsed <= 0 -> editingError = "Enter an amount above ₹0."
                        parsed > maxForEdit -> editingError = "Max available is ${AppCurrency.formatPaiseUnsigned(maxForEdit)}."
                        else -> {
                            scope.launch {
                                try {
                                    viewModel.updateTagAllocationAmount(activeEdit.allocationId, parsed)
                                    editingTag = null
                                    onFeedback("Updated #${activeEdit.tagName} to ${AppCurrency.formatPaiseUnsigned(parsed)}")
                                } catch (e: Exception) {
                                    editingError = e.message ?: "Could not update."
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun QuickAmountChip(
    label: String,
    onClick: () -> Unit,
) {
    val palette = rememberLedgerPalette()
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(palette.shareTrack)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                color = palette.ink,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

internal fun paiseToPlainRupees(paise: Int): String {
    val absPaise = abs(paise)
    return if (absPaise % 100 == 0) {
        (absPaise / 100).toString()
    } else {
        "${absPaise / 100}.${(absPaise % 100).toString().padStart(2, '0')}"
    }
}
