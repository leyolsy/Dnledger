package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.theme.spacing
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StudentTile(
    student: Student,
    balance: PaiseBalance,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    positiveCustodyTotalPaise: Long = 0L,
) {
    val palette = rememberLedgerPalette()
    val paise = balance.paise

    val shareFraction = if (paise > 0 && positiveCustodyTotalPaise > 0L) {
        (paise.toFloat() / positiveCustodyTotalPaise.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val sharePct = shareFraction * 100f

    val balanceColor = when {
        balance.isNegative -> palette.amber
        paise > 0 -> palette.green
        else -> palette.muted
    }
    val balanceLabel = when {
        balance.isZero -> "₹0"
        balance.isNegative -> AppCurrency.formatPaise(paise)
        else -> AppCurrency.formatPaiseUnsigned(paise)
    }
    val statusCaption = when {
        balance.isNegative -> stringResource(R.string.students_status_overdrawn)
        balance.isZero -> stringResource(R.string.students_status_settled)
        positiveCustodyTotalPaise <= 0L -> null
        sharePct < 1f -> stringResource(R.string.students_share_less_than_one)
        else -> stringResource(R.string.students_share_pct, sharePct.roundToInt())
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .defaultMinSize(minHeight = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudentAvatar(
            name = student.name,
            balance = balance,
        )
        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = student.name,
                    modifier = Modifier.weight(1f, fill = false),
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                val nickname = student.nickname
                if (!nickname.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "($nickname)",
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 12.sp,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            val subtitleParts = remember(student) {
                buildList {
                    val cls = student.className
                    if (!cls.isNullOrBlank()) add(cls)
                    val roll = student.rollNumber
                    if (!roll.isNullOrBlank()) add("Roll #$roll")
                    add(AppDate.formatShort(student.updatedAt))
                }
            }
            Text(
                text = subtitleParts.joinToString(" · "),
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 12.sp,
                ),
            )

            if (paise > 0 && positiveCustodyTotalPaise > 0L) {
                Spacer(modifier = Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.shareTrack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(shareFraction.coerceAtLeast(0.03f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.green),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = balanceLabel,
                    color = balanceColor,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
                if (statusCaption != null) {
                    Text(
                        text = statusCaption,
                        color = if (balance.isNegative) palette.amber else palette.muted,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.chevron,
            )
        }
    }
}

@Composable
private fun StudentAvatar(
    name: String,
    balance: PaiseBalance,
    modifier: Modifier = Modifier,
) {
    val palette = rememberLedgerPalette()
    val initials = remember(name) {
        name
            .trim()
            .split(Regex("\\s+"))
            .mapNotNull { token ->
                val cp = token.codePoints()
                    .filter { Character.isLetterOrDigit(it) }
                    .findFirst()
                if (cp.isPresent) String(Character.toChars(cp.asInt)) else null
            }
            .take(2)
            .joinToString("")
            .uppercase(Locale.ROOT)
            .ifEmpty { "?" }
    }

    val containerColor: Color
    val contentColor: Color
    when {
        balance.isNegative -> {
            containerColor = palette.amberSoft
            contentColor = palette.amber
        }
        balance.isZero -> {
            containerColor = palette.shareTrack
            contentColor = palette.muted
        }
        else -> {
            containerColor = palette.greenSoft
            contentColor = palette.green
        }
    }

    Box(
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = initials,
            modifier = Modifier.padding(2.dp),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = HankenGrotesk,
                color = contentColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = 15.sp,
                stepSize = 0.5.sp,
            ),
        )
    }
}

@Composable
fun StudentSwipeTile(
    student: Student,
    balance: PaiseBalance,
    confirmSwipe: suspend () -> Boolean,
    onSwiped: (hasBalance: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val palette = rememberLedgerPalette()
    val hasBalance = balance.paise != 0
    val currentHasBalance by rememberUpdatedState(hasBalance)
    val currentConfirmSwipe by rememberUpdatedState(confirmSwipe)
    val currentOnSwiped by rememberUpdatedState(onSwiped)
    val scope = rememberCoroutineScope()

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                scope.launch {
                    if (currentConfirmSwipe()) {
                        currentOnSwiped(currentHasBalance)
                    }
                }
            }
            false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.clip(shape),
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            if (dismissState.targetValue != SwipeToDismissBoxValue.Settled ||
                dismissState.currentValue != SwipeToDismissBoxValue.Settled
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (hasBalance) palette.amber else palette.danger),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = if (hasBalance) AppIcons.Archive else AppIcons.Trash2,
                        contentDescription = null,
                        modifier = Modifier.padding(end = spacing.lg),
                        tint = Color.White,
                    )
                }
            }
        },
    ) {
        content()
    }
}

@Composable
fun StaggeredEntrance(
    index: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val shouldAnimate = remember { enabled && !reduceMotion }
    if (!shouldAnimate) {
        Box(modifier = modifier) {
            content()
        }
        return
    }

    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index.toLong() * 40L).coerceAtMost(320L))
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = LinearOutSlowInEasing),
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * size.height * 0.1f
        },
    ) {
        content()
    }
}
