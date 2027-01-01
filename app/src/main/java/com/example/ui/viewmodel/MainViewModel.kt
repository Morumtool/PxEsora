package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.backup.AutoBackupInfo
import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferencesManager
import com.example.data.local.LocalBookmarkEntity
import com.example.data.local.MutedIllustEntity
import com.example.data.local.MutedTagEntity
import com.example.data.local.MutedUserEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.UserFrequencyWeightEntity
import com.example.data.local.ViewingHistoryEntity
import com.example.data.model.AccountProfileStats
import com.example.data.model.AppSettings
import com.example.data.model.Author
import com.example.data.model.BookmarkSortOrder
import com.example.data.model.BookmarkTagItem
import com.example.data.model.BookmarkToastMode
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.IllustComment
import com.example.data.model.IllustRegionClassifier
import com.example.data.model.IllustTypeFilter
import com.example.data.model.PixivUser
import com.example.data.model.RankingMode
import com.example.data.model.RegionFilter
import com.example.data.model.SavedAccountSummary
import com.example.data.model.SearchMode
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.StartTabOption
import com.example.data.model.TagSuggestion
import com.example.data.model.ThemeConfig
import com.example.data.model.TrendingTag
import com.example.data.model.UserSearchResult
import com.example.data.network.MockIllustData
import com.example.data.network.PixivAuthManager
import com.example.data.network.PkceUtil
import com.example.data.repository.PixivRepository
import com.example.data.ugoira.UgoiraRepository
import com.example.data.update.AppUpdateDownloader
import com.example.data.update.DownloadUpdateState
import com.example.data.update.GitHubUpdateChecker
import com.example.data.update.UpdateCheckResult
import com.example.data.update.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class AppTab(val label: String) {
    HOME("ホーム"),
    RANKING("ランキング"),
    SEARCH("検索"),
    BOOKMARKS("ブックマーク"),
    PROFILE("マイページ")
}

enum class HomeFeedMode(val label: String) {
    RECOMMENDED("おすすめ"),
    FOLLOWING("フォロー新着"),
    MANGA("マンガ")
}

enum class BookmarkTabMode(val label: String, val restrict: String) {
    PUBLIC("公開", "public"),
    PRIVATE("非公開", "private")
}

