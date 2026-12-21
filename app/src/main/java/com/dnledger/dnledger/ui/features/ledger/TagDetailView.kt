package com.dnledger.dnledger.ui.features.ledger

import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.AmountTextStyles
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun TagDetailBody(
    tag: TagSummary,
    transactions: List<Transaction>,
    isLoading: Boolean,
    students: List<Student>,
    onOpenStudentDetail: (String) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(spacing.radiusMd)
    val netColor = moneyColor(tag.netPaise, colorScheme)
    val studentMap = remember(students) { students.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md)
                .clip(cardShape)
                .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.4f))
                .border(
                    width = 1.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.4f),
                    shape = cardShape,
                )
                .padding(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Net Held in Custody",
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = AppCurrency.formatPaise(tag.netPaise),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = netColor,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }

            Spacer(modifier = Modifier.height(spacing.sm))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(spacing.sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.ArrowDownLeft,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = colorScheme.tertiary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Received: ${AppCurrency.formatPaise(tag.totalReceivedPaise)}",
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.ArrowUpRight,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = colorScheme.error,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Returned: ${AppCurrency.formatPaise(tag.totalGivenPaise)}",
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        Text(
            text = "Transactions (${transactions.size})",
            modifier = Modifier
                .padding(horizontal = spacing.md, vertical = spacing.xs)
                .semantics { heading() },
            color = colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Bold,
            ),
        )

        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            transactions.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No transactions found for this tag.",
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    items(transactions, key = { it.id }) { tx ->
                        TagTransactionRow(
                            tx = tx,
                            student = studentMap[tx.studentId],
                            onOpenStudentDetail = onOpenStudentDetail,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TagTransactionRow(
    tx: Transaction,
    student: Student?,
    onOpenStudentDetail: (String) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val rowShape = RoundedCornerShape(spacing.radiusSm)
    val accent = when {
        tx.isVoided -> colorScheme.outline
        tx.isCredit -> colorScheme.tertiary
        else -> colorScheme.error
    }

    val clickModifier = if (student != null) {
        Modifier.clickable {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onOpenStudentDetail(tx.studentId)
        }
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(colorScheme.surface)
            .border(
                width = 1.dp,
                color = colorScheme.outlineVariant.copy(alpha = 0.3f),
                shape = rowShape,
            )
            .then(clickModifier)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (tx.isCredit) AppIcons.ArrowDownLeft else AppIcons.ArrowUpRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = accent,
            )
        }

        Spacer(modifier = Modifier.width(spacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = student?.name ?: "Student",
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (tx.isVoided) {
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colorScheme.outline.copy(alpha = 0.12f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "Voided",
                            color = colorScheme.outline,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                            ),
                        )
                    }
                }
            }

            tx.note?.takeIf { it.isNotEmpty() }?.let { note ->
                Text(
                    text = note,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Text(
                text = AppDate.formatShort(tx.date),
                color = colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                ),
            )
        }

        Text(
            text = AppCurrency.formatPaise(if (tx.isVoided) 0 else tx.signedAmountPaise),
            style = AmountTextStyles.small.copy(
                color = if (tx.isVoided) colorScheme.outline else accent,
                textDecoration = if (tx.isVoided) TextDecoration.LineThrough else null,
            ),
        )

        if (student != null) {
            Spacer(modifier = Modifier.width(spacing.xs))
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            )
        }
    }
}

fun moneyColor(paise: Int, colorScheme: ColorScheme): Color = when {
    paise > 0 -> colorScheme.tertiary
    paise < 0 -> colorScheme.error
    else -> colorScheme.onSurfaceVariant
}
