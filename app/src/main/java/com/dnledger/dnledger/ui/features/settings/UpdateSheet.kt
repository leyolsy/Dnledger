package com.dnledger.dnledger.ui.features.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.service.AppUpdateDownloader
import com.dnledger.dnledger.data.service.AppUpdateInfo
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.components.CenterGrabber
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.spacing
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheetHost(
    currentVersion: String,
    updateInfo: AppUpdateInfo,
    downloadState: UpdateDownloadState,
    needsInstallPermission: Boolean,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: (File) -> Unit,
    onGrantInstallPermission: () -> Unit,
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
            downloadState = downloadState,
            needsInstallPermission = needsInstallPermission,
            onDownload = onDownload,
            onCancelDownload = onCancelDownload,
            onInstall = onInstall,
            onGrantInstallPermission = onGrantInstallPermission,
            onOpenRelease = { onOpenRelease(updateInfo.releaseUrl) },
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun UpdateSheetContent(
    currentVersion: String,
    updateInfo: AppUpdateInfo,
    downloadState: UpdateDownloadState,
    needsInstallPermission: Boolean,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: (File) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onOpenRelease: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val comparisonShape = RoundedCornerShape(spacing.radiusMd)
    val isDownloading = downloadState is UpdateDownloadState.Downloading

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
        val metaParts = buildList {
            updateInfo.publishedAt?.takeIf { it.isNotBlank() }?.let(::add)
            updateInfo.apkSizeBytes?.takeIf { it > 0L }?.let { add(AppUpdateDownloader.formatBytes(it)) }
        }
        if (metaParts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(spacing.xxs))
            Text(
                text = metaParts.joinToString(" · "),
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

        AnimatedContent(
            targetState = downloadState,
            transitionSpec = {
                (fadeIn(tween(220, easing = EaseOutCubic)) +
                    scaleIn(initialScale = 0.98f, animationSpec = tween(220, easing = EaseOutCubic))) togetherWith
                    fadeOut(tween(140))
            },
            contentKey = { state -> state::class },
            label = "updateDownloadAction",
        ) { currentDownload ->
            when (currentDownload) {
                UpdateDownloadState.Idle -> {
                    AppButton(
                        label = stringResource(R.string.settings_update_download_apk),
                        onPressed = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDownload()
                        },
                        icon = AppIcons.Download,
                    )
                }

                is UpdateDownloadState.Downloading -> {
                    DownloadingCard(
                        state = currentDownload,
                        onCancel = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCancelDownload()
                        },
                    )
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    ReadyToInstallSection(
                        needsPermission = needsInstallPermission,
                        onInstall = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onInstall(currentDownload.apkFile)
                        },
                        onGrantPermission = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onGrantInstallPermission()
                        },
                    )
                }

                is UpdateDownloadState.Failed -> {
                    FailedDownloadSection(
                        state = currentDownload,
                        onRetry = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDownload()
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(
                        if (isDownloading) R.string.settings_update_hide else R.string.settings_update_not_now,
                    ),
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

@Composable
private fun DownloadingCard(
    state: UpdateDownloadState.Downloading,
    onCancel: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val reduceMotion = rememberReduceMotion()
    val cardShape = RoundedCornerShape(spacing.radiusMd)

    val rawFraction = state.fraction
    val animatedProgress by animateFloatAsState(
        targetValue = rawFraction ?: 0f,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = EaseOutCubic),
        label = "apkDownloadProgress",
    )

    val downloadedText = AppUpdateDownloader.formatBytes(state.downloadedBytes)
    val bytesSummary = if (state.totalBytes > 0L) {
        "$downloadedText / ${AppUpdateDownloader.formatBytes(state.totalBytes)}"
    } else {
        downloadedText
    }
    val speedText = if (state.speedBytesPerSec > 0L) {
        stringResource(
            R.string.settings_update_speed,
            AppUpdateDownloader.formatBytes(state.speedBytesPerSec),
        )
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colorScheme.primaryContainer.copy(alpha = 0.55f))
            .border(1.dp, colorScheme.primary.copy(alpha = 0.2f), cardShape)
            .padding(spacing.md)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(colorScheme.primary.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.width(spacing.sm))
                Text(
                    text = stringResource(R.string.settings_update_downloading),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
            state.percent?.let { pct ->
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (rawFraction != null) {
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = colorScheme.primary,
                trackColor = colorScheme.surface.copy(alpha = 0.85f),
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = colorScheme.primary,
                trackColor = colorScheme.surface.copy(alpha = 0.85f),
                strokeCap = StrokeCap.Round,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = listOfNotNull(bytesSummary, speedText).joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colorScheme.onSurfaceVariant,
                    fontFeatureSettings = "tnum",
                ),
            )
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun ReadyToInstallSection(
    needsPermission: Boolean,
    onInstall: () -> Unit,
    onGrantPermission: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(spacing.radiusMd)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colorScheme.tertiaryContainer.copy(alpha = 0.7f))
                .border(1.dp, colorScheme.tertiary.copy(alpha = 0.25f), cardShape)
                .padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(colorScheme.tertiary.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.CircleCheck,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colorScheme.tertiary,
                )
            }
            Spacer(modifier = Modifier.width(spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (needsPermission) {
                            R.string.settings_update_allow_install_title
                        } else {
                            R.string.settings_update_ready_title
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                if (needsPermission) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_update_allow_install_body),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.sm))

        if (needsPermission) {
            AppButton(
                label = stringResource(R.string.settings_update_allow_install_button),
                onPressed = onGrantPermission,
                icon = AppIcons.ShieldCheck,
            )
        } else {
            AppButton(
                label = stringResource(R.string.settings_update_install_now),
                onPressed = onInstall,
                icon = AppIcons.Check,
            )
        }
    }
}

@Composable
private fun FailedDownloadSection(
    state: UpdateDownloadState.Failed,
    onRetry: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(spacing.radiusMd)
    val messageRes = when {
        state.isChecksumError -> R.string.settings_update_download_failed_checksum
        state.isNetworkError -> R.string.settings_update_download_failed_network
        else -> R.string.settings_update_download_failed_generic
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colorScheme.errorContainer.copy(alpha = 0.7f))
                .border(1.dp, colorScheme.error.copy(alpha = 0.25f), cardShape)
                .padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = AppIcons.CircleAlert,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colorScheme.error,
            )
            Spacer(modifier = Modifier.width(spacing.sm))
            Text(
                text = stringResource(messageRes),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colorScheme.onErrorContainer,
                ),
            )
        }
        Spacer(modifier = Modifier.height(spacing.sm))
        OutlinedButton(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(spacing.radiusMd),
        ) {
            Icon(
                imageVector = AppIcons.RefreshCw,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(spacing.sm))
            Text(text = stringResource(R.string.settings_update_retry_download))
        }
    }
}

@Preview
@Composable
private fun UpdateSheetPreview() {
    DNledgerTheme {
        UpdateSheetContent(
            currentVersion = "1.3.13",
            updateInfo = AppUpdateInfo(
                latestVersion = "1.3.14",
                releaseUrl = "https://github.com/leyolsy/Dnledger/releases/tag/v1.3.14",
                apkDownloadUrl = "https://github.com/leyolsy/Dnledger/releases/download/v1.3.14/DNledger-v1.3.14-release.apk",
                apkSizeBytes = 9_528_174L,
                releaseNotes = "- Redesigned Personal IOUs tab\n- Faster in-app update download & install",
                publishedAt = "2026-12-21",
            ),
            downloadState = UpdateDownloadState.Downloading(
                downloadedBytes = 5_600_000L,
                totalBytes = 9_528_174L,
                speedBytesPerSec = 3_400_000L,
            ),
            needsInstallPermission = false,
            onDownload = {},
            onCancelDownload = {},
            onInstall = {},
            onGrantInstallPermission = {},
            onOpenRelease = {},
            onDismiss = {},
        )
    }
}