data class UiMessage(
    val text: String,
    val isError: Boolean = false,
    val replacePrevious: Boolean = true,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val authManager = PixivAuthManager(application)
    val preferencesManager = AppPreferencesManager(application)
    private val database = AppDatabase.getInstance(application)
    val repository = PixivRepository(application, authManager, database)
    val ugoiraRepository = UgoiraRepository(application) { authManager.accessToken.value }

    // Deterministic sampling seed bumped on refresh so weighted feeds stay stable during scroll
    private var frequencySeed: Long = System.currentTimeMillis()

    // Current navigation tab
    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    // Home sub-tab (おすすめ / フォロー新着 / マンガ)
    private val _homeFeedMode = MutableStateFlow(HomeFeedMode.RECOMMENDED)
    val homeFeedMode: StateFlow<HomeFeedMode> = _homeFeedMode.asStateFlow()

    // Current logged-in Pixiv user, saved accounts & session readiness
    val currentUser: StateFlow<PixivUser?> = authManager.currentUser
    val savedAccounts: StateFlow<List<SavedAccountSummary>> = authManager.savedAccounts
    val isSessionLoaded: StateFlow<Boolean> = authManager.isSessionLoaded

    // GitHub Releases non-intrusive update check state
    private val _availableUpdate = MutableStateFlow<UpdateInfo?>(null)
    val availableUpdate: StateFlow<UpdateInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _lastUpdateStatus = MutableStateFlow<String?>(null)
    val lastUpdateStatus: StateFlow<String?> = _lastUpdateStatus.asStateFlow()

    private val _downloadUpdateState = MutableStateFlow<DownloadUpdateState>(DownloadUpdateState.Idle)
    val downloadUpdateState: StateFlow<DownloadUpdateState> = _downloadUpdateState.asStateFlow()

    private var downloadUpdateJob: Job? = null

    // Automatic rolling backup state
    private val _autoBackupInfo = MutableStateFlow<AutoBackupInfo?>(null)
    val autoBackupInfo: StateFlow<AutoBackupInfo?> = _autoBackupInfo.asStateFlow()
    private var autoBackupJob: Job? = null

    // Ranking Mode & Optional Historical Date (yyyy-MM-dd)
    private val _rankingMode = MutableStateFlow(RankingMode.DAY)
    val rankingMode: StateFlow<RankingMode> = _rankingMode.asStateFlow()

    private val _selectedRankingDate = MutableStateFlow<String?>(null)
    val selectedRankingDate: StateFlow<String?> = _selectedRankingDate.asStateFlow()

    // Bookmark Tab Mode & Filters
    private val _bookmarkMode = MutableStateFlow(BookmarkTabMode.PUBLIC)
    val bookmarkMode: StateFlow<BookmarkTabMode> = _bookmarkMode.asStateFlow()

    private val _bookmarkSortOrder = MutableStateFlow(BookmarkSortOrder.ADDED_ORDER)
    val bookmarkSortOrder: StateFlow<BookmarkSortOrder> = _bookmarkSortOrder.asStateFlow()

    private val _bookmarkFilterQuery = MutableStateFlow("")
    val bookmarkFilterQuery: StateFlow<String> = _bookmarkFilterQuery.asStateFlow()

    // Persisted Global Filter Options & App Settings
    private val _filterOptions = MutableStateFlow(FilterOptions())
    val filterOptions: StateFlow<FilterOptions> = _filterOptions.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    private val _themeConfig = MutableStateFlow(ThemeConfig())
    val themeConfig: StateFlow<ThemeConfig> = _themeConfig.asStateFlow()

    private val _settingsLoaded = MutableStateFlow(false)

    // Bookmark Queue Status (rate-limit protection)
    val bookmarkQueueCount: StateFlow<Int> = repository.bookmarkQueueCount
    val bookmarkCooldownActive: StateFlow<Boolean> = repository.bookmarkCooldownActive

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchTarget = MutableStateFlow(SearchTarget.PARTIAL_TAGS)
    val searchTarget: StateFlow<SearchTarget> = _searchTarget.asStateFlow()

    private val _searchMode = MutableStateFlow(SearchMode.ILLUST)
    val searchMode: StateFlow<SearchMode> = _searchMode.asStateFlow()

    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched.asStateFlow()

    private val _isDeepSearching = MutableStateFlow(false)
    val isDeepSearching: StateFlow<Boolean> = _isDeepSearching.asStateFlow()

    private val _deepSearchProgress = MutableStateFlow("人気順集計中...")
    val deepSearchProgress: StateFlow<String> = _deepSearchProgress.asStateFlow()

    // Tag Autocomplete & Trending Tags
    private val _tagSuggestions = MutableStateFlow<List<TagSuggestion>>(emptyList())
    val tagSuggestions: StateFlow<List<TagSuggestion>> = _tagSuggestions.asStateFlow()

    private val _trendingTags = MutableStateFlow<List<TrendingTag>>(emptyList())
    val trendingTags: StateFlow<List<TrendingTag>> = _trendingTags.asStateFlow()

    private val _isLoadingTrending = MutableStateFlow(false)
    val isLoadingTrending: StateFlow<Boolean> = _isLoadingTrending.asStateFlow()

    private var autocompleteJob: Job? = null

    // User Search Results
    private val _userSearchResults = MutableStateFlow<List<UserSearchResult>>(emptyList())
    val userSearchResults: StateFlow<List<UserSearchResult>> = _userSearchResults.asStateFlow()

    // Illust Lists & Demo flags
    private val _homeIllusts = MutableStateFlow<List<Illust>>(emptyList())
    val homeIllusts: StateFlow<List<Illust>> = _homeIllusts.asStateFlow()

    private val _rankingIllusts = MutableStateFlow<List<Illust>>(emptyList())
    val rankingIllusts: StateFlow<List<Illust>> = _rankingIllusts.asStateFlow()

    private val _rankingIsDemo = MutableStateFlow(false)
    val rankingIsDemo: StateFlow<Boolean> = _rankingIsDemo.asStateFlow()

    private val _searchIllusts = MutableStateFlow<List<Illust>>(emptyList())
    val searchIllusts: StateFlow<List<Illust>> = _searchIllusts.asStateFlow()

    private val _cloudBookmarks = MutableStateFlow<List<Illust>>(emptyList())
    val cloudBookmarks: StateFlow<List<Illust>> = _cloudBookmarks.asStateFlow()

    // Logged-in account synced data (history, bookmark tags, following list, profile stats)
    private val _bookmarkTags = MutableStateFlow<List<BookmarkTagItem>>(emptyList())
    val bookmarkTags: StateFlow<List<BookmarkTagItem>> = _bookmarkTags.asStateFlow()

    private val _selectedBookmarkTag = MutableStateFlow<String?>(null)
    val selectedBookmarkTag: StateFlow<String?> = _selectedBookmarkTag.asStateFlow()

    private val _accountBrowsingHistory = MutableStateFlow<List<Illust>>(emptyList())
    val accountBrowsingHistory: StateFlow<List<Illust>> = _accountBrowsingHistory.asStateFlow()

    private val _isLoadingAccountHistory = MutableStateFlow(false)
    val isLoadingAccountHistory: StateFlow<Boolean> = _isLoadingAccountHistory.asStateFlow()

    private val _followingUsers = MutableStateFlow<List<UserSearchResult>>(emptyList())
    val followingUsers: StateFlow<List<UserSearchResult>> = _followingUsers.asStateFlow()

    private val _isLoadingFollowing = MutableStateFlow(false)
    val isLoadingFollowing: StateFlow<Boolean> = _isLoadingFollowing.asStateFlow()

    private val _accountStats = MutableStateFlow<AccountProfileStats?>(null)
    val accountStats: StateFlow<AccountProfileStats?> = _accountStats.asStateFlow()

    private var accountMutesSyncedForUserId: Long = 0L
    private var lastLoadedUserId: Long = 0L

    // Pagination cursors
    private var homeNextUrl: String? = null
    private var rankingNextUrl: String? = null
    private var searchNextUrl: String? = null
    private var userSearchNextUrl: String? = null
    private var bookmarksNextUrl: String? = null
    private var accountHistoryNextUrl: String? = null
    private var followingNextUrl: String? = null
    private var isLoadingMoreHome = false
    private var isLoadingMoreRanking = false
    private var isLoadingMoreSearch = false
    private var isLoadingMoreUsers = false
    private var isLoadingMoreBookmarks = false
    private var isLoadingMoreHistory = false
    private var isLoadingMoreFollowing = false
    private var loadHomeJob: Job? = null
    private var loadRankingJob: Job? = null
    private var searchJob: Job? = null
    private var refreshAllJob: Job? = null
    private var homeLoadSeq = 0L
    private var rankingLoadSeq = 0L
    private var searchLoadSeq = 0L

    private val _isSwitchingAccount = MutableStateFlow(false)
    val isSwitchingAccount: StateFlow<Boolean> = _isSwitchingAccount.asStateFlow()

    // Selected Illust & Author detail overlays
    private val _selectedIllust = MutableStateFlow<Illust?>(null)
    val selectedIllust: StateFlow<Illust?> = _selectedIllust.asStateFlow()

    private val _detailBrowseQueue = MutableStateFlow<List<Illust>>(emptyList())
    val detailBrowseQueue: StateFlow<List<Illust>> = _detailBrowseQueue.asStateFlow()

    private val _relatedIllusts = MutableStateFlow<List<Illust>>(emptyList())
    val relatedIllusts: StateFlow<List<Illust>> = _relatedIllusts.asStateFlow()

    private val _illustComments = MutableStateFlow<List<IllustComment>>(emptyList())
    val illustComments: StateFlow<List<IllustComment>> = _illustComments.asStateFlow()

    private val _isLoadingComments = MutableStateFlow(false)
    val isLoadingComments: StateFlow<Boolean> = _isLoadingComments.asStateFlow()

    private val _commentsHasMore = MutableStateFlow(false)
    val commentsHasMore: StateFlow<Boolean> = _commentsHasMore.asStateFlow()

    private var commentsNextUrl: String? = null
    private var isLoadingMoreComments = false

    private val _selectedAuthor = MutableStateFlow<Author?>(null)
    val selectedAuthor: StateFlow<Author?> = _selectedAuthor.asStateFlow()

    private val _authorRawIllusts = MutableStateFlow<List<Illust>>(emptyList())
    private val _authorIllusts = MutableStateFlow<List<Illust>>(emptyList())
    val authorIllusts: StateFlow<List<Illust>> = _authorIllusts.asStateFlow()

    private val _authorSearchQuery = MutableStateFlow("")
    val authorSearchQuery: StateFlow<String> = _authorSearchQuery.asStateFlow()

    private val _authorSearchTarget = MutableStateFlow(SearchTarget.PARTIAL_TAGS)
    val authorSearchTarget: StateFlow<SearchTarget> = _authorSearchTarget.asStateFlow()

    private val _authorFilterOptions = MutableStateFlow(FilterOptions(sortOrder = SortOrder.NEWEST))
    val authorFilterOptions: StateFlow<FilterOptions> = _authorFilterOptions.asStateFlow()

    private val _authorTagSuggestions = MutableStateFlow<List<TagSuggestion>>(emptyList())
    val authorTagSuggestions: StateFlow<List<TagSuggestion>> = _authorTagSuggestions.asStateFlow()

    private val _authorTopTags = MutableStateFlow<List<Pair<String, Int>>>(emptyList())
    val authorTopTags: StateFlow<List<Pair<String, Int>>> = _authorTopTags.asStateFlow()

    private val _authorHasMore = MutableStateFlow(false)
    val authorHasMore: StateFlow<Boolean> = _authorHasMore.asStateFlow()

    private val _isLoadingMoreAuthor = MutableStateFlow(false)
    val isLoadingMoreAuthor: StateFlow<Boolean> = _isLoadingMoreAuthor.asStateFlow()

    private val _authorLoadedCount = MutableStateFlow(0)
    val authorLoadedCount: StateFlow<Int> = _authorLoadedCount.asStateFlow()

    private var authorIllustNextUrl: String? = null
    private var authorMangaNextUrl: String? = null
    private var authorAutocompleteJob: Job? = null

    private val _isLoadingAuthor = MutableStateFlow(false)
    val isLoadingAuthor: StateFlow<Boolean> = _isLoadingAuthor.asStateFlow()

    // Loading & Pull-to-refresh states
    private val _isLoadingHome = MutableStateFlow(false)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    private val _isLoadingRanking = MutableStateFlow(false)
    val isLoadingRanking: StateFlow<Boolean> = _isLoadingRanking.asStateFlow()

    private val _isLoadingBookmarks = MutableStateFlow(false)
    val isLoadingBookmarks: StateFlow<Boolean> = _isLoadingBookmarks.asStateFlow()

    // Snackbars / Toast events (extraBufferCapacity prevents blocking rapid emits)
    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    // Rapid bookmark message collapsing tracker
    private var lastBookmarkToastTime = 0L
    private var rapidBookmarkStreak = 0

    // Room-backed persistent flows
    val mutedUsers: StateFlow<List<MutedUserEntity>> = repository.mutedUsers
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val mutedTags: StateFlow<List<MutedTagEntity>> = repository.mutedTags
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val mutedIllusts: StateFlow<List<MutedIllustEntity>> = repository.mutedIllusts
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val userFrequencyWeights: StateFlow<List<UserFrequencyWeightEntity>> = repository.userFrequencyWeights
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val userFrequencyWeightMap: StateFlow<Map<Long, Int>> = repository.userFrequencyWeightMap
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    val mutedIllustIds: StateFlow<Set<Long>> = repository.mutedIllustIds
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    val viewingHistory: StateFlow<List<ViewingHistoryEntity>> = repository.viewingHistory
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val visitedIllustIds: StateFlow<Set<Long>> = repository.viewingHistory
        .map { list -> list.map { it.illustId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.searchHistory
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val localBookmarks: StateFlow<List<LocalBookmarkEntity>> = repository.localBookmarks
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _followedAuthorIds = MutableStateFlow<Set<Long>>(emptySet())
    val followedAuthorIds: StateFlow<Set<Long>> = _followedAuthorIds.asStateFlow()

    // Cache of loaded artworks so history/bookmarks/random jump work seamlessly
    private val illustCache = mutableMapOf<Long, Illust>()

    init {
        // 1. Load persisted FilterOptions and AppSettings BEFORE fetching feeds
        viewModelScope.launch {
            val savedFilter = preferencesManager.loadFilterOptions()
            val savedSettings = preferencesManager.loadAppSettings()
            val savedTheme = preferencesManager.loadThemeConfig()
            _filterOptions.value = savedFilter
            _appSettings.value = savedSettings
            _themeConfig.value = savedTheme
            _searchTarget.value = savedSettings.defaultSearchTarget
            _searchMode.value = savedSettings.defaultSearchMode
            repository.rateLimitProtectionEnabled = savedSettings.bookmarkRateLimitProtection
            repository.saveFilenameFormat = savedSettings.saveFilenameFormat

            when (savedSettings.startTab) {
                StartTabOption.HOME -> _currentTab.value = AppTab.HOME
                StartTabOption.FOLLOWING -> {
                    _currentTab.value = AppTab.HOME
                    _homeFeedMode.value = HomeFeedMode.FOLLOWING
                }
                StartTabOption.RANKING -> _currentTab.value = AppTab.RANKING
                StartTabOption.MANGA -> {
                    _currentTab.value = AppTab.HOME
                    _homeFeedMode.value = HomeFeedMode.MANGA
                }
                StartTabOption.SEARCH -> _currentTab.value = AppTab.SEARCH
                StartTabOption.BOOKMARKS -> _currentTab.value = AppTab.BOOKMARKS
            }
            _settingsLoaded.value = true

            // Load auto-backup status and ensure a fresh rolling snapshot if enabled
            val latestBackup = BackupManager.getLatestAutoBackupInfo(getApplication())
            _autoBackupInfo.value = latestBackup
            if (savedSettings.autoBackupEnabled) {
                val backupStaleMs = 6L * 60L * 60L * 1000L
                val lastAt = latestBackup?.timestampMs ?: savedSettings.lastAutoBackupAt
                if (latestBackup == null || System.currentTimeMillis() - lastAt >= backupStaleMs) {
                    performAutoBackupInternal(showSuccessToast = false)
                }
            }

            // Quiet, non-intrusive auto-update check only if enabled & interval elapsed
            if (savedSettings.autoUpdateCheckEnabled && savedSettings.updateCheckIntervalHours > 0) {
                val intervalMs = savedSettings.updateCheckIntervalHours.toLong() * 60L * 60L * 1000L
                val elapsed = System.currentTimeMillis() - savedSettings.lastUpdateCheckAt
                if (elapsed >= intervalMs && GitHubUpdateChecker.normalizeRepoPath(savedSettings.githubRepo).isNotEmpty()) {
                    checkForUpdates(manual = false)
                }
            }
        }

        // 2. React to BOTH settings load completion AND auth session load/login/logout
        viewModelScope.launch {
            combine(_settingsLoaded, authManager.authVersion) { ready, version ->
                ready to version
            }.collect { (ready, version) ->
                if (ready && version > 0) {
                    refreshAllTabs()
                }
            }
        }

        // 3. Re-filter when muted users/tags/illusts or frequency weights change (skip initial emission)
        viewModelScope.launch {
            combine(
                repository.mutedUserIds,
                repository.mutedTagNames,
                repository.mutedIllustIds,
                repository.userFrequencyWeightMap
            ) { u, t, i, w -> listOf(u, t, i, w) }
                .drop(1)
                .collect {
                    recomputeAuthorFilteredList()
                    refreshAllTabs()
                }
        }
    }

    private fun cacheIllusts(list: List<Illust>) {
        list.forEach { illust ->
            illustCache[illust.id] = illust
            if (illust.author.isFollowed) {
                _followedAuthorIds.value = _followedAuthorIds.value + illust.author.id
            }
        }
    }

    fun findIllustById(id: Long): Illust? {
        return illustCache[id] ?: MockIllustData.sampleIllusts.find { it.id == id }
    }

    fun getAllCachedIllusts(): List<Illust> {
        return (illustCache.values + MockIllustData.sampleIllusts).distinctBy { it.id }
    }

    fun refreshAllTabs() {
        refreshAllJob?.cancel()
        refreshAllJob = viewModelScope.launch {
            frequencySeed = System.currentTimeMillis()
            val uid = authManager.getCurrentUserId()
            if (lastLoadedUserId != 0L && uid != lastLoadedUserId) {
                clearAccountState(clearFeeds = true)
                repository.clearLocalBookmarks()
            }
            lastLoadedUserId = uid
            loadHome()
            loadRankings()
            loadTrendingTags()
            if (authManager.isUserLoggedIn()) {
                loadBookmarks()
                loadBookmarkTags()
                loadAccountHistory()
                loadFollowingUsers()
                loadAccountProfileStats()
                if (uid > 0L && accountMutesSyncedForUserId != uid) {
                    accountMutesSyncedForUserId = uid
                    syncAccountMutes(showToast = false)
                }
            } else {
                clearAccountState(clearFeeds = true)
                repository.clearLocalBookmarks()
            }
            if (_hasSearched.value) {
                executeSearch(_searchQuery.value, recordHistory = false)
            }
        }
    }

    fun syncAllAccountData() {
        if (!authManager.isUserLoggedIn()) {
            emitMessage("pixivアカウントにログインしてください", true)
            return
        }
        loadBookmarks()
        loadBookmarkTags()
        loadAccountHistory()
        loadFollowingUsers()
        loadAccountProfileStats()
        syncAccountMutes(showToast = true)
    }

    private fun clearAccountState(clearFeeds: Boolean = false) {
        repository.clearPendingBookmarks()
        _cloudBookmarks.value = emptyList()
        _bookmarkTags.value = emptyList()
        _selectedBookmarkTag.value = null
        _accountBrowsingHistory.value = emptyList()
        _followingUsers.value = emptyList()
        _accountStats.value = null
        _followedAuthorIds.value = emptySet()
        accountMutesSyncedForUserId = 0L
        bookmarksNextUrl = null
        accountHistoryNextUrl = null
        followingNextUrl = null
        isLoadingMoreBookmarks = false
        isLoadingMoreHistory = false
        isLoadingMoreFollowing = false
        if (clearFeeds) {
            loadHomeJob?.cancel()
            loadRankingJob?.cancel()
            searchJob?.cancel()
            illustCache.clear()
            _homeIllusts.value = emptyList()
            _rankingIllusts.value = emptyList()
            _searchIllusts.value = emptyList()
            _userSearchResults.value = emptyList()
            _selectedIllust.value = null
            _detailBrowseQueue.value = emptyList()
            _relatedIllusts.value = emptyList()
            _illustComments.value = emptyList()
            _isLoadingComments.value = false
            _commentsHasMore.value = false
            commentsNextUrl = null
            _selectedAuthor.value = null
            _authorRawIllusts.value = emptyList()
            _authorIllusts.value = emptyList()
            _authorTopTags.value = emptyList()
            _authorLoadedCount.value = 0
            _authorHasMore.value = false
            _isLoadingAuthor.value = false
            _isLoadingMoreAuthor.value = false
            authorIllustNextUrl = null
            authorMangaNextUrl = null
            homeNextUrl = null
            rankingNextUrl = null
            searchNextUrl = null
            userSearchNextUrl = null
            isLoadingMoreHome = false
            isLoadingMoreRanking = false
            isLoadingMoreSearch = false
            isLoadingMoreUsers = false
        }
    }

    fun setTab(tab: AppTab) {
        _currentTab.value = tab
        when (tab) {
            AppTab.RANKING -> if (_rankingIllusts.value.isEmpty() || _rankingIsDemo.value) loadRankings()
            AppTab.SEARCH -> if (_trendingTags.value.isEmpty()) loadTrendingTags()
            AppTab.BOOKMARKS -> if (authManager.isUserLoggedIn() && _cloudBookmarks.value.isEmpty()) {
                loadBookmarks()
                loadBookmarkTags()
            }
            AppTab.PROFILE -> if (authManager.isUserLoggedIn()) {
                if (_accountStats.value == null) loadAccountProfileStats()
                if (_followingUsers.value.isEmpty()) loadFollowingUsers()
            }
            else -> Unit
        }
    }

    fun setHomeFeedMode(mode: HomeFeedMode) {
        if (_homeFeedMode.value != mode) {
            _homeFeedMode.value = mode
            loadHome()
        }
    }

    fun setRankingMode(mode: RankingMode) {
        _rankingMode.value = mode
        loadRankings()
    }

    fun setRankingDate(date: String?) {
        val normalized = date?.trim()?.takeIf { it.matches(Regex("""\d{4}-\d{2}-\d{2}""")) }
        _selectedRankingDate.value = normalized
        loadRankings()
    }

    fun shiftRankingDate(days: Int) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Tokyo")
        }
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tokyo"))
        val current = _selectedRankingDate.value
        if (current != null) {
            runCatching { fmt.parse(current) }.getOrNull()?.let { cal.time = it }
        }
        cal.add(Calendar.DAY_OF_MONTH, days)

        val todayStr = fmt.format(Calendar.getInstance(TimeZone.getTimeZone("Asia/Tokyo")).time)
        val nextStr = fmt.format(cal.time)
        when {
            nextStr >= todayStr -> setRankingDate(null)
            nextStr < "2007-09-13" -> setRankingDate("2007-09-13")
            else -> setRankingDate(nextStr)
        }
    }

    fun setBookmarkMode(mode: BookmarkTabMode) {
        _bookmarkMode.value = mode
        _selectedBookmarkTag.value = null
        loadBookmarks()
        loadBookmarkTags()
    }

    fun selectBookmarkTag(tag: String?) {
        _selectedBookmarkTag.value = tag
        loadBookmarks()
    }

    fun setBookmarkSortOrder(order: BookmarkSortOrder) {
        _bookmarkSortOrder.value = order
    }

    fun setBookmarkFilterQuery(query: String) {
        _bookmarkFilterQuery.value = query
    }

    fun setSearchTarget(target: SearchTarget) {
        _searchTarget.value = target
    }

    fun setSearchMode(mode: SearchMode) {
        _searchMode.value = mode
        if (mode == SearchMode.MANGA && !_hasSearched.value) {
            // Let user browse manga right away or keep trending tags visible
            _tagSuggestions.value = emptyList()
        } else if (mode == SearchMode.ID || mode == SearchMode.USER) {
            _tagSuggestions.value = emptyList()
        }
    }

    // --- Persisted FilterOptions & AppSettings ---
    private fun applyFilterImmediatelyToLoadedFeeds(options: FilterOptions) {
        val mutedIds = mutedUsers.value.map { it.userId }.toSet()
        val mutedTagSet = mutedTags.value.map { it.tagName }.toSet()
        val mutedWorks = mutedIllustIds.value
        val weights = userFrequencyWeightMap.value
        val bookmarked = localBookmarks.value.map { it.illustId }.toSet()
        _homeIllusts.value = repository.filterAndSort(
            _homeIllusts.value, options, mutedIds, mutedTagSet, bookmarked,
            mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
        )
        _rankingIllusts.value = repository.filterAndSort(
            _rankingIllusts.value, options, mutedIds, mutedTagSet, bookmarked,
            preserveOriginalOrder = true, mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
        )
        if (_hasSearched.value && _searchMode.value != SearchMode.USER) {
            _searchIllusts.value = repository.filterAndSort(
                _searchIllusts.value, options, mutedIds, mutedTagSet, bookmarked,
                mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
            )
        }
    }

    fun updateFilter(options: FilterOptions) {
        _filterOptions.value = options
        if (options.safeModeOnly && _rankingMode.value.isR18Mode) {
            _rankingMode.value = RankingMode.DAY
        }
        applyFilterImmediatelyToLoadedFeeds(options)
        viewModelScope.launch {
            preferencesManager.saveFilterOptions(options)
        }
        scheduleAutoBackup()
        refreshAllTabs()
    }

    fun updateAppSettings(settings: AppSettings) {
        val newlyEnabled = settings.autoBackupEnabled && !_appSettings.value.autoBackupEnabled
        _appSettings.value = settings
        repository.rateLimitProtectionEnabled = settings.bookmarkRateLimitProtection
        repository.saveFilenameFormat = settings.saveFilenameFormat
        viewModelScope.launch {
            preferencesManager.saveAppSettings(settings)
        }
        if (settings.autoBackupEnabled) {
            scheduleAutoBackup(immediate = newlyEnabled)
        } else {
            autoBackupJob?.cancel()
        }
    }

    fun updateThemeConfig(config: ThemeConfig) {
        _themeConfig.value = config
        viewModelScope.launch {
            preferencesManager.saveThemeConfig(config)
        }
        scheduleAutoBackup()
    }

    fun resetThemeConfig() {
        val defaultTheme = ThemeConfig()
        _themeConfig.value = defaultTheme
        viewModelScope.launch {
            preferencesManager.saveThemeConfig(defaultTheme)
        }
        scheduleAutoBackup()
    }

    // --- GitHub Releases Update Check (Non-intrusive) ---
    fun checkForUpdates(manual: Boolean = false) {
        if (_isCheckingUpdate.value) return
        val settings = _appSettings.value
        val normalizedRepo = GitHubUpdateChecker.normalizeRepoPath(settings.githubRepo)
        if (normalizedRepo.isEmpty()) {
            _lastUpdateStatus.value = "GitHubリポジトリが未設定です"
            if (manual) emitMessage("GitHubリポジトリ（owner/repo）を設定してください", isError = true)
            return
        }

        viewModelScope.launch {
            _isCheckingUpdate.value = true
            try {
                val result = GitHubUpdateChecker.checkLatestRelease(
                    rawRepoPath = normalizedRepo,
                    currentVersionName = BuildConfig.VERSION_NAME
                )
                val now = System.currentTimeMillis()
                val updatedSettings = _appSettings.value.copy(lastUpdateCheckAt = now)
                _appSettings.value = updatedSettings
                preferencesManager.saveAppSettings(updatedSettings)

                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val info = result.info
                        val isSkipped = !manual && info.tagName == updatedSettings.dismissedVersionTag
                        _lastUpdateStatus.value = "新バージョン ${info.tagName} があります"
                        if (!isSkipped) {
                            _availableUpdate.value = info
                            if (manual) {
                                emitMessage("新バージョン ${info.tagName} が見つかりました")
                            }
                        } else if (manual) {
                            _availableUpdate.value = info
                            emitMessage("新バージョン ${info.tagName} が見つかりました")
                        }
                    }
                    is UpdateCheckResult.UpToDate -> {
                        _availableUpdate.value = null
                        _lastUpdateStatus.value = "最新バージョンです (v${BuildConfig.VERSION_NAME})"
                        if (manual) emitMessage("最新バージョン (v${BuildConfig.VERSION_NAME}) を使用中です")
                    }
                    is UpdateCheckResult.NotConfigured -> {
                        _lastUpdateStatus.value = "GitHubリポジトリが未設定です"
                        if (manual) emitMessage("GitHubリポジトリを設定してください", isError = true)
                    }
                    is UpdateCheckResult.NotFound -> {
                        _lastUpdateStatus.value = "公開リリースが見つかりませんでした"
                        if (manual) emitMessage("GitHubに公開リリースが見つかりませんでした")
                    }
                    is UpdateCheckResult.Error -> {
                        _lastUpdateStatus.value = result.message
                        if (manual) emitMessage(result.message, isError = true)
                    }
                }
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }

    fun dismissUpdateForSession() {
        _availableUpdate.value = null
    }

    fun skipUpdateVersion(tagName: String) {
        _availableUpdate.value = null
        updateAppSettings(_appSettings.value.copy(dismissedVersionTag = tagName))
        emitMessage("$tagName の通知をスキップしました")
    }

    fun startDownloadUpdate(info: UpdateInfo) {
        if (_downloadUpdateState.value is DownloadUpdateState.Downloading) return
        downloadUpdateJob?.cancel()
        downloadUpdateJob = viewModelScope.launch {
            _downloadUpdateState.value = DownloadUpdateState.Downloading(
                info = info,
                bytesRead = 0L,
                totalBytes = info.apkSizeBytes,
                progress = 0f
            )
            val result = AppUpdateDownloader.downloadApk(
                context = getApplication(),
                info = info
            ) { bytesRead, totalBytes, progress ->
                _downloadUpdateState.value = DownloadUpdateState.Downloading(
                    info = info,
                    bytesRead = bytesRead,
                    totalBytes = totalBytes,
                    progress = progress
                )
            }
            result.onSuccess { completed ->
                _downloadUpdateState.value = completed
            }.onFailure { e ->
                _downloadUpdateState.value = DownloadUpdateState.Error(
                    info = info,
                    message = e.localizedMessage ?: "ダウンロードに失敗しました"
                )
            }
        }
    }

    fun cancelUpdateDownload() {
        downloadUpdateJob?.cancel()
        downloadUpdateJob = null
        _downloadUpdateState.value = DownloadUpdateState.Idle
    }

    fun resetDownloadUpdateState() {
        _downloadUpdateState.value = DownloadUpdateState.Idle
    }

    // --- Backup & Restore (JSON via zero-permission SAF) ---
    fun exportBackup(targetUri: Uri) {
        viewModelScope.launch {
            val result = BackupManager.exportBackupJson(
                context = getApplication(),
                targetUri = targetUri,
                filterOptions = _filterOptions.value,
                appSettings = _appSettings.value,
                database = database,
                themeConfig = _themeConfig.value
            )
            result.onSuccess { summary ->
                emitMessage(
                    "バックアップを保存しました（ユーザー${summary.mutedUsersCount}/タグ${summary.mutedTagsCount}/作品${summary.mutedIllustsCount}件・テーマ含む）"
                )
            }.onFailure { e ->
                emitMessage("バックアップ失敗: ${e.message}", isError = true)
            }
        }
    }

    fun importBackup(sourceUri: Uri) {
        viewModelScope.launch {
            val result = BackupManager.importBackupJson(
                context = getApplication(),
                sourceUri = sourceUri,
                database = database,
                preferencesManager = preferencesManager,
                currentFilter = _filterOptions.value,
                currentSettings = _appSettings.value,
                currentTheme = _themeConfig.value
            )
            result.onSuccess { summary ->
                _filterOptions.value = summary.filterOptions
                _appSettings.value = summary.appSettings
                _themeConfig.value = summary.themeConfig
                repository.rateLimitProtectionEnabled = summary.appSettings.bookmarkRateLimitProtection
                repository.saveFilenameFormat = summary.appSettings.saveFilenameFormat
                emitMessage(
                    "復元しました（ユーザー${summary.mutedUsersCount}/タグ${summary.mutedTagsCount}/作品${summary.mutedIllustsCount}/頻度${summary.frequencyWeightsCount}件・テーマ含む）"
                )
                refreshAllTabs()
            }.onFailure { e ->
                emitMessage("復元失敗: ${e.message}", isError = true)
            }
        }
    }

    private fun scheduleAutoBackup(immediate: Boolean = false) {
        if (!_appSettings.value.autoBackupEnabled) return
        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch {
            if (!immediate) {
                delay(1200L)
            }
            performAutoBackupInternal(showSuccessToast = false)
        }
    }

    private suspend fun performAutoBackupInternal(showSuccessToast: Boolean) {
        val result = BackupManager.performAutoBackup(
            context = getApplication(),
            filterOptions = _filterOptions.value,
            appSettings = _appSettings.value,
            database = database,
            themeConfig = _themeConfig.value
        )
        result.onSuccess { info ->
            _autoBackupInfo.value = info
            val updated = _appSettings.value.copy(lastAutoBackupAt = info.timestampMs)
            _appSettings.value = updated
            preferencesManager.saveAppSettings(updated)
            if (showSuccessToast) {
                val mirrorNote = if (info.hasPublicDownloadsCopy) "・Downloads/PxEsora にも保存" else ""
                emitMessage("自動バックアップを作成しました (${info.summaryText}$mirrorNote)")
            }
        }.onFailure { e ->
            if (showSuccessToast) {
                emitMessage("自動バックアップ失敗: ${e.message}", isError = true)
            }
        }
    }

    fun runAutoBackupNow() {
        autoBackupJob?.cancel()
        viewModelScope.launch {
            performAutoBackupInternal(showSuccessToast = true)
        }
    }

    fun restoreFromLatestAutoBackup() {
        viewModelScope.launch {
            val result = BackupManager.restoreLatestAutoBackup(
                context = getApplication(),
                database = database,
                preferencesManager = preferencesManager,
                currentFilter = _filterOptions.value,
                currentSettings = _appSettings.value,
                currentTheme = _themeConfig.value
            )
            result.onSuccess { summary ->
                _filterOptions.value = summary.filterOptions
                _appSettings.value = summary.appSettings
                _themeConfig.value = summary.themeConfig
                repository.rateLimitProtectionEnabled = summary.appSettings.bookmarkRateLimitProtection
                repository.saveFilenameFormat = summary.appSettings.saveFilenameFormat
                _autoBackupInfo.value = BackupManager.getLatestAutoBackupInfo(getApplication())
                emitMessage(
                    "自動バックアップから復元しました（ユーザー${summary.mutedUsersCount}/タグ${summary.mutedTagsCount}/作品${summary.mutedIllustsCount}/頻度${summary.frequencyWeightsCount}件・テーマ含む）"
                )
                refreshAllTabs()
            }.onFailure { e ->
                emitMessage("自動バックアップからの復元に失敗しました: ${e.message}", isError = true)
            }
        }
    }

    fun clearUgoiraCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                ugoiraRepository.clearCache()
            }
            emitMessage("うごイラキャッシュを削除しました")
        }
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            preferencesManager.resetAll()
            val defaultFilter = FilterOptions()
            val defaultSettings = AppSettings()
            _filterOptions.value = defaultFilter
            _appSettings.value = defaultSettings
            repository.rateLimitProtectionEnabled = defaultSettings.bookmarkRateLimitProtection
            repository.saveFilenameFormat = defaultSettings.saveFilenameFormat
            _searchTarget.value = defaultSettings.defaultSearchTarget
            _searchMode.value = defaultSettings.defaultSearchMode
            emitMessage("すべての設定を初期値に戻しました")
            refreshAllTabs()
        }
    }

    fun setSortOrder(sortOrder: SortOrder) {
        val updated = _filterOptions.value.copy(sortOrder = sortOrder)
        _filterOptions.value = updated
        viewModelScope.launch {
            preferencesManager.saveFilterOptions(updated)
        }
        scheduleAutoBackup()
        loadHome()
        if (_hasSearched.value) {
            executeSearch(_searchQuery.value, recordHistory = false)
        }
    }

    fun setRegionFilter(region: RegionFilter) {
        if (_filterOptions.value.regionFilter == region) return
        val updated = _filterOptions.value.copy(regionFilter = region)
        _filterOptions.value = updated
        applyFilterImmediatelyToLoadedFeeds(updated)
        viewModelScope.launch {
            preferencesManager.saveFilterOptions(updated)
        }
        scheduleAutoBackup()
        refreshAllTabs()
    }

    // --- Search Input + Debounced Tag Autocomplete ---
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isEmpty()) {
            _hasSearched.value = false
            _searchIllusts.value = emptyList()
            _userSearchResults.value = emptyList()
            _tagSuggestions.value = emptyList()
            autocompleteJob?.cancel()
            return
        }

        // Only run tag autocomplete on keyword-based modes and non-numeric inputs
        val trimmed = query.trim()
        val looksLikeIdOrUrl = trimmed.all { it.isDigit() } || trimmed.contains("pixiv.net/")
        if (_searchMode.value in listOf(SearchMode.ILLUST, SearchMode.MANGA, SearchMode.TITLE) && !looksLikeIdOrUrl) {
            autocompleteJob?.cancel()
            autocompleteJob = viewModelScope.launch {
                delay(280L)
                // Query the last space-separated token for multi-tag autocomplete convenience
                val lastToken = trimmed.substringAfterLast(' ').substringAfterLast('　')
                if (lastToken.isNotEmpty()) {
                    _tagSuggestions.value = repository.getTagSuggestions(lastToken)
                }
            }
        } else {
            _tagSuggestions.value = emptyList()
        }
    }

    fun applyTagSuggestion(tagName: String) {
        val current = _searchQuery.value
        val replaced = if (current.contains(' ')) {
            current.substringBeforeLast(' ') + " " + tagName
        } else if (current.contains('　')) {
            current.substringBeforeLast('　') + " " + tagName
        } else {
            tagName
        }
        _searchQuery.value = replaced
        _tagSuggestions.value = emptyList()
        executeSearch(replaced)
    }

    fun clearSuggestions() {
        _tagSuggestions.value = emptyList()
    }

    fun loadTrendingTags() {
        viewModelScope.launch {
            _isLoadingTrending.value = true
            try {
                val tags = repository.getTrendingTags()
                tags.mapNotNull { it.illust }.let { cacheIllusts(it) }
                _trendingTags.value = tags
            } finally {
                _isLoadingTrending.value = false
            }
        }
    }

    fun loadHome() {
        frequencySeed = System.currentTimeMillis()
        val seq = ++homeLoadSeq
        loadHomeJob?.cancel()
        loadHomeJob = viewModelScope.launch {
            _isLoadingHome.value = true
            try {
                val activeFilter = _filterOptions.value
                val result = when (_homeFeedMode.value) {
                    HomeFeedMode.RECOMMENDED -> repository.getRecommendedIllusts(activeFilter, frequencySeed = frequencySeed)
                    HomeFeedMode.FOLLOWING -> repository.getFollowIllusts(activeFilter, frequencySeed = frequencySeed)
                    HomeFeedMode.MANGA -> repository.getMangaRecommended(activeFilter, frequencySeed = frequencySeed)
                }
                cacheIllusts(result.illusts)
                homeNextUrl = result.nextUrl
                _homeIllusts.value = result.illusts
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                emitMessage("ホームの取得に失敗しました", true)
            } finally {
                if (seq == homeLoadSeq) {
                    _isLoadingHome.value = false
                }
            }
        }
    }

    fun loadMoreHome() {
        val next = homeNextUrl ?: return
        if (isLoadingMoreHome || _isLoadingHome.value) return
        viewModelScope.launch {
            isLoadingMoreHome = true
            try {
                val result = when (_homeFeedMode.value) {
                    HomeFeedMode.RECOMMENDED -> repository.getRecommendedIllusts(_filterOptions.value, nextUrl = next, frequencySeed = frequencySeed)
                    HomeFeedMode.FOLLOWING -> repository.getFollowIllusts(_filterOptions.value, nextUrl = next, frequencySeed = frequencySeed)
                    HomeFeedMode.MANGA -> repository.getMangaRecommended(_filterOptions.value, nextUrl = next, frequencySeed = frequencySeed)
                }
                cacheIllusts(result.illusts)
                homeNextUrl = result.nextUrl
                val existingIds = _homeIllusts.value.map { it.id }.toSet()
                _homeIllusts.value = _homeIllusts.value + result.illusts.filterNot { existingIds.contains(it.id) }
            } finally {
                isLoadingMoreHome = false
            }
        }
    }

    fun loadRankings() {
        frequencySeed = System.currentTimeMillis()
        val seq = ++rankingLoadSeq
        loadRankingJob?.cancel()
        loadRankingJob = viewModelScope.launch {
            _isLoadingRanking.value = true
            try {
                val result = repository.getRankings(
                    mode = _rankingMode.value,
                    filter = _filterOptions.value,
                    date = _selectedRankingDate.value,
                    frequencySeed = frequencySeed
                )
                cacheIllusts(result.illusts)
                rankingNextUrl = result.nextUrl
                _rankingIsDemo.value = result.isDemo
                _rankingIllusts.value = result.illusts
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                emitMessage("ランキングの取得に失敗しました", true)
            } finally {
                if (seq == rankingLoadSeq) {
                    _isLoadingRanking.value = false
                }
            }
        }
    }

    fun loadMoreRankings() {
        val next = rankingNextUrl ?: return
        if (isLoadingMoreRanking || _isLoadingRanking.value) return
        viewModelScope.launch {
            isLoadingMoreRanking = true
            try {
                val result = repository.getRankings(
                    mode = _rankingMode.value,
                    filter = _filterOptions.value,
                    date = _selectedRankingDate.value,
                    nextUrl = next,
                    frequencySeed = frequencySeed
                )
                cacheIllusts(result.illusts)
                rankingNextUrl = result.nextUrl
                val existingIds = _rankingIllusts.value.map { it.id }.toSet()
                _rankingIllusts.value = _rankingIllusts.value + result.illusts.filterNot { existingIds.contains(it.id) }
            } finally {
                isLoadingMoreRanking = false
            }
        }
    }

    fun executeSearch(query: String = _searchQuery.value, recordHistory: Boolean = true) {
        val trimmed = query.trim()
        _searchQuery.value = trimmed
        _tagSuggestions.value = emptyList()

        // Smart ID / pixiv URL detection in ANY search mode
        val extractedIllustId = Regex("""(?:artworks/|illust_id=)(\d+)""").find(trimmed)?.groupValues?.get(1)?.toLongOrNull()
        val extractedUserId = Regex("""users/(\d+)""").find(trimmed)?.groupValues?.get(1)?.toLongOrNull()
        if (extractedIllustId != null) {
            openIllustById(extractedIllustId)
            return
        }
        if (extractedUserId != null) {
            openAuthorById(extractedUserId)
            return
        }
        if (_searchMode.value == SearchMode.ID) {
            val numericId = trimmed.toLongOrNull()
            if (numericId == null) {
                emitMessage("作品IDまたはユーザーIDを数字で入力してください", true)
                return
            }
            openIdSmartLookup(numericId)
            return
        }

        _hasSearched.value = true

        if (_searchMode.value == SearchMode.USER) {
            viewModelScope.launch {
                _isDeepSearching.value = true
                _deepSearchProgress.value = "ユーザーを検索中..."
                try {
                    val result = repository.searchUsers(trimmed)
                    result.users.flatMap { it.previewIllusts }.let { cacheIllusts(it) }
                    userSearchNextUrl = result.nextUrl
                    _userSearchResults.value = result.users
                } catch (e: Exception) {
                    emitMessage("ユーザー検索エラー: ${e.message}", true)
                } finally {
                    _isDeepSearching.value = false
                }
            }
            return
        }

        val effectiveTarget = when (_searchMode.value) {
            SearchMode.TITLE -> SearchTarget.TITLE_CAPTION
            else -> _searchTarget.value
        }
        val isManga = _searchMode.value == SearchMode.MANGA
        val isTitle = _searchMode.value == SearchMode.TITLE
        val pageLimit = _appSettings.value.deepSearchPages.coerceIn(1, 6)

        val seq = ++searchLoadSeq
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _isDeepSearching.value = true
            _deepSearchProgress.value = "作品を一括取得して人気順比較中..."
            try {
                val result = repository.searchIllusts(
                    query = if (recordHistory) trimmed else trimmed.ifBlank { if (isManga) "漫画" else "オリジナル" },
                    filter = _filterOptions.value,
                    searchTarget = effectiveTarget,
                    mangaOnly = isManga,
                    titlePriority = isTitle,
                    pageBatchLimit = pageLimit,
                    frequencySeed = frequencySeed
                ) { current, total ->
                    _deepSearchProgress.value = "作品を集計中: $current / $total 件取得"
                }
                cacheIllusts(result.illusts)
                searchNextUrl = result.nextUrl
                _searchIllusts.value = result.illusts
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                emitMessage("検索中にエラーが発生しました: ${e.message}", true)
            } finally {
                if (seq == searchLoadSeq) {
                    _isDeepSearching.value = false
                }
            }
        }
    }

    fun loadMoreSearch() {
        if (_searchMode.value == SearchMode.USER) {
            val next = userSearchNextUrl ?: return
            if (isLoadingMoreUsers || _isDeepSearching.value) return
            viewModelScope.launch {
                isLoadingMoreUsers = true
                try {
                    val result = repository.searchUsers(_searchQuery.value, nextUrl = next)
                    result.users.flatMap { it.previewIllusts }.let { cacheIllusts(it) }
                    userSearchNextUrl = result.nextUrl
                    val existing = _userSearchResults.value.map { it.author.id }.toSet()
                    _userSearchResults.value = _userSearchResults.value + result.users.filterNot { existing.contains(it.author.id) }
                } finally {
                    isLoadingMoreUsers = false
                }
            }
            return
        }

        val next = searchNextUrl ?: return
        if (isLoadingMoreSearch || _isDeepSearching.value) return
        val isManga = _searchMode.value == SearchMode.MANGA
        val isTitle = _searchMode.value == SearchMode.TITLE
        val effectiveTarget = if (isTitle) SearchTarget.TITLE_CAPTION else _searchTarget.value

        viewModelScope.launch {
            isLoadingMoreSearch = true
            try {
                val result = repository.searchIllusts(
                    query = _searchQuery.value,
                    filter = _filterOptions.value,
                    searchTarget = effectiveTarget,
                    mangaOnly = isManga,
                    titlePriority = isTitle,
                    nextUrl = next,
                    frequencySeed = frequencySeed
                )
                cacheIllusts(result.illusts)
                searchNextUrl = result.nextUrl
                val existingIds = _searchIllusts.value.map { it.id }.toSet()
                _searchIllusts.value = _searchIllusts.value + result.illusts.filterNot { existingIds.contains(it.id) }
            } finally {
                isLoadingMoreSearch = false
            }
        }
    }

    private fun openIdSmartLookup(id: Long) {
        viewModelScope.launch {
            _isDeepSearching.value = true
            _deepSearchProgress.value = "ID: $id を照会中..."
            try {
                val illust = repository.getIllustById(id)
                if (illust != null) {
                    openIllustDetail(illust)
                } else {
                    val author = repository.getUserById(id)
                    if (author != null) {
                        openAuthorDetail(author)
                    } else {
                        emitMessage("ID「$id」の作品・ユーザーが見つかりませんでした", true)
                    }
                }
            } finally {
                _isDeepSearching.value = false
            }
        }
    }

    fun openIllustById(illustId: Long) {
        viewModelScope.launch {
            val cached = findIllustById(illustId)
            val illust = cached ?: repository.getIllustById(illustId)
            if (illust != null) {
                openIllustDetail(illust)
            } else {
                emitMessage("作品ID「$illustId」が見つかりませんでした", true)
            }
        }
    }

    fun openAuthorById(userId: Long) {
        viewModelScope.launch {
            val author = repository.getUserById(userId)
            if (author != null) {
                openAuthorDetail(author)
            } else {
                emitMessage("ユーザーID「$userId」が見つかりませんでした", true)
            }
        }
    }

    fun openRandomIllust() {
        val filter = _filterOptions.value
        val pool = getAllCachedIllusts().filter { illust ->
            (!filter.safeModeOnly || !illust.isR18) &&
                IllustRegionClassifier.matches(illust, filter.regionFilter, filter.strictRegionFilter)
        }
        val pick = pool.randomOrNull()
        if (pick != null) {
            openIllustDetail(pick)
        } else {
            emitMessage("表示できる作品がありません", true)
        }
    }

    fun loadBookmarks() {
        if (!authManager.isUserLoggedIn()) {
            _cloudBookmarks.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isLoadingBookmarks.value = true
            try {
                val result = repository.getUserBookmarks(
                    restrict = _bookmarkMode.value.restrict,
                    tag = _selectedBookmarkTag.value
                )
                cacheIllusts(result.illusts)
                bookmarksNextUrl = result.nextUrl
                if (!result.isDemo) {
                    _cloudBookmarks.value = result.illusts
                }
            } finally {
                _isLoadingBookmarks.value = false
            }
        }
    }

    fun loadMoreBookmarks() {
        val next = bookmarksNextUrl ?: return
        if (isLoadingMoreBookmarks || _isLoadingBookmarks.value) return
        viewModelScope.launch {
            isLoadingMoreBookmarks = true
            try {
                val result = repository.getUserBookmarks(
                    restrict = _bookmarkMode.value.restrict,
                    tag = _selectedBookmarkTag.value,
                    nextUrl = next
                )
                cacheIllusts(result.illusts)
                bookmarksNextUrl = result.nextUrl
                val existingIds = _cloudBookmarks.value.map { it.id }.toSet()
                _cloudBookmarks.value = _cloudBookmarks.value + result.illusts.filterNot { existingIds.contains(it.id) }
            } finally {
                isLoadingMoreBookmarks = false
            }
        }
    }

    fun loadBookmarkTags() {
        if (!authManager.isUserLoggedIn()) {
            _bookmarkTags.value = emptyList()
            return
        }
        viewModelScope.launch {
            _bookmarkTags.value = repository.getAccountBookmarkTags(_bookmarkMode.value.restrict)
        }
    }

    fun loadAccountHistory() {
        if (!authManager.isUserLoggedIn()) {
            _accountBrowsingHistory.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isLoadingAccountHistory.value = true
            try {
                val result = repository.getAccountBrowsingHistory()
                cacheIllusts(result.illusts)
                accountHistoryNextUrl = result.nextUrl
                if (!result.isDemo) {
                    _accountBrowsingHistory.value = result.illusts
                }
            } finally {
                _isLoadingAccountHistory.value = false
            }
        }
    }

    fun loadMoreAccountHistory() {
        val next = accountHistoryNextUrl ?: return
        if (isLoadingMoreHistory || _isLoadingAccountHistory.value) return
        viewModelScope.launch {
            isLoadingMoreHistory = true
            try {
                val result = repository.getAccountBrowsingHistory(nextUrl = next)
                cacheIllusts(result.illusts)
                accountHistoryNextUrl = result.nextUrl
                val existingIds = _accountBrowsingHistory.value.map { it.id }.toSet()
                _accountBrowsingHistory.value = _accountBrowsingHistory.value + result.illusts.filterNot { existingIds.contains(it.id) }
            } finally {
                isLoadingMoreHistory = false
            }
        }
    }

    fun loadFollowingUsers() {
        if (!authManager.isUserLoggedIn()) {
            _followingUsers.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isLoadingFollowing.value = true
            try {
                val result = repository.getUserFollowing("public")
                result.users.flatMap { it.previewIllusts }.let { cacheIllusts(it) }
                followingNextUrl = result.nextUrl
                if (!result.isDemo) {
                    _followingUsers.value = result.users
                    _followedAuthorIds.value = _followedAuthorIds.value + result.users.map { it.author.id }
                }
            } finally {
                _isLoadingFollowing.value = false
            }
        }
    }

    fun loadMoreFollowingUsers() {
        val next = followingNextUrl ?: return
        if (isLoadingMoreFollowing || _isLoadingFollowing.value) return
        viewModelScope.launch {
            isLoadingMoreFollowing = true
            try {
                val result = repository.getUserFollowing("public", nextUrl = next)
                result.users.flatMap { it.previewIllusts }.let { cacheIllusts(it) }
                followingNextUrl = result.nextUrl
                val existing = _followingUsers.value.map { it.author.id }.toSet()
                _followingUsers.value = _followingUsers.value + result.users.filterNot { existing.contains(it.author.id) }
                _followedAuthorIds.value = _followedAuthorIds.value + result.users.map { it.author.id }
            } finally {
                isLoadingMoreFollowing = false
            }
        }
    }

    fun loadAccountProfileStats() {
        val uid = authManager.getCurrentUserId()
        if (!authManager.isUserLoggedIn() || uid <= 0L) {
            _accountStats.value = null
            return
        }
        viewModelScope.launch {
            _accountStats.value = repository.getAccountProfileStats(uid)
        }
    }

    fun syncAccountMutes(showToast: Boolean = true) {
        if (!authManager.isUserLoggedIn()) return
        viewModelScope.launch {
            val (uCount, tCount) = repository.syncAccountMuteList()
            if (showToast) {
                emitMessage("アカウントのデータを同期しました（ミュート: ユーザー${uCount}人 / タグ${tCount}件）")
            }
        }
    }

    // --- Illust & Author Detail ---
    fun openIllustDetail(illust: Illust, sourceList: List<Illust>? = null) {
        illustCache[illust.id] = illust
        _selectedIllust.value = illust
        if (sourceList != null) {
            _detailBrowseQueue.value = sourceList.distinctBy { it.id }
        } else if (_detailBrowseQueue.value.none { it.id == illust.id }) {
            _detailBrowseQueue.value = emptyList()
        }
        _relatedIllusts.value = emptyList()
        _illustComments.value = emptyList()
        commentsNextUrl = null
        _commentsHasMore.value = false
        _isLoadingComments.value = true

        val targetId = illust.id
        viewModelScope.launch {
            repository.recordHistory(illust)
            val related = repository.getRelatedIllusts(targetId, _filterOptions.value)
            cacheIllusts(related)
            if (_selectedIllust.value?.id == targetId) {
                _relatedIllusts.value = related
            }
        }
        viewModelScope.launch {
            try {
                val commentsRes = repository.getIllustComments(targetId)
                if (_selectedIllust.value?.id == targetId) {
                    _illustComments.value = commentsRes.comments
                    commentsNextUrl = commentsRes.nextUrl
                    _commentsHasMore.value = !commentsRes.nextUrl.isNullOrEmpty()
                }
            } finally {
                if (_selectedIllust.value?.id == targetId) {
                    _isLoadingComments.value = false
                }
            }
        }
    }

    fun loadMoreIllustComments() {
        val illustId = _selectedIllust.value?.id ?: return
        val next = commentsNextUrl ?: return
        if (isLoadingMoreComments || _isLoadingComments.value) return
        viewModelScope.launch {
            isLoadingMoreComments = true
            try {
                val res = repository.getIllustComments(illustId, nextUrl = next)
                if (_selectedIllust.value?.id == illustId) {
                    val seen = _illustComments.value.map { it.id }.toSet()
                    _illustComments.value = _illustComments.value + res.comments.filterNot { seen.contains(it.id) }
                    commentsNextUrl = res.nextUrl
                    _commentsHasMore.value = !res.nextUrl.isNullOrEmpty()
                }
            } finally {
                isLoadingMoreComments = false
            }
        }
    }

    fun navigateDetailRelative(delta: Int) {
        val queue = _detailBrowseQueue.value
        val currentId = _selectedIllust.value?.id ?: return
        val idx = queue.indexOfFirst { it.id == currentId }
        if (idx < 0) return
        val target = queue.getOrNull(idx + delta) ?: return
        openIllustDetail(target, sourceList = queue)
    }

    fun closeIllustDetail() {
        _selectedIllust.value = null
        _detailBrowseQueue.value = emptyList()
        _illustComments.value = emptyList()
        commentsNextUrl = null
        _commentsHasMore.value = false
    }

    fun openAuthorDetail(author: Author) {
        _selectedAuthor.value = author
        _authorSearchQuery.value = ""
        _authorTagSuggestions.value = emptyList()
        _authorSearchTarget.value = SearchTarget.PARTIAL_TAGS
        _authorFilterOptions.value = _filterOptions.value.copy(
            illustType = IllustTypeFilter.ALL,
            sortOrder = SortOrder.NEWEST,
            minBookmarks = 0,
            minViews = 0,
            negativeTags = emptySet()
        )
        _authorRawIllusts.value = emptyList()
        _authorIllusts.value = emptyList()
        _authorTopTags.value = emptyList()
        _authorLoadedCount.value = 0
        authorIllustNextUrl = null
        authorMangaNextUrl = null
        _authorHasMore.value = false
        _isLoadingAuthor.value = true

        viewModelScope.launch {
            try {
                // Fetch page 1 of illusts (includes ugoira) and manga in sequence for fast portfolio search
                val illustPage = repository.getUserIllustsPaged(author.id, type = "illust", nextUrl = null)
                val mangaPage = repository.getUserIllustsPaged(author.id, type = "manga", nextUrl = null)
                val merged = (illustPage.illusts + mangaPage.illusts).distinctBy { it.id }
                cacheIllusts(merged)
                authorIllustNextUrl = illustPage.nextUrl
                authorMangaNextUrl = mangaPage.nextUrl
                _authorHasMore.value = !authorIllustNextUrl.isNullOrEmpty() || !authorMangaNextUrl.isNullOrEmpty()
                _authorRawIllusts.value = merged
                _authorLoadedCount.value = merged.size
                rebuildAuthorTopTags(merged)
                recomputeAuthorFilteredList()
            } finally {
                _isLoadingAuthor.value = false
            }
        }
    }

    fun loadMoreAuthorIllusts() {
        if (_isLoadingMoreAuthor.value || _isLoadingAuthor.value) return
        val illustNext = authorIllustNextUrl
        val mangaNext = authorMangaNextUrl
        val author = _selectedAuthor.value ?: return
        if (illustNext.isNullOrEmpty() && mangaNext.isNullOrEmpty()) return

        viewModelScope.launch {
            _isLoadingMoreAuthor.value = true
            try {
                val added = mutableListOf<Illust>()
                if (!illustNext.isNullOrEmpty()) {
                    val page = repository.getUserIllustsPaged(author.id, type = "illust", nextUrl = illustNext)
                    authorIllustNextUrl = page.nextUrl
                    added.addAll(page.illusts)
                }
                if (!mangaNext.isNullOrEmpty()) {
                    val page = repository.getUserIllustsPaged(author.id, type = "manga", nextUrl = mangaNext)
                    authorMangaNextUrl = page.nextUrl
                    added.addAll(page.illusts)
                }
                cacheIllusts(added)
                val merged = (_authorRawIllusts.value + added).distinctBy { it.id }
                _authorRawIllusts.value = merged
                _authorLoadedCount.value = merged.size
                _authorHasMore.value = !authorIllustNextUrl.isNullOrEmpty() || !authorMangaNextUrl.isNullOrEmpty()
                rebuildAuthorTopTags(merged)
                recomputeAuthorFilteredList()
            } finally {
                _isLoadingMoreAuthor.value = false
            }
        }
    }

    /**
     * Loads additional pages until a limit is reached so deep tag search covers older works.
     */
    fun deepLoadAuthorIllusts(maxExtraRounds: Int = 3) {
        if (_isLoadingMoreAuthor.value || _isLoadingAuthor.value) return
        val author = _selectedAuthor.value ?: return
        if (authorIllustNextUrl.isNullOrEmpty() && authorMangaNextUrl.isNullOrEmpty()) return

        viewModelScope.launch {
            _isLoadingMoreAuthor.value = true
            try {
                var rounds = 0
                val current = _authorRawIllusts.value.toMutableList()
                val seen = current.map { it.id }.toMutableSet()
                while (rounds < maxExtraRounds && (!authorIllustNextUrl.isNullOrEmpty() || !authorMangaNextUrl.isNullOrEmpty())) {
                    val nextIllust = authorIllustNextUrl
                    val nextManga = authorMangaNextUrl
                    if (!nextIllust.isNullOrEmpty()) {
                        val page = repository.getUserIllustsPaged(author.id, "illust", nextIllust)
                        authorIllustNextUrl = page.nextUrl
                        page.illusts.forEach { if (seen.add(it.id)) current.add(it) }
                    }
                    if (!nextManga.isNullOrEmpty()) {
                        val page = repository.getUserIllustsPaged(author.id, "manga", nextManga)
                        authorMangaNextUrl = page.nextUrl
                        page.illusts.forEach { if (seen.add(it.id)) current.add(it) }
                    }
                    rounds++
                    cacheIllusts(current)
                    _authorRawIllusts.value = current.toList()
                    _authorLoadedCount.value = current.size
                    _authorHasMore.value = !authorIllustNextUrl.isNullOrEmpty() || !authorMangaNextUrl.isNullOrEmpty()
                    rebuildAuthorTopTags(current)
                    recomputeAuthorFilteredList()
                }
                emitMessage("さらに読み込みました（合計 ${_authorLoadedCount.value} 作品）")
            } finally {
                _isLoadingMoreAuthor.value = false
            }
        }
    }

    fun setAuthorSearchQuery(query: String) {
        _authorSearchQuery.value = query
        recomputeAuthorFilteredList()

        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _authorTagSuggestions.value = emptyList()
            authorAutocompleteJob?.cancel()
            return
        }

        val lastToken = trimmed.substringAfterLast(' ').substringAfterLast('　')
        if (lastToken.isEmpty() || lastToken.all { it.isDigit() } || lastToken.contains("pixiv.net/")) {
            _authorTagSuggestions.value = emptyList()
            return
        }

        // Immediate suggestions from this creator's own tags
        val localMatches = _authorTopTags.value
            .filter { it.first.contains(lastToken, ignoreCase = true) }
            .take(8)
            .map { (name, count) -> TagSuggestion(name = name, translatedName = "${count}作品") }
        _authorTagSuggestions.value = localMatches

        // Merge with Pixiv autocomplete for extra discoverability
        authorAutocompleteJob?.cancel()
        authorAutocompleteJob = viewModelScope.launch {
            delay(250L)
            val remote = repository.getTagSuggestions(lastToken)
            val existingNames = localMatches.map { it.name.lowercase() }.toSet()
            val merged = (localMatches + remote.filterNot { existingNames.contains(it.name.lowercase()) }).take(12)
            _authorTagSuggestions.value = merged
        }
    }

    fun applyAuthorTagSuggestion(tagName: String) {
        val current = _authorSearchQuery.value
        val replaced = when {
            current.contains(' ') -> current.substringBeforeLast(' ') + " " + tagName
            current.contains('　') -> current.substringBeforeLast('　') + " " + tagName
            else -> tagName
        }
        _authorSearchQuery.value = replaced
        _authorTagSuggestions.value = emptyList()
        recomputeAuthorFilteredList()
    }

    fun executeAuthorSearch(query: String = _authorSearchQuery.value) {
        val trimmed = query.trim()
        _authorTagSuggestions.value = emptyList()
        val extractedIllustId = Regex("""(?:artworks/|illust_id=)(\d+)""").find(trimmed)?.groupValues?.get(1)?.toLongOrNull()
        val extractedUserId = Regex("""users/(\d+)""").find(trimmed)?.groupValues?.get(1)?.toLongOrNull()
        if (extractedIllustId != null) {
            openIllustById(extractedIllustId)
            return
        }
        if (extractedUserId != null) {
            openAuthorById(extractedUserId)
            return
        }
        if (trimmed.isNotEmpty() && trimmed.all { it.isDigit() } && trimmed.length >= 6) {
            openIdSmartLookup(trimmed.toLong())
            return
        }
        _authorSearchQuery.value = trimmed
        recomputeAuthorFilteredList()
    }

    fun clearAuthorTagSuggestions() {
        _authorTagSuggestions.value = emptyList()
    }

    fun setAuthorSearchTarget(target: SearchTarget) {
        _authorSearchTarget.value = target
        recomputeAuthorFilteredList()
    }

    fun updateAuthorFilterOptions(options: FilterOptions) {
        _authorFilterOptions.value = options
        recomputeAuthorFilteredList()
    }

    fun openAuthorRandomIllust() {
        val pick = _authorIllusts.value.randomOrNull()
        if (pick != null) {
            openIllustDetail(pick)
        } else {
            emitMessage("該当する作品がありません", true)
        }
    }

    private fun rebuildAuthorTopTags(raw: List<Illust>) {
        val counts = LinkedHashMap<String, Int>()
        raw.forEach { illust ->
            illust.tags.forEach { tag ->
                val name = tag.name.trim()
                if (name.isNotEmpty()) {
                    counts[name] = (counts[name] ?: 0) + 1
                }
            }
        }
        _authorTopTags.value = counts.entries
            .sortedByDescending { it.value }
            .take(24)
            .map { it.key to it.value }
    }

    private fun recomputeAuthorFilteredList() {
        val raw = _authorRawIllusts.value
        val filter = _authorFilterOptions.value
        val query = _authorSearchQuery.value.trim()
        val target = _authorSearchTarget.value
        val mutedWorks = mutedIllustIds.value

        val tokens = if (query.isEmpty()) emptyList() else query.split(Regex("[\\s　]+")).filter { it.isNotBlank() }
        val queryMatched = if (tokens.isEmpty()) {
            raw
        } else {
            raw.filter { illust ->
                tokens.all { tok ->
                    when (target) {
                        SearchTarget.EXACT_TAGS -> illust.tags.any {
                            it.name.equals(tok, ignoreCase = true) ||
                                (it.translatedName?.equals(tok, ignoreCase = true) == true)
                        }
                        SearchTarget.TITLE_CAPTION -> illust.title.contains(tok, ignoreCase = true) ||
                            illust.caption.contains(tok, ignoreCase = true)
                        SearchTarget.PARTIAL_TAGS -> illust.tags.any {
                            it.name.contains(tok, ignoreCase = true) ||
                                (it.translatedName?.contains(tok, ignoreCase = true) == true)
                        } || illust.title.contains(tok, ignoreCase = true)
                    }
                }
            }
        }

        // Ignore author mute & frequency reduction inside that creator's own portfolio page
        _authorIllusts.value = repository.filterAndSort(
            list = queryMatched,
            filter = filter,
            mutedIds = emptySet(),
            mutedTags = emptySet(),
            mutedIllustIds = mutedWorks,
            applyUserFrequency = false
        )
    }

    fun closeAuthorDetail() {
        _selectedAuthor.value = null
        _authorRawIllusts.value = emptyList()
        _authorIllusts.value = emptyList()
        _authorTopTags.value = emptyList()
        _authorTagSuggestions.value = emptyList()
        _authorSearchQuery.value = ""
        authorIllustNextUrl = null
        authorMangaNextUrl = null
        _authorHasMore.value = false
    }

    // --- Search History ---
    fun deleteSearchHistory(keyword: String) {
        viewModelScope.launch {
            repository.deleteSearchHistory(keyword)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            emitMessage("検索履歴をすべて削除しました")
        }
    }

    // --- Mute & Appearance Frequency Actions ---
    fun muteIllust(illust: Illust) {
        viewModelScope.launch {
            repository.muteIllust(illust)
            if (_selectedIllust.value?.id == illust.id) {
                closeIllustDetail()
            }
            _homeIllusts.value = _homeIllusts.value.filterNot { it.id == illust.id }
            _rankingIllusts.value = _rankingIllusts.value.filterNot { it.id == illust.id }
            _searchIllusts.value = _searchIllusts.value.filterNot { it.id == illust.id }
            _relatedIllusts.value = _relatedIllusts.value.filterNot { it.id == illust.id }
            recomputeAuthorFilteredList()
            emitMessage(
                text = "作品「${illust.title}」を非表示にしました",
                actionLabel = "元に戻す",
                onAction = { unmuteIllust(illust.id) }
            )
            scheduleAutoBackup()
        }
    }

    fun unmuteIllust(illustId: Long) {
        viewModelScope.launch {
            repository.unmuteIllust(illustId)
            emitMessage("作品の非表示を解除しました")
            recomputeAuthorFilteredList()
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun clearAllMutedIllusts() {
        viewModelScope.launch {
            repository.clearAllMutedIllusts()
            emitMessage("非表示作品をすべて解除しました")
            recomputeAuthorFilteredList()
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun setUserFrequencyWeight(author: Author, weightPercent: Int) {
        val clamped = weightPercent.coerceIn(10, 100)
        val previous = userFrequencyWeightMap.value[author.id] ?: 100
        viewModelScope.launch {
            repository.setUserFrequencyWeight(author, clamped)
            val label = if (clamped >= 100) {
                "「${author.name}」の出現頻度を通常 (100%) に戻しました"
            } else {
                "「${author.name}」の出現頻度を ${clamped}% に下げました"
            }
            emitMessage(
                text = label,
                actionLabel = "元に戻す",
                onAction = {
                    viewModelScope.launch {
                        repository.setUserFrequencyWeight(author, previous)
                        scheduleAutoBackup()
                        refreshAllTabs()
                    }
                }
            )
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun removeUserFrequencyWeight(userId: Long) {
        viewModelScope.launch {
            repository.removeUserFrequencyWeight(userId)
            emitMessage("出現頻度の調整を解除しました (100%)")
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun clearAllUserFrequencyWeights() {
        viewModelScope.launch {
            repository.clearAllUserFrequencyWeights()
            emitMessage("出現頻度設定をすべてリセットしました")
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun muteUser(author: Author) {
        viewModelScope.launch {
            repository.muteUser(author)
            emitMessage(
                text = "「${author.name}」を非表示にしました（無制限）",
                actionLabel = "元に戻す",
                onAction = { unmuteUser(author.id) }
            )
            if (_selectedIllust.value?.author?.id == author.id) {
                closeIllustDetail()
            }
            if (_selectedAuthor.value?.id == author.id) {
                closeAuthorDetail()
            }
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun unmuteUser(userId: Long) {
        viewModelScope.launch {
            repository.unmuteUser(userId)
            emitMessage("ユーザーの非表示を解除しました")
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun muteTag(tagName: String) {
        viewModelScope.launch {
            repository.muteTag(tagName)
            emitMessage(
                text = "タグ「$tagName」を非表示にしました",
                actionLabel = "元に戻す",
                onAction = { unmuteTag(tagName) }
            )
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun unmuteTag(tagName: String) {
        viewModelScope.launch {
            repository.unmuteTag(tagName)
            emitMessage("タグの非表示を解除しました")
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    fun clearAllMutes() {
        viewModelScope.launch {
            repository.clearAllMutes()
            emitMessage("非表示リスト・頻度設定をすべてクリアしました")
            recomputeAuthorFilteredList()
            scheduleAutoBackup()
            refreshAllTabs()
        }
    }

    // --- Bookmarking & Follow (Toast-flood-free + Rate-limit-protected) ---
    fun toggleBookmark(illust: Illust) {
        val usePrivateDefault = _appSettings.value.defaultPrivateBookmark
        viewModelScope.launch {
            val bookmarked = repository.toggleBookmark(illust, isPrivate = usePrivateDefault)
            updateBookmarkStateEverywhere(illust.id, bookmarked)

            if (_appSettings.value.bookmarkToastMode == BookmarkToastMode.LATEST_ONLY) {
                val now = System.currentTimeMillis()
                if (now - lastBookmarkToastTime < 3500L) {
                    rapidBookmarkStreak += 1
                } else {
                    rapidBookmarkStreak = 1
                }
                lastBookmarkToastTime = now
                val baseMsg = if (bookmarked) {
                    if (usePrivateDefault) "非公開ブックマークに追加しました" else "ブックマークに追加しました"
                } else {
                    "ブックマークを解除しました"
                }
                val queued = repository.bookmarkQueueCount.value
                val text = when {
                    queued >= 2 -> "$baseMsg（安全同期中: 残り${queued}件）"
                    rapidBookmarkStreak >= 2 -> "$baseMsg（連続${rapidBookmarkStreak}件）"
                    else -> baseMsg
                }
                emitMessage(text, isError = false, replacePrevious = true)
            }
        }
    }

    fun addPrivateBookmark(illust: Illust) {
        viewModelScope.launch {
            repository.addPrivateBookmark(illust)
            updateBookmarkStateEverywhere(illust.id, true)
            if (_appSettings.value.bookmarkToastMode == BookmarkToastMode.LATEST_ONLY) {
                emitMessage("非公開ブックマークに追加しました", replacePrevious = true)
            }
        }
    }

    fun bookmarkWithTags(illust: Illust, isPrivate: Boolean, tags: List<String>) {
        viewModelScope.launch {
            val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
            repository.addBookmarkWithTags(illust, isPrivate, cleanTags)
            updateBookmarkStateEverywhere(illust.id, true)
            if (cleanTags.isNotEmpty()) {
                loadBookmarkTags()
            }
            if (_appSettings.value.bookmarkToastMode != BookmarkToastMode.OFF) {
                val scopeLabel = if (isPrivate) "非公開" else "公開"
                val tagSuffix = if (cleanTags.isNotEmpty()) "・タグ${cleanTags.size}件" else ""
                emitMessage("ブックマークを更新しました（$scopeLabel$tagSuffix）", replacePrevious = true)
            }
        }
    }

    fun removeBookmarkExplicit(illust: Illust) {
        viewModelScope.launch {
            repository.removeBookmark(illust)
            updateBookmarkStateEverywhere(illust.id, false)
            if (_appSettings.value.bookmarkToastMode == BookmarkToastMode.LATEST_ONLY) {
                emitMessage("ブックマークを解除しました", replacePrevious = true)
            }
        }
    }

    private fun updateBookmarkStateEverywhere(id: Long, bookmarked: Boolean) {
        illustCache[id]?.let { illustCache[id] = it.copy(isBookmarked = bookmarked) }
        _homeIllusts.value = _homeIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _rankingIllusts.value = _rankingIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _searchIllusts.value = _searchIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _authorIllusts.value = _authorIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _authorRawIllusts.value = _authorRawIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _detailBrowseQueue.value = _detailBrowseQueue.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _cloudBookmarks.value = if (bookmarked) {
            _cloudBookmarks.value.map { if (it.id == id) it.copy(isBookmarked = true) else it }
        } else {
            _cloudBookmarks.value.filterNot { it.id == id }
        }
        if (_selectedIllust.value?.id == id) {
            _selectedIllust.value = _selectedIllust.value?.copy(isBookmarked = bookmarked)
        }
    }

    fun toggleFollowAuthor(authorId: Long) {
        val current = _followedAuthorIds.value
        val nextFollowed = !current.contains(authorId)
        _followedAuthorIds.value = if (nextFollowed) current + authorId else current - authorId
        viewModelScope.launch {
            repository.setFollowAuthor(authorId, nextFollowed)
            emitMessage(if (nextFollowed) "フォローしました" else "フォローを解除しました")
        }
    }

    // --- Download & Wallpaper ---
    fun downloadImage(illust: Illust, pageIndex: Int = 0) {
        viewModelScope.launch {
            emitMessage("最高画質画像を保存中...")
            val result = repository.downloadOriginalImage(illust, pageIndex)
            result.onSuccess {
                emitMessage("ギャラリー（Pictures/PxEsora）に保存しました")
            }.onFailure { e ->
                emitMessage("保存失敗: ${e.message}", true)
            }
        }
    }

    fun downloadAllPages(illust: Illust) {
        viewModelScope.launch {
            emitMessage("全${illust.pageCount}ページを保存中...")
            val result = repository.downloadAllPages(illust)
            result.onSuccess { count ->
                emitMessage("${count}枚の画像を保存しました")
            }.onFailure { e ->
                emitMessage("保存失敗: ${e.message}", true)
            }
        }
    }

    fun setWallpaper(illust: Illust, pageIndex: Int = 0) {
        viewModelScope.launch {
            emitMessage("壁紙を設定中...")
            val result = repository.setAsWallpaper(illust, pageIndex)
            result.onSuccess {
                emitMessage("壁紙に設定しました")
            }.onFailure { e ->
                emitMessage("壁紙設定エラー: ${e.message}", true)
            }
        }
    }

    // --- History ---
    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            emitMessage("閲覧履歴をすべて削除しました")
        }
    }

    fun deleteHistoryItem(illustId: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(illustId)
        }
    }

    // --- Auth (External Browser PKCE + WebView + Refresh Token) ---
    suspend fun prepareBrowserOAuthUrl(): String {
        val verifier = PkceUtil.generateCodeVerifier()
        val challenge = PkceUtil.generateCodeChallenge(verifier)
        authManager.savePendingCodeVerifier(verifier)
        return "https://app-api.pixiv.net/web/v1/login?code_challenge=$challenge&code_challenge_method=S256&client=pixiv-android"
    }

    fun handleOAuthRedirectUri(uri: Uri) {
        val code = uri.getQueryParameter("code")
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrEmpty()) {
            showMessage("認証エラー: $error", isError = true)
            return
        }
        if (code.isNullOrEmpty()) return
        viewModelScope.launch {
            val verifier = authManager.consumePendingCodeVerifier()
            if (verifier.isNullOrEmpty()) {
                emitMessage("認証セッションが見つかりません。もう一度ログインしてください。", true)
                return@launch
            }
            loginWithOAuthCode(code, verifier)
        }
    }

    fun loginWithOAuthCode(code: String, codeVerifier: String) {
        viewModelScope.launch {
            emitMessage("pixivトークンを取得中...")
            val result = authManager.loginWithCode(code, codeVerifier)
            result.onSuccess { user ->
                emitMessage("「${user.name}」でログインしました")
            }.onFailure { e ->
                emitMessage("ログインエラー: ${e.message}", true)
            }
        }
    }

    fun loginWithRefreshToken(token: String) {
        viewModelScope.launch {
            emitMessage("トークンを認証中...")
            val result = authManager.loginWithRefreshToken(token)
            result.onSuccess { user ->
                emitMessage("「${user.name}」で連携完了しました")
            }.onFailure { e ->
                emitMessage("連携エラー: ${e.message}", true)
            }
        }
    }

    private fun emitMessage(
        text: String,
        isError: Boolean = false,
        replacePrevious: Boolean = true,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        _messages.tryEmit(UiMessage(text, isError, replacePrevious, actionLabel, onAction))
    }

    fun showMessage(text: String, isError: Boolean = false) {
        emitMessage(text, isError, replacePrevious = true)
    }

    fun switchAccount(userId: Long) {
        if (_isSwitchingAccount.value || currentUser.value?.id == userId) return
        viewModelScope.launch {
            _isSwitchingAccount.value = true
            try {
                val targetName = savedAccounts.value.find { it.user.id == userId }?.user?.name ?: "アカウント"
                emitMessage("「$targetName」に切り替え中...")
                val result = authManager.switchAccount(userId)
                result.onSuccess { user ->
                    emitMessage("「${user.name}」に切り替えました")
                }.onFailure { e ->
                    emitMessage("アカウント切替失敗: ${e.message}", true)
                }
            } finally {
                _isSwitchingAccount.value = false
            }
        }
    }

    fun removeSavedAccount(userId: Long) {
        if (_isSwitchingAccount.value) return
        viewModelScope.launch {
            _isSwitchingAccount.value = true
            try {
                val wasActive = currentUser.value?.id == userId
                val removedName = savedAccounts.value.find { it.user.id == userId }?.user?.name ?: "アカウント"
                val result = authManager.removeAccount(userId)
                result.onSuccess { nextUser ->
                    if (wasActive) {
                        if (nextUser != null) {
                            // authManager.removeAccount already switched to nextUser and triggered refreshAllTabs()
                            emitMessage("「$removedName」からログアウトし、「${nextUser.name}」に切り替えました")
                        } else {
                            refreshAllJob?.cancel()
                            clearAccountState(clearFeeds = true)
                            lastLoadedUserId = 0L
                            repository.clearLocalBookmarks()
                            emitMessage("「$removedName」からログアウトしました")
                        }
                    } else {
                        emitMessage("「$removedName」を削除しました")
                    }
                }.onFailure { e ->
                    emitMessage("削除失敗: ${e.message}", true)
                }
            } finally {
                _isSwitchingAccount.value = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            refreshAllJob?.cancel()
            clearAccountState(clearFeeds = true)
            lastLoadedUserId = 0L
            repository.clearLocalBookmarks()
            authManager.logout()
            emitMessage("すべてのアカウントからログアウトしました")
        }
    }
}
