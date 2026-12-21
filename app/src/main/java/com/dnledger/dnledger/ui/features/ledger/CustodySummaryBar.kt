package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.AmountTextStyles
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun CustodySummaryBar(
    student: Student,
    balance: PaiseBalance,
    custodyTotal: PaiseBalance,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val isNegative = balance.isNegative
    val balanceColor = when {
        balance.isZero -> colorScheme.onSurfaceVariant
        isNegative -> colorScheme.error
        else -> colorScheme.tertiary
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(spacing.md)) {
            Row {
                StatTile(
                    label = "Held for ${student.name}",
                    amountPaise = balance.paise,
                    color = balanceColor,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                StatTile(
                    label = "Total in custody",
                    amountPaise = custodyTotal.paise,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }

            if (isNegative) {
                Spacer(modifier = Modifier.height(spacing.sm))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.TriangleAlert,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = colorScheme.error,
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = "Returned more than received — check data",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
        }
        HorizontalDivider(color = colorScheme.outlineVariant)
    }
}

@Composable
private fun StatTile(
    label: String,
    amountPaise: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(spacing.radiusMd))
            .background(color.copy(alpha = 0.08f))
            .padding(spacing.md),
    ) {
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                color = colorScheme.onSurfaceVariant,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        ScaleDownText(
            text = AppCurrency.formatPaise(amountPaise),
            style = AmountTextStyles.small.copy(
                color = color,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

@Composable
private fun ScaleDownText(
    text: String,
    style: TextStyle,
) {
    var scale by remember(text) { mutableFloatStateOf(1.0f) }

    Text(
        text = text,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0.5f)
        },
        maxLines = 1,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && result.size.width > 0) {
                val needed = result.size.width.toFloat() / result.layoutInput.constraints.maxWidth.toFloat()
                if (scale > needed && needed > 0f) {
                    scale = needed
                }
            }
        },
        style = style,
    )
}
