package com.dnledger.dnledger.ui.features.home.widgets

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.features.home.PersonalReminderItem
import com.dnledger.dnledger.ui.features.home.rememberHomePalette
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.util.Locale

private const val MAX_VISIBLE_REMINDERS = 2
private const val MIN_RATIO_SEGMENT_WEIGHT = 0.04f
private val PersonalBarEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

@Composable
fun PersonalSummaryCard(
    personalCount: Int,
    owesMeTotal: Int,
    iOweTotal: Int,
    reminders: List<PersonalReminderItem>,
    onTap: (() -> Unit)?,
) {
    val palette = rememberHomePalette()
    val cardShape = RoundedCornerShape(18.dp)
    val openCount = maxOf(personalCount, reminders.size)
    val hasActiveBalance = owesMeTotal > 0 || iOweTotal > 0
    val headingText = if (hasActiveBalance && openCount > 0) {
        stringResource(R.string.home_personal_heading_open, openCount)
    } else {
        stringResource(R.string.home_personal_heading_clear)
    }
    val openActionLabel = stringResource(R.string.home_personal_open_action)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = headingText.uppercase(Locale.ROOT),
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.78.sp,
                ),
            )
            if (onTap != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClickLabel = openActionLabel, onClick = onTap)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_personal_open_link),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = HankenGrotesk,
                            color = palette.green,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.green,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.surface)
                .border(1.dp, palette.line, cardShape),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .then(
                        if (onTap != null) {
                            Modifier.clickable(onClickLabel = openActionLabel, onClick = onTap)
                        } else {
                            Modifier
                        },
                    )
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SplitBalanceColumn(
                    label = stringResource(R.string.home_personal_owed_to_you),
                    amountPaise = owesMeTotal,
                    accentColor = palette.green,
                    labelColor = palette.muted,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(palette.line),
                )
                SplitBalanceColumn(
                    label = stringResource(R.string.personal_you_owe),
                    amountPaise = iOweTotal,
                    accentColor = palette.amber,
                    labelColor = palette.muted,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp),
                )
            }

            ProportionalSplitBar(
                owesMeTotal = owesMeTotal,
                iOweTotal = iOweTotal,
                owesMeColor = palette.green,
                iOweColor = palette.amber,
                emptyTrackColor = palette.shareTrack,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            )

            val visibleReminders = reminders.take(MAX_VISIBLE_REMINDERS)
            visibleReminders.forEach { reminder ->
                HorizontalDivider(
                    thickness = 1.dp,
                    color = palette.line,
                )
                PersonalReminderRow(
                    reminder = reminder,
                    onClick = onTap,
                )
            }
        }
    }
}

@Composable
private fun SplitBalanceColumn(
    label: String,
    amountPaise: Int,
    accentColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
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
        BasicText(
            text = if (amountPaise > 0) AppCurrency.formatPaiseUnsigned(amountPaise) else "₹0",
            maxLines = 1,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = HankenGrotesk,
                color = accentColor,
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = 13.sp,
                maxFontSize = 18.sp,
                stepSize = 0.5.sp,
            ),
        )
    }
}

@Composable
private fun ProportionalSplitBar(
    owesMeTotal: Int,
    iOweTotal: Int,
    owesMeColor: Color,
    iOweColor: Color,
    emptyTrackColor: Color,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    var settled by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { settled = true }

    val owesMePositive = owesMeTotal.coerceAtLeast(0).toFloat()
    val iOwePositive = iOweTotal.coerceAtLeast(0).toFloat()
    val total = owesMePositive + iOwePositive

    val targetInFraction = when {
        total <= 0f -> 0f
        iOwePositive <= 0f -> 1f
        owesMePositive <= 0f -> 0f
        else -> (owesMePositive / total).coerceIn(MIN_RATIO_SEGMENT_WEIGHT, 1f - MIN_RATIO_SEGMENT_WEIGHT)
    }
    val animatedInFraction by animateFloatAsState(
        targetValue = if (settled) targetInFraction else 0.5f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 700, easing = PersonalBarEasing)
        },
        label = "personalSummaryBarIn",
    )

    val pillShape = RoundedCornerShape(99.dp)
    Row(
        modifier = modifier.height(6.dp),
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

            iOwePositive <= 0f -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(owesMeColor),
                )
            }

            owesMePositive <= 0f -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(iOweColor),
                )
            }

            else -> {
                val clampedIn = animatedInFraction.coerceIn(MIN_RATIO_SEGMENT_WEIGHT, 1f - MIN_RATIO_SEGMENT_WEIGHT)
                Box(
                    modifier = Modifier
                        .weight(clampedIn)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(owesMeColor),
                )
                Box(
                    modifier = Modifier
                        .weight((1f - clampedIn).coerceAtLeast(MIN_RATIO_SEGMENT_WEIGHT))
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(iOweColor),
                )
            }
        }
    }
}

@Composable
private fun PersonalReminderRow(
    reminder: PersonalReminderItem,
    onClick: (() -> Unit)?,
) {
    val palette = rememberHomePalette()
    val isOwesMe = reminder.direction == PersonalDirection.OWES_ME
    val directionLabel = stringResource(
        if (isOwesMe) R.string.home_personal_reminder_owes_you else R.string.home_personal_reminder_you_owe,
    )
    val accent = if (isOwesMe) palette.green else palette.amber

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = reminder.personName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Text(
                text = directionLabel,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
        }
        Text(
            text = AppCurrency.formatPaiseUnsigned(reminder.remainingPaise),
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
