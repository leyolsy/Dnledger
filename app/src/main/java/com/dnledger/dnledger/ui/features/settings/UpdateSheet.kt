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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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
import com.dnledger.dnledger.ui.components.CenterGrabber
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.io.File
import java.util.Locale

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

private data class ParsedReleaseNote(
    val text: String,
    val isBullet: Boolean,
)

private fun parseReleaseNotes(raw: String): List<ParsedReleaseNote> {
    val lines = raw.lineSequence()
        .map { it.trim() }
        .filter { line ->
            line.isNotEmpty() &&
                !line.startsWith("---") &&
                !line.startsWith("***") &&
                !line.contains("SHA-256", ignoreCase = true) &&
                !SHA256_LINE_REGEX.containsMatchIn(line)
        }
    val out = mutableListOf<ParsedReleaseNote>()
    for (line in lines) {
        val clean = line
            .replace(Regex("^#+\\s*"), "")
            .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
            .trim()
        if (clean.isEmpty()) continue
        when {
            clean.startsWith("- ") || clean.startsWith("* ") || clean.startsWith("• ") -> {
                val bulletText = clean.drop(2).trim()
                if (bulletText.isNotEmpty()) {
                    out += ParsedReleaseNote(bulletText, isBullet = true)
                }
            }

            else -> {
                out += ParsedReleaseNote(clean, isBullet = false)
            }
        }
    }
    return out
}

private val SHA256_LINE_REGEX = Regex("[0-9a-fA-F]{64}")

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
    val palette = rememberSettingsPalette()
    val haptics = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val isDownloading = downloadState is UpdateDownloadState.Downloading
    val isReady = downloadState is UpdateDownloadState.ReadyToInstall
    val isFailed = downloadState is UpdateDownloadState.Failed
    val hasDirectApk = !updateInfo.apkDownloadUrl.isNullOrBlank()

    val (headerIcon, headerBg, headerTint, titleRes) = when {
        isReady -> HeaderStyle(
            AppIcons.CircleCheck,
            palette.greenSoft,
            palette.green,
            R.string.settings_update_sheet_title_ready,
        )

        isFailed -> HeaderStyle(
            AppIcons.CircleAlert,
            if (downloadState.isChecksumError) palette.dangerSoft else palette.amberSoft,
            if (downloadState.isChecksumError) palette.danger else palette.amber,
            R.string.settings_update_sheet_title_failed,
        )

        isDownloading -> HeaderStyle(
            AppIcons.Download,
            palette.greenSoft,
            palette.green,
            R.string.settings_update_sheet_title_downloading,
        )

        else -> HeaderStyle(
            AppIcons.Download,
            palette.greenSoft,
            palette.green,
            R.string.settings_update_sheet_title,
        )
    }

    val metaParts = buildList {
        updateInfo.publishedAt?.takeIf { it.isNotBlank() }?.let(::add)
        updateInfo.apkSizeBytes?.takeIf { it > 0L }?.let { add(AppUpdateDownloader.formatBytes(it)) }
    }
    val parsedNotes = remember(updateInfo.releaseNotes) {
        updateInfo.releaseNotes?.let(::parseReleaseNotes).orEmpty()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 12.dp),
    ) {
        CenterGrabber()
        Spacer(modifier = Modifier.height(14.dp))

        // Header with semantic tone tile
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(headerBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = headerIcon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = headerTint,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(titleRes),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.36).sp,
                        color = palette.ink,
                    ),
                )
                if (metaParts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 12.sp,
                            color = palette.muted,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Version transition card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.line),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_update_current_label).uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                            color = palette.muted,
                        ),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "v$currentVersion",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.muted,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.ArrowLeft,
                        contentDescription = null,
                        modifier = Modifier
                            .size(14.dp)
                            .rotate(180f),
                        tint = palette.green,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = stringResource(R.string.settings_update_latest_label).uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            color = palette.green,
                        ),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "v${updateInfo.latestVersion}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.green,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        // Release notes card
        if (parsedNotes.isNotEmpty() || !updateInfo.apkSha256.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.settings_update_notes_heading).uppercase(Locale.ROOT),
                modifier = Modifier
                    .padding(start = 2.dp, bottom = 8.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.66.sp,
                    color = palette.muted,
                ),
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.line),
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    parsedNotes.forEachIndexed { index, note ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(7.dp))
                        }
                        if (note.isBullet) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(palette.green),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = note.text,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = HankenGrotesk,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        color = palette.ink,
                                    ),
                                )
                            }
                        } else {
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = HankenGrotesk,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.ink,
                                ),
                            )
                        }
                    }

                    if (!updateInfo.apkSha256.isNullOrBlank()) {
                        if (parsedNotes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(thickness = 1.dp, color = palette.line)
                            Spacer(modifier = Modifier.height(9.dp))
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.ShieldCheck,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = palette.green,
                            )
                            Text(
                                text = stringResource(
                                    if (isReady) {
                                        R.string.settings_update_checksum_verified
                                    } else {
                                        R.string.settings_update_checksum_included
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HankenGrotesk,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.muted,
                                ),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Action / download progress area
        AnimatedContent(
            targetState = downloadState,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    (fadeIn(tween(200, easing = EaseOutCubic)) +
                        scaleIn(initialScale = 0.98f, animationSpec = tween(200, easing = EaseOutCubic))) togetherWith
                        fadeOut(tween(120))
                }
            },
            contentKey = { state -> state::class },
            label = "updateSheetAction",
        ) { currentDownload ->
            when (currentDownload) {
                UpdateDownloadState.Idle -> {
                    val label = when {
                        !hasDirectApk -> stringResource(R.string.settings_update_open_github_download)
                        updateInfo.apkSizeBytes != null && updateInfo.apkSizeBytes > 0L -> stringResource(
                            R.string.settings_update_download_apk_size,
                            AppUpdateDownloader.formatBytes(updateInfo.apkSizeBytes),
                        )
                        else -> stringResource(R.string.settings_update_download_apk)
                    }
                    SheetPrimaryButton(
                        label = label,
                        icon = if (hasDirectApk) AppIcons.Download else AppIcons.ExternalLink,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDownload()
                        },
                    )
                }

                is UpdateDownloadState.Downloading -> {
                    SheetDownloadingCard(
                        state = currentDownload,
                        onCancel = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCancelDownload()
                        },
                    )
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    SheetReadyCard(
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
                    SheetFailedCard(
                        state = currentDownload,
                        onRetry = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDownload()
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Footer actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onDismiss)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        if (isDownloading) R.string.settings_update_hide else R.string.settings_update_not_now,
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.muted,
                    ),
                )
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onOpenRelease)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_update_view_release),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.green,
                    ),
                )
                Icon(
                    imageVector = AppIcons.ExternalLink,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = palette.green,
                )
            }
        }
    }
}

