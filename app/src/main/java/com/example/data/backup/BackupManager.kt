package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferencesManager
import com.example.data.local.MutedIllustEntity
import com.example.data.local.MutedTagEntity
import com.example.data.local.MutedUserEntity
import com.example.data.local.UserFrequencyWeightEntity
import com.example.data.model.AiFilter
import com.example.data.model.AppSettings
import com.example.data.model.AspectRatioFilter
import com.example.data.model.BookmarkStatusFilter
import com.example.data.model.BookmarkToastMode
import com.example.data.model.FilterOptions
import com.example.data.model.IllustTypeFilter
import com.example.data.model.ImageQuality
import com.example.data.model.PageFilter
import com.example.data.model.SaveFilenameFormat
import com.example.data.model.SearchMode
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.StartTabOption
import com.example.data.model.ThemeConfig
import com.example.data.model.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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

object BackupManager {

    private const val BACKUP_SCHEMA_VERSION = 1

    fun defaultBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "PxEsora_backup_$stamp.json"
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
            val muteDao = database.muteDao()
            val mutedUsers = muteDao.getAllMutedUsers().first()
            val mutedTags = muteDao.getAllMutedTags().first()
            val mutedIllusts = muteDao.getAllMutedIllusts().first()
            val weights = muteDao.getUserFrequencyWeightsOnce()

            val root = JSONObject().apply {
                put("app", "PxEsora")
                put("schemaVersion", BACKUP_SCHEMA_VERSION)
                put("exportedAt", System.currentTimeMillis())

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

            val output = context.contentResolver.openOutputStream(targetUri)
                ?: error("書き出し先を開けませんでした")
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
                writer.flush()
            }

            BackupSummary(
                mutedUsersCount = mutedUsers.size,
                mutedTagsCount = mutedTags.size,
                mutedIllustsCount = mutedIllusts.size,
                frequencyWeightsCount = weights.size,
                filterOptions = filterOptions,
                appSettings = appSettings,
                themeConfig = themeConfig
            )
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
                    safeModeOnly = f.optBoolean("safeModeOnly", currentFilter.safeModeOnly)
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
                    showVisitedBadge = s.optBoolean("showVisitedBadge", currentSettings.showVisitedBadge)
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

            BackupSummary(
                mutedUsersCount = usersCount,
                mutedTagsCount = tagsCount,
                mutedIllustsCount = illustsCount,
                frequencyWeightsCount = weightsCount,
                filterOptions = restoredFilter,
                appSettings = restoredSettings,
                themeConfig = restoredTheme
            )
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrEmpty()) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
