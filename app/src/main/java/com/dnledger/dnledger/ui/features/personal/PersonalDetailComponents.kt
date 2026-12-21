package com.dnledger.dnledger.ui.features.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.components.AmountInput
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.theme.spacing

@Composable
internal fun StatusChip(
    text: String,
    color: Color,
) {
    val spacing = MaterialTheme.spacing
    Box(
        modifier = Modifier
            .background(
                color = color.copy(alpha = 0.12f),
                shape = RoundedCornerShape(spacing.radiusSm),
            )
            .padding(horizontal = spacing.xs, vertical = 2.dp),
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

@Composable
internal fun BalanceHero(
    remainingPaise: Int,
    originalPaise: Int,
    repaidPaise: Int,
    progress: Float,
    accentColor: Color,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(spacing.radiusMd)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.4f), shape)
            .border(1.dp, colorScheme.outlineVariant, shape)
            .padding(spacing.md),
    ) {
        Text(
            text = stringResource(R.string.personal_remaining_label),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelSmall.copy(
                color = colorScheme.onSurfaceVariant,
                letterSpacing = 1.1.sp,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        BasicText(
            text = AppCurrency.formatPaiseUnsigned(remainingPaise),
            maxLines = 1,
            style = MaterialTheme.typography.displayLarge.copy(
                color = colorScheme.onSurface,
                fontFeatureSettings = "tnum",
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = 20.sp,
                maxFontSize = MaterialTheme.typography.displayLarge.fontSize,
                stepSize = 1.sp,
            ),
        )
        Spacer(modifier = Modifier.height(spacing.sm))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(spacing.xs)),
            color = accentColor,
            trackColor = colorScheme.outlineVariant,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(
                    R.string.personal_original_amount,
                    AppCurrency.formatPaiseUnsigned(originalPaise),
                ),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colorScheme.onSurfaceVariant,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(modifier = Modifier.width(spacing.sm))
            Text(
                text = stringResource(
                    R.string.personal_repaid_amount,
                    AppCurrency.formatPaiseUnsigned(repaidPaise),
                ),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colorScheme.onSurfaceVariant,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

@Composable
internal fun RepaymentForm(
    repayAmount: TextFieldValue,
    repayNote: TextFieldValue,
    repayError: String?,
    isLoading: Boolean,
    accentColor: Color,
    onAmountChange: (TextFieldValue) -> Unit,
    onNoteChange: (TextFieldValue) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.personal_record_repayment),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        )
        Spacer(modifier = Modifier.height(spacing.sm))
        AmountInput(
            value = repayAmount,
            onValueChange = onAmountChange,
            errorText = repayError,
        )
        Spacer(modifier = Modifier.height(spacing.sm))
        TextField(
            value = repayNote,
            onValueChange = onNoteChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(text = stringResource(R.string.tx_note_label_optional)) },
        )
        Spacer(modifier = Modifier.height(spacing.md))
        Row {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
            Spacer(modifier = Modifier.width(spacing.sm))
            Box(modifier = Modifier.weight(1f)) {
                AppButton(
                    label = stringResource(R.string.action_save),
                    onPressed = if (isLoading) null else onSave,
                    isLoading = isLoading,
                    backgroundColor = accentColor,
                )
            }
        }
    }
}
