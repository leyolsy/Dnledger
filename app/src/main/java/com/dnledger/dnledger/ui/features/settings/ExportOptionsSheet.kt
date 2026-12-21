package com.dnledger.dnledger.ui.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.ui.components.CenterGrabber
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk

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
    val palette = rememberSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = palette.surface,
        scrimColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.35f),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        ExportOptionsContent(onSelectFormat = onSelectFormat)
    }
}

@Composable
fun ExportOptionsContent(
    onSelectFormat: (ExportFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberSettingsPalette()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 20.dp),
    ) {
        CenterGrabber()
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.settings_export_sheet_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = HankenGrotesk,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.4).sp,
                color = palette.ink,
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_export_sheet_subtitle),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = HankenGrotesk,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.muted,
            ),
        )
        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.line),
            tonalElevation = 0.dp,
        ) {
            Column {
                ExportOptionRow(
                    icon = AppIcons.FileJson,
                    label = stringResource(R.string.settings_export_json_title),
                    subtitle = stringResource(R.string.settings_export_json_subtitle),
                    badge = stringResource(R.string.settings_export_recommended),
                    isPrimary = true,
                    onTap = { onSelectFormat(ExportFormat.JSON) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 68.dp),
                    thickness = 1.dp,
                    color = palette.line,
                )
                ExportOptionRow(
                    icon = AppIcons.FileText,
                    label = stringResource(R.string.settings_export_csv_title),
                    subtitle = stringResource(R.string.settings_export_csv_subtitle),
                    badge = null,
                    isPrimary = false,
                    onTap = { onSelectFormat(ExportFormat.CSV) },
                )
            }
        }
    }
}

@Composable
private fun ExportOptionRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    badge: String?,
    isPrimary: Boolean,
    onTap: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    val tileBg = if (isPrimary) palette.greenSoft else palette.neutralSoft
    val tileTint = if (isPrimary) palette.green else palette.ink

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(role = Role.Button, onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tileBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = tileTint,
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink,
                    ),
                )
                if (badge != null) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.green,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.greenSoft)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 12.sp,
                    color = palette.muted,
                ),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = palette.chevron,
        )
    }
}
