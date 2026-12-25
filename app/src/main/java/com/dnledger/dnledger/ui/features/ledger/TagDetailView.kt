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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.TagMemberRow
import com.dnledger.dnledger.domain.model.TagSummary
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

@Composable
fun TagDetailBody(
    tag: TagSummary,
    members: List<TagMemberRow>,
    viewModel: StudentsViewModel,
    onOpenStudentDetail: (String) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val palette = rememberLedgerPalette()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val cardShape = RoundedCornerShape(18.dp)

    var selectedMember by remember { mutableStateOf<TagMemberRow?>(null) }
    var editAmountInput by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }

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
        // One white summary card with In vs Out split bar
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
                    text = "NET IN TAG",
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
                // Split bar (Received = green, Returned = amber)
                val totalSplit = (tag.totalReceivedPaise + tag.totalGivenPaise).coerceAtLeast(1)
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
                    if (tag.totalGivenPaise > 0) {
                        Box(
                            modifier = Modifier
                                .weight((tag.totalGivenPaise.toFloat() / totalSplit).coerceAtLeast(0.04f))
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
                        text = "Out ${AppCurrency.formatPaise(-tag.totalGivenPaise)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = if (tag.totalGivenPaise > 0) palette.amber else palette.muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        // Section label
        item(key = "tag-members-header") {
            Text(
                text = "STUDENTS · ${members.size}",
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

        // Grouped card of unique students
        item(key = "tag-members-card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(1.dp, palette.line, cardShape),
            ) {
                if (members.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No students in this tag",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap a transaction inside a student's page to add them here.",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.muted,
                                fontSize = 12.5.sp,
                            ),
                        )
                    }
                } else {
                    members.forEachIndexed { idx, row ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = palette.line)
                        }
                        TagMemberListRow(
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
}

@Composable
private fun TagMemberListRow(
    row: TagMemberRow,
    onTap: () -> Unit,
) {
    val palette = rememberLedgerPalette()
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
                if (isPartial) {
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
