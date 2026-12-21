package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun StudentActionBar(
    onReceived: () -> Unit,
    onReturned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .fillMaxWidth()
            .safeDrawingPadding()
            .padding(
                start = spacing.md,
                top = spacing.sm,
                end = spacing.md,
                bottom = spacing.md,
            ),
    ) {
        Row(modifier = Modifier.weight(1f)) {
            AppButton(
                label = "Returned",
                onPressed = onReturned,
                icon = AppIcons.ArrowUpRight,
                backgroundColor = colorScheme.errorContainer,
                foregroundColor = colorScheme.onErrorContainer,
            )
        }
        Spacer(modifier = Modifier.width(spacing.sm))
        Row(modifier = Modifier.weight(1f)) {
            AppButton(
                label = "Received",
                onPressed = onReceived,
                icon = AppIcons.ArrowDownLeft,
                backgroundColor = colorScheme.tertiary,
            )
        }
    }
}
