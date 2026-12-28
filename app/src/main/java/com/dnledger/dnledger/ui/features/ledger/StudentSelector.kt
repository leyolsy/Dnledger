package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.util.Locale

private const val MAX_VISIBLE_MATCHES = 5

@Composable
fun StudentSelector(
    students: List<Student>,
    selected: Student?,
    onSelected: (Student?) -> Unit,
    balances: Map<String, PaiseBalance> = emptyMap(),
) {
    val palette = rememberLedgerPalette()
    val haptics = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }

    if (selected != null) {
        val balance = balances[selected.id]
        val cardShape = RoundedCornerShape(18.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = palette.surface,
            border = BorderStroke(1.dp, palette.line),
            tonalElevation = 0.dp,
        ) {
            PickerStudentRow(
                student = selected,
                balance = balance,
                trailingActionLabel = "Change",
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    searchQuery = ""
                    onSelected(null)
                },
            )
        }
        return
    }

    val normalized = remember(searchQuery) { searchQuery.trim().lowercase(Locale.ROOT) }
    val matchingStudents = remember(students, normalized) {
        if (normalized.isEmpty()) {
            students
        } else {
            students.filter { student ->
                student.name.lowercase(Locale.ROOT).contains(normalized) ||
                    student.nickname?.lowercase(Locale.ROOT)?.contains(normalized) == true ||
                    student.className?.lowercase(Locale.ROOT)?.contains(normalized) == true ||
                    student.rollNumber?.lowercase(Locale.ROOT)?.contains(normalized) == true
            }
        }
    }
    val visibleMatches = remember(matchingStudents) { matchingStudents.take(MAX_VISIBLE_MATCHES) }
    val hiddenCount = (matchingStudents.size - visibleMatches.size).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                fontSize = 14.sp,
                color = palette.ink,
            ),
            placeholder = {
                Text(
                    text = "Search student by name, class, roll no...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 14.sp,
                        color = palette.muted,
                    ),
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = AppIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.muted,
                )
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = AppIcons.X,
                            contentDescription = "Clear student search",
                            modifier = Modifier.size(16.dp),
                            tint = palette.muted,
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surface,
                unfocusedContainerColor = palette.surface,
                focusedBorderColor = palette.green,
                unfocusedBorderColor = palette.line,
                cursorColor = palette.green,
            ),
        )

        Spacer(modifier = Modifier.height(8.dp))

        val cardShape = RoundedCornerShape(18.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = palette.surface,
            border = BorderStroke(1.dp, palette.line),
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (visibleMatches.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (normalized.isEmpty()) {
                                "No students yet"
                            } else {
                                "No match for \"${searchQuery.trim()}\""
                            },
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Try a name, nickname, class, or roll number.",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.muted,
                                fontSize = 12.sp,
                            ),
                        )
                    }
                } else {
                    visibleMatches.forEachIndexed { index, student ->
                        if (index > 0) {
                            HorizontalDivider(thickness = 1.dp, color = palette.line)
                        }
                        PickerStudentRow(
                            student = student,
                            balance = balances[student.id],
                            trailingActionLabel = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                searchQuery = ""
                                onSelected(student)
                            },
                        )
                    }
                    if (hiddenCount > 0) {
                        HorizontalDivider(thickness = 1.dp, color = palette.line)
                        Text(
                            text = "$hiddenCount more ${if (hiddenCount == 1) "student" else "students"} · keep typing to narrow",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.muted,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerStudentRow(
    student: Student,
    balance: PaiseBalance?,
    trailingActionLabel: String?,
    onClick: () -> Unit,
) {
    val palette = rememberLedgerPalette()
    val balPaise = balance?.paise
    val avatarBg = when {
        balPaise == null || balPaise == 0 -> palette.shareTrack
        balPaise < 0 -> palette.amberSoft
        else -> palette.greenSoft
    }
    val avatarFg = when {
        balPaise == null || balPaise == 0 -> palette.muted
        balPaise < 0 -> palette.amber
        else -> palette.green
    }
    val initials = remember(student.name) {
        student.name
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
    val meta = remember(student.className, student.rollNumber, student.nickname) {
        buildList {
            student.className?.takeIf { it.isNotBlank() }?.let { add(it) }
            student.rollNumber?.takeIf { it.isNotBlank() }?.let { add("Roll $it") }
            if (isEmpty()) {
                student.nickname?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }.joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(avatarBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = HankenGrotesk,
                    color = avatarFg,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = student.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            if (meta.isNotEmpty()) {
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
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (trailingActionLabel != null) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (balPaise != null) {
                    Text(
                        text = when {
                            balPaise == 0 -> "Settled"
                            balPaise < 0 -> AppCurrency.formatPaise(balPaise)
                            else -> AppCurrency.formatPaiseUnsigned(balPaise)
                        },
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = avatarFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
                Text(
                    text = trailingActionLabel,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.green,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        } else if (balPaise != null) {
            Text(
                text = when {
                    balPaise == 0 -> "Settled"
                    balPaise < 0 -> AppCurrency.formatPaise(balPaise)
                    else -> AppCurrency.formatPaiseUnsigned(balPaise)
                },
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = avatarFg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}
