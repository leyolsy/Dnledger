package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.domain.util.AppDate
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StudentTile(
    student: Student,
    balance: PaiseBalance,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surface)
            .clickable(onClick = onTap)
            .padding(horizontal = spacing.md, vertical = 12.dp)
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
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                val nickname = student.nickname
                if (!nickname.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = "($nickname)",
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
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
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(modifier = Modifier.width(spacing.sm))
        BalanceChip(balance = balance)
    }
}

@Composable
private fun StudentAvatar(
    name: String,
    balance: PaiseBalance,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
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
            containerColor = colorScheme.errorContainer
            contentColor = colorScheme.onErrorContainer
        }
        balance.isZero -> {
            containerColor = colorScheme.surfaceContainer
            contentColor = colorScheme.onSurfaceVariant
        }
        else -> {
            containerColor = colorScheme.primaryContainer
            contentColor = colorScheme.onPrimaryContainer
        }
    }

    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = initials,
            modifier = Modifier.padding(spacing.xxs),
            style = MaterialTheme.typography.labelLarge.copy(
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 9.sp,
                maxFontSize = 13.sp,
                stepSize = 0.5.sp,
            ),
        )
    }
}

@Composable
fun BalanceChip(
    balance: PaiseBalance,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme

    val bgColor: Color
    val fgColor: Color
    val icon: ImageVector
    val label: String

    when {
        balance.isZero -> {
            bgColor = colorScheme.surfaceContainer
            fgColor = colorScheme.onSurfaceVariant
            icon = AppIcons.Check
            label = "₹0"
        }

        balance.isNegative -> {
            bgColor = colorScheme.errorContainer
            fgColor = colorScheme.error
            icon = AppIcons.TriangleAlert
            label = AppCurrency.formatPaise(balance.paise)
        }

        else -> {
            bgColor = colorScheme.tertiaryContainer
            fgColor = colorScheme.tertiary
            icon = AppIcons.ArrowDownLeft
            label = AppCurrency.formatPaiseUnsigned(balance.paise)
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = fgColor,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = fgColor,
            maxLines = 1,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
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
    shape: Shape = RoundedCornerShape(MaterialTheme.spacing.radiusMd),
    content: @Composable () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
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
                        .background(if (hasBalance) colorScheme.secondary else colorScheme.error),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = if (hasBalance) AppIcons.Archive else AppIcons.Trash2,
                        contentDescription = null,
                        modifier = Modifier.padding(end = spacing.lg),
                        tint = if (hasBalance) colorScheme.onSecondary else colorScheme.onError,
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
        delay((index.toLong() * 50L).coerceAtMost(500L))
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 150, easing = LinearOutSlowInEasing),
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
