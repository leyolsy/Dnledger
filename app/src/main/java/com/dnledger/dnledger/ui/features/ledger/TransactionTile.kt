package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.PaymentMode
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionTagView
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import java.time.Instant
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionTile(
    transaction: Transaction,
    modifier: Modifier = Modifier,
    studentName: String? = null,
    tags: List<TransactionTagView> = emptyList(),
    tagHint: String? = null,
    showTime: Boolean = false,
    showDate: Boolean = true,
    dayGrouped: Boolean = false,
    inlineNote: Boolean = false,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    onTagTap: ((String) -> Unit)? = null,
) {
    val palette = rememberLedgerPalette()
    val activeTags = tags.filter { it.amountPaise > 0 }
    val isCredit = transaction.isCredit
    val hasTags = activeTags.isNotEmpty()
    val totalTaggedPaise = if (hasTags) activeTags.sumOf { it.amountPaise } else 0
    val txAbsPaise = abs(transaction.amountPaise)
    val isPartiallyTagged = hasTags && totalTaggedPaise < txAbsPaise

    val accentColor = if (isCredit) palette.green else palette.amber
    val tileBgColor = if (isCredit) palette.greenSoft else palette.amberSoft
    val rowBgColor = when {
        hasTags && isCredit -> palette.greenSoft.copy(alpha = 0.28f)
        hasTags -> palette.amberSoft.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val effectiveTap = onTap ?: onLongPress

    val interactionModifier = if (effectiveTap != null || onLongPress != null) {
        Modifier.combinedClickable(
            onLongClick = { onLongPress?.invoke() },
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
            .height(IntrinsicSize.Min)
            .background(rowBgColor)
            .then(interactionModifier),
    ) {
        // Subtle 3dp vertical accent strip to clearly highlight tagged entries
        if (hasTags) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 64.dp)
                .padding(
                    start = if (hasTags) 13.dp else 16.dp,
                    end = 16.dp,
                    top = 13.dp,
                    bottom = 13.dp,
                ),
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
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    if (transaction.type == TransactionType.RECEIVED &&
                        transaction.paymentMode != null
                    ) {
                        val mode = transaction.paymentMode!!
                        TileTag(
                            label = mode.label,
                            color = if (mode == PaymentMode.ONLINE) palette.green else palette.ink,
                            bgColor = if (mode == PaymentMode.ONLINE) palette.greenSoft else palette.shareTrack,
                        )
                    }
                    activeTags.forEach { tagView ->
                        val amountText = if (tagView.amountPaise < txAbsPaise || activeTags.size > 1) {
                            "#${tagView.tagName} · ${AppCurrency.formatPaiseUnsigned(tagView.amountPaise)}"
                        } else {
                            "#${tagView.tagName}"
                        }
                        TileTag(
                            label = amountText,
                            color = accentColor,
                            bgColor = tileBgColor,
                            borderColor = accentColor.copy(alpha = 0.28f),
                            modifier = if (onTagTap != null) {
                                Modifier.clickable { onTagTap(tagView.tagId) }
                            } else {
                                Modifier
                            },
                        )
                    }
                }

                val subtitleParts = buildList {
                    if (studentName != null) add(transaction.type.label)
                    if (note != null) add(note)
                    if (isPartiallyTagged) {
                        add("${AppCurrency.formatPaiseUnsigned(txAbsPaise - totalTaggedPaise)} untagged")
                    }
                    if (!tagHint.isNullOrBlank()) {
                        add(tagHint)
                    }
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
                text = AppCurrency.formatPaise(transaction.signedAmountPaise),
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = accentColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

@Composable
private fun TileTag(
    label: String,
    color: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .then(
                if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier,
            )
            .padding(horizontal = 7.dp, vertical = 1.5.dp),
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                color = color,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TransactionTileTaggedPreview() {
    DNledgerTheme {
        TransactionTile(
            transaction = Transaction(
                id = "t1",
                studentId = "s1",
                type = TransactionType.RECEIVED,
                amountPaise = 50000,
                source = "online",
                date = Instant.now(),
                createdAt = Instant.now(),
            ),
            tags = listOf(
                TransactionTagView("a1", "tg1", "Tour", "t1", "s1", 20000),
            ),
            showTime = true,
            dayGrouped = true,
        )
    }
}
