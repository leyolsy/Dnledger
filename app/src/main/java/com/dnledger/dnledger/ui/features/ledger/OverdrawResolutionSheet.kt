package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun OverdrawResolutionContent(
    student: Student,
    availablePaise: Int,
    attemptedPaise: Int?,
    onDismiss: () -> Unit,
    onGiveRemaining: () -> Unit,
    onAdjustBalance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val haptics = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(spacing.radiusSm))
                    .background(colorScheme.errorContainer)
                    .padding(spacing.sm),
            ) {
                Icon(
                    imageVector = AppIcons.CircleAlert,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = colorScheme.onErrorContainer,
                )
            }
            Spacer(modifier = Modifier.width(spacing.md))
            Text(
                text = "Only ${AppCurrency.formatPaiseUnsigned(availablePaise)} recorded",
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Spacer(modifier = Modifier.height(spacing.md))

        val explanation = if (availablePaise == 0) {
            "${student.name} has ${AppCurrency.formatPaiseUnsigned(availablePaise)} in custody, so nothing can be returned yet. Fix the balance if money was missed, or log Received first."
        } else {
            "${student.name} only has ${AppCurrency.formatPaiseUnsigned(availablePaise)} in custody. Normal return cannot exceed the recorded balance."
        }
        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyLarge,
        )

        Spacer(modifier = Modifier.height(spacing.lg))

        if (availablePaise > 0) {
            AppButton(
                label = "Give ${AppCurrency.formatPaiseUnsigned(availablePaise)}",
                onPressed = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDismiss()
                    onGiveRemaining()
                },
            )
            Spacer(modifier = Modifier.height(spacing.sm))
        }

        OutlinedButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDismiss()
                onAdjustBalance()
            },
        ) {
            val fixLabel = if (attemptedPaise == null || attemptedPaise <= 0) {
                "Fix balance"
            } else {
                "Fix balance for ${AppCurrency.formatPaiseUnsigned(attemptedPaise)}"
            }
            Text(
                text = fixLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}
