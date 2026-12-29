package com.example.data.backup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferencesManager
import com.example.data.local.MutedIllustEntity
import com.example.data.local.MutedTagEntity
import com.example.data.local.MutedUserEntity
import com.example.data.local.UserFrequencyWeightEntity
import com.example.data.model.AppSettings
import com.example.data.model.FilterOptions
import com.example.data.model.RegionFilter
import com.example.data.model.ThemeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupSummary(
    val mutedUsersCount: Int,
    val mutedTagsCount: Int,
    val mutedIllustsCount: Int,
    val frequencyWeightsCount: Int,
    val filterOptions: FilterOptions,
    val appSettings: AppSettings,
    val themeConfig: ThemeConfig = ThemeConfig()
)

data class AutoBackupInfo(
    val timestampMs: Long,
    val snapshotCount: Int,
    val fileSizeBytes: Long,
    val hasPublicDownloadsCopy: Boolean,
    val summaryText: String
)

object BackupManager {

    private const val BACKUP_SCHEMA_VERSION = 1
    private const val AUTO_BACKUP_DIR = "auto_backups"
    private const val AUTO_BACKUP_LATEST_FILE = "auto_backup_latest.json"
    private const val AUTO_BACKUP_PREFS = "pxesora_autobackup_prefs"
    private const val KEY_MEDIASTORE_URI = "public_downloads_backup_uri"
    private const val MAX_TIMED_SNAPSHOTS = 5
    private const val PUBLIC_BACKUP_FILENAME = "PxEsora_auto_backup.json"

