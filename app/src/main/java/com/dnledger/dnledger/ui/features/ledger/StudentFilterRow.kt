package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.ui.theme.spacing

@Composable
internal fun StudentFilterRow(
    currentFilter: StudentFilter,
    totalCount: Int,
    withBalanceCount: Int,
    settledCount: Int,
    overdrawnCount: Int,
    onFilterChange: (StudentFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val haptics = LocalHapticFeedback.current

    fun select(filter: StudentFilter) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onFilterChange(filter)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = spacing.md),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorialFilterPill(
            label = stringResource(
                R.string.students_filter_count,
                stringResource(R.string.students_filter_all),
                totalCount,
            ),
            isSelected = currentFilter == StudentFilter.ALL,
            isError = false,
            onClick = { select(StudentFilter.ALL) },
        )
        EditorialFilterPill(
            label = stringResource(
                R.string.students_filter_count,
                stringResource(R.string.students_filter_with_balance),
                withBalanceCount,
            ),
            isSelected = currentFilter == StudentFilter.WITH_BALANCE,
            isError = false,
            onClick = { select(StudentFilter.WITH_BALANCE) },
        )
        EditorialFilterPill(
            label = stringResource(
                R.string.students_filter_count,
                stringResource(R.string.students_filter_settled),
                settledCount,
            ),
            isSelected = currentFilter == StudentFilter.SETTLED,
            isError = false,
            onClick = { select(StudentFilter.SETTLED) },
        )
        if (overdrawnCount > 0) {
            EditorialFilterPill(
                label = stringResource(
                    R.string.students_filter_count,
                    stringResource(R.string.students_filter_overdrawn),
                    overdrawnCount,
                ),
                isSelected = currentFilter == StudentFilter.OVERDRAWN,
                isError = true,
                onClick = { select(StudentFilter.OVERDRAWN) },
            )
        }
    }
}

@Composable
private fun EditorialFilterPill(
    label: String,
    isSelected: Boolean,
    isError: Boolean,
    onClick: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(spacing.radiusFull)

    val containerColor: Color
    val contentColor: Color
    val borderColor: Color

    when {
        isError && isSelected -> {
            containerColor = colorScheme.errorContainer
            contentColor = colorScheme.onErrorContainer
            borderColor = colorScheme.error.copy(alpha = 0.45f)
        }
        isError -> {
            containerColor = colorScheme.surface
            contentColor = colorScheme.error
            borderColor = colorScheme.error.copy(alpha = 0.25f)
        }
        isSelected -> {
            containerColor = colorScheme.primary
            contentColor = colorScheme.onPrimary
            borderColor = colorScheme.primary
        }
        else -> {
            containerColor = colorScheme.surface
            contentColor = colorScheme.onSurfaceVariant
            borderColor = colorScheme.outlineVariant
        }
    }

    Surface(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .clickable(onClick = onClick),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isError) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colorScheme.error),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = contentColor,
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}