private data class HeaderStyle(
    val icon: ImageVector,
    val bg: Color,
    val tint: Color,
    val titleRes: Int,
)

@Composable
private fun SheetPrimaryButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.green,
            contentColor = palette.onGreen,
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun SheetDownloadingCard(
    state: UpdateDownloadState.Downloading,
    onCancel: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    val reduceMotion = rememberReduceMotion()
    val rawFraction = state.fraction
    val animatedProgress by animateFloatAsState(
        targetValue = rawFraction ?: 0f,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = EaseOutCubic),
        label = "sheetDownloadProgress",
    )

    val downloadedText = AppUpdateDownloader.formatBytes(state.downloadedBytes)
    val bytesText = if (state.totalBytes > 0L) {
        stringResource(
            R.string.settings_update_bytes_of,
            downloadedText,
            AppUpdateDownloader.formatBytes(state.totalBytes),
        )
    } else {
        downloadedText
    }
    val speedText = if (state.speedBytesPerSec > 0L && !state.isVerifying) {
        stringResource(
            R.string.settings_update_speed,
            AppUpdateDownloader.formatBytes(state.speedBytesPerSec),
        )
    } else {
        null
    }
    val etaText = if (!state.isVerifying) {
        state.etaSeconds?.let { sec ->
            if (sec >= 60L) {
                stringResource(R.string.settings_update_eta_min, ((sec + 59L) / 60L).toInt())
            } else {
                stringResource(R.string.settings_update_eta_sec, sec.toInt())
            }
        }
    } else {
        null
    }

    val footerMeta = if (state.isVerifying) {
        stringResource(R.string.settings_update_verifying)
    } else {
        listOfNotNull(bytesText, speedText, etaText).joinToString(" · ")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(16.dp),
        color = palette.greenSoft.copy(alpha = if (palette.isDark) 0.55f else 0.72f),
        border = BorderStroke(1.dp, palette.green.copy(alpha = 0.25f)),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        if (state.isVerifying) {
                            R.string.settings_update_verifying
                        } else {
                            R.string.settings_update_downloading
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                    ),
                )
                state.percent?.let { pct ->
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.green,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (rawFraction != null && !state.isVerifying) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = palette.green,
                    trackColor = palette.surface.copy(alpha = if (palette.isDark) 0.7f else 0.9f),
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {},
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = palette.green,
                    trackColor = palette.surface.copy(alpha = if (palette.isDark) 0.7f else 0.9f),
                    strokeCap = StrokeCap.Round,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = footerMeta,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 12.sp,
                        color = palette.muted,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.surface.copy(alpha = if (palette.isDark) 0.65f else 0.9f))
                        .clickable(role = Role.Button, onClick = onCancel)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetReadyCard(
    needsPermission: Boolean,
    onInstall: () -> Unit,
    onGrantPermission: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    val container = if (needsPermission) palette.amberSoft else palette.greenSoft
    val accent = if (needsPermission) palette.amber else palette.green
    val icon = if (needsPermission) AppIcons.ShieldCheck else AppIcons.CircleCheck

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = container.copy(alpha = if (palette.isDark) 0.65f else 0.85f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp),
                    tint = accent,
                )
                Spacer(modifier = Modifier.width(10.dp))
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
                            fontFamily = HankenGrotesk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                        ),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            if (needsPermission) {
                                R.string.settings_update_allow_install_body
                            } else {
                                R.string.settings_update_ready_body
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = palette.muted,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (needsPermission) {
            SheetPrimaryButton(
                label = stringResource(R.string.settings_update_allow_install_button),
                icon = AppIcons.ShieldCheck,
                onClick = onGrantPermission,
            )
        } else {
            SheetPrimaryButton(
                label = stringResource(R.string.settings_update_install_now),
                icon = AppIcons.Check,
                onClick = onInstall,
            )
        }
    }
}

