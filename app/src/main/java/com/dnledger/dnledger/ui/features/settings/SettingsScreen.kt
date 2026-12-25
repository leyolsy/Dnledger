package com.dnledger.dnledger.ui.features.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.tooling.preview.Preview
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
import com.dnledger.dnledger.data.service.AppUpdateInfo
import com.dnledger.dnledger.ui.components.rememberConfirmDialog
import com.dnledger.dnledger.ui.feedback.showInstant
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import com.dnledger.dnledger.ui.theme.spacing
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val BACKUP_OVERDUE_DAYS = 7L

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
            container.settingsViewModel.openUpdateSheet()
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
        onInstallReadyUpdate = {
            val ready = state.downloadState as? UpdateDownloadState.ReadyToInstall
            if (ready != null) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                installDownloadedApk(ready.apkFile)
            }
        },
        onCancelDownload = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            container.settingsViewModel.cancelUpdateDownload()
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
    val skippedNote = if (backup.skippedVoidedCount > 0) {
        " (${backup.skippedVoidedCount} old voided skipped)"
    } else {
        ""
    }
    val tagsLine = if (backup.tags.isNotEmpty()) "\n${backup.tags.size} tags" else ""
    return "This replaces everything on this phone with:\n\n" +
        "${backup.students.size} students\n" +
        "${backup.transactions.size} transactions$skippedNote$tagsLine\n" +
        "${backup.personalItems.size} personal items\n" +
        "${backup.repayments.size} repayments"
}

@Composable
internal fun formatRelativeDay(timestampMs: Long): String {
    val nowMs = System.currentTimeMillis()
    val diffDays = TimeUnit.MILLISECONDS.toDays((nowMs - timestampMs).coerceAtLeast(0L))
    return when {
        diffDays == 0L -> stringResource(R.string.settings_backup_today)
        diffDays == 1L -> stringResource(R.string.settings_backup_yesterday)
        else -> stringResource(R.string.settings_backup_days_ago, diffDays.toInt())
    }
}

