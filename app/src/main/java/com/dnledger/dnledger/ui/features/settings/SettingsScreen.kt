package com.dnledger.dnledger.ui.features.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.R
import com.dnledger.dnledger.data.repository.BackupPreview
import com.dnledger.dnledger.data.service.AppUpdateDownloader
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.Newsreader
import com.dnledger.dnledger.ui.theme.spacing
import java.io.File
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    container: AppContainer,
    rootSnackbar: SnackbarHostState,
) {
    val state by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val confirm = rememberConfirmDialog()
    val haptics = LocalHapticFeedback.current

    var isExporting by rememberSaveable { mutableStateOf(false) }
    var isRestoring by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var canInstallPackages by remember {
        mutableStateOf(AppUpdateDownloader.canInstallPackages(context))
    }

    fun installDownloadedApk(apkFile: File) {
        if (!AppUpdateDownloader.canInstallPackages(context)) {
            canInstallPackages = false
            return
        }
        val launched = AppUpdateDownloader.launchPackageInstaller(context, apkFile)
        if (!launched) {
            scope.launch {
                rootSnackbar.showInstant(context.getString(R.string.settings_update_install_failed))
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val allowed = AppUpdateDownloader.canInstallPackages(context)
                canInstallPackages = allowed
                if (allowed && container.settingsViewModel.pendingInstallAfterPermission) {
                    container.settingsViewModel.pendingInstallAfterPermission = false
                    val ready = container.settingsViewModel.uiState.value.downloadState
                        as? UpdateDownloadState.ReadyToInstall
                    if (ready != null) {
                        installDownloadedApk(ready.apkFile)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun export(format: ExportFormat) {
        showExportSheet = false
        isExporting = true
        scope.launch {
            try {
                val ok = container.settingsViewModel.exportData(context, format)
                if (ok) {
                    rootSnackbar.showInstant(context.getString(R.string.settings_backup_shared))
                } else {
                    rootSnackbar.showInstant(context.getString(R.string.settings_backup_share_failed))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val result = rootSnackbar.showInstant(
                    message = context.getString(R.string.settings_backup_create_failed),
                    actionLabel = context.getString(R.string.action_retry),
                )
                if (result == SnackbarResult.ActionPerformed) {
                    showExportSheet = true
                }
            } finally {
                isExporting = false
            }
        }
    }

    suspend fun runRestore(uri: Uri) {
        val backup = try {
            val json = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().decodeToString()
                } ?: ""
            }
            container.settingsViewModel.parseBackup(json)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            rootSnackbar.showInstant(context.getString(R.string.settings_restore_read_failed))
            return
        }

        val confirmed = confirm.show(
            title = context.getString(R.string.settings_restore_title_confirm),
            message = restoreDialogMessage(backup),
            confirmLabel = context.getString(R.string.action_restore),
        )
        if (!confirmed) return

        isRestoring = true
        try {
            container.settingsViewModel.restoreBackup(backup)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            rootSnackbar.showInstant(context.getString(R.string.settings_restore_done))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            rootSnackbar.showInstant(context.getString(R.string.settings_restore_failed))
        } finally {
            isRestoring = false
        }
    }

    fun openExternalUrl(url: String) {
        val opened = openBrowserUrl(context, url)
        if (!opened) {
            scope.launch {
                rootSnackbar.showInstant(context.getString(R.string.settings_update_open_failed))
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch { runRestore(uri) }
        }
    }

    if (showExportSheet) {
        ExportOptionsSheetHost(
            onSelectFormat = { format -> export(format) },
            onDismiss = { showExportSheet = false },
        )
    }

    val availableUpdate = state.updateState as? UpdateCheckState.UpdateAvailable
    if (state.showUpdateSheet && availableUpdate != null) {
        UpdateSheetHost(
            currentVersion = state.versionName,
            updateInfo = availableUpdate.info,
            downloadState = state.downloadState,
            needsInstallPermission = !canInstallPackages,
            onDownload = {
                val info = availableUpdate.info
                if (info.apkDownloadUrl.isNullOrBlank()) {
                    container.settingsViewModel.dismissUpdateSheet()
                    openExternalUrl(info.releaseUrl)
                } else {
                    container.settingsViewModel.startUpdateDownload(
                        cacheDir = context.cacheDir,
                        onReady = { apkFile ->
                            if (AppUpdateDownloader.canInstallPackages(context)) {
                                canInstallPackages = true
                                installDownloadedApk(apkFile)
                            } else {
                                canInstallPackages = false
                            }
                        },
                    )
                }
            },
            onCancelDownload = { container.settingsViewModel.cancelUpdateDownload() },
            onInstall = { apkFile -> installDownloadedApk(apkFile) },
            onGrantInstallPermission = {
                container.settingsViewModel.pendingInstallAfterPermission = true
                val opened = AppUpdateDownloader.openInstallPermissionSettings(context)
                if (!opened) {
                    container.settingsViewModel.pendingInstallAfterPermission = false
                    scope.launch {
                        rootSnackbar.showInstant(context.getString(R.string.settings_update_install_failed))
                    }
                }
            },
            onOpenRelease = { url ->
                container.settingsViewModel.dismissUpdateSheet()
                openExternalUrl(url)
            },
            onDismiss = { container.settingsViewModel.dismissUpdateSheet() },
        )
    }

    SettingsScreenContent(
        state = state,
        isExporting = isExporting,
        isRestoring = isRestoring,
        onToggleDarkMode = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            container.settingsViewModel.toggleDarkMode()
        },
        onOpenExportOptions = { showExportSheet = true },
        onPickRestoreFile = {
            restoreLauncher.launch(
                arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"),
            )
        },
        onCheckForUpdates = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (state.updateState is UpdateCheckState.UpdateAvailable) {
                container.settingsViewModel.openUpdateSheet()
            } else {
                container.settingsViewModel.checkForUpdates()
            }
        },
    )
}

private fun openBrowserUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}

internal fun restoreDialogMessage(backup: BackupPreview): String {
    val voidedSuffix = if (backup.voidedCount > 0) " (${backup.voidedCount} voided)" else ""
    return "This replaces everything on this phone with:\n\n" +
        "${backup.students.size} students\n" +
        "${backup.transactions.size} transactions$voidedSuffix\n" +
        "${backup.personalItems.size} personal items\n" +
        "${backup.repayments.size} repayments"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreenContent(
    state: SettingsUiState,
    isExporting: Boolean,
    isRestoring: Boolean,
    onToggleDarkMode: () -> Unit,
    onOpenExportOptions: () -> Unit,
    onPickRestoreFile: () -> Unit,
    onCheckForUpdates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val isBusy = isExporting || isRestoring

    Scaffold(
        modifier = modifier,
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorScheme.background,
                    scrolledContainerColor = colorScheme.background,
                ),
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = Newsreader,
                            fontSize = 28.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.3).sp,
                            color = colorScheme.onSurface,
                        ),
                    )
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
            ) {
                SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                    val isDark = state.themeMode == AppThemeMode.DARK
                    val darkModeLabel = stringResource(R.string.settings_dark_mode)
                    SettingsTile(
                        icon = AppIcons.Moon,
                        title = darkModeLabel,
                        subtitle = stringResource(
                            if (isDark) R.string.settings_dark_mode_on else R.string.settings_dark_mode_off,
                        ),
                        rowModifier = Modifier.toggleable(
                            value = isDark,
                            role = Role.Switch,
                            onValueChange = { onToggleDarkMode() },
                        ),
                        trailing = {
                            Switch(
                                checked = isDark,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colorScheme.onPrimary,
                                    checkedTrackColor = colorScheme.primary,
                                    checkedBorderColor = colorScheme.primary,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = colorScheme.outlineVariant,
                                    uncheckedBorderColor = colorScheme.outlineVariant,
                                ),
                            )
                        },
                    )
                }
                Spacer(modifier = Modifier.height(spacing.lg))
                SettingsSection(
                    title = stringResource(R.string.settings_section_data),
                    footer = stringResource(R.string.settings_data_caption),
                ) {
                    SettingsTile(
                        icon = AppIcons.Download,
                        title = stringResource(R.string.settings_export_title),
                        subtitle = stringResource(R.string.settings_export_subtitle),
                        accentIcon = true,
                        onTap = if (isBusy) null else onOpenExportOptions,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp),
                        thickness = 1.dp,
                        color = colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                    SettingsTile(
                        icon = AppIcons.Upload,
                        title = stringResource(R.string.settings_restore_title),
                        subtitle = stringResource(R.string.settings_restore_subtitle),
                        onTap = if (isBusy) null else onPickRestoreFile,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.lg))
                SettingsSection(title = stringResource(R.string.settings_section_about)) {
                    val version = state.version.ifEmpty { "…" }
                    SettingsTile(
                        icon = AppIcons.Info,
                        title = stringResource(R.string.settings_version),
                        trailing = {
                            Text(
                                text = version,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = colorScheme.onSurfaceVariant,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp),
                        thickness = 1.dp,
                        color = colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                    CheckForUpdatesTile(
                        updateState = state.updateState,
                        downloadState = state.downloadState,
                        enabled = !isBusy && state.updateState !is UpdateCheckState.Checking,
                        onTap = onCheckForUpdates,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.bottomNavContentClearance))
            }

            if (isBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colorScheme.scrim.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center,
                ) {
                    val cardShape = RoundedCornerShape(spacing.radiusMd)
                    Box(
                        modifier = Modifier
                            .clip(cardShape)
                            .background(colorScheme.surface)
                            .border(1.dp, colorScheme.outlineVariant, cardShape)
                            .padding(spacing.lg),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(spacing.md))
                            Text(
                                text = stringResource(
                                    if (isRestoring) R.string.settings_restoring else R.string.settings_preparing,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckForUpdatesTile(
    updateState: UpdateCheckState,
    downloadState: UpdateDownloadState,
    enabled: Boolean,
    onTap: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val isDownloading = downloadState is UpdateDownloadState.Downloading
    val isReadyToInstall = downloadState is UpdateDownloadState.ReadyToInstall

    val (icon, badgeBg, badgeTint) = when {
        isReadyToInstall -> Triple(
            AppIcons.CircleCheck,
            colorScheme.tertiaryContainer,
            colorScheme.tertiary,
        )

        updateState is UpdateCheckState.UpdateAvailable -> Triple(
            AppIcons.Download,
            colorScheme.primaryContainer,
            colorScheme.primary,
        )

        updateState is UpdateCheckState.UpToDate -> Triple(
            AppIcons.CircleCheck,
            colorScheme.tertiaryContainer,
            colorScheme.tertiary,
        )

        updateState is UpdateCheckState.Error -> Triple(
            AppIcons.CircleAlert,
            colorScheme.errorContainer,
            colorScheme.error,
        )

        else -> Triple(
            AppIcons.RefreshCw,
            colorScheme.surfaceContainer,
            colorScheme.onSurfaceVariant,
        )
    }

    val subtitleText = when {
        downloadState is UpdateDownloadState.Downloading -> {
            val pct = downloadState.percent
            if (pct != null) {
                stringResource(R.string.settings_update_downloading_row, pct)
            } else {
                stringResource(R.string.settings_update_downloading)
            }
        }

        isReadyToInstall -> stringResource(R.string.settings_update_ready_row)

        updateState is UpdateCheckState.Idle -> stringResource(R.string.settings_updates_idle_subtitle)
        updateState is UpdateCheckState.Checking -> stringResource(R.string.settings_updates_checking)
        updateState is UpdateCheckState.UpToDate -> stringResource(
            R.string.settings_updates_up_to_date,
            updateState.currentVersion,
        )

        updateState is UpdateCheckState.UpdateAvailable -> stringResource(
            R.string.settings_updates_available_subtitle,
            updateState.info.latestVersion,
        )

        updateState is UpdateCheckState.NoReleases -> stringResource(R.string.settings_updates_none_published)
        updateState is UpdateCheckState.Error -> stringResource(
            if (updateState.isNetworkError) {
                R.string.settings_updates_error_offline
            } else {
                R.string.settings_updates_error_generic
            },
        )

        else -> stringResource(R.string.settings_updates_idle_subtitle)
    }

    val subtitleColor = when {
        isReadyToInstall -> colorScheme.tertiary
        isDownloading || updateState is UpdateCheckState.UpdateAvailable -> colorScheme.primary
        updateState is UpdateCheckState.UpToDate -> colorScheme.tertiary
        updateState is UpdateCheckState.Error -> colorScheme.error
        else -> colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onTap)
            .padding(horizontal = spacing.md, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(spacing.radiusSm))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = badgeTint,
            )
        }
        Spacer(modifier = Modifier.width(spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_check_updates),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            AnimatedContent(
                targetState = subtitleText to subtitleColor,
                transitionSpec = {
                    fadeIn(animationSpec = tween(180)) togetherWith
                        fadeOut(animationSpec = tween(120))
                },
                label = "updateStatusText",
            ) { (text, color) ->
                Text(
                    text = text,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = color,
                        fontWeight = if (updateState is UpdateCheckState.UpdateAvailable) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.width(spacing.sm))
        if (updateState is UpdateCheckState.Checking) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = colorScheme.primary,
            )
        } else if (downloadState is UpdateDownloadState.Downloading) {
            val frac = downloadState.fraction
            if (frac != null) {
                CircularProgressIndicator(
                    progress = { frac },
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                    color = colorScheme.primary,
                    trackColor = colorScheme.primaryContainer,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colorScheme.primary,
                )
            }
        } else {
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    footer: String? = null,
    tiles: @Composable () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(spacing.radiusMd)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(Locale.ROOT),
            modifier = Modifier
                .padding(start = spacing.xs, bottom = spacing.sm)
                .semantics { heading() },
            style = MaterialTheme.typography.labelSmall.copy(
                color = colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colorScheme.surface)
                .border(1.dp, colorScheme.outlineVariant, cardShape),
        ) {
            Column {
                tiles()
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                modifier = Modifier.padding(start = spacing.xs, top = spacing.sm),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                ),
            )
        }
    }
}

@Composable
private fun SettingsTile(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    accentIcon: Boolean = false,
    rowModifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onTap: (() -> Unit)? = null,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val enabled = onTap != null
    val badgeBg = if (accentIcon) colorScheme.primaryContainer else colorScheme.surfaceContainer
    val badgeTint = when {
        accentIcon -> colorScheme.primary
        trailing != null || enabled -> colorScheme.onSurfaceVariant
        else -> colorScheme.outline
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (subtitle != null) 64.dp else 56.dp)
            .then(
                if (enabled) {
                    Modifier.clickable(onClick = { onTap?.invoke() })
                } else {
                    rowModifier
                },
            )
            .padding(horizontal = spacing.md, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(spacing.radiusSm))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = badgeTint,
            )
        }
        Spacer(modifier = Modifier.width(spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                ),
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (enabled) {
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}
