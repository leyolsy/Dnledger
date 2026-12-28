package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.TagMemberRow
import com.dnledger.dnledger.domain.model.TagStudentBreakdown
import com.dnledger.dnledger.domain.model.TagSubtraction
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.computeTagBreakdowns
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

private enum class TagMemberFilter {
    IN,
    SETTLED,
}

@Composable
fun TagDetailBody(
    tag: TagSummary,
    members: List<TagMemberRow>,
    subtractions: List<TagSubtraction>,
    viewModel: StudentsViewModel,
    onOpenStudentDetail: (String) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val palette = rememberLedgerPalette()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val cardShape = RoundedCornerShape(18.dp)

    val activeMembers = remember(members) { members.filter { it.amountPaise > 0 } }
    val settledMembers = remember(members) { members.filter { it.amountPaise == 0 } }
    val breakdowns = remember(activeMembers, tag.totalSubtractedPaise) {
        computeTagBreakdowns(activeMembers, tag.totalSubtractedPaise)
    }

    var memberFilter by remember { mutableStateOf(TagMemberFilter.IN) }
    var selectedMember by remember { mutableStateOf<TagMemberRow?>(null) }
    var editAmountInput by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }

    var selectedSubtraction by remember { mutableStateOf<TagSubtraction?>(null) }
    var editSubAmount by remember { mutableStateOf("") }
    var editSubNote by remember { mutableStateOf("") }
    var editSubError by remember { mutableStateOf<String?>(null) }

    val totalOut = tag.totalOutPaise
    val netColor = when {
        tag.netPaise > 0 -> palette.green
        tag.netPaise < 0 -> palette.amber
        else -> palette.muted
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // One white summary card with In vs Out/Subtracted split bar
        item(key = "tag-detail-summary") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(1.dp, palette.line, cardShape)
                    .padding(16.dp),
            ) {
                Text(
                    text = "REMAINING IN TAG",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.7.sp,
                    ),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (tag.netPaise == 0) "Settled" else AppCurrency.formatPaise(tag.netPaise),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = netColor,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Spacer(modifier = Modifier.height(12.dp))
                val totalSplit = (tag.totalReceivedPaise + totalOut).coerceAtLeast(1)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.shareTrack),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (tag.totalReceivedPaise > 0) {
                        Box(
                            modifier = Modifier
                                .weight((tag.totalReceivedPaise.toFloat() / totalSplit).coerceAtLeast(0.04f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(palette.green),
                        )
                    }
                    if (totalOut > 0) {
                        Box(
                            modifier = Modifier
                                .weight((totalOut.toFloat() / totalSplit).coerceAtLeast(0.04f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(palette.amber),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "In ${AppCurrency.formatPaise(tag.totalReceivedPaise)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = if (tag.totalReceivedPaise > 0) palette.green else palette.muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = if (tag.totalSubtractedPaise > 0) {
                            "Spent ${AppCurrency.formatPaise(-totalOut)}"
                        } else {
                            "Out ${AppCurrency.formatPaise(-totalOut)}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = if (totalOut > 0) palette.amber else palette.muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        // Section label + In / Settled filter pills
        item(key = "tag-members-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (memberFilter == TagMemberFilter.IN) {
                        "STUDENTS · ${activeMembers.size}"
                    } else {
                        "SETTLED · ${settledMembers.size}"
                    },
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.72.sp,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Row(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        TagMemberFilter.IN to "In · ${activeMembers.size}",
                        TagMemberFilter.SETTLED to "Settled · ${settledMembers.size}",
                    ).forEach { (filter, label) ->
                        val isSelected = memberFilter == filter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (isSelected) palette.ink else palette.surface)
                                .border(
                                    1.dp,
                                    if (isSelected) palette.ink else palette.line,
                                    RoundedCornerShape(99.dp),
                                )
                                .semantics {
                                    role = Role.RadioButton
                                    selected = isSelected
                                }
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    memberFilter = filter
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HankenGrotesk,
                                    color = if (isSelected) palette.onInk else palette.muted,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
            }
        }

        // Grouped card of unique students (In vs Settled)
        item(key = "tag-members-card") {
            val showingSettled = memberFilter == TagMemberFilter.SETTLED
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(1.dp, palette.line, cardShape),
            ) {
                if (showingSettled) {
                    if (settledMembers.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "No settled students",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Students whose tag balance is returned to ₹0 appear here.",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.muted,
                                    fontSize = 12.5.sp,
                                ),
                            )
                        }
                    } else {
                        settledMembers.forEachIndexed { idx, row ->
                            if (idx > 0) {
                                HorizontalDivider(thickness = 1.dp, color = palette.line)
                            }
                            TagSettledMemberRow(
                                row = row,
                                onTap = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedMember = row
                                    editAmountInput = paiseToPlainRupees(row.amountPaise)
                                    editError = null
                                },
                            )
                        }
                    }
                } else {
                    if (breakdowns.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = if (settledMembers.isNotEmpty()) "Everyone is settled" else "No students in this tag",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (settledMembers.isNotEmpty()) {
                                    "Switch to Settled to view returned members."
                                } else {
                                    "Tap a transaction inside a student's page to add them here."
                                },
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.muted,
                                    fontSize = 12.5.sp,
                                ),
                            )
                        }
                    } else {
                        breakdowns.forEachIndexed { idx, breakdown ->
                            if (idx > 0) {
                                HorizontalDivider(thickness = 1.dp, color = palette.line)
                            }
                            TagMemberListRow(
                                breakdown = breakdown,
                                onTap = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedMember = breakdown.member
                                    editAmountInput = paiseToPlainRupees(breakdown.member.amountPaise)
                                    editError = null
                                },
                            )
                        }
                    }
                }
            }
        }

        // Subtracted / Spend log section (only visible when subtractions exist)
        if (subtractions.isNotEmpty()) {
            item(key = "tag-subtractions-header") {
                Text(
                    text = "SUBTRACTED · ${subtractions.size}",
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.72.sp,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            item(key = "tag-subtractions-card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.surface)
                        .border(1.dp, palette.line, cardShape),
                ) {
                    subtractions.forEachIndexed { idx, sub ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = palette.line)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 60.dp)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedSubtraction = sub
                                    editSubAmount = paiseToPlainRupees(sub.amountPaise)
                                    editSubNote = sub.note.orEmpty()
                                    editSubError = null
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.amberSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Minus,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = palette.amber,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.note?.takeIf { it.isNotBlank() } ?: "Subtracted from tag",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.ink,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                                Text(
                                    text = AppDate.formatShort(sub.date),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = HankenGrotesk,
                                        color = palette.muted,
                                        fontSize = 12.sp,
                                    ),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = AppCurrency.formatPaise(-sub.amountPaise),
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.amber,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    // Edit single student's tagged entry dialog
    val activeMember = selectedMember
    if (activeMember != null) {
        val txAbs = abs(activeMember.txAmountPaise)
        DnDialogContainer(
            title = activeMember.studentName,
            subtitle = "#${activeMember.tagName} · from ${AppCurrency.formatPaiseUnsigned(txAbs)} entry",
            icon = AppIcons.Tag,
            tone = DialogTone.NORMAL,
            onDismissRequest = { selectedMember = null },
        ) {
            OutlinedTextField(
                value = editAmountInput,
                onValueChange = {
                    editAmountInput = it
                    editError = null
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
            editError?.let { err ->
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
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.shareTrack)
                        .semantics { role = Role.Button }
                        .clickable {
                            selectedMember = null
                            onOpenStudentDetail(activeMember.studentId)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Open student",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.ink,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.dangerSoft)
                        .semantics { role = Role.Button }
                        .clickable {
                            scope.launch {
                                viewModel.removeTagAllocation(activeMember.allocationId)
                                selectedMember = null
                                onFeedback("Removed ${activeMember.studentName} from #${activeMember.tagName}")
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Remove tag",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.danger,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            DnDialogActionRow(
                cancelLabel = "Cancel",
                confirmLabel = "Save",
                onCancel = { selectedMember = null },
                onConfirm = {
                    val parsed = runCatching { AppCurrency.parseRupeesToPaise(editAmountInput) }.getOrNull()
                    if (parsed == null || parsed <= 0) {
                        editError = "Enter an amount above ₹0."
                    } else {
                        scope.launch {
                            try {
                                viewModel.updateTagAllocationAmount(activeMember.allocationId, parsed)
                                selectedMember = null
                                onFeedback("Updated ${activeMember.studentName} to ${AppCurrency.formatPaiseUnsigned(parsed)}")
                            } catch (e: Exception) {
                                editError = e.message ?: "Could not update amount."
                            }
                        }
                    }
                },
            )
        }
    }

    // Edit or delete a subtraction dialog
    val activeSub = selectedSubtraction
    if (activeSub != null) {
        DnDialogContainer(
            title = "Edit subtraction",
            subtitle = "#${tag.tag} · ${AppDate.formatShort(activeSub.date)}",
            icon = AppIcons.Minus,
            tone = DialogTone.WARNING,
            onDismissRequest = { selectedSubtraction = null },
        ) {
            OutlinedTextField(
                value = editSubAmount,
                onValueChange = {
                    editSubAmount = it
                    editSubError = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Amount") },
                prefix = { Text("₹ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.amber,
                    unfocusedBorderColor = palette.line,
                ),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = editSubNote,
                onValueChange = { editSubNote = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Note (optional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.amber,
                    unfocusedBorderColor = palette.line,
                ),
            )
            editSubError?.let { err ->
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
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.dangerSoft)
                    .semantics { role = Role.Button }
                    .clickable {
                        scope.launch {
                            viewModel.deleteTagSubtraction(activeSub.id)
                            selectedSubtraction = null
                            onFeedback("Removed subtraction of ${AppCurrency.formatPaiseUnsigned(activeSub.amountPaise)}")
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Delete subtraction (restores main balances)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.danger,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            DnDialogActionRow(
                cancelLabel = "Cancel",
                confirmLabel = "Save",
                tone = DialogTone.WARNING,
                onCancel = { selectedSubtraction = null },
                onConfirm = {
                    val parsed = runCatching { AppCurrency.parseRupeesToPaise(editSubAmount) }.getOrNull()
                    if (parsed == null || parsed <= 0) {
                        editSubError = "Enter an amount above ₹0."
                    } else {
                        scope.launch {
                            try {
                                viewModel.updateTagSubtraction(activeSub.id, parsed, editSubNote)
                                selectedSubtraction = null
                                onFeedback("Updated subtraction to ${AppCurrency.formatPaiseUnsigned(parsed)}")
                            } catch (e: Exception) {
                                editSubError = e.message ?: "Could not update."
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun TagMemberListRow(
    breakdown: TagStudentBreakdown,
    onTap: () -> Unit,
) {
    val row = breakdown.member
    val palette = rememberLedgerPalette()
    val hasDeduction = breakdown.subtractedSharePaise > 0
    val accent = if (row.isCredit) palette.green else palette.amber
    val accentSoft = if (row.isCredit) palette.greenSoft else palette.amberSoft
    val initials = remember(row.studentName) {
        row.studentName
            .trim()
            .split(Regex("\\s+"))
            .mapNotNull { token ->
                val cp = token.codePoints().filter { Character.isLetterOrDigit(it) }.findFirst()
                if (cp.isPresent) String(Character.toChars(cp.asInt)) else null
            }
            .take(2)
            .joinToString("")
            .uppercase(Locale.ROOT)
            .ifEmpty { "?" }
    }
    val txAbs = abs(row.txAmountPaise)
    val isPartial = row.amountPaise < txAbs

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = HankenGrotesk,
                    color = accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.studentName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            val meta = buildList {
                add(row.txType.label)
                if (hasDeduction) {
                    add("${AppCurrency.formatPaiseUnsigned(breakdown.subtractedSharePaise)} used")
                } else if (isPartial) {
                    add("${AppCurrency.formatPaiseUnsigned(row.amountPaise)} of ${AppCurrency.formatPaiseUnsigned(txAbs)}")
                }
                add(AppDate.formatShort(row.txDate))
            }.joinToString(" · ")
            Text(
                text = meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (hasDeduction) {
                Text(
                    text = if (breakdown.remainingPaise == 0) "Settled" else "${AppCurrency.formatPaiseUnsigned(breakdown.remainingPaise)}",
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = if (breakdown.remainingPaise > 0) palette.green else palette.muted,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Text(
                    text = "of ${AppCurrency.formatPaiseUnsigned(row.amountPaise)}",
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                    ),
                )
            } else {
                Text(
                    text = AppCurrency.formatPaise(row.signedAmountPaise),
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = accent,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }
    }
}

@Composable
private fun TagSettledMemberRow(
    row: TagMemberRow,
    onTap: () -> Unit,
) {
    val palette = rememberLedgerPalette()
    val initials = remember(row.studentName) {
        row.studentName
            .trim()
            .split(Regex("\\s+"))
            .mapNotNull { token ->
                val cp = token.codePoints().filter { Character.isLetterOrDigit(it) }.findFirst()
                if (cp.isPresent) String(Character.toChars(cp.asInt)) else null
            }
            .take(2)
            .joinToString("")
            .uppercase(Locale.ROOT)
            .ifEmpty { "?" }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.shareTrack),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.studentName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Text(
                text = "Returned · ${AppDate.formatShort(row.txDate)}",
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
            text = "Settled",
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                color = palette.muted,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}