@Composable
private fun SheetFailedCard(
    state: UpdateDownloadState.Failed,
    onRetry: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    val container = if (state.isChecksumError) palette.dangerSoft else palette.amberSoft
    val accent = if (state.isChecksumError) palette.danger else palette.amber
    val messageRes = when {
        state.isChecksumError -> R.string.settings_update_download_failed_checksum
        state.isNetworkError -> R.string.settings_update_download_failed_network
        else -> R.string.settings_update_download_failed_generic
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = container.copy(alpha = if (palette.isDark) 0.7f else 0.9f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = AppIcons.CircleAlert,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = accent,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(messageRes),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = palette.ink,
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        SheetPrimaryButton(
            label = stringResource(R.string.settings_update_retry_download),
            icon = AppIcons.RefreshCw,
            onClick = onRetry,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UpdateSheetPreview() {
    DNledgerTheme {
        UpdateSheetContent(
            currentVersion = "1.3.17",
            updateInfo = AppUpdateInfo(
                latestVersion = "1.3.18",
                releaseUrl = "https://github.com/leyolsy/Dnledger/releases/tag/v1.3.18",
                apkDownloadUrl = "https://github.com/leyolsy/Dnledger/releases/download/v1.3.18/DNledger-v1.3.18-release.apk",
                apkSizeBytes = 9_611_018L,
                apkSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                releaseNotes = "- Redesigned Settings tab with backup status card\n- Cleaner update download progress and release notes",
                publishedAt = "2026-12-21",
            ),
            downloadState = UpdateDownloadState.Downloading(
                downloadedBytes = 5_800_000L,
                totalBytes = 9_611_018L,
                speedBytesPerSec = 3_200_000L,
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
