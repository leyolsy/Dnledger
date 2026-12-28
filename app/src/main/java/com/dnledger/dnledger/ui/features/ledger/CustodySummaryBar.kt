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
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.util.Locale
import kotlin.math.roundToInt

private val SplitBarEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private const val MIN_SPLIT_SEGMENT = 0.04f

@Composable
fun CustodySummaryBar(
    student: Student,
    balance: PaiseBalance,
    custodyTotal: PaiseBalance,
    totalInPaise: Long = 0L,
    totalOutPaise: Long = 0L,
    positiveCustodyTotalPaise: Long = 0L,
    tagDeductedPaise: Int = 0,
    modifier: Modifier = Modifier,
) {
    val palette = rememberLedgerPalette()
    val cardShape = RoundedCornerShape(18.dp)
    val isNegative = balance.isNegative
    val isZero = balance.isZero

    val balanceLabel = when {
        isNegative -> stringResource(R.string.detail_overdrawn_balance)
        isZero -> stringResource(R.string.detail_settled_balance)
        else -> stringResource(R.string.detail_held_balance)
    }.uppercase(Locale.ROOT)

    val balanceColor = when {
        isZero -> palette.muted
        isNegative -> palette.amber
        else -> palette.green
    }

    val balanceText = when {
        isZero -> "₹0"
        isNegative -> AppCurrency.formatPaise(balance.paise)
        else -> AppCurrency.formatPaiseUnsigned(balance.paise)
    }

    val shareFraction = if (balance.paise > 0 && positiveCustodyTotalPaise > 0L) {
        (balance.paise.toFloat() / positiveCustodyTotalPaise.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val sharePct = shareFraction * 100f

    val badgeText: String?
    val badgeBg: Color
    val badgeFg: Color
    when {
        isNegative -> {
            badgeText = stringResource(R.string.students_status_overdrawn)
            badgeBg = palette.amberSoft
            badgeFg = palette.amber
        }
        isZero -> {
            badgeText = stringResource(R.string.students_status_settled)
            badgeBg = palette.shareTrack
            badgeFg = palette.muted
        }
        positiveCustodyTotalPaise > 0L -> {
            badgeText = if (sharePct < 1f) {
                stringResource(R.string.detail_of_custody_less_than_one)
            } else {
                stringResource(R.string.detail_of_custody, sharePct.roundToInt())
            }
            badgeBg = palette.greenSoft
            badgeFg = palette.green
        }
        else -> {
            badgeText = null
            badgeBg = Color.Transparent
            badgeFg = Color.Transparent
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = cardShape,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.line),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.clip(cardShape)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = balanceLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = HankenGrotesk,
                                color = if (isNegative) palette.amber else palette.muted,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.7.sp,
                            ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicText(
                            text = balanceText,
                            maxLines = 1,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = HankenGrotesk,
                                color = balanceColor,
                                fontSize = 28.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.56).sp,
                                fontFeatureSettings = "tnum",
                            ),
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 18.sp,
                                maxFontSize = 28.sp,
                                stepSize = 1.sp,
                            ),
                        )
                    }

                    if (badgeText != null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(badgeBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = badgeText,
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HankenGrotesk,
                                    color = badgeFg,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                InOutSplitBar(
                    inPaise = totalInPaise,
                    outPaise = totalOutPaise,
                    inColor = palette.green,
                    outColor = palette.amber,
                    emptyTrackColor = palette.shareTrack,
                )
            }

            HorizontalDivider(thickness = 1.dp, color = palette.line)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SummaryStatCell(
                    label = stringResource(R.string.detail_total_in),
                    value = if (totalInPaise > 0L) {
                        "+${AppCurrency.formatPaiseUnsigned(totalInPaise.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())}"
                    } else {
                        "₹0"
                    },
                    dotColor = palette.green,
                    valueColor = if (totalInPaise > 0L) palette.green else palette.muted,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(palette.line),
                )
                SummaryStatCell(
                    label = stringResource(R.string.detail_total_out),
                    value = if (totalOutPaise > 0L) {
                        "−${AppCurrency.formatPaiseUnsigned(totalOutPaise.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())}"
                    } else {
                        "₹0"
                    },
                    dotColor = palette.amber,
                    valueColor = if (totalOutPaise > 0L) palette.amber else palette.muted,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(palette.line),
                )
                SummaryStatCell(
                    label = stringResource(R.string.detail_total_custody),
                    value = if (custodyTotal.isNegative) {
                        AppCurrency.formatPaise(custodyTotal.paise)
                    } else {
                        AppCurrency.formatPaiseUnsigned(custodyTotal.paise)
                    },
                    dotColor = null,
                    valueColor = if (custodyTotal.isNegative) palette.amber else palette.ink,
                    modifier = Modifier.weight(1.1f),
                )
            }

            if (tagDeductedPaise > 0) {
                HorizontalDivider(thickness = 1.dp, color = palette.line)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Tags,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = palette.amber,
                    )
                    Text(
                        text = "Total out includes ${AppCurrency.formatPaiseUnsigned(tagDeductedPaise)} spent from tags",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.muted,
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }

            if (isNegative) {
                HorizontalDivider(thickness = 1.dp, color = palette.line)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.amberSoft)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.TriangleAlert,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = palette.amber,
                    )
                    Text(
                        text = stringResource(R.string.detail_overdrawn_warning),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.amber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCell(
    label: String,
    value: String,
    dotColor: Color?,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = rememberLedgerPalette()
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 11.5.sp,
                ),
            )
        }
        BasicText(
            text = value,
            maxLines = 1,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = valueColor,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = 13.5.sp,
                stepSize = 0.5.sp,
            ),
        )
    }
}

@Composable
private fun InOutSplitBar(
    inPaise: Long,
    outPaise: Long,
    inColor: Color,
    outColor: Color,
    emptyTrackColor: Color,
) {
    val reduceMotion = rememberReduceMotion()
    var settled by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { settled = true }

    val inVal = inPaise.coerceAtLeast(0L).toFloat()
    val outVal = outPaise.coerceAtLeast(0L).toFloat()
    val total = inVal + outVal

    val targetInFraction = when {
        total <= 0f -> 0f
        outVal <= 0f -> 1f
        inVal <= 0f -> 0f
        else -> (inVal / total).coerceIn(MIN_SPLIT_SEGMENT, 1f - MIN_SPLIT_SEGMENT)
    }
    val animatedInFraction by animateFloatAsState(
        targetValue = if (settled) targetInFraction else 0.5f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 700, easing = SplitBarEasing)
        },
        label = "detailSplitBar",
    )

    val pillShape = RoundedCornerShape(99.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        when {
            total <= 0f -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(emptyTrackColor),
                )
            }
            outVal <= 0f -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(inColor),
                )
            }
            inVal <= 0f -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(outColor),
                )
            }
            else -> {
                val clampedIn = animatedInFraction.coerceIn(MIN_SPLIT_SEGMENT, 1f - MIN_SPLIT_SEGMENT)
                Box(
                    modifier = Modifier
                        .weight(clampedIn)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(inColor),
                )
                Box(
                    modifier = Modifier
                        .weight((1f - clampedIn).coerceAtLeast(MIN_SPLIT_SEGMENT))
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(outColor),
                )
            }
        }
    }
}