    fun defaultBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "PxEsora_backup_$stamp.json"
    }

    private suspend fun buildBackupJsonPayload(
        filterOptions: FilterOptions,
        appSettings: AppSettings,
        database: AppDatabase,
        themeConfig: ThemeConfig,
        exportedAt: Long = System.currentTimeMillis()
    ): Pair<JSONObject, BackupSummary> {
        val muteDao = database.muteDao()
        val mutedUsers = muteDao.getAllMutedUsers().first()
        val mutedTags = muteDao.getAllMutedTags().first()
        val mutedIllusts = muteDao.getAllMutedIllusts().first()
        val weights = muteDao.getUserFrequencyWeightsOnce()

        val root = JSONObject().apply {
            put("app", "PxEsora")
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("exportedAt", exportedAt)

            put("filterOptions", JSONObject().apply {
                put("sortOrder", filterOptions.sortOrder.name)
                put("minBookmarks", filterOptions.minBookmarks)
                put("minViews", filterOptions.minViews)
                put("aspectRatio", filterOptions.aspectRatio.name)
                put("illustType", filterOptions.illustType.name)
                put("pageFilter", filterOptions.pageFilter.name)
                put("aiFilter", filterOptions.aiFilter.name)
                put("timeRange", filterOptions.timeRange.name)
                put("bookmarkStatus", filterOptions.bookmarkStatus.name)
                put("negativeTags", JSONArray(filterOptions.negativeTags.toList()))
                put("exactTagMatch", filterOptions.exactTagMatch)
                put("safeModeOnly", filterOptions.safeModeOnly)
                put("regionFilter", filterOptions.regionFilter.name)
                put("strictRegionFilter", filterOptions.strictRegionFilter)
            })

            put("appSettings", JSONObject().apply {
                put("imageQuality", appSettings.imageQuality.name)
                put("bookmarkToastMode", appSettings.bookmarkToastMode.name)
                put("bookmarkRateLimitProtection", appSettings.bookmarkRateLimitProtection)
                put("defaultPrivateBookmark", appSettings.defaultPrivateBookmark)
                put("showCardMetadata", appSettings.showCardMetadata)
                put("hapticFeedback", appSettings.hapticFeedback)
                put("saveFilenameFormat", appSettings.saveFilenameFormat.name)
                put("startTab", appSettings.startTab.name)
                put("defaultSearchTarget", appSettings.defaultSearchTarget.name)
                put("defaultSearchMode", appSettings.defaultSearchMode.name)
                put("deepSearchPages", appSettings.deepSearchPages)
                put("autoHideMutedInBookmarks", appSettings.autoHideMutedInBookmarks)
                put("gridColumns", appSettings.gridColumns)
                put("preferMangaOriginalOrder", appSettings.preferMangaOriginalOrder)
                put("confirmBeforeMute", appSettings.confirmBeforeMute)
                put("githubRepo", appSettings.githubRepo)
                put("autoUpdateCheckEnabled", appSettings.autoUpdateCheckEnabled)
                put("updateCheckIntervalHours", appSettings.updateCheckIntervalHours)
                put("showVisitedBadge", appSettings.showVisitedBadge)
                put("autoBackupEnabled", appSettings.autoBackupEnabled)
            })

            put("themeConfig", themeConfig.toJsonObject())

            put("mutedUsers", JSONArray().apply {
                mutedUsers.forEach { u ->
                    put(JSONObject().apply {
                        put("userId", u.userId)
                        put("userName", u.userName)
                        put("userAccount", u.userAccount)
                        put("avatarUrl", u.avatarUrl)
                        put("mutedAt", u.mutedAt)
                    })
                }
            })

            put("mutedTags", JSONArray().apply {
                mutedTags.forEach { t ->
                    put(JSONObject().apply {
                        put("tagName", t.tagName)
                        put("mutedAt", t.mutedAt)
                    })
                }
            })

            put("mutedIllusts", JSONArray().apply {
                mutedIllusts.forEach { i ->
                    put(JSONObject().apply {
                        put("illustId", i.illustId)
                        put("title", i.title)
                        put("authorId", i.authorId)
                        put("authorName", i.authorName)
                        put("thumbnailUrl", i.thumbnailUrl)
                        put("mutedAt", i.mutedAt)
                    })
                }
            })

            put("userFrequencyWeights", JSONArray().apply {
                weights.forEach { w ->
                    put(JSONObject().apply {
                        put("userId", w.userId)
                        put("userName", w.userName)
                        put("userAccount", w.userAccount)
                        put("avatarUrl", w.avatarUrl)
                        put("weightPercent", w.weightPercent)
                        put("updatedAt", w.updatedAt)
                    })
                }
            })
        }

        val summary = BackupSummary(
            mutedUsersCount = mutedUsers.size,
            mutedTagsCount = mutedTags.size,
            mutedIllustsCount = mutedIllusts.size,
            frequencyWeightsCount = weights.size,
            filterOptions = filterOptions,
            appSettings = appSettings,
            themeConfig = themeConfig
        )
        return root to summary
    }

    private suspend fun restoreBackupFromText(
        text: String,
        database: AppDatabase,
        preferencesManager: AppPreferencesManager,
        currentFilter: FilterOptions,
        currentSettings: AppSettings,
        currentTheme: ThemeConfig
    ): BackupSummary {
        if (text.length > 10 * 1024 * 1024) {
            error("ファイルサイズが大きすぎます")
        }
        val root = JSONObject(text)
        if (root.optString("app") != "PxEsora") {
            error("PxEsoraのバックアップファイルではありません")
        }

        val restoredFilter = root.optJSONObject("filterOptions")?.let { f ->
            val negSet = mutableSetOf<String>()
            f.optJSONArray("negativeTags")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val tag = arr.optString(i, "").trim()
                    if (tag.isNotEmpty()) negSet.add(tag)
                }
            }
            FilterOptions(
                sortOrder = enumOrDefault(f.optString("sortOrder"), currentFilter.sortOrder),
                minBookmarks = f.optInt("minBookmarks", currentFilter.minBookmarks).coerceAtLeast(0),
                minViews = f.optInt("minViews", currentFilter.minViews).coerceAtLeast(0),
                aspectRatio = enumOrDefault(f.optString("aspectRatio"), currentFilter.aspectRatio),
                illustType = enumOrDefault(f.optString("illustType"), currentFilter.illustType),
                pageFilter = enumOrDefault(f.optString("pageFilter"), currentFilter.pageFilter),
                aiFilter = enumOrDefault(f.optString("aiFilter"), currentFilter.aiFilter),
                timeRange = enumOrDefault(f.optString("timeRange"), currentFilter.timeRange),
                bookmarkStatus = enumOrDefault(f.optString("bookmarkStatus"), currentFilter.bookmarkStatus),
                negativeTags = negSet,
                exactTagMatch = f.optBoolean("exactTagMatch", currentFilter.exactTagMatch),
                safeModeOnly = f.optBoolean("safeModeOnly", currentFilter.safeModeOnly),
                regionFilter = enumOrDefault(f.optString("regionFilter"), currentFilter.regionFilter),
                strictRegionFilter = f.optBoolean("strictRegionFilter", currentFilter.strictRegionFilter)
            )
        } ?: currentFilter

        val restoredSettings = root.optJSONObject("appSettings")?.let { s ->
            AppSettings(
                imageQuality = enumOrDefault(s.optString("imageQuality"), currentSettings.imageQuality),
                bookmarkToastMode = enumOrDefault(s.optString("bookmarkToastMode"), currentSettings.bookmarkToastMode),
                bookmarkRateLimitProtection = s.optBoolean("bookmarkRateLimitProtection", currentSettings.bookmarkRateLimitProtection),
                defaultPrivateBookmark = s.optBoolean("defaultPrivateBookmark", currentSettings.defaultPrivateBookmark),
                showCardMetadata = s.optBoolean("showCardMetadata", currentSettings.showCardMetadata),
                hapticFeedback = s.optBoolean("hapticFeedback", currentSettings.hapticFeedback),
                saveFilenameFormat = enumOrDefault(s.optString("saveFilenameFormat"), currentSettings.saveFilenameFormat),
                startTab = enumOrDefault(s.optString("startTab"), currentSettings.startTab),
                defaultSearchTarget = enumOrDefault(s.optString("defaultSearchTarget"), currentSettings.defaultSearchTarget),
                defaultSearchMode = enumOrDefault(s.optString("defaultSearchMode"), currentSettings.defaultSearchMode),
                deepSearchPages = s.optInt("deepSearchPages", currentSettings.deepSearchPages).coerceIn(1, 6),
                autoHideMutedInBookmarks = s.optBoolean("autoHideMutedInBookmarks", currentSettings.autoHideMutedInBookmarks),
                gridColumns = s.optInt("gridColumns", currentSettings.gridColumns).coerceIn(2, 3),
                preferMangaOriginalOrder = s.optBoolean("preferMangaOriginalOrder", currentSettings.preferMangaOriginalOrder),
                confirmBeforeMute = s.optBoolean("confirmBeforeMute", currentSettings.confirmBeforeMute),
                githubRepo = s.optString("githubRepo", currentSettings.githubRepo),
                autoUpdateCheckEnabled = s.optBoolean("autoUpdateCheckEnabled", currentSettings.autoUpdateCheckEnabled),
                updateCheckIntervalHours = s.optInt("updateCheckIntervalHours", currentSettings.updateCheckIntervalHours),
                lastUpdateCheckAt = currentSettings.lastUpdateCheckAt,
                dismissedVersionTag = currentSettings.dismissedVersionTag,
                showVisitedBadge = s.optBoolean("showVisitedBadge", currentSettings.showVisitedBadge),
                autoBackupEnabled = s.optBoolean("autoBackupEnabled", currentSettings.autoBackupEnabled),
                lastAutoBackupAt = currentSettings.lastAutoBackupAt
            )
        } ?: currentSettings

        val restoredTheme = root.optJSONObject("themeConfig")?.let {
            ThemeConfig.fromJsonObject(it, currentTheme)
        } ?: currentTheme

        preferencesManager.saveFilterOptions(restoredFilter)
        preferencesManager.saveAppSettings(restoredSettings)
        preferencesManager.saveThemeConfig(restoredTheme)

        val muteDao = database.muteDao()
        var usersCount = 0
        root.optJSONArray("mutedUsers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optLong("userId", 0L)
                if (id <= 0L) continue
                muteDao.insertMutedUser(
                    MutedUserEntity(
                        userId = id,
                        userName = o.optString("userName", "ID:$id"),
                        userAccount = o.optString("userAccount", ""),
                        avatarUrl = o.optString("avatarUrl", ""),
                        mutedAt = o.optLong("mutedAt", System.currentTimeMillis())
                    )
                )
                usersCount++
            }
        }

        var tagsCount = 0
        root.optJSONArray("mutedTags")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("tagName", "").trim()
                if (name.isEmpty()) continue
                muteDao.insertMutedTag(
                    MutedTagEntity(
                        tagName = name,
                        mutedAt = o.optLong("mutedAt", System.currentTimeMillis())
                    )
                )
                tagsCount++
            }
        }

        var illustsCount = 0
        root.optJSONArray("mutedIllusts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optLong("illustId", 0L)
                if (id <= 0L) continue
                muteDao.insertMutedIllust(
                    MutedIllustEntity(
                        illustId = id,
                        title = o.optString("title", ""),
                        authorId = o.optLong("authorId", 0L),
                        authorName = o.optString("authorName", ""),
                        thumbnailUrl = o.optString("thumbnailUrl", ""),
                        mutedAt = o.optLong("mutedAt", System.currentTimeMillis())
                    )
                )
                illustsCount++
            }
        }

        var weightsCount = 0
        root.optJSONArray("userFrequencyWeights")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optLong("userId", 0L)
                if (id <= 0L) continue
                muteDao.insertUserFrequencyWeight(
                    UserFrequencyWeightEntity(
                        userId = id,
                        userName = o.optString("userName", "ID:$id"),
                        userAccount = o.optString("userAccount", ""),
                        avatarUrl = o.optString("avatarUrl", ""),
                        weightPercent = o.optInt("weightPercent", 50).coerceIn(10, 100),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                weightsCount++
            }
        }

        return BackupSummary(
            mutedUsersCount = usersCount,
            mutedTagsCount = tagsCount,
            mutedIllustsCount = illustsCount,
            frequencyWeightsCount = weightsCount,
            filterOptions = restoredFilter,
            appSettings = restoredSettings,
            themeConfig = restoredTheme
        )
    }

    /**
     * Exports settings, filters, mute lists, and author frequency weights to JSON.
     * Deliberately excludes OAuth tokens and account credentials.
     */
    suspend fun exportBackupJson(
        context: Context,
        targetUri: Uri,
        filterOptions: FilterOptions,
        appSettings: AppSettings,
        database: AppDatabase,
        themeConfig: ThemeConfig = ThemeConfig()
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val (root, summary) = buildBackupJsonPayload(
                filterOptions = filterOptions,
                appSettings = appSettings,
                database = database,
                themeConfig = themeConfig
            )
            val output = context.contentResolver.openOutputStream(targetUri)
                ?: error("書き出し先を開けませんでした")
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
                writer.flush()
            }
            summary
        }
    }

    suspend fun importBackupJson(
        context: Context,
        sourceUri: Uri,
        database: AppDatabase,
        preferencesManager: AppPreferencesManager,
        currentFilter: FilterOptions,
        currentSettings: AppSettings,
        currentTheme: ThemeConfig = ThemeConfig()
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: error("バックアップファイルを開けませんでした")
            val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            restoreBackupFromText(
                text = text,
                database = database,
                preferencesManager = preferencesManager,
                currentFilter = currentFilter,
                currentSettings = currentSettings,
                currentTheme = currentTheme
            )
        }
    }

    /**
     * Writes an automatic rolling backup snapshot into internal storage (filesDir/auto_backups)
     * and mirrors the latest snapshot to Downloads/PxEsora/PxEsora_auto_backup.json on Android 10+.
     * Zero storage permissions required.
     */
    suspend fun performAutoBackup(
        context: Context,
        filterOptions: FilterOptions,
        appSettings: AppSettings,
        database: AppDatabase,
        themeConfig: ThemeConfig = ThemeConfig()
    ): Result<AutoBackupInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val (root, summary) = buildBackupJsonPayload(
                filterOptions = filterOptions,
                appSettings = appSettings,
                database = database,
                themeConfig = themeConfig,
                exportedAt = now
            )
            val jsonText = root.toString(2)
            val backupDir = File(context.filesDir, AUTO_BACKUP_DIR).apply { mkdirs() }

            val latestFile = File(backupDir, AUTO_BACKUP_LATEST_FILE)
            latestFile.writeText(jsonText, Charsets.UTF_8)

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
            val snapshotFile = File(backupDir, "auto_backup_$stamp.json")
            snapshotFile.writeText(jsonText, Charsets.UTF_8)

            // Keep only the newest MAX_TIMED_SNAPSHOTS timestamped snapshots
            val timedFiles = backupDir.listFiles { file ->
                file.isFile &&
                    file.name.startsWith("auto_backup_") &&
                    file.name != AUTO_BACKUP_LATEST_FILE &&
                    file.name.endsWith(".json")
            }?.sortedByDescending { it.lastModified() } ?: emptyList()
            timedFiles.drop(MAX_TIMED_SNAPSHOTS).forEach { oldFile ->
                runCatching { oldFile.delete() }
            }

            val publicCopied = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mirrorToPublicDownloads(context, jsonText)
            } else {
                false
            }

            val remainingTimedCount = timedFiles.size.coerceAtMost(MAX_TIMED_SNAPSHOTS).coerceAtLeast(1)
            AutoBackupInfo(
                timestampMs = now,
                snapshotCount = remainingTimedCount,
                fileSizeBytes = latestFile.length(),
                hasPublicDownloadsCopy = publicCopied,
                summaryText = formatSummaryText(summary)
            )
        }
    }

    suspend fun getLatestAutoBackupInfo(context: Context): AutoBackupInfo? = withContext(Dispatchers.IO) {
        val backupDir = File(context.filesDir, AUTO_BACKUP_DIR)
        if (!backupDir.exists()) return@withContext null

        val timedFiles = backupDir.listFiles { file ->
            file.isFile &&
                file.name.startsWith("auto_backup_") &&
                file.name != AUTO_BACKUP_LATEST_FILE &&
                file.name.endsWith(".json")
        }?.sortedByDescending { it.lastModified() } ?: emptyList()

        val latestFile = File(backupDir, AUTO_BACKUP_LATEST_FILE).takeIf { it.exists() && it.length() > 0L }
            ?: timedFiles.firstOrNull()
            ?: return@withContext null

        val parsed = runCatching { JSONObject(latestFile.readText(Charsets.UTF_8)) }.getOrNull()
        val exportedAt = parsed?.optLong("exportedAt", 0L)?.takeIf { it > 0L } ?: latestFile.lastModified()
        val usersCount = parsed?.optJSONArray("mutedUsers")?.length() ?: 0
        val tagsCount = parsed?.optJSONArray("mutedTags")?.length() ?: 0
        val illustsCount = parsed?.optJSONArray("mutedIllusts")?.length() ?: 0
        val weightsCount = parsed?.optJSONArray("userFrequencyWeights")?.length() ?: 0

        val hasPublic = !context.getSharedPreferences(AUTO_BACKUP_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MEDIASTORE_URI, null)
            .isNullOrBlank()

        AutoBackupInfo(
            timestampMs = exportedAt,
            snapshotCount = timedFiles.size.coerceAtLeast(1),
            fileSizeBytes = latestFile.length(),
            hasPublicDownloadsCopy = hasPublic,
            summaryText = "ユーザー${usersCount}/タグ${tagsCount}/作品${illustsCount}/頻度${weightsCount}件"
        )
    }

    suspend fun restoreLatestAutoBackup(
        context: Context,
        database: AppDatabase,
        preferencesManager: AppPreferencesManager,
        currentFilter: FilterOptions,
        currentSettings: AppSettings,
        currentTheme: ThemeConfig = ThemeConfig()
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = File(context.filesDir, AUTO_BACKUP_DIR)
            val latestFile = File(backupDir, AUTO_BACKUP_LATEST_FILE).takeIf { it.exists() && it.length() > 0L }
                ?: backupDir.listFiles { file ->
                    file.isFile && file.name.startsWith("auto_backup_") && file.name.endsWith(".json")
                }?.maxByOrNull { it.lastModified() }

            val text = if (latestFile != null) {
                latestFile.readText(Charsets.UTF_8)
            } else {
                readPublicDownloadsBackup(context)
                    ?: error("自動バックアップがまだ作成されていません")
            }

            restoreBackupFromText(
                text = text,
                database = database,
                preferencesManager = preferencesManager,
                currentFilter = currentFilter,
                currentSettings = currentSettings,
                currentTheme = currentTheme
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mirrorToPublicDownloads(context: Context, jsonText: String): Boolean {
        val prefs = context.getSharedPreferences(AUTO_BACKUP_PREFS, Context.MODE_PRIVATE)
        val resolver = context.contentResolver
        val existingUriStr = prefs.getString(KEY_MEDIASTORE_URI, null)

        // Try updating the existing app-owned Downloads file so we don't duplicate files
        if (!existingUriStr.isNullOrBlank()) {
            val updated = runCatching {
                val uri = Uri.parse(existingUriStr)
                resolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                    out.flush()
                    true
                } ?: false
            }.getOrDefault(false)
            if (updated) return true
        }

        // Insert a fresh MediaStore Downloads entry (zero-permission scoped storage)
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, PUBLIC_BACKUP_FILENAME)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PxEsora")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val newUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false

            val written = runCatching {
                resolver.openOutputStream(newUri, "wt")?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                    out.flush()
                }
                true
            }.getOrDefault(false)

            if (written) {
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(newUri, finalizeValues, null, null)
                prefs.edit().putString(KEY_MEDIASTORE_URI, newUri.toString()).apply()
                true
            } else {
                runCatching { resolver.delete(newUri, null, null) }
                false
            }
        }.getOrDefault(false)
    }

    private fun readPublicDownloadsBackup(context: Context): String? {
        val prefs = context.getSharedPreferences(AUTO_BACKUP_PREFS, Context.MODE_PRIVATE)
        val uriStr = prefs.getString(KEY_MEDIASTORE_URI, null) ?: return null
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(uriStr))
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
        }.getOrNull()
    }

    private fun formatSummaryText(summary: BackupSummary): String {
        return "ユーザー${summary.mutedUsersCount}/タグ${summary.mutedTagsCount}/作品${summary.mutedIllustsCount}/頻度${summary.frequencyWeightsCount}件"
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrEmpty()) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
