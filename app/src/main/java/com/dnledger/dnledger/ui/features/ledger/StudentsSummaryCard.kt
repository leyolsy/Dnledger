package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion

private val StudentsBarEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val AllocationAlphas = floatArrayOf(1f, 0.60f, 0.35f, 0.22f)

/**
 * Compact B2 bar-edge custody ticker card for the Students tab.
 * Home retains the sole tall green hero slab per DESIGN.md.
 */
@Composable
internal fun StudentsSummaryCard(
    custodyTotalPaise: Int,
    positiveBalances: List<Int>,
    withBalanceCount: Int,
    overdrawnCount: Int,
    modifier: Modifier = Modifier,
) {
    val palette = rememberLedgerPalette()
    val cardShape = RoundedCornerShape(14.dp)
    val amountText = if (custodyTotalPaise < 0) {
        AppCurrency.formatPaise(custodyTotalPaise)
    } else {
        AppCurrency.formatPaiseUnsigned(custodyTotalPaise)
    }
    val amountColor = if (custodyTotalPaise < 0) palette.amber else palette.ink

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp),
        shape = cardShape,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.line),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.clip(cardShape)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.students_compact_custody_label),
                    modifier = Modifier.semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                ) {
                    BasicText(
                        text = amountText,
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = HankenGrotesk,
                            color = amountColor,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.32).sp,
                            fontFeatureSettings = "tnum",
                        ),
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 13.sp,
                            maxFontSize = 16.sp,
                            stepSize = 1.sp,
                        ),
                    )
                    Text(
                        text = "·",
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.muted.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                        ),
                    )
                    if (overdrawnCount > 0) {
                        Text(
                            text = stringResource(R.string.students_compact_overdrawn, overdrawnCount),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.amber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.students_compact_funded, withBalanceCount),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }

            StudentAllocationBar(
                positiveBalances = positiveBalances,
                barColor = palette.green,
                trackColor = palette.shareTrack,
            )
        }
    }
}

@Composable
private fun StudentAllocationBar(
    positiveBalances: List<Int>,
    barColor: Color,
    trackColor: Color,
) {
    val reduceMotion = rememberReduceMotion()
    var settled by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { settled = true }

    val progress by animateFloatAsState(
        targetValue = if (settled) 1f else 0.15f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 700, easing = StudentsBarEasing)
        },
        label = "studentsCompactAlloc",
    )

    val sorted = remember(positiveBalances) {
        positiveBalances.filter { it > 0 }.sortedDescending()
    }
    val total = remember(sorted) { sorted.sumOf { it.toLong() }.toFloat() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(if (sorted.isEmpty() || total <= 0f) trackColor else Color.Transparent),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (sorted.isNotEmpty() && total > 0f) {
            val weights = sorted.take(6).map { bal -> maxOf(bal.toFloat(), total * 0.02f) }
            val weightSum = weights.sum()
            val animatedSum = weightSum * progress
            weights.forEachIndexed { index, rawWeight ->
                val alpha = AllocationAlphas.getOrElse(index) { AllocationAlphas.last() }
                Box(
                    modifier = Modifier
                        .weight(rawWeight.coerceAtLeast(0.01f))
                        .fillMaxHeight()
                        .background(barColor.copy(alpha = alpha)),
                )
            }
            val remainder = (weightSum - animatedSum).coerceAtLeast(0f)
            if (remainder > 0.01f) {
                Spacer(modifier = Modifier.weight(remainder))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StudentsSummaryCardPreview() {
    DNledgerTheme {
        Box(modifier = Modifier.padding(vertical = 12.dp)) {
            StudentsSummaryCard(
                custodyTotalPaise = 25_250_000,
                positiveBalances = listOf(14_000_000, 7_500_000, 3_750_000),
                withBalanceCount = 3,
                overdrawnCount = 0,
            )
        }
    }
}
