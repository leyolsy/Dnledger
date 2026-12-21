package com.dnledger.dnledger.ui.features.home.widgets

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.features.home.rememberHomePalette
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import androidx.compose.ui.res.stringResource

private val HeroBarEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val AllocationAlphas = floatArrayOf(1f, 0.60f, 0.35f, 0.22f)

@Composable
fun SummaryCard(
    custodyTotal: Int,
    studentCount: Int,
    allocationBalances: List<Int> = emptyList(),
    onRecordMoney: (() -> Unit)? = null,
    onDisburse: (() -> Unit)? = null,
) {
    val palette = rememberHomePalette()
    val cardShape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp)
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
                text = stringResource(R.string.home_custody_balance),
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
                    text = stringResource(R.string.home_audited_daily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.heroContent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        BasicText(
            text = if (custodyTotal < 0) {
                AppCurrency.formatPaise(custodyTotal)
            } else {
                AppCurrency.formatPaiseUnsigned(custodyTotal)
            },
            maxLines = 1,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = HankenGrotesk,
                color = palette.heroContent,
                fontSize = 38.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.76).sp,
                fontFeatureSettings = "tnum",
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = 24.sp,
                maxFontSize = 38.sp,
                stepSize = 1.sp,
            ),
        )

        Spacer(modifier = Modifier.height(4.dp))

        val trustText = if (studentCount == 1) {
            stringResource(R.string.home_held_in_trust_one, studentCount)
        } else {
            stringResource(R.string.home_held_in_trust_other, studentCount)
        }
        Text(
            text = trustText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = HankenGrotesk,
                color = palette.heroContent.copy(alpha = 0.75f),
                fontSize = 13.sp,
            ),
        )

        Spacer(modifier = Modifier.height(18.dp))

        AllocationBar(
            balances = allocationBalances,
            barColor = palette.heroContent,
        )

        if (onRecordMoney != null) {
            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRecordMoney,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.heroButtonContainer,
                        contentColor = palette.heroButtonContent,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Plus,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_record_money),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.heroGhostContainer)
                        .border(
                            BorderStroke(1.dp, palette.heroGhostBorder),
                            RoundedCornerShape(14.dp),
                        )
                        .clickable { (onDisburse ?: onRecordMoney).invoke() }
                        .padding(horizontal = 10.dp, vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = AppIcons.ArrowUpRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = palette.heroContent,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.home_disburse_return),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.heroContent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationBar(
    balances: List<Int>,
    barColor: androidx.compose.ui.graphics.Color,
) {
    val reduceMotion = rememberReduceMotion()
    var settled by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { settled = true }

    val progress by animateFloatAsState(
        targetValue = if (settled) 1f else 0.15f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 700, easing = HeroBarEasing)
        },
        label = "custodyAllocProgress",
    )

    val positive = remember(balances) {
        balances.filter { it > 0 }.sortedDescending()
    }
    val total = remember(positive) { positive.sumOf { it.toLong() }.toFloat() }
    val pillShape = RoundedCornerShape(99.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (positive.isEmpty() || total <= 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(barColor.copy(alpha = 0.20f)),
            )
        } else {
            val weights = positive.map { bal -> maxOf(bal.toFloat(), total * 0.02f) }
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
