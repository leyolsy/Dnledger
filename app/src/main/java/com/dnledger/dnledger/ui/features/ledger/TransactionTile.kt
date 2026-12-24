package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.time.Instant

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionTile(
    transaction: Transaction,
    modifier: Modifier = Modifier,
    studentName: String? = null,
    showTime: Boolean = false,
    showDate: Boolean = true,
    dayGrouped: Boolean = false,
    inlineNote: Boolean = false,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    onTagTap: ((String) -> Unit)? = null,
) {
    val palette = rememberLedgerPalette()
    val isVoided = transaction.isVoided
    val isCredit = transaction.isCredit

    val accentColor = when {
        isVoided -> palette.muted
        isCredit -> palette.green
        else -> palette.amber
    }
    val tileBgColor = when {
        isVoided -> palette.shareTrack
        isCredit -> palette.greenSoft
        else -> palette.amberSoft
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

    val titleText = studentName ?: transaction.type.label
    val note = transaction.note?.takeIf { it.isNotBlank() }
    val timeLabel = when {
        !showDate && !dayGrouped -> null
        dayGrouped && showTime -> AppDate.formatTimeOnly(transaction.date)
        dayGrouped -> null
        showTime -> AppDate.formatWithTime(transaction.date)
        else -> AppDate.formatShort(transaction.date)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(interactionModifier)
            .defaultMinSize(minHeight = 64.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tileBgColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isCredit) AppIcons.ArrowDownLeft else AppIcons.ArrowUpRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = accentColor,
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = titleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (isVoided && studentName == null) TextDecoration.LineThrough else null,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = if (isVoided) palette.muted else palette.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                if (isVoided) {
                    TileTag(
                        label = "Voided",
                        color = palette.muted,
                        bgColor = palette.shareTrack,
                    )
                }
                if (!isVoided &&
                    transaction.type == TransactionType.RECEIVED &&
                    transaction.paymentMode != null
                ) {
                    val mode = transaction.paymentMode!!
                    TileTag(
                        label = mode.label,
                        color = if (mode == PaymentMode.ONLINE) palette.green else palette.ink,
                        bgColor = if (mode == PaymentMode.ONLINE) palette.greenSoft else palette.shareTrack,
                    )
                }
                val tag = transaction.tag
                if (!isVoided && !tag.isNullOrBlank()) {
                    val tagInteraction = remember { MutableInteractionSource() }
                    TileTag(
                        label = "#$tag",
                        color = palette.ink,
                        bgColor = palette.shareTrack,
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
            }

            val subtitleParts = buildList {
                if (studentName != null) add(transaction.type.label)
                if (note != null) add(note)
                if (timeLabel != null) add(timeLabel)
            }
            if (subtitleParts.isNotEmpty() || (inlineNote && note != null)) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleParts.joinToString(" · "),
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

        Spacer(modifier = Modifier.width(4.dp))

        Text(
            text = AppCurrency.formatPaise(displayPaise),
            maxLines = 1,
            softWrap = false,
            textDecoration = if (isVoided) TextDecoration.LineThrough else null,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = if (isVoided) palette.muted else accentColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun TileTag(
    label: String,
    color: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 7.dp, vertical = 1.5.dp),
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                color = color,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TransactionTileReceivedPreview() {
    DNledgerTheme {
        TransactionTile(
            transaction = Transaction(
                id = "t1",
                studentId = "s1",
                type = TransactionType.RECEIVED,
                amountPaise = 100000,
                source = "online",
                date = Instant.now(),
                createdAt = Instant.now(),
                isVoided = false,
                tag = "Classfund",
            ),
            showTime = true,
            dayGrouped = true,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TransactionTileGivenPreview() {
    DNledgerTheme {
        TransactionTile(
            transaction = Transaction(
                id = "t2",
                studentId = "s1",
                type = TransactionType.GIVEN,
                amountPaise = 38000,
                note = "Magz etc",
                date = Instant.now(),
                createdAt = Instant.now(),
                isVoided = false,
            ),
            showTime = true,
            dayGrouped = true,
        )
    }
}
