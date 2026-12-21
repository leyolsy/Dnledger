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
import androidx.compose.foundation.selection.selectableGroup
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
import com.dnledger.dnledger.ui.theme.HankenGrotesk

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
    val haptics = LocalHapticFeedback.current

    fun select(filter: StudentFilter) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onFilterChange(filter)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudentFilterPill(
            label = stringResource(
                R.string.students_filter_count,
                stringResource(R.string.students_filter_all),
                totalCount,
            ),
            isSelected = currentFilter == StudentFilter.ALL,
            isWarning = false,
            onClick = { select(StudentFilter.ALL) },
        )
        StudentFilterPill(
            label = stringResource(
                R.string.students_filter_count,
                stringResource(R.string.students_filter_with_balance),
                withBalanceCount,
            ),
            isSelected = currentFilter == StudentFilter.WITH_BALANCE,
            isWarning = false,
            onClick = { select(StudentFilter.WITH_BALANCE) },
        )
        StudentFilterPill(
            label = stringResource(
                R.string.students_filter_count,
                stringResource(R.string.students_filter_settled),
                settledCount,
            ),
            isSelected = currentFilter == StudentFilter.SETTLED,
            isWarning = false,
            onClick = { select(StudentFilter.SETTLED) },
        )
        if (overdrawnCount > 0) {
            StudentFilterPill(
                label = stringResource(
                    R.string.students_filter_count,
                    stringResource(R.string.students_filter_overdrawn),
                    overdrawnCount,
                ),
                isSelected = currentFilter == StudentFilter.OVERDRAWN,
                isWarning = true,
                onClick = { select(StudentFilter.OVERDRAWN) },
            )
        }
    }
}

@Composable
private fun StudentFilterPill(
    label: String,
    isSelected: Boolean,
    isWarning: Boolean,
    onClick: () -> Unit,
) {
    val palette = rememberLedgerPalette()
    val shape = RoundedCornerShape(99.dp)

    val containerColor: Color
    val contentColor: Color
    val borderColor: Color

    when {
        isWarning && isSelected -> {
            containerColor = palette.amber
            contentColor = Color.White
            borderColor = palette.amber
        }
        isWarning -> {
            containerColor = palette.amberSoft
            contentColor = palette.amber
            borderColor = palette.amber.copy(alpha = 0.25f)
        }
        isSelected -> {
            containerColor = palette.ink
            contentColor = palette.onInk
            borderColor = palette.ink
        }
        else -> {
            containerColor = palette.surface
            contentColor = palette.muted
            borderColor = palette.line
        }
    }

    Surface(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .semantics {
                role = Role.RadioButton
                selected = isSelected
            }
            .clickable(onClick = onClick),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isWarning) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else palette.amber),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}