@Composable
fun SettingsScreenContent(
    state: SettingsUiState,
    isExporting: Boolean,
    isRestoring: Boolean,
    onToggleDarkMode: () -> Unit,
    onOpenExportOptions: () -> Unit,
    onPickRestoreFile: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onInstallReadyUpdate: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val palette = rememberSettingsPalette()
    val isBusy = isExporting || isRestoring

    Scaffold(
        modifier = modifier,
        containerColor = palette.background,
        topBar = {
            SettingsTopBar(versionName = state.versionName)
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                BackupStatusCard(
                    state = state,
                    enabled = !isBusy,
                    onExport = onOpenExportOptions,
                    onRestore = onPickRestoreFile,
                )

                Spacer(modifier = Modifier.height(24.dp))

                SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                    val isDark = state.themeMode == AppThemeMode.DARK
                    SettingsTile(
                        icon = AppIcons.Moon,
                        tone = TileTone.NEUTRAL,
                        title = stringResource(R.string.settings_dark_mode),
                        subtitle = stringResource(
                            if (isDark) R.string.settings_dark_mode_on else R.string.settings_dark_mode_off,
                        ),
                        rowModifier = Modifier.toggleable(
                            value = isDark,
                            role = Role.Switch,
                            onValueChange = { onToggleDarkMode() },
                        ),
                        trailing = {
                            DnSwitch(checked = isDark)
                        },
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                SettingsSection(title = stringResource(R.string.settings_section_about)) {
                    val versionLabel = if (state.versionName.isNotEmpty()) {
                        "v${state.versionName}"
                    } else {
                        "…"
                    }
                    val versionBuild = state.versionCode.takeIf { it.isNotEmpty() }
                    SettingsTile(
                        icon = AppIcons.Info,
                        tone = TileTone.NEUTRAL,
                        title = stringResource(R.string.settings_version),
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (versionBuild != null) {
                                    Text(
                                        text = versionBuild,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = HankenGrotesk,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.muted,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(palette.neutralSoft)
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                                Text(
                                    text = versionLabel,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = HankenGrotesk,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.muted,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        },
                    )
                    SettingsDivider()
                    UpdatesRow(
                        updateState = state.updateState,
                        downloadState = state.downloadState,
                        lastUpdateCheckAtMs = state.lastUpdateCheckAtMs,
                        enabled = !isBusy && state.updateState !is UpdateCheckState.Checking,
                        onTap = onCheckForUpdates,
                        onInstall = onInstallReadyUpdate,
                        onCancelDownload = onCancelDownload,
                    )
                }

                Spacer(modifier = Modifier.height(spacing.bottomNavContentClearance))
            }

            if (isBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.line),
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.green,
                                trackColor = palette.greenSoft,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = stringResource(
                                    if (isRestoring) R.string.settings_restoring else R.string.settings_preparing,
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = HankenGrotesk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.ink,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTopBar(
    versionName: String,
) {
    val palette = rememberSettingsPalette()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.72).sp,
                    color = palette.ink,
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (versionName.isNotEmpty()) {
                    stringResource(R.string.settings_header_subtitle, versionName)
                } else {
                    stringResource(R.string.settings_header_subtitle_plain)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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

private enum class TileTone {
    GREEN,
    AMBER,
    NEUTRAL,
    DANGER,
}

@Composable
private fun StatusToneTile(
    icon: ImageVector,
    tone: TileTone,
    modifier: Modifier = Modifier,
) {
    val palette = rememberSettingsPalette()
    val (bg, fg) = when (tone) {
        TileTone.GREEN -> palette.greenSoft to palette.green
        TileTone.AMBER -> palette.amberSoft to palette.amber
        TileTone.NEUTRAL -> palette.neutralSoft to palette.ink
        TileTone.DANGER -> palette.dangerSoft to palette.danger
    }

    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = fg,
        )
    }
}

@Composable
private fun BackupStatusCard(
    state: SettingsUiState,
    enabled: Boolean,
    onExport: () -> Unit,
    onRestore: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    val numberFormat = remember { NumberFormat.getIntegerInstance(Locale("en", "IN")) }
    val lastBackupMs = state.lastBackupAtMs
    val hasRecords = state.totalRecordCount > 0
    val daysSinceBackup = lastBackupMs?.let {
        TimeUnit.MILLISECONDS.toDays((System.currentTimeMillis() - it).coerceAtLeast(0L))
    }

    val (tone, icon, title, subtitle) = when {
        lastBackupMs != null && daysSinceBackup != null && daysSinceBackup < BACKUP_OVERDUE_DAYS -> {
            val rel = formatRelativeDay(lastBackupMs)
            val sub = if (!state.lastBackupFormat.isNullOrBlank()) {
                stringResource(R.string.settings_backup_status_last, rel, state.lastBackupFormat)
            } else {
                stringResource(R.string.settings_backup_status_last_plain, rel)
            }
            Quad(
                TileTone.GREEN,
                AppIcons.ShieldCheck,
                stringResource(R.string.settings_backup_status_ok_title),
                sub,
            )
        }

        lastBackupMs != null && daysSinceBackup != null -> {
            val rel = formatRelativeDay(lastBackupMs)
            val sub = if (!state.lastBackupFormat.isNullOrBlank()) {
                stringResource(R.string.settings_backup_status_last, rel, state.lastBackupFormat)
            } else {
                stringResource(R.string.settings_backup_status_last_plain, rel)
            }
            Quad(
                TileTone.AMBER,
                AppIcons.TriangleAlert,
                stringResource(R.string.settings_backup_status_overdue_title),
                sub,
            )
        }

        !hasRecords -> {
            Quad(
                TileTone.NEUTRAL,
                AppIcons.ShieldCheck,
                stringResource(R.string.settings_backup_status_empty_title),
                stringResource(R.string.settings_backup_status_empty_subtitle),
            )
        }

        else -> {
            Quad(
                TileTone.AMBER,
                AppIcons.TriangleAlert,
                stringResource(R.string.settings_backup_status_none_title),
                stringResource(R.string.settings_backup_status_none_subtitle),
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.line),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusToneTile(icon = icon, tone = tone)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                        ),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 12.sp,
                            color = palette.muted,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(thickness = 1.dp, color = palette.line)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CountStripItem(
                    count = numberFormat.format(state.studentCount),
                    label = stringResource(R.string.settings_backup_count_students),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.85f)
                        .width(1.dp)
                        .background(palette.line),
                )
                CountStripItem(
                    count = numberFormat.format(state.transactionCount),
                    label = stringResource(R.string.settings_backup_count_entries),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.85f)
                        .width(1.dp)
                        .background(palette.line),
                )
                CountStripItem(
                    count = numberFormat.format(state.personalItemCount),
                    label = stringResource(R.string.settings_backup_count_personal),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onExport,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.green,
                        contentColor = palette.onGreen,
                        disabledContainerColor = palette.neutralSoft,
                        disabledContentColor = palette.muted,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_backup_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }

                Button(
                    onClick = onRestore,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    border = if (enabled) {
                        BorderStroke(1.dp, palette.amber.copy(alpha = if (palette.isDark) 0.30f else 0.22f))
                    } else {
                        null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.amberSoft,
                        contentColor = palette.amber,
                        disabledContainerColor = palette.neutralSoft,
                        disabledContentColor = palette.muted,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_backup_restore_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CountStripItem(
    count: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = rememberSettingsPalette()
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = count,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = HankenGrotesk,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.36).sp,
                color = palette.ink,
                fontFeatureSettings = "tnum",
            ),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = HankenGrotesk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = palette.muted,
            ),
        )
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@Composable
private fun DnSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberSettingsPalette()
    val reduceMotion = rememberReduceMotion()
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.green else palette.line,
        animationSpec = if (reduceMotion) snap() else tween(200),
        label = "dnSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = if (reduceMotion) snap() else tween(200, easing = EaseOutCubic),
        label = "dnSwitchThumb",
    )

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 28.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(trackColor)
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .clip(CircleShape)
                .background(palette.surface),
        )
    }
}

