package com.dnledger.dnledger.data.service

import androidx.compose.runtime.Immutable
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Immutable
data class AppUpdateInfo(
    val latestVersion: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String? = null,
    val apkSizeBytes: Long? = null,
    val apkSha256: String? = null,
    val releaseNotes: String?,
    val publishedAt: String?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data object NoReleases : UpdateCheckResult
    data class Failed(val isNetworkError: Boolean) : UpdateCheckResult
}

object UpdateCheckService {
    private const val REPO_OWNER = "leyolsy"
    private const val REPO_NAME = "Dnledger"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val FALLBACK_RELEASES_URL =
        "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdates(currentVersionName: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val normalizedCurrent = normalizeVersion(currentVersionName)
            var connection: HttpURLConnection? = null
            try {
                val url = URL(LATEST_RELEASE_API)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "DNledger-Android/$normalizedCurrent")
                }

                when (connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                            it.readText()
                        }
                        val release = json.decodeFromString<GitHubReleaseDto>(body)
                        val latestVersion = normalizeVersion(release.tagName)
                        if (latestVersion.isEmpty()) {
                            return@withContext UpdateCheckResult.Failed(isNetworkError = false)
                        }

                        if (isNewerVersion(latest = latestVersion, current = normalizedCurrent)) {
                            val apkAsset = pickApkAsset(release.assets)
                            val expectedSha256 = extractSha256(apkAsset?.digest, release.body)
                            UpdateCheckResult.UpdateAvailable(
                                AppUpdateInfo(
                                    latestVersion = latestVersion,
                                    releaseUrl = release.htmlUrl.ifBlank { FALLBACK_RELEASES_URL },
                                    apkDownloadUrl = apkAsset?.browserDownloadUrl,
                                    apkFileName = apkAsset?.name?.takeIf { it.isNotBlank() },
                                    apkSizeBytes = apkAsset?.size?.takeIf { it > 0L },
                                    apkSha256 = expectedSha256,
                                    releaseNotes = release.body?.trim()?.ifEmpty { null },
                                    publishedAt = release.publishedAt?.take(10),
                                ),
                            )
                        } else {
                            UpdateCheckResult.UpToDate(currentVersion = normalizedCurrent)
                        }
                    }

                    HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheckResult.NoReleases
                    else -> UpdateCheckResult.Failed(isNetworkError = false)
                }
            } catch (_: IOException) {
                UpdateCheckResult.Failed(isNetworkError = true)
            } catch (_: Exception) {
                UpdateCheckResult.Failed(isNetworkError = false)
            } finally {
                connection?.disconnect()
            }
        }

    internal fun normalizeVersion(raw: String): String =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("+")
            .substringBefore("-")
            .trim()

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = parseNumericParts(latest)
        val currentParts = parseNumericParts(current)
        if (latestParts.isEmpty()) return false
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        val cleaned = normalizeVersion(version)
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull()
        }
    }

    private fun pickApkAsset(assets: List<GitHubReleaseAssetDto>): GitHubReleaseAssetDto? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        return apks.firstOrNull {
            it.name.contains("arm64", ignoreCase = true) && it.name.contains("release", ignoreCase = true)
        } ?: apks.firstOrNull {
            it.name.contains("release", ignoreCase = true)
        } ?: apks.firstOrNull()
    }

    private fun extractSha256(assetDigest: String?, releaseBody: String?): String? {
        if (!assetDigest.isNullOrBlank()) {
            val cleaned = assetDigest.trim()
                .removePrefix("sha256:")
                .removePrefix("SHA256:")
                .trim()
                .lowercase()
            if (SHA256_REGEX.matches(cleaned)) return cleaned
        }
        if (!releaseBody.isNullOrBlank()) {
            val match = SHA256_IN_NOTES_REGEX.find(releaseBody)
            val found = match?.groupValues?.getOrNull(1)?.lowercase()
            if (found != null && SHA256_REGEX.matches(found)) return found
        }
        return null
    }

    private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
    private val SHA256_IN_NOTES_REGEX = Regex("SHA-256[^0-9a-fA-F]{0,64}([0-9a-fA-F]{64})")

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        @SerialName("body") val body: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        @SerialName("assets") val assets: List<GitHubReleaseAssetDto> = emptyList(),
    )

    @Serializable
    private data class GitHubReleaseAssetDto(
        @SerialName("name") val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
        @SerialName("size") val size: Long = 0L,
        @SerialName("digest") val digest: String? = null,
    )
}
