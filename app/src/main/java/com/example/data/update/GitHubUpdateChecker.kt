package com.example.data.update

import com.example.data.network.PixivNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val apkDownloadUrl: String?,
    val releasePageUrl: String,
    val apkSizeBytes: Long,
    val publishedAt: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult
    data class UpToDate(val latestVersion: String) : UpdateCheckResult
    data object NotConfigured : UpdateCheckResult
    data object NotFound : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object GitHubUpdateChecker {

    private val repoRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")

    fun normalizeRepoPath(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = trimmed.split('/')
        return if (parts.size >= 2) {
            val candidate = "${parts[0]}/${parts[1]}"
            if (repoRegex.matches(candidate)) candidate else ""
        } else {
            ""
        }
    }

    fun buildReleasesPageUrl(rawRepo: String): String? {
        val normalized = normalizeRepoPath(rawRepo)
        if (normalized.isEmpty()) return null
        return "https://github.com/$normalized/releases"
    }

    fun isVersionNewer(remoteRaw: String, currentRaw: String): Boolean {
        val remoteParts = parseVersionParts(remoteRaw)
        val currentParts = parseVersionParts(currentRaw)
        if (remoteParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull()
        }
    }

    suspend fun checkLatestRelease(
        rawRepoPath: String,
        currentVersionName: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repoPath = normalizeRepoPath(rawRepoPath)
        if (repoPath.isEmpty()) {
            return@withContext UpdateCheckResult.NotConfigured
        }

        val apiUrl = "https://api.github.com/repos/$repoPath/releases/latest"
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "PxEsora/$currentVersionName")
            .get()
            .build()

        runCatching {
            PixivNetworkClient.okHttpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    404 -> return@withContext UpdateCheckResult.NotFound
                    403, 429 -> return@withContext UpdateCheckResult.Error(
                        "GitHub APIの回数制限に達しました。時間をおいてお試しください"
                    )
                    in 200..299 -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) {
                            return@withContext UpdateCheckResult.Error("更新情報が空でした")
                        }
                        val json = JSONObject(body)
                        val tagName = json.optString("tag_name", "").trim()
                        val versionName = tagName.removePrefix("v").removePrefix("V").ifEmpty { tagName }
                        val title = json.optString("name", "").trim().ifEmpty { tagName }
                        val notes = json.optString("body", "").trim()
                        val releasePageUrl = json.optString("html_url", "")
                            .takeIf { it.startsWith("https://github.com/") }
                            ?: "https://github.com/$repoPath/releases"
                        val publishedAt = json.optString("published_at", "").trim()

                        var apkUrl: String? = null
                        var apkSize = 0L
                        val assets = json.optJSONArray("assets")
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.optJSONObject(i) ?: continue
                                val name = asset.optString("name", "")
                                val url = asset.optString("browser_download_url", "")
                                if (name.endsWith(".apk", ignoreCase = true) &&
                                    url.startsWith("https://github.com/")
                                ) {
                                    apkUrl = url
                                    apkSize = asset.optLong("size", 0L)
                                    break
                                }
                            }
                        }

                        if (isVersionNewer(tagName, currentVersionName)) {
                            UpdateCheckResult.UpdateAvailable(
                                UpdateInfo(
                                    tagName = tagName,
                                    versionName = versionName,
                                    title = title,
                                    notes = notes,
                                    apkDownloadUrl = apkUrl,
                                    releasePageUrl = releasePageUrl,
                                    apkSizeBytes = apkSize,
                                    publishedAt = publishedAt
                                )
                            )
                        } else {
                            UpdateCheckResult.UpToDate(versionName.ifEmpty { currentVersionName })
                        }
                    }
                    else -> UpdateCheckResult.Error("更新確認に失敗しました (HTTP ${response.code})")
                }
            }
        }.getOrElse { error ->
            UpdateCheckResult.Error(error.localizedMessage ?: "ネットワーク接続に失敗しました")
        }
    }
}