@Composable
private fun UpdatesRow(
    updateState: UpdateCheckState,
    downloadState: UpdateDownloadState,
    lastUpdateCheckAtMs: Long?,
    enabled: Boolean,
    onTap: () -> Unit,
    onInstall: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    val reduceMotion = rememberReduceMotion()

    if (downloadState is UpdateDownloadState.Downloading && updateState is UpdateCheckState.UpdateAvailable) {
        InlineDownloadingRow(
            targetVersion = updateState.info.latestVersion,
            state = downloadState,
            onOpenSheet = onTap,
            onCancel = onCancelDownload,
        )
        return
    }

    val isReady = downloadState is UpdateDownloadState.ReadyToInstall &&
        updateState is UpdateCheckState.UpdateAvailable
    val isDownloadFailed = downloadState is UpdateDownloadState.Failed &&
        updateState is UpdateCheckState.UpdateAvailable

    val (icon, tone) = when {
        isReady -> AppIcons.CircleCheck to TileTone.GREEN
        isDownloadFailed -> AppIcons.CircleAlert to TileTone.AMBER
        updateState is UpdateCheckState.Checking -> AppIcons.RefreshCw to TileTone.GREEN
        updateState is UpdateCheckState.UpdateAvailable -> AppIcons.Download to TileTone.GREEN
        updateState is UpdateCheckState.UpToDate -> AppIcons.CircleCheck to TileTone.GREEN
        updateState is UpdateCheckState.Error -> AppIcons.CircleAlert to TileTone.AMBER
        else -> AppIcons.RefreshCw to TileTone.NEUTRAL
    }

    val titleText = when {
        isReady -> stringResource(R.string.settings_update_ready_title)
        isDownloadFailed -> stringResource(R.string.settings_updates_download_failed_title)
        updateState is UpdateCheckState.Checking -> stringResource(R.string.settings_updates_checking_title)
        updateState is UpdateCheckState.UpdateAvailable -> stringResource(R.string.settings_updates_available_title)
        updateState is UpdateCheckState.UpToDate -> stringResource(R.string.settings_updates_up_to_date_title)
        updateState is UpdateCheckState.NoReleases -> stringResource(R.string.settings_updates_none_title)
        updateState is UpdateCheckState.Error -> stringResource(R.string.settings_updates_error_title)
        else -> stringResource(R.string.settings_check_updates)
    }

    val badgeText = when (updateState) {
        is UpdateCheckState.UpdateAvailable -> "v${updateState.info.latestVersion}"
        else -> null
    }

    val subtitleText = when {
        isReady && updateState is UpdateCheckState.UpdateAvailable -> stringResource(
            R.string.settings_update_ready_row,
            updateState.info.latestVersion,
        )
        isDownloadFailed -> stringResource(R.string.settings_updates_download_failed_subtitle)
        updateState is UpdateCheckState.Checking -> stringResource(R.string.settings_updates_checking)
        updateState is UpdateCheckState.UpdateAvailable -> {
            val sizeBytes = updateState.info.apkSizeBytes?.takeIf { it > 0L }
            if (sizeBytes != null) {
                stringResource(
                    R.string.settings_updates_available_size,
                    AppUpdateDownloader.formatBytes(sizeBytes),
                )
            } else {
                stringResource(R.string.settings_updates_available_subtitle)
            }
        }
        updateState is UpdateCheckState.UpToDate -> stringResource(
            R.string.settings_updates_up_to_date,
            updateState.currentVersion,
        )
        updateState is UpdateCheckState.NoReleases -> stringResource(R.string.settings_updates_none_published)
        updateState is UpdateCheckState.Error -> stringResource(
            if (updateState.isNetworkError) {
                R.string.settings_updates_error_offline
            } else {
                R.string.settings_updates_error_generic
            },
        )
        lastUpdateCheckAtMs != null -> stringResource(
            R.string.settings_updates_last_checked,
            formatRelativeDay(lastUpdateCheckAtMs),
        )
        else -> stringResource(R.string.settings_updates_idle_subtitle)
    }

    val subtitleColor = when {
        isReady || updateState is UpdateCheckState.UpdateAvailable && !isDownloadFailed -> palette.green
        isDownloadFailed || updateState is UpdateCheckState.Error -> palette.amber
        else -> palette.muted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusToneTile(icon = icon, tone = tone)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = titleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink,
                    ),
                )
                if (badgeText != null && !isDownloadFailed) {
                    Text(
                        text = badgeText,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.green,
                            fontFeatureSettings = "tnum",
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.greenSoft)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            AnimatedContent(
                targetState = subtitleText to subtitleColor,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    }
                },
                label = "updateSubtitle",
            ) { (text, color) ->
                Text(
                    text = text,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 12.sp,
                        color = color,
                        fontWeight = if (isReady || (updateState is UpdateCheckState.UpdateAvailable && !isDownloadFailed)) {
                            FontWeight.Medium
                        } else {
                            FontWeight.Normal
                        },
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        when {
            updateState is UpdateCheckState.Checking -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.green,
                    trackColor = palette.greenSoft,
                )
            }

            isReady -> {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.green)
                        .clickable(role = Role.Button, onClick = onInstall)
                        .heightIn(min = 32.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.settings_update_install_chip),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onGreen,
                        ),
                    )
                }
            }

            updateState is UpdateCheckState.UpdateAvailable && !isDownloadFailed -> {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.green)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.settings_updates_available_cta),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = HankenGrotesk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onGreen,
                        ),
                    )
                }
            }

            else -> {
                Icon(
                    imageVector = AppIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.chevron,
                )
            }
        }
    }
}

