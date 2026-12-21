package com.dnledger.dnledger.ui.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.service.AppUpdateInfo
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.components.CenterGrabber
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheetHost(
    currentVersion: String,
    updateInfo: AppUpdateInfo,
    onDownload: (String) -> Unit,
    onOpenRelease: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        UpdateSheetContent(
            currentVersion = currentVersion,
            updateInfo = updateInfo,
            onDownload = {
                onDownload(updateInfo.apkDownloadUrl ?: updateInfo.releaseUrl)
            },
            onOpenRelease = { onOpenRelease(updateInfo.releaseUrl) },
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun UpdateSheetContent(
    currentVersion: String,
    updateInfo: AppUpdateInfo,
    onDownload: () -> Unit,
    onOpenRelease: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val comparisonShape = RoundedCornerShape(spacing.radiusMd)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.md)
            .padding(bottom = spacing.lg),
    ) {
        Spacer(modifier = Modifier.height(spacing.xs))
        CenterGrabber()
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = stringResource(R.string.settings_update_sheet_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge.copy(
                color = colorScheme.onSurface,
            ),
        )
        if (!updateInfo.publishedAt.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(spacing.xxs))
            Text(
                text = updateInfo.publishedAt,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colorScheme.onSurfaceVariant,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Spacer(modifier = Modifier.height(spacing.md))

        // Side-by-side peer comparison with intrinsic height divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(comparisonShape)
                .background(colorScheme.surfaceContainerLow)
                .border(1.dp, colorScheme.outlineVariant, comparisonShape)
                .padding(horizontal = spacing.md, vertical = spacing.md),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_update_current_label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colorScheme.onSurfaceVariant,
                        ),
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = "v$currentVersion",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colorScheme.onSurfaceVariant,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = spacing.md)
                        .fillMaxHeight(0.85f)
                        .width(1.dp)
                        .background(colorScheme.outlineVariant),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_update_latest_label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = "v${updateInfo.latestVersion}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        val notes = updateInfo.releaseNotes
        if (!notes.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(spacing.md))
            Text(
                text = stringResource(R.string.settings_update_notes_heading),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.labelMedium.copy(
                    color = colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                ),
            )
            Spacer(modifier = Modifier.height(spacing.xs))
            Text(
                text = notes,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colorScheme.onSurface,
                ),
            )
        }

        Spacer(modifier = Modifier.height(spacing.lg))
        AppButton(
            label = stringResource(R.string.settings_update_download_apk),
            onPressed = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDownload()
            },
            icon = AppIcons.Download,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_update_not_now),
                    color = colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onOpenRelease) {
                Icon(
                    imageVector = AppIcons.ExternalLink,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                Text(
                    text = stringResource(R.string.settings_update_view_release),
                    color = colorScheme.primary,
                )
            }
        }
    }
}

@Preview
@Composable
private fun UpdateSheetPreview() {
    DNledgerTheme {
        UpdateSheetContent(
            currentVersion = "1.3.12",
            updateInfo = AppUpdateInfo(
                latestVersion = "1.3.13",
                releaseUrl = "https://github.com/leyolsy/Dnledger/releases/tag/v1.3.13",
                apkDownloadUrl = "https://github.com/leyolsy/Dnledger/releases/download/v1.3.13/DNledger-v1.3.13-release.apk",
                releaseNotes = "- Redesigned Personal IOUs tab\n- Switched builds to arm64-v8a release APKs\n- Added in-app update checker in Settings",
                publishedAt = "2026-12-21",
            ),
            onDownload = {},
            onOpenRelease = {},
            onDismiss = {},
        )
    }
}
