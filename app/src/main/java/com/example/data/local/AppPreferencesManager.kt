package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiFilter
import com.example.data.model.AppSettings
import com.example.data.model.AspectRatioFilter
import com.example.data.model.BookmarkStatusFilter
import com.example.data.model.BookmarkToastMode
import com.example.data.model.FilterOptions
import com.example.data.model.IllustTypeFilter
import com.example.data.model.ImageQuality
import com.example.data.model.PageFilter
import com.example.data.model.RegionFilter
import com.example.data.model.SaveFilenameFormat
import com.example.data.model.SearchMode
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.StartTabOption
import com.example.data.model.ThemeConfig
import com.example.data.model.TimeRangeFilter
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private val Context.settingsDataStore by preferencesDataStore(name = "pxesora_settings_prefs")

class AppPreferencesManager(private val context: Context) {

    // FilterOptions keys
    private val KEY_SAFE_MODE = booleanPreferencesKey("safe_mode_only")
    private val KEY_AI_FILTER = stringPreferencesKey("ai_filter")
    private val KEY_SORT_ORDER = stringPreferencesKey("sort_order")
    private val KEY_MIN_BOOKMARKS = intPreferencesKey("min_bookmarks")
    private val KEY_MIN_VIEWS = intPreferencesKey("min_views")
    private val KEY_ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
    private val KEY_ILLUST_TYPE = stringPreferencesKey("illust_type")
    private val KEY_PAGE_FILTER = stringPreferencesKey("page_filter")
    private val KEY_TIME_RANGE = stringPreferencesKey("time_range")
    private val KEY_BOOKMARK_STATUS = stringPreferencesKey("bookmark_status")
    private val KEY_EXACT_TAG_MATCH = booleanPreferencesKey("exact_tag_match")
    private val KEY_NEGATIVE_TAGS = stringSetPreferencesKey("negative_tags")
    private val KEY_REGION_FILTER = stringPreferencesKey("region_filter")
    private val KEY_STRICT_REGION_FILTER = booleanPreferencesKey("strict_region_filter")

    // AppSettings keys
    private val KEY_IMAGE_QUALITY = stringPreferencesKey("image_quality")
    private val KEY_BOOKMARK_TOAST_MODE = stringPreferencesKey("bookmark_toast_mode")
    private val KEY_BOOKMARK_RATE_LIMIT = booleanPreferencesKey("bookmark_rate_limit_protection")
    private val KEY_DEFAULT_PRIVATE_BM = booleanPreferencesKey("default_private_bookmark")
    private val KEY_SHOW_CARD_METADATA = booleanPreferencesKey("show_card_metadata")
    private val KEY_HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    private val KEY_SAVE_FILENAME_FORMAT = stringPreferencesKey("save_filename_format")
    private val KEY_START_TAB = stringPreferencesKey("start_tab")
    private val KEY_DEFAULT_SEARCH_TARGET = stringPreferencesKey("default_search_target")
    private val KEY_DEFAULT_SEARCH_MODE = stringPreferencesKey("default_search_mode")
    private val KEY_DEEP_SEARCH_PAGES = intPreferencesKey("deep_search_pages")
    private val KEY_HIDE_MUTED_BM = booleanPreferencesKey("auto_hide_muted_bookmarks")
    private val KEY_GRID_COLUMNS = intPreferencesKey("grid_columns")
    private val KEY_CONFIRM_MUTE = booleanPreferencesKey("confirm_before_mute")
    private val KEY_GITHUB_REPO = stringPreferencesKey("github_repo")
    private val KEY_AUTO_UPDATE_CHECK = booleanPreferencesKey("auto_update_check_enabled")
    private val KEY_UPDATE_INTERVAL_HOURS = intPreferencesKey("update_check_interval_hours")
    private val KEY_LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
    private val KEY_DISMISSED_VERSION_TAG = stringPreferencesKey("dismissed_version_tag")
    private val KEY_THEME_CONFIG = stringPreferencesKey("theme_config_json")
    private val KEY_SHOW_VISITED_BADGE = booleanPreferencesKey("show_visited_badge")
    private val KEY_AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
    private val KEY_LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")

