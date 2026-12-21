package com.dnledger.dnledger.ui.features.home.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import java.util.Locale

@Composable
fun StudentRosterSnippet(
    students: List<Student>,
    balances: Map<String, PaiseBalance>,
    onViewAll: (() -> Unit)?,
    onStudentTap: (String) -> Unit,
) {
    if (students.isEmpty()) return

    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md)
                .padding(top = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_active_custody),
                    modifier = Modifier.semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = colorScheme.onSurface,
                    ),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colorScheme.surfaceContainer)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = students.size.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .heightIn(min = spacing.minTouchTarget)
                    .clip(RoundedCornerShape(spacing.xs))
                    .clickable { onViewAll?.invoke() }
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.action_view_all),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                )
                Icon(
                    imageVector = AppIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(students, key = { it.id }) { student ->
                val balancePaise = balances[student.id]?.paise ?: 0
                val initials = safeInitials(student.name)

                val cardShape = RoundedCornerShape(spacing.radiusMd)
                Box(
                    modifier = Modifier
                        .widthIn(min = 168.dp, max = 220.dp)
                        .clip(cardShape)
                        .background(colorScheme.surface)
                        .border(
                            width = 1.dp,
                            color = colorScheme.outlineVariant,
                            shape = cardShape,
                        )
                        .clickable { onStudentTap(student.id) }
                        .padding(14.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colorScheme.surfaceContainerLow)
                                    .border(
                                        width = 0.5.dp,
                                        color = colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(9.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = colorScheme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                            Icon(
                                imageVector = AppIcons.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = student.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )

                        Text(
                            text = if (student.phone.isNullOrBlank()) {
                                stringResource(R.string.home_custody_account)
                            } else {
                                student.phone
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                            ),
                        )

                        Spacer(modifier = Modifier.height(spacing.sm))
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        Spacer(modifier = Modifier.height(spacing.sm))

                        val balanceColor = when {
                            balancePaise < 0 -> colorScheme.error
                            balancePaise > 0 -> colorScheme.tertiary
                            else -> colorScheme.onSurfaceVariant
                        }
                        val balanceText = if (balancePaise < 0) {
                            AppCurrency.formatPaise(balancePaise)
                        } else {
                            AppCurrency.formatPaiseUnsigned(balancePaise)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.home_balance_label),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 9.sp,
                                    letterSpacing = 1.sp,
                                ),
                            )
                            Text(
                                text = balanceText,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = balanceColor,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun safeInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val letterInitials = parts.mapNotNull { part ->
        var idx = 0
        while (idx < part.length) {
            val cp = part.codePointAt(idx)
            if (Character.isLetterOrDigit(cp)) {
                return@mapNotNull String(Character.toChars(cp)).uppercase(Locale.ROOT)
            }
            idx += Character.charCount(cp)
        }
        null
    }.take(2)
    if (letterInitials.isNotEmpty()) return letterInitials.joinToString("")
    val first = parts.firstOrNull() ?: return "S"
    val cp = first.codePointAt(0)
    return String(Character.toChars(cp)).ifEmpty { "S" }
}
