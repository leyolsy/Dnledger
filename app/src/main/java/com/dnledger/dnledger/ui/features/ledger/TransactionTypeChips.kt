package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionTypeChipsRow(
    selectedType: TransactionType,
    onTypeChanged: (TransactionType) -> Unit,
) {
    val spacing = MaterialTheme.spacing

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "What happened?",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            FilterChip(
                selected = selectedType == TransactionType.RECEIVED,
                onClick = { onTypeChanged(TransactionType.RECEIVED) },
                label = { Text("Parent paid") },
            )
            FilterChip(
                selected = selectedType == TransactionType.GIVEN,
                onClick = { onTypeChanged(TransactionType.GIVEN) },
                label = { Text("Returned") },
            )
            FilterChip(
                selected = selectedType == TransactionType.RETURNED_TO_TEACHER,
                onClick = { onTypeChanged(TransactionType.RETURNED_TO_TEACHER) },
                label = { Text("Student returned") },
            )
            FilterChip(
                selected = selectedType == TransactionType.ADJUSTMENT,
                onClick = { onTypeChanged(TransactionType.ADJUSTMENT) },
                label = { Text("Fix balance") },
            )
        }
    }
}

@Composable
fun AdjustmentSignToggle(
    isPositive: Boolean,
    onSignChanged: (Boolean) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(spacing.radiusSm)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.4f))
            .border(width = 1.dp, color = colorScheme.outlineVariant, shape = shape)
            .padding(spacing.sm),
    ) {
        Text(
            text = "Adjustment Effect",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Row {
            FilterChip(
                selected = isPositive,
                onClick = { onSignChanged(true) },
                label = { Text("Add to balance") },
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    Icon(
                        imageVector = AppIcons.Plus,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
            Spacer(modifier = Modifier.width(spacing.xs))
            FilterChip(
                selected = !isPositive,
                onClick = { onSignChanged(false) },
                label = { Text("Reduce balance") },
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    Icon(
                        imageVector = AppIcons.Minus,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
    }
}