@Composable
private fun InlineDownloadingRow(
    targetVersion: String,
    state: UpdateDownloadState.Downloading,
    onOpenSheet: () -> Unit,
    onCancel: () -> Unit,
) {
    val palette = rememberSettingsPalette()
    val reduceMotion = rememberReduceMotion()
    val rawFraction = state.fraction
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction ?: 0f,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = EaseOutCubic),
        label = "inlineApkProgress",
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
    val metaText = when {
        state.isVerifying -> stringResource(R.string.settings_update_verifying)
        state.speedBytesPerSec > 0L -> listOf(
            bytesText,
            stringResource(
                R.string.settings_update_speed,
                AppUpdateDownloader.formatBytes(state.speedBytesPerSec),
            ),
        ).joinToString(" · ")
        else -> bytesText
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpenSheet)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusToneTile(icon = AppIcons.Download, tone = TileTone.GREEN)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_update_downloading_title, targetVersion),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metaText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 12.sp,
                        color = palette.muted,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            state.percent?.let { pct ->
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.green,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (rawFraction != null && !state.isVerifying) {
                LinearProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = palette.green,
                    trackColor = palette.neutralSoft,
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {},
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = palette.green,
                    trackColor = palette.neutralSoft,
                    strokeCap = StrokeCap.Round,
                )
            }
            Text(
                text = stringResource(R.string.action_cancel),
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .clickable(role = Role.Button, onClick = onCancel)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.muted,
                ),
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
    val palette = rememberSettingsPalette()

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(Locale.ROOT),
            modifier = Modifier
                .padding(start = 4.dp, bottom = 8.dp)
                .semantics { heading() },
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = HankenGrotesk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.72.sp,
                color = palette.muted,
            ),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.line),
            tonalElevation = 0.dp,
        ) {
            Column {
                tiles()
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 12.sp,
                    color = palette.muted,
                ),
            )
        }
    }
}

