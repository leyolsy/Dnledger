package com.dnledger.dnledger.ui.features.settings

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dnledger.dnledger.data.local.DnledgerDatabase
import com.dnledger.dnledger.data.repository.BackupPreview
import com.dnledger.dnledger.data.repository.BackupService
import com.dnledger.dnledger.data.repository.PersonalRepository
import com.dnledger.dnledger.data.repository.StudentRepository
import com.dnledger.dnledger.data.repository.TagRepository
import com.dnledger.dnledger.data.repository.TransactionRepository
import com.dnledger.dnledger.data.service.ApkDownloadResult
import com.dnledger.dnledger.data.service.AppUpdateDownloader
import com.dnledger.dnledger.data.service.AppUpdateInfo
import com.dnledger.dnledger.data.service.ShareService
import com.dnledger.dnledger.data.service.UpdateCheckResult
import com.dnledger.dnledger.data.service.UpdateCheckService
import com.dnledger.dnledger.domain.util.AppLogger
import java.io.File
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppThemeMode {
    LIGHT,
    DARK,
}

@Immutable
sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String) : UpdateCheckState
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckState
    data object NoReleases : UpdateCheckState
    data class Error(val isNetworkError: Boolean) : UpdateCheckState
}

@Immutable
sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
    ) : UpdateDownloadState {
        val fraction: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
        val percent: Int?
            get() = fraction?.let { (it * 100f).toInt().coerceIn(0, 100) }
        val isVerifying: Boolean
            get() = totalBytes > 0L && downloadedBytes >= totalBytes
        val etaSeconds: Long?
            get() = if (totalBytes > downloadedBytes && speedBytesPerSec > 0L) {
                ((totalBytes - downloadedBytes) / speedBytesPerSec).coerceAtLeast(1L)
            } else {
                null
            }
    }
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class Failed(
        val isNetworkError: Boolean = false,
        val isChecksumError: Boolean = false,
    ) : UpdateDownloadState
}

@Immutable
data class SettingsUiState(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val isLoading: Boolean = false,
    val version: String = "",
    val studentCount: Int = 0,
    val transactionCount: Int = 0,
    val personalItemCount: Int = 0,
    val lastBackupAtMs: Long? = null,
    val lastBackupFormat: String? = null,
    val lastUpdateCheckAtMs: Long? = null,
    val updateState: UpdateCheckState = UpdateCheckState.Idle,
    val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val showUpdateSheet: Boolean = false,
) {
    val versionName: String
        get() = UpdateCheckService.normalizeVersion(version)

    val versionCode: String
        get() = version.substringAfter("+", missingDelimiterValue = "").trim()

    val totalRecordCount: Int
        get() = studentCount + transactionCount + personalItemCount
}

