package com.dnledger.dnledger.ui.features.personal

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun PersonalSectionCard(
    items: List<PersonalItem>,
    remainingMap: Map<String, Int>,
    sectionTotalPaise: Int,
    onOpenItem: (PersonalItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberPersonalPalette()
    val containerShape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(palette.surface)
            .border(1.dp, palette.border, containerShape),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = palette.divider,
                )
            }
            val remaining = remainingMap[item.id] ?: item.originalAmountPaise
            PersonalItemCard(
                item = item,
                remainingPaise = remaining,
                sectionTotalPaise = sectionTotalPaise,
                animationIndex = index,
                grouped = true,
                onTap = { onOpenItem(item) },
            )
        }
    }
}

@Composable
fun PersonalItemCard(
    item: PersonalItem,
    remainingPaise: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    sectionTotalPaise: Int = remainingPaise,
    animationIndex: Int = 0,
    grouped: Boolean = false,
) {
    val palette = rememberPersonalPalette()
    val reduceMotion = rememberReduceMotion()
    val isOwesMe = item.direction == PersonalDirection.OWES_ME
    val accent = if (isOwesMe) palette.owesMeAccent else palette.iOweAccent
    val avatarBg = if (isOwesMe) palette.owesMeAvatarBg else palette.iOweAvatarBg

    val directionLabel = stringResource(
        if (isOwesMe) R.string.personal_row_owes_you else R.string.personal_row_you_owe,
    )
    val amountText = AppCurrency.formatPaiseUnsigned(remainingPaise)
    val rowA11yLabel = "${item.personName}, $directionLabel $amountText"

    val initials = item.personName.trim()
        .split(Regex("""\s+"""))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { part ->
            part.first().toString().uppercase(Locale.ROOT)
        }

    val pctRaw = if (sectionTotalPaise > 0) {
        ((remainingPaise.toDouble() / sectionTotalPaise.toDouble()) * 100.0).roundToInt()
    } else {
        0
    }
    val pctLabel = when {
        sectionTotalPaise > 0 && remainingPaise > 0 && pctRaw < 1 ->
            stringResource(R.string.personal_pct_less_than_one)
        else ->
            stringResource(R.string.personal_pct_of_total, pctRaw.coerceIn(0, 100))
    }
    val trackFraction = if (sectionTotalPaise > 0 && remainingPaise > 0) {
        (pctRaw.toFloat() / 100f).coerceIn(0.02f, 1f)
    } else {
        0f
    }

    var visible by remember(item.id) { mutableStateOf(reduceMotion) }
    LaunchedEffect(item.id) {
        if (!reduceMotion && !visible) {
            delay((animationIndex.coerceAtMost(8) * 60L))
            visible = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(400, easing = EaseOutCubic),
        label = "personalRowAlpha",
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 6.dp,
        animationSpec = if (reduceMotion) snap() else tween(400, easing = EaseOutCubic),
        label = "personalRowOffset",
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val outerModifier = if (grouped) {
        modifier.fillMaxWidth()
    } else {
        val cardShape = RoundedCornerShape(18.dp)
        modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(cardShape)
            .border(1.dp, palette.border, cardShape)
    }

    Row(
        modifier = outerModifier
            .graphicsLayer {
                this.alpha = alpha
                translationY = offsetY.toPx()
            }
            .background(if (isPressed) palette.rowPressed else palette.surface)
            .semantics { contentDescription = rowA11yLabel }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent.copy(alpha = 0.08f)),
                role = Role.Button,
                onClick = onTap,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(avatarBg, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (initials.isNotEmpty()) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        color = accent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            } else {
                Icon(
                    imageVector = AppIcons.User,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = accent,
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.personName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(min = 24.dp, max = 120.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.shareTrack),
                ) {
                    if (trackFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(trackFraction)
                                .fillMaxHeight()
                                .background(accent, RoundedCornerShape(99.dp)),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = pctLabel,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            val note = item.note?.trim()
            if (!note.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = note,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = amountText,
                maxLines = 1,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = HankenGrotesk,
                    color = accent,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (remainingPaise != item.originalAmountPaise) {
                    "of ${AppCurrency.formatPaiseUnsigned(item.originalAmountPaise)}"
                } else {
                    directionLabel
                },
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.chevron,
        )
    }
}