@Composable
private fun SettingsDivider() {
    val palette = rememberSettingsPalette()
    HorizontalDivider(
        modifier = Modifier.padding(start = 68.dp),
        thickness = 1.dp,
        color = palette.line,
    )
}

@Composable
private fun SettingsTile(
    icon: ImageVector,
    tone: TileTone,
    title: String,
    subtitle: String? = null,
    rowModifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onTap: (() -> Unit)? = null,
) {
    val palette = rememberSettingsPalette()
    val enabled = onTap != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Button, onClick = { onTap?.invoke() })
                } else {
                    rowModifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusToneTile(icon = icon, tone = tone)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = HankenGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.ink,
                ),
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        fontSize = 12.sp,
                        color = palette.muted,
                    ),
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        } else if (enabled) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.chevron,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    DNledgerTheme {
        SettingsScreenContent(
            state = SettingsUiState(
                themeMode = AppThemeMode.LIGHT,
                version = "1.3.17+35",
                studentCount = 12,
                transactionCount = 84,
                personalItemCount = 4,
                updateState = UpdateCheckState.UpdateAvailable(
                    AppUpdateInfo(
                        latestVersion = "1.3.18",
                        releaseUrl = "https://github.com/leyolsy/Dnledger/releases/tag/v1.3.18",
                        apkDownloadUrl = "https://example.com/app.apk",
                        apkSizeBytes = 9_611_018L,
                        releaseNotes = "- Redesigned Settings screen\n- Cleaner update download card",
                        publishedAt = "2026-12-21",
                    ),
                ),
            ),
            isExporting = false,
            isRestoring = false,
            onToggleDarkMode = {},
            onOpenExportOptions = {},
            onPickRestoreFile = {},
            onCheckForUpdates = {},
        )
    }
}