class SettingsViewModel(
    private val prefs: SharedPreferences,
    appContext: Context,
    private val studentRepository: StudentRepository? = null,
    private val transactionRepository: TransactionRepository? = null,
    private val personalRepository: PersonalRepository? = null,
    private val tagRepository: TagRepository? = null,
    private val database: DnledgerDatabase? = null,
) : ViewModel() {

    private val mutableState = MutableStateFlow(SettingsUiState(isLoading = true))
    val uiState: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    var pendingInstallAfterPermission: Boolean = false

    init {
        try {
            val isDark = prefs.getBoolean(KEY_DARK_MODE, false)
            val lastBackup = prefs.getLong(KEY_LAST_BACKUP_AT_MS, 0L).takeIf { it > 0L }
            val lastBackupFormat = prefs.getString(KEY_LAST_BACKUP_FORMAT, null)
            val lastUpdateCheck = prefs.getLong(KEY_LAST_UPDATE_CHECK_AT_MS, 0L).takeIf { it > 0L }
            mutableState.value = SettingsUiState(
                themeMode = if (isDark) AppThemeMode.DARK else AppThemeMode.LIGHT,
                isLoading = false,
                version = readVersion(appContext),
                lastBackupAtMs = lastBackup,
                lastBackupFormat = lastBackupFormat,
                lastUpdateCheckAtMs = lastUpdateCheck,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.debug("Settings load failed, keeping defaults", error = e)
            mutableState.value = SettingsUiState(isLoading = false)
        }

        observeRecordCounts()
    }

    private fun observeRecordCounts() {
        val studentRepo = studentRepository ?: return
        val txRepo = transactionRepository ?: return
        val personalRepo = personalRepository ?: return

        viewModelScope.launch {
            combine(
                studentRepo.observeTotalCount(),
                txRepo.observeTotalCount(),
                personalRepo.observeTotalCount(),
            ) { students, transactions, personal ->
                Triple(students, transactions, personal)
            }
                .catch { e ->
                    if (e is CancellationException) throw e
                    AppLogger.debug("Settings record counts failed", error = e)
                }
                .collect { (students, transactions, personal) ->
                    mutableState.update { prev ->
                        prev.copy(
                            studentCount = students,
                            transactionCount = transactions,
                            personalItemCount = personal,
                        )
                    }
                }
        }
    }

    fun toggleDarkMode() {
        val next = if (mutableState.value.themeMode == AppThemeMode.DARK) {
            AppThemeMode.LIGHT
        } else {
            AppThemeMode.DARK
        }
        mutableState.update { it.copy(themeMode = next) }
        prefs.edit().putBoolean(KEY_DARK_MODE, next == AppThemeMode.DARK).apply()
    }

    fun checkForUpdates() {
        if (updateCheckJob?.isActive == true) return
        val currentVersionName = mutableState.value.versionName
        mutableState.update {
            it.copy(updateState = UpdateCheckState.Checking, showUpdateSheet = false)
        }
        updateCheckJob = viewModelScope.launch {
            try {
                when (val result = UpdateCheckService.checkForUpdates(currentVersionName)) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val checkedAt = System.currentTimeMillis()
                        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_AT_MS, checkedAt).apply()
                        mutableState.update { prev ->
                            val keepDownload = prev.updateState is UpdateCheckState.UpdateAvailable &&
                                prev.updateState.info.latestVersion == result.info.latestVersion &&
                                prev.downloadState is UpdateDownloadState.ReadyToInstall
                            prev.copy(
                                updateState = UpdateCheckState.UpdateAvailable(result.info),
                                downloadState = if (keepDownload) prev.downloadState else UpdateDownloadState.Idle,
                                lastUpdateCheckAtMs = checkedAt,
                                showUpdateSheet = true,
                            )
                        }
                    }

                    is UpdateCheckResult.UpToDate -> {
                        val checkedAt = System.currentTimeMillis()
                        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_AT_MS, checkedAt).apply()
                        mutableState.update {
                            it.copy(
                                updateState = UpdateCheckState.UpToDate(result.currentVersion),
                                downloadState = UpdateDownloadState.Idle,
                                lastUpdateCheckAtMs = checkedAt,
                                showUpdateSheet = false,
                            )
                        }
                    }

                    UpdateCheckResult.NoReleases -> {
                        val checkedAt = System.currentTimeMillis()
                        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_AT_MS, checkedAt).apply()
                        mutableState.update {
                            it.copy(
                                updateState = UpdateCheckState.NoReleases,
                                downloadState = UpdateDownloadState.Idle,
                                lastUpdateCheckAtMs = checkedAt,
                                showUpdateSheet = false,
                            )
                        }
                    }

                    is UpdateCheckResult.Failed -> {
                        mutableState.update {
                            it.copy(
                                updateState = UpdateCheckState.Error(result.isNetworkError),
                                showUpdateSheet = false,
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.debug("Update check failed", error = e)
                mutableState.update {
                    it.copy(
                        updateState = UpdateCheckState.Error(isNetworkError = false),
                        showUpdateSheet = false,
                    )
                }
            }
        }
    }

    fun startUpdateDownload(
        cacheDir: File,
        onReady: (File) -> Unit,
    ) {
        if (updateDownloadJob?.isActive == true) return
        val info = (mutableState.value.updateState as? UpdateCheckState.UpdateAvailable)?.info ?: return
        val userAgentVersion = mutableState.value.versionName.ifEmpty { "1.0" }

        mutableState.update {
            it.copy(
                downloadState = UpdateDownloadState.Downloading(
                    downloadedBytes = 0L,
                    totalBytes = info.apkSizeBytes ?: -1L,
                    speedBytesPerSec = 0L,
                ),
            )
        }

        updateDownloadJob = viewModelScope.launch {
            try {
                when (
                    val result = AppUpdateDownloader.downloadApk(
                        cacheDir = cacheDir,
                        info = info,
                        userAgentVersion = userAgentVersion,
                        onProgress = { progress ->
                            mutableState.update { prev ->
                                prev.copy(
                                    downloadState = UpdateDownloadState.Downloading(
                                        downloadedBytes = progress.downloadedBytes,
                                        totalBytes = progress.totalBytes,
                                        speedBytesPerSec = progress.speedBytesPerSec,
                                    ),
                                )
                            }
                        },
                    )
                ) {
                    is ApkDownloadResult.Success -> {
                        mutableState.update {
                            it.copy(downloadState = UpdateDownloadState.ReadyToInstall(result.apkFile))
                        }
                        onReady(result.apkFile)
                    }

                    ApkDownloadResult.ChecksumMismatch -> {
                        mutableState.update {
                            it.copy(
                                downloadState = UpdateDownloadState.Failed(isChecksumError = true),
                            )
                        }
                    }

                    is ApkDownloadResult.Failed -> {
                        mutableState.update {
                            it.copy(
                                downloadState = UpdateDownloadState.Failed(
                                    isNetworkError = result.isNetworkError,
                                ),
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                mutableState.update { it.copy(downloadState = UpdateDownloadState.Idle) }
                throw e
            } catch (e: Exception) {
                AppLogger.debug("APK download failed", error = e)
                mutableState.update {
                    it.copy(downloadState = UpdateDownloadState.Failed(isNetworkError = false))
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        mutableState.update { it.copy(downloadState = UpdateDownloadState.Idle) }
    }

    fun openUpdateSheet() {
        if (mutableState.value.updateState is UpdateCheckState.UpdateAvailable) {
            mutableState.update { it.copy(showUpdateSheet = true) }
        }
    }

    fun dismissUpdateSheet() {
        mutableState.update { it.copy(showUpdateSheet = false) }
    }

    suspend fun exportData(context: Context, format: ExportFormat): Boolean =
        withContext(Dispatchers.IO) {
            val studentRepo = checkNotNull(studentRepository) { "StudentRepository not provided" }
            val txRepo = checkNotNull(transactionRepository) { "TransactionRepository not provided" }
            val personalRepo = checkNotNull(personalRepository) { "PersonalRepository not provided" }
            val ok = when (format) {
                ExportFormat.CSV -> ShareService.exportCsv(
                    context = context,
                    studentRepo = studentRepo,
                    transactionRepo = txRepo,
                    personalRepo = personalRepo,
                    tagRepo = tagRepository,
                )

                ExportFormat.JSON -> ShareService.exportJson(
                    context = context,
                    studentRepo = studentRepo,
                    transactionRepo = txRepo,
                    personalRepo = personalRepo,
                    tagRepo = tagRepository,
                )
            }
            if (ok) {
                val exportedAt = System.currentTimeMillis()
                val formatName = format.name
                prefs.edit()
                    .putLong(KEY_LAST_BACKUP_AT_MS, exportedAt)
                    .putString(KEY_LAST_BACKUP_FORMAT, formatName)
                    .apply()
                mutableState.update {
                    it.copy(
                        lastBackupAtMs = exportedAt,
                        lastBackupFormat = formatName,
                    )
                }
            }
            ok
        }

    suspend fun parseBackup(json: String): BackupPreview =
        withContext(Dispatchers.IO) {
            BackupService.parse(json)
        }

    suspend fun restoreBackup(backup: BackupPreview) {
        withContext(Dispatchers.IO) {
            val db = checkNotNull(database) { "Database not provided" }
            BackupService.restore(db, backup)
        }
    }

    @Suppress("DEPRECATION")
    private fun readVersion(context: Context): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                info.versionCode.toLong()
            }
            val versionName = info.versionName ?: ""
            "$versionName+$versionCode"
        } catch (e: Exception) {
            AppLogger.debug("PackageInfo unavailable, defaulting to empty version", error = e)
            ""
        }
    }

    private companion object {
        const val KEY_DARK_MODE = "darkMode"
        const val KEY_LAST_BACKUP_AT_MS = "lastBackupAtMs"
        const val KEY_LAST_BACKUP_FORMAT = "lastBackupFormat"
        const val KEY_LAST_UPDATE_CHECK_AT_MS = "lastUpdateCheckAtMs"
    }
}