    suspend fun loadFilterOptions(): FilterOptions {
        val prefs = context.settingsDataStore.data.first()
        return FilterOptions(
            sortOrder = enumOrDefault(prefs[KEY_SORT_ORDER], SortOrder.POPULARITY_BOOKMARKS),
            minBookmarks = prefs[KEY_MIN_BOOKMARKS] ?: 0,
            minViews = prefs[KEY_MIN_VIEWS] ?: 0,
            aspectRatio = enumOrDefault(prefs[KEY_ASPECT_RATIO], AspectRatioFilter.ALL),
            illustType = enumOrDefault(prefs[KEY_ILLUST_TYPE], IllustTypeFilter.ALL),
            pageFilter = enumOrDefault(prefs[KEY_PAGE_FILTER], PageFilter.ALL),
            aiFilter = enumOrDefault(prefs[KEY_AI_FILTER], AiFilter.HIDE_AI),
            timeRange = enumOrDefault(prefs[KEY_TIME_RANGE], TimeRangeFilter.ALL),
            bookmarkStatus = enumOrDefault(prefs[KEY_BOOKMARK_STATUS], BookmarkStatusFilter.ALL),
            negativeTags = prefs[KEY_NEGATIVE_TAGS] ?: emptySet(),
            exactTagMatch = prefs[KEY_EXACT_TAG_MATCH] ?: false,
            safeModeOnly = prefs[KEY_SAFE_MODE] ?: true,
            regionFilter = enumOrDefault(prefs[KEY_REGION_FILTER], RegionFilter.ALL),
            strictRegionFilter = prefs[KEY_STRICT_REGION_FILTER] ?: false
        )
    }

