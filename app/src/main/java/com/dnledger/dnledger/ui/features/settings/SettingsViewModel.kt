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
import com.dnledger.dnledger.data.repository.TransactionRepository
import com.dnledger.dnledger.data.service.AppUpdateInfo
import com.dnledger.dnledger.data.service.ShareService
import com.dnledger.dnledger.data.service.UpdateCheckResult
import com.dnledger.dnledger.data.service.UpdateCheckService
import com.dnledger.dnledger.domain.util.AppLogger
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
data class SettingsUiState(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val isLoading: Boolean = false,
    val version: String = "",
    val updateState: UpdateCheckState = UpdateCheckState.Idle,
    val showUpdateSheet: Boolean = false,
) {
    val versionName: String
        get() = UpdateCheckService.normalizeVersion(version)
}

class SettingsViewModel(
    private val prefs: SharedPreferences,
    appContext: Context,
    private val studentRepository: StudentRepository? = null,
    private val transactionRepository: TransactionRepository? = null,
    private val personalRepository: PersonalRepository? = null,
    private val database: DnledgerDatabase? = null,
) : ViewModel() {

    private val mutableState = MutableStateFlow(SettingsUiState(isLoading = true))
    val uiState: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    private var updateCheckJob: Job? = null

    init {
        try {
            val isDark = prefs.getBoolean(KEY_DARK_MODE, false)
            mutableState.value = SettingsUiState(
                themeMode = if (isDark) AppThemeMode.DARK else AppThemeMode.LIGHT,
                isLoading = false,
                version = readVersion(appContext),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.debug("Settings load failed, keeping defaults", error = e)
            mutableState.value = SettingsUiState(isLoading = false)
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
                        mutableState.update {
                            it.copy(
                                updateState = UpdateCheckState.UpdateAvailable(result.info),
                                showUpdateSheet = true,
                            )
                        }
                    }

                    is UpdateCheckResult.UpToDate -> {
                        mutableState.update {
                            it.copy(
                                updateState = UpdateCheckState.UpToDate(result.currentVersion),
                                showUpdateSheet = false,
                            )
                        }
                    }

                    UpdateCheckResult.NoReleases -> {
                        mutableState.update {
                            it.copy(
                                updateState = UpdateCheckState.NoReleases,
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
            when (format) {
                ExportFormat.CSV -> ShareService.exportCsv(
                    context = context,
                    studentRepo = studentRepo,
                    transactionRepo = txRepo,
                    personalRepo = personalRepo,
                )

                ExportFormat.JSON -> ShareService.exportJson(
                    context = context,
                    studentRepo = studentRepo,
                    transactionRepo = txRepo,
                    personalRepo = personalRepo,
                )
            }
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
    }
}
