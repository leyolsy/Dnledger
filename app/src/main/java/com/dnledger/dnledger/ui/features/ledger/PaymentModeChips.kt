package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.domain.model.PaymentMode
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun PaymentModeChipsRow(
    mode: PaymentMode,
    onChanged: (PaymentMode) -> Unit,
) {
    val spacing = MaterialTheme.spacing

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "How was it paid?",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Row {
            ModeChip(
                label = PaymentMode.ONLINE.label,
                icon = AppIcons.Wifi,
                selected = mode == PaymentMode.ONLINE,
                onTap = { onChanged(PaymentMode.ONLINE) },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(spacing.sm))
            ModeChip(
                label = PaymentMode.CASH.label,
                icon = AppIcons.Banknote,
                selected = mode == PaymentMode.CASH,
                onTap = { onChanged(PaymentMode.CASH) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(spacing.radiusMd)

    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    colorScheme.primaryContainer
                } else {
                    colorScheme.surfaceContainerHighest.copy(alpha = 0.4f)
                },
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colorScheme.primary else colorScheme.outlineVariant,
                shape = shape,
            )
            .heightIn(min = spacing.minTouchTarget)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTap()
            }
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(spacing.xs))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
            )
        }
    }
}
