package com.mediasieve.app.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val currentVersion: String,
        val latest: ReleaseInfo
    ) : UpdateCheckResult()

    data class UpToDate(
        val currentVersion: String,
        val latestTag: String
    ) : UpdateCheckResult()

    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Pure Kotlin semantic version comparison helper (unit-testable).
 */
object UpdateVersionComparator {

    fun parseCoreParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split(".").map { part ->
            part.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    /**
     * Returns > 0 if [remoteVersion] is newer than [currentVersion],
     * 0 if equal, < 0 if older.
     */
    fun compareVersions(remoteVersion: String, currentVersion: String): Int {
        val remoteParts = parseCoreParts(remoteVersion)
        val currentParts = parseCoreParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        // If core numbers match, a stable release beats a pre-release (e.g., 1.2.0 > 1.2.0-beta)
        val remoteHasPre = remoteVersion.contains("-")
        val currentHasPre = currentVersion.contains("-")
        return when {
            !remoteHasPre && currentHasPre -> 1
            remoteHasPre && !currentHasPre -> -1
            else -> 0
        }
    }

    fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
        return compareVersions(remoteVersion, currentVersion) > 0
    }
}

/**
 * Checks GitHub public Releases REST API for newer MediaSieve versions.
 * Strictly read-only, zero telemetry, invoked only when user explicitly taps "Check Updates".
 */
object UpdateChecker {

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/UID000000001/MediaSieve/releases/latest"

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MediaSieve-Android/$currentVersion")
            }

            val code = connection.responseCode
            if (code == 404) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion, "v$currentVersion")
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub 接口返回状态码 HTTP $code，请稍后重试或手动前往 Releases 页面查看")
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val release = parseReleaseJson(body)
                ?: return@withContext UpdateCheckResult.Error("解析版本信息失败")

            if (UpdateVersionComparator.isNewer(release.tagName, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(currentVersion, release)
            } else {
                UpdateCheckResult.UpToDate(currentVersion, release.tagName)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("无法连接 GitHub（${e.javaClass.simpleName}），请检查网络或手动前往 Releases 页面查看")
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseReleaseJson(jsonText: String): ReleaseInfo? {
        return runCatching {
            val obj = JSONObject(jsonText)
            val tag = obj.optString("tag_name").trim()
            if (tag.isBlank()) return@runCatching null

            val title = obj.optString("name").ifBlank { "MediaSieve $tag" }
            val notes = obj.optString("body").ifBlank { "查看 GitHub Release 页面了解本次更新详情。" }
            val htmlUrl = obj.optString("html_url").ifBlank {
                "https://github.com/UID000000001/MediaSieve/releases/tag/$tag"
            }
            val publishedAt = obj.optString("published_at").take(10)

            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkName = name
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            ReleaseInfo(
                tagName = tag,
                title = title,
                releaseNotes = notes,
                releasePageUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                publishedAt = publishedAt
            )
        }.getOrNull()
    }
}
