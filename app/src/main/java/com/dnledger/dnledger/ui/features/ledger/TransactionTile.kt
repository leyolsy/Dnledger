package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.PaymentMode
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.AmountTextStyles
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.spacing
import java.time.Instant

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionTile(
    transaction: Transaction,
    modifier: Modifier = Modifier,
    studentName: String? = null,
    showTime: Boolean = false,
    showDate: Boolean = true,
    inlineNote: Boolean = false,
    squareBadge: Boolean = false,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    onTagTap: ((String) -> Unit)? = null,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val isVoided = transaction.isVoided
    val isCredit = transaction.isCredit

    val accentColor = when {
        isVoided -> colorScheme.onSurfaceVariant
        isCredit -> colorScheme.tertiary
        else -> colorScheme.error
    }
    val badgeBgColor = when {
        isVoided -> colorScheme.surfaceContainerLow
        isCredit -> colorScheme.tertiaryContainer
        else -> colorScheme.errorContainer
    }
    val displayPaise = if (isVoided) 0 else transaction.signedAmountPaise
    val effectiveTap = onTap ?: onLongPress
    val effectiveLongPress = if (isVoided) null else onLongPress

    val interactionModifier = if (effectiveTap != null || effectiveLongPress != null) {
        Modifier.combinedClickable(
            onLongClick = { effectiveLongPress?.invoke() },
            onClick = { effectiveTap?.invoke() },
        )
    } else {
        Modifier
    }

    val badgeShape = if (squareBadge) RoundedCornerShape(10.dp) else CircleShape
    val rowVerticalPadding = if (inlineNote) 12.dp else spacing.sm

    Row(
        modifier = modifier
            .then(if (!inlineNote) Modifier.clip(RoundedCornerShape(spacing.radiusMd)) else Modifier)
            .then(interactionModifier)
            .padding(
                horizontal = if (inlineNote) spacing.md else 0.dp,
                vertical = rowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    if (squareBadge) badgeBgColor else accentColor.copy(alpha = 0.12f),
                    badgeShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isCredit) AppIcons.ArrowDownLeft else AppIcons.ArrowUpRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = accentColor,
            )
        }
        Spacer(modifier = Modifier.width(if (inlineNote) 14.dp else spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            if (studentName != null) {
                Text(
                    text = studentName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colorScheme.onSurface,
                        fontSize = if (inlineNote) 14.5.sp else 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(modifier = Modifier.height(if (inlineNote) 2.dp else spacing.xxs))
            }
            val note = transaction.note
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Text(
                    text = transaction.type.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                )
                if (isVoided) {
                    Spacer(modifier = Modifier.width(6.dp))
                    TileTag(
                        label = "Voided",
                        color = colorScheme.outline,
                        bgColor = colorScheme.surfaceContainer,
                    )
                }
                if (!isVoided &&
                    transaction.type == TransactionType.RECEIVED &&
                    transaction.paymentMode != null
                ) {
                    val mode = transaction.paymentMode!!
                    Spacer(modifier = Modifier.width(6.dp))
                    val modeColor = if (mode == PaymentMode.ONLINE) {
                        colorScheme.primary
                    } else {
                        colorScheme.onSurface
                    }
                    val modeBg = if (mode == PaymentMode.ONLINE) {
                        colorScheme.tertiaryContainer
                    } else {
                        colorScheme.surfaceContainer
                    }
                    TileTag(
                        label = mode.label,
                        color = modeColor,
                        bgColor = if (inlineNote) modeBg else modeColor.copy(alpha = 0.12f),
                    )
                }
                val tag = transaction.tag
                if (!isVoided && !tag.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    val tagInteraction = remember { MutableInteractionSource() }
                    TileTag(
                        label = "#$tag",
                        color = colorScheme.secondary,
                        bgColor = colorScheme.secondaryContainer,
                        modifier = if (onTagTap != null) {
                            Modifier.combinedClickable(
                                interactionSource = tagInteraction,
                                indication = null,
                                onClick = { onTagTap(tag) },
                            )
                        } else {
                            Modifier
                        },
                    )
                }
                if (inlineNote && !note.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "· $note",
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        ),
                    )
                }
            }
            if (!inlineNote && !note.isNullOrBlank()) {
                Text(
                    text = note,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colorScheme.onSurfaceVariant,
                    ),
                )
            }
            if (showDate) {
                Text(
                    text = if (showTime) {
                        AppDate.formatWithTime(transaction.date)
                    } else {
                        AppDate.formatShort(transaction.date)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.width(spacing.sm))
        Text(
            text = AppCurrency.formatPaise(displayPaise),
            textDecoration = if (isVoided) TextDecoration.LineThrough else null,
            style = AmountTextStyles.small.copy(
                color = if (isVoided) colorScheme.outline else accentColor,
            ),
        )
    }
}

@Composable
private fun TileTag(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    bgColor: Color = color.copy(alpha = 0.12f),
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

@Preview
@Composable
private fun TransactionTileReceivedPreview() {
    DNledgerTheme {
        TransactionTile(
            transaction = Transaction(
                id = "t1",
                studentId = "s1",
                type = TransactionType.RECEIVED,
                amountPaise = 125000,
                note = "Exam fees",
                source = "online",
                date = Instant.now(),
                createdAt = Instant.now(),
                isVoided = false,
                tag = "Exam",
            ),
            showTime = true,
        )
    }
}

@Preview
@Composable
private fun TransactionTileVoidedPreview() {
    DNledgerTheme {
        TransactionTile(
            transaction = Transaction(
                id = "t2",
                studentId = "s1",
                type = TransactionType.GIVEN,
                amountPaise = 60000,
                date = Instant.now(),
                createdAt = Instant.now(),
                isVoided = true,
            ),
            showTime = true,
        )
    }
}
