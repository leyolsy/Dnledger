package com.dnledger.dnledger.ui.features.home.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.features.home.PersonalReminderItem
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing

private const val MAX_VISIBLE_REMINDERS = 2
private const val MIN_RATIO_SEGMENT_WEIGHT = 0.06f

@Composable
fun PersonalSummaryCard(
    personalCount: Int,
    owesMeTotal: Int,
    iOweTotal: Int,
    reminders: List<PersonalReminderItem>,
    onTap: (() -> Unit)?,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(spacing.radiusMd)
    val hasActiveBalance = owesMeTotal > 0 || iOweTotal > 0
    val openCount = maxOf(personalCount, reminders.size)
    val badgeText = if (hasActiveBalance && openCount > 0) {
        stringResource(R.string.home_personal_open_count, openCount)
    } else {
        stringResource(R.string.home_personal_all_clear)
    }
    val openActionLabel = stringResource(R.string.home_personal_open_action)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = 8.dp)
            .clip(cardShape)
            .background(colorScheme.surface)
            .border(
                width = 1.dp,
                color = colorScheme.outlineVariant,
                shape = cardShape,
            )
            .then(
                if (onTap != null) {
                    Modifier.clickable(onClickLabel = openActionLabel, onClick = onTap)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = spacing.md, vertical = 16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row: icon + title + quiet status pill + chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = AppIcons.Wallet,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                Text(
                    text = stringResource(R.string.home_personal_ledger),
                    modifier = Modifier.semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp,
                    ),
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colorScheme.surfaceContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badgeText,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = AppIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Compact full-width inline balance strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BalanceInlineCell(
                    label = stringResource(R.string.home_personal_owed_to_you),
                    amountPaise = owesMeTotal,
                    dotColor = colorScheme.tertiary,
                    activeValueColor = colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .height(30.dp)
                        .width(1.dp)
                        .background(colorScheme.outlineVariant.copy(alpha = 0.6f)),
                )
                BalanceInlineCell(
                    label = stringResource(R.string.personal_you_owe),
                    amountPaise = iOweTotal,
                    dotColor = colorScheme.secondary,
                    activeValueColor = colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Razor-thin proportional split bar
            ProportionalSplitBar(
                owesMeTotal = owesMeTotal,
                iOweTotal = iOweTotal,
                owesMeColor = colorScheme.tertiary,
                iOweColor = colorScheme.secondary,
                emptyTrackColor = colorScheme.outlineVariant.copy(alpha = 0.45f),
            )

            // Up to 2 compact reminder rows (matching DashboardViewModel.REMINDER_LIMIT)
            val visibleReminders = reminders.take(MAX_VISIBLE_REMINDERS)
            if (visibleReminders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    visibleReminders.forEach { reminder ->
                        PersonalReminderRow(reminder = reminder)
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceInlineCell(
    label: String,
    amountPaise: Int,
    dotColor: Color,
    activeValueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = if (amountPaise > 0) AppCurrency.formatPaiseUnsigned(amountPaise) else "₹0",
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.titleMedium.copy(
                color = if (amountPaise > 0) activeValueColor else colorScheme.onSurfaceVariant,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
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
) {
    val barShape = RoundedCornerShape(2.dp)
    val owesMePositive = owesMeTotal.coerceAtLeast(0).toLong()
    val iOwePositive = iOweTotal.coerceAtLeast(0).toLong()
    val total = owesMePositive + iOwePositive

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(barShape),
    ) {
        when {
            total <= 0L -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(emptyTrackColor, barShape),
                )
            }

            iOwePositive == 0L -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(owesMeColor, barShape),
                )
            }

            owesMePositive == 0L -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(iOweColor, barShape),
                )
            }

            else -> {
                val rawOwesMeRatio = (owesMePositive.toFloat() / total.toFloat())
                    .coerceIn(MIN_RATIO_SEGMENT_WEIGHT, 1f - MIN_RATIO_SEGMENT_WEIGHT)
                Box(
                    modifier = Modifier
                        .weight(rawOwesMeRatio)
                        .fillMaxHeight()
                        .background(owesMeColor, barShape),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .weight(1f - rawOwesMeRatio)
                        .fillMaxHeight()
                        .background(iOweColor, barShape),
                )
            }
        }
    }
}

@Composable
private fun PersonalReminderRow(
    reminder: PersonalReminderItem,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isOwesMe = reminder.direction == PersonalDirection.OWES_ME
    val directionSuffix = stringResource(
        if (isOwesMe) R.string.home_personal_reminder_owes_you else R.string.home_personal_reminder_you_owe,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                ) {
                    append(reminder.personName)
                }
                withStyle(
                    SpanStyle(
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                ) {
                    append(directionSuffix)
                }
            },
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = AppCurrency.formatPaiseUnsigned(reminder.remainingPaise),
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.bodySmall.copy(
                color = if (isOwesMe) colorScheme.tertiary else colorScheme.secondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
