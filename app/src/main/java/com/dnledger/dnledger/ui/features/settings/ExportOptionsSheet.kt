package com.dnledger.dnledger.ui.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.ui.components.CenterGrabber
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing

enum class ExportFormat {
    CSV,
    JSON,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportOptionsSheetHost(
    onSelectFormat: (ExportFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        ExportOptionsContent(onSelectFormat = onSelectFormat)
    }
}

@Composable
fun ExportOptionsContent(
    onSelectFormat: (ExportFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(spacing.md),
    ) {
        Spacer(modifier = Modifier.height(spacing.xs))
        CenterGrabber()
        Text(
            text = "Export backup",
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = "Students, transactions, and personal ledger. Share or save the file somewhere safe.",
            style = MaterialTheme.typography.bodySmall.copy(color = colorScheme.onSurfaceVariant),
        )
        Spacer(modifier = Modifier.height(spacing.md))
        ExportOption(
            icon = AppIcons.FileText,
            label = "CSV file",
            subtitle = "Opens in Excel",
            onTap = { onSelectFormat(ExportFormat.CSV) },
        )
        Spacer(modifier = Modifier.height(spacing.sm))
        ExportOption(
            icon = AppIcons.FileJson,
            label = "JSON file",
            subtitle = "Lossless data backup",
            onTap = { onSelectFormat(ExportFormat.JSON) },
        )
        Spacer(modifier = Modifier.height(spacing.md))
    }
}

@Composable
private fun ExportOption(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onTap: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(spacing.radiusMd))
            .background(colorScheme.surfaceContainerLow)
            .clickable { onTap() }
            .padding(spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(spacing.radiusMd),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.width(spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(spacing.xxs))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = colorScheme.onSurfaceVariant),
                )
            }
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colorScheme.onSurfaceVariant,
            )
        }
    }
}
