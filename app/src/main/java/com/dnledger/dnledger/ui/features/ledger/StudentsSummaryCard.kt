package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion

private val StudentsHeroBarEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val AllocationAlphas = floatArrayOf(1f, 0.60f, 0.35f, 0.22f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudentsSummaryCard(
    custodyTotalPaise: Int,
    positiveBalances: List<Int>,
    withBalanceCount: Int,
    settledCount: Int,
    overdrawnCount: Int,
    modifier: Modifier = Modifier,
) {
    val palette = rememberLedgerPalette()
    val cardShape = RoundedCornerShape(22.dp)
    val badgeText = if (withBalanceCount > 0) {
        stringResource(R.string.students_hero_badge_funded, withBalanceCount)
    } else {
        stringResource(R.string.students_hero_badge_settled)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp)
            .clip(cardShape)
            .background(palette.heroContainer)
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.students_hero_label),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.heroContent.copy(alpha = 0.75f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.heroContent.copy(alpha = 0.12f))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.heroBadgeDot),
                )
                Text(
                    text = badgeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.heroContent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        BasicText(
            text = if (custodyTotalPaise < 0) {
                AppCurrency.formatPaise(custodyTotalPaise)
            } else {
                AppCurrency.formatPaiseUnsigned(custodyTotalPaise)
            },
            maxLines = 1,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = HankenGrotesk,
                color = palette.heroContent,
                fontSize = 34.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.68).sp,
                fontFeatureSettings = "tnum",
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = 22.sp,
                maxFontSize = 34.sp,
                stepSize = 1.sp,
            ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        StudentAllocationBar(
            positiveBalances = positiveBalances,
            barColor = palette.heroContent,
        )

        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            HeroLegendDot(
                dotColor = palette.heroContent,
                label = stringResource(R.string.students_legend_funded, withBalanceCount),
                textColor = palette.heroContent.copy(alpha = 0.85f),
            )
            HeroLegendDot(
                dotColor = palette.heroContent.copy(alpha = 0.45f),
                label = stringResource(R.string.students_legend_settled, settledCount),
                textColor = palette.heroContent.copy(alpha = 0.72f),
            )
            if (overdrawnCount > 0) {
                HeroLegendDot(
                    dotColor = Color(0xFFE2B776),
                    label = stringResource(R.string.students_legend_overdrawn, overdrawnCount),
                    textColor = Color(0xFFF6D9A8),
                )
            }
        }
    }
}

@Composable
private fun StudentAllocationBar(
    positiveBalances: List<Int>,
    barColor: Color,
) {
    val reduceMotion = rememberReduceMotion()
    var settled by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { settled = true }

    val progress by animateFloatAsState(
        targetValue = if (settled) 1f else 0.15f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 700, easing = StudentsHeroBarEasing)
        },
        label = "studentsHeroAlloc",
    )

    val sorted = remember(positiveBalances) {
        positiveBalances.filter { it > 0 }.sortedDescending()
    }
    val total = remember(sorted) { sorted.sumOf { it.toLong() }.toFloat() }
    val pillShape = RoundedCornerShape(99.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (sorted.isEmpty() || total <= 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(barColor.copy(alpha = 0.20f)),
            )
        } else {
            val weights = sorted.take(6).map { bal -> maxOf(bal.toFloat(), total * 0.02f) }
            val weightSum = weights.sum()
            val animatedSum = weightSum * progress
            weights.forEachIndexed { index, rawWeight ->
                val alpha = AllocationAlphas.getOrElse(index) { AllocationAlphas.last() }
                Box(
                    modifier = Modifier
                        .weight(rawWeight.coerceAtLeast(0.01f))
                        .fillMaxHeight()
                        .clip(pillShape)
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

@Composable
private fun HeroLegendDot(
    dotColor: Color,
    label: String,
    textColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
