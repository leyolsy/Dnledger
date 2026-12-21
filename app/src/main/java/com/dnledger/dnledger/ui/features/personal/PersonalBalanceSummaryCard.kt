package com.dnledger.dnledger.ui.features.personal

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion

private val SummaryBarEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

@Composable
internal fun PersonalBalanceSummaryCard(
    owesMeTotalPaise: Int,
    iOweTotalPaise: Int,
    modifier: Modifier = Modifier,
) {
    val palette = rememberPersonalPalette()
    val reduceMotion = rememberReduceMotion()

    val netBalancePaise = owesMeTotalPaise - iOweTotalPaise
    val subText = stringResource(
        when {
            netBalancePaise > 0 -> R.string.personal_net_sub_owed
            netBalancePaise < 0 -> R.string.personal_net_sub_owe
            else -> R.string.personal_net_sub_even
        },
    )

    val safeIn = owesMeTotalPaise.coerceAtLeast(0).toFloat()
    val safeOut = iOweTotalPaise.coerceAtLeast(0).toFloat()
    val total = safeIn + safeOut

    val targetInFraction = when {
        total <= 0f -> 0f
        safeOut <= 0f -> 1f
        safeIn <= 0f -> 0f
        else -> (safeIn / total).coerceIn(0.03f, 0.97f)
    }

    var barSettled by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) {
        barSettled = true
    }

    val animatedInFraction by animateFloatAsState(
        targetValue = if (barSettled) targetInFraction else 0.5f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 600, easing = SummaryBarEasing)
        },
        label = "personalRatioBarIn",
    )

    val cardShape = RoundedCornerShape(22.dp)
    val contentMuted = palette.summaryContent.copy(alpha = 0.75f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.summaryContainer)
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 18.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            text = stringResource(R.string.personal_net_position),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = HankenGrotesk,
                color = contentMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
        BasicText(
            text = AppCurrency.formatPaise(netBalancePaise),
            maxLines = 1,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = HankenGrotesk,
                color = palette.summaryContent,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.7).sp,
                fontFeatureSettings = "tnum",
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = 22.sp,
                maxFontSize = 36.sp,
                stepSize = 1.sp,
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = HankenGrotesk,
                color = contentMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
            ),
        )

        Spacer(modifier = Modifier.height(18.dp))
        SplitRatioBar(
            total = total,
            hasIn = safeIn > 0f,
            hasOut = safeOut > 0f,
            inFraction = animatedInFraction,
            inColor = palette.summaryBarIn,
            outColor = palette.summaryBarOut,
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            LegendColumn(
                label = stringResource(R.string.personal_owed_to_you),
                amountPaise = owesMeTotalPaise,
                dotColor = palette.summaryBarIn,
                labelColor = contentMuted,
                amountColor = palette.summaryContent,
                alignEnd = false,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            LegendColumn(
                label = stringResource(R.string.personal_you_owe),
                amountPaise = iOweTotalPaise,
                dotColor = palette.summaryBarOut,
                labelColor = contentMuted,
                amountColor = palette.summaryContent,
                alignEnd = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SplitRatioBar(
    total: Float,
    hasIn: Boolean,
    hasOut: Boolean,
    inFraction: Float,
    inColor: Color,
    outColor: Color,
) {
    val barShape = RoundedCornerShape(99.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(barShape),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        when {
            total <= 0f -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.2f), barShape),
                )
            }

            hasIn && !hasOut -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(inColor, barShape),
                )
            }

            !hasIn && hasOut -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(outColor, barShape),
                )
            }

            else -> {
                val clampedIn = inFraction.coerceIn(0.03f, 0.97f)
                val clampedOut = (1f - clampedIn).coerceAtLeast(0.03f)
                Box(
                    modifier = Modifier
                        .weight(clampedIn)
                        .fillMaxHeight()
                        .background(inColor, barShape),
                )
                Box(
                    modifier = Modifier
                        .weight(clampedOut)
                        .fillMaxHeight()
                        .background(outColor, barShape),
                )
            }
        }
    }
}

@Composable
private fun LegendColumn(
    label: String,
    amountPaise: Int,
    dotColor: Color,
    labelColor: Color,
    amountColor: Color,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = labelColor,
                    fontSize = 12.sp,
                ),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        BasicText(
            text = AppCurrency.formatPaiseUnsigned(amountPaise),
            maxLines = 1,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = amountColor,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = 12.sp,
                maxFontSize = 15.sp,
                stepSize = 0.5.sp,
            ),
        )
    }
}