    suspend fun saveFilterOptions(options: FilterOptions) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_SAFE_MODE] = options.safeModeOnly
            prefs[KEY_AI_FILTER] = options.aiFilter.name
            prefs[KEY_SORT_ORDER] = options.sortOrder.name
            prefs[KEY_MIN_BOOKMARKS] = options.minBookmarks
            prefs[KEY_MIN_VIEWS] = options.minViews
            prefs[KEY_ASPECT_RATIO] = options.aspectRatio.name
            prefs[KEY_ILLUST_TYPE] = options.illustType.name
            prefs[KEY_PAGE_FILTER] = options.pageFilter.name
            prefs[KEY_TIME_RANGE] = options.timeRange.name
            prefs[KEY_BOOKMARK_STATUS] = options.bookmarkStatus.name
            prefs[KEY_EXACT_TAG_MATCH] = options.exactTagMatch
            prefs[KEY_NEGATIVE_TAGS] = options.negativeTags
            prefs[KEY_REGION_FILTER] = options.regionFilter.name
            prefs[KEY_STRICT_REGION_FILTER] = options.strictRegionFilter
        }
    }

    suspend fun loadAppSettings(): AppSettings {
        val prefs = context.settingsDataStore.data.first()
        return AppSettings(
            imageQuality = enumOrDefault(prefs[KEY_IMAGE_QUALITY], ImageQuality.LARGE),
            bookmarkToastMode = enumOrDefault(prefs[KEY_BOOKMARK_TOAST_MODE], BookmarkToastMode.LATEST_ONLY),
            bookmarkRateLimitProtection = prefs[KEY_BOOKMARK_RATE_LIMIT] ?: true,
            defaultPrivateBookmark = prefs[KEY_DEFAULT_PRIVATE_BM] ?: false,
            showCardMetadata = prefs[KEY_SHOW_CARD_METADATA] ?: true,
            hapticFeedback = prefs[KEY_HAPTIC_FEEDBACK] ?: true,
            saveFilenameFormat = enumOrDefault(prefs[KEY_SAVE_FILENAME_FORMAT], SaveFilenameFormat.ID_TITLE_AUTHOR),
            startTab = enumOrDefault(prefs[KEY_START_TAB], StartTabOption.HOME),
            defaultSearchTarget = enumOrDefault(prefs[KEY_DEFAULT_SEARCH_TARGET], SearchTarget.PARTIAL_TAGS),
            defaultSearchMode = enumOrDefault(prefs[KEY_DEFAULT_SEARCH_MODE], SearchMode.ILLUST),
            deepSearchPages = (prefs[KEY_DEEP_SEARCH_PAGES] ?: 3).coerceIn(1, 6),
            autoHideMutedInBookmarks = prefs[KEY_HIDE_MUTED_BM] ?: false,
            gridColumns = (prefs[KEY_GRID_COLUMNS] ?: 2).coerceIn(2, 3),
            confirmBeforeMute = prefs[KEY_CONFIRM_MUTE] ?: true,
            githubRepo = prefs[KEY_GITHUB_REPO] ?: "morumtool/PxEsora",
            autoUpdateCheckEnabled = prefs[KEY_AUTO_UPDATE_CHECK] ?: true,
            updateCheckIntervalHours = prefs[KEY_UPDATE_INTERVAL_HOURS] ?: 24,
            lastUpdateCheckAt = prefs[KEY_LAST_UPDATE_CHECK_AT] ?: 0L,
            dismissedVersionTag = prefs[KEY_DISMISSED_VERSION_TAG] ?: "",
            showVisitedBadge = prefs[KEY_SHOW_VISITED_BADGE] ?: true,
            autoBackupEnabled = prefs[KEY_AUTO_BACKUP_ENABLED] ?: true,
            lastAutoBackupAt = prefs[KEY_LAST_AUTO_BACKUP_AT] ?: 0L
        )
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_IMAGE_QUALITY] = settings.imageQuality.name
            prefs[KEY_BOOKMARK_TOAST_MODE] = settings.bookmarkToastMode.name
            prefs[KEY_BOOKMARK_RATE_LIMIT] = settings.bookmarkRateLimitProtection
            prefs[KEY_DEFAULT_PRIVATE_BM] = settings.defaultPrivateBookmark
            prefs[KEY_SHOW_CARD_METADATA] = settings.showCardMetadata
            prefs[KEY_HAPTIC_FEEDBACK] = settings.hapticFeedback
            prefs[KEY_SAVE_FILENAME_FORMAT] = settings.saveFilenameFormat.name
            prefs[KEY_START_TAB] = settings.startTab.name
            prefs[KEY_DEFAULT_SEARCH_TARGET] = settings.defaultSearchTarget.name
            prefs[KEY_DEFAULT_SEARCH_MODE] = settings.defaultSearchMode.name
            prefs[KEY_DEEP_SEARCH_PAGES] = settings.deepSearchPages
            prefs[KEY_HIDE_MUTED_BM] = settings.autoHideMutedInBookmarks
            prefs[KEY_GRID_COLUMNS] = settings.gridColumns
            prefs[KEY_CONFIRM_MUTE] = settings.confirmBeforeMute
            prefs[KEY_GITHUB_REPO] = settings.githubRepo
            prefs[KEY_AUTO_UPDATE_CHECK] = settings.autoUpdateCheckEnabled
            prefs[KEY_UPDATE_INTERVAL_HOURS] = settings.updateCheckIntervalHours
            prefs[KEY_LAST_UPDATE_CHECK_AT] = settings.lastUpdateCheckAt
            prefs[KEY_DISMISSED_VERSION_TAG] = settings.dismissedVersionTag
            prefs[KEY_SHOW_VISITED_BADGE] = settings.showVisitedBadge
            prefs[KEY_AUTO_BACKUP_ENABLED] = settings.autoBackupEnabled
            prefs[KEY_LAST_AUTO_BACKUP_AT] = settings.lastAutoBackupAt
        }
    }

    suspend fun loadThemeConfig(): ThemeConfig {
        val prefs = context.settingsDataStore.data.first()
        val raw = prefs[KEY_THEME_CONFIG] ?: return ThemeConfig()
        return runCatching { ThemeConfig.fromJsonObject(JSONObject(raw)) }
            .getOrDefault(ThemeConfig())
    }

    suspend fun saveThemeConfig(config: ThemeConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_THEME_CONFIG] = config.toJsonObject().toString()
        }
    }

    suspend fun resetAll() {
        context.settingsDataStore.edit { it.clear() }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrEmpty()) return default
        return try {
            enumValueOf<T>(name)
        } catch (_: Exception) {
            default
        }
    }
}
