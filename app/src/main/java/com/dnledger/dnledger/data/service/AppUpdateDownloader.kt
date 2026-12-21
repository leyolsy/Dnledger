package com.dnledger.dnledger.data.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

sealed interface ApkDownloadResult {
    data class Success(val apkFile: File) : ApkDownloadResult
    data object ChecksumMismatch : ApkDownloadResult
    data class Failed(val isNetworkError: Boolean) : ApkDownloadResult
}

data class ApkDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
)

object AppUpdateDownloader {
    private const val UPDATES_DIR_NAME = "updates"
    private const val BUFFER_SIZE = 64 * 1024
    private const val MAX_REDIRECTS = 5
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val PROGRESS_EMIT_INTERVAL_MS = 90L

    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    suspend fun downloadApk(
        cacheDir: File,
        info: AppUpdateInfo,
        userAgentVersion: String,
        onProgress: (ApkDownloadProgress) -> Unit,
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val downloadUrl = info.apkDownloadUrl?.trim().orEmpty()
        if (!downloadUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext ApkDownloadResult.Failed(isNetworkError = false)
        }

        val updatesDir = File(cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        val safeFileName = sanitizeFileName(
            info.apkFileName ?: "DNledger-v${info.latestVersion}-release.apk",
        )
        val targetFile = File(updatesDir, safeFileName)
        val partFile = File(updatesDir, "$safeFileName.part")

        if (isValidCachedApk(targetFile, info.apkSizeBytes, info.apkSha256)) {
            cleanupOldApks(updatesDir, keepFileName = targetFile.name)
            return@withContext ApkDownloadResult.Success(targetFile)
        }

        partFile.delete()
        var connection: HttpURLConnection? = null
        try {
            connection = openHttpsFollowingRedirects(downloadUrl, userAgentVersion)
            val contentLength = connection.contentLengthLong.takeIf { it > 0L }
                ?: info.apkSizeBytes?.takeIf { it > 0L }
                ?: -1L

            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(BUFFER_SIZE)
            var downloadedBytes = 0L
            val startMs = SystemClock.elapsedRealtime()
            var lastEmitMs = startMs
            var lastPercent = -1

            onProgress(
                ApkDownloadProgress(
                    downloadedBytes = 0L,
                    totalBytes = contentLength,
                    speedBytesPerSec = 0L,
                ),
            )

            connection.inputStream.use { input ->
                BufferedOutputStream(FileOutputStream(partFile), BUFFER_SIZE).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloadedBytes += read

                        val nowMs = SystemClock.elapsedRealtime()
                        val percent = if (contentLength > 0L) {
                            ((downloadedBytes * 100L) / contentLength).toInt().coerceIn(0, 100)
                        } else {
                            -1
                        }
                        if (nowMs - lastEmitMs >= PROGRESS_EMIT_INTERVAL_MS || percent != lastPercent) {
                            val elapsedSec = ((nowMs - startMs).coerceAtLeast(1L)) / 1000.0
                            val speed = (downloadedBytes / elapsedSec).toLong()
                            lastEmitMs = nowMs
                            lastPercent = percent
                            onProgress(
                                ApkDownloadProgress(
                                    downloadedBytes = downloadedBytes,
                                    totalBytes = contentLength,
                                    speedBytesPerSec = speed,
                                ),
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (contentLength > 0L && downloadedBytes != contentLength) {
                partFile.delete()
                return@withContext ApkDownloadResult.Failed(isNetworkError = true)
            }

            val expectedSha = info.apkSha256?.lowercase(Locale.ROOT)
            if (!expectedSha.isNullOrBlank()) {
                val actualSha = digest.digest().toHexString()
                if (actualSha != expectedSha) {
                    partFile.delete()
                    return@withContext ApkDownloadResult.ChecksumMismatch
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            cleanupOldApks(updatesDir, keepFileName = targetFile.name)
            ApkDownloadResult.Success(targetFile)
        } catch (e: CancellationException) {
            partFile.delete()
            throw e
        } catch (_: IOException) {
            partFile.delete()
            ApkDownloadResult.Failed(isNetworkError = true)
        } catch (_: Exception) {
            partFile.delete()
            ApkDownloadResult.Failed(isNetworkError = false)
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context): Boolean {
        return try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchPackageInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    private fun openHttpsFollowingRedirects(
        initialUrl: String,
        userAgentVersion: String,
    ): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS + 1) {
            val url = URL(currentUrl)
            if (!url.protocol.equals("https", ignoreCase = true)) {
                throw IOException("Refusing non-HTTPS redirect for APK download")
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "DNledger-Android/$userAgentVersion")
            }
            val code = conn.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> return conn
                HttpURLConnection.HTTP_MOVED_PERM,
                HttpURLConnection.HTTP_MOVED_TEMP,
                HttpURLConnection.HTTP_SEE_OTHER,
                307,
                308,
                -> {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IOException("Missing redirect location")
                    }
                    currentUrl = URL(url, location).toString()
                }

                else -> {
                    conn.disconnect()
                    throw IOException("Unexpected HTTP status $code")
                }
            }
        }
        throw IOException("Too many redirects")
    }

    private fun isValidCachedApk(
        file: File,
        expectedSize: Long?,
        expectedSha256: String?,
    ): Boolean {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return false
        if (expectedSize != null && expectedSize > 0L && file.length() != expectedSize) {
            return false
        }
        if (!expectedSha256.isNullOrBlank()) {
            val actual = computeFileSha256(file) ?: return false
            return actual.equals(expectedSha256, ignoreCase = true)
        }
        return expectedSize != null && expectedSize > 0L
    }

    private fun computeFileSha256(file: File): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(BUFFER_SIZE)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().toHexString()
        } catch (_: Exception) {
            null
        }
    }

    private fun cleanupOldApks(dir: File, keepFileName: String) {
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name != keepFileName) {
                file.delete()
            }
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = File(raw).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned else "$cleaned.apk"
    }

    private fun ByteArray.toHexString(): String = buildString(size * 2) {
        for (b in this@toHexString) {
            val v = b.toInt() and 0xFF
            append(HEX_CHARS[v ushr 4])
            append(HEX_CHARS[v and 0x0F])
        }
    }

    private val HEX_CHARS = "0123456789abcdef".toCharArray()
}
