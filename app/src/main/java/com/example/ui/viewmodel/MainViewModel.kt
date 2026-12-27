package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferencesManager
import com.example.data.local.LocalBookmarkEntity
import com.example.data.local.MutedTagEntity
import com.example.data.local.MutedUserEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.ViewingHistoryEntity
import com.example.data.model.AccountProfileStats
import com.example.data.model.AppSettings
import com.example.data.model.Author
import com.example.data.model.BookmarkSortOrder
import com.example.data.model.BookmarkTagItem
import com.example.data.model.BookmarkToastMode
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.PixivUser
import com.example.data.model.RankingMode
import com.example.data.model.SearchMode
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.StartTabOption
import com.example.data.model.TagSuggestion
import com.example.data.model.TrendingTag
import com.example.data.model.UserSearchResult
import com.example.data.network.MockIllustData
import com.example.data.network.PixivAuthManager
import com.example.data.network.PkceUtil
import com.example.data.repository.PixivRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    val replacePrevious: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val authManager = PixivAuthManager(application)
    val preferencesManager = AppPreferencesManager(application)
    private val database = AppDatabase.getInstance(application)
    val repository = PixivRepository(application, authManager, database)

    // Current navigation tab
    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    // Home sub-tab (おすすめ / フォロー新着 / マンガ)
    private val _homeFeedMode = MutableStateFlow(HomeFeedMode.RECOMMENDED)
    val homeFeedMode: StateFlow<HomeFeedMode> = _homeFeedMode.asStateFlow()

    // Current logged-in Pixiv user
    val currentUser: StateFlow<PixivUser?> = authManager.currentUser

    // Ranking Mode
    private val _rankingMode = MutableStateFlow(RankingMode.DAY)
    val rankingMode: StateFlow<RankingMode> = _rankingMode.asStateFlow()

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

    // Selected Illust & Author detail overlays
    private val _selectedIllust = MutableStateFlow<Illust?>(null)
    val selectedIllust: StateFlow<Illust?> = _selectedIllust.asStateFlow()

    private val _relatedIllusts = MutableStateFlow<List<Illust>>(emptyList())
    val relatedIllusts: StateFlow<List<Illust>> = _relatedIllusts.asStateFlow()

    private val _selectedAuthor = MutableStateFlow<Author?>(null)
    val selectedAuthor: StateFlow<Author?> = _selectedAuthor.asStateFlow()

    private val _authorIllusts = MutableStateFlow<List<Illust>>(emptyList())
    val authorIllusts: StateFlow<List<Illust>> = _authorIllusts.asStateFlow()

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

    val viewingHistory: StateFlow<List<ViewingHistoryEntity>> = repository.viewingHistory
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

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
            _filterOptions.value = savedFilter
            _appSettings.value = savedSettings
            _searchTarget.value = savedSettings.defaultSearchTarget
            _searchMode.value = savedSettings.defaultSearchMode
            repository.rateLimitProtectionEnabled = savedSettings.bookmarkRateLimitProtection
            repository.saveFilenameFormat = savedSettings.saveFilenameFormat

            when (savedSettings.startTab) {
                StartTabOption.HOME -> _currentTab.value = AppTab.HOME
                StartTabOption.RANKING -> _currentTab.value = AppTab.RANKING
                StartTabOption.MANGA -> {
                    _currentTab.value = AppTab.HOME
                    _homeFeedMode.value = HomeFeedMode.MANGA
                }
                StartTabOption.SEARCH -> _currentTab.value = AppTab.SEARCH
                StartTabOption.BOOKMARKS -> _currentTab.value = AppTab.BOOKMARKS
            }
            _settingsLoaded.value = true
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

        // 3. Re-filter when muted users/tags change (skip initial emission)
        viewModelScope.launch {
            combine(repository.mutedUserIds, repository.mutedTagNames) { u, t -> u to t }
                .drop(1)
                .collect {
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
        loadHome()
        loadRankings()
        loadTrendingTags()
        if (authManager.isUserLoggedIn()) {
            loadBookmarks()
            loadBookmarkTags()
            loadAccountHistory()
            loadFollowingUsers()
            loadAccountProfileStats()
            val uid = authManager.getCurrentUserId()
            if (uid > 0L && accountMutesSyncedForUserId != uid) {
                accountMutesSyncedForUserId = uid
                syncAccountMutes(showToast = false)
            }
        } else {
            clearAccountState()
        }
        if (_hasSearched.value) {
            executeSearch(_searchQuery.value, recordHistory = false)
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

    private fun clearAccountState() {
        _cloudBookmarks.value = emptyList()
        _bookmarkTags.value = emptyList()
        _selectedBookmarkTag.value = null
        _accountBrowsingHistory.value = emptyList()
        _followingUsers.value = emptyList()
        _accountStats.value = null
        _followedAuthorIds.value = emptySet()
        accountMutesSyncedForUserId = 0L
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
    fun updateFilter(options: FilterOptions) {
        _filterOptions.value = options
        viewModelScope.launch {
            preferencesManager.saveFilterOptions(options)
        }
        refreshAllTabs()
    }

    fun updateAppSettings(settings: AppSettings) {
        _appSettings.value = settings
        repository.rateLimitProtectionEnabled = settings.bookmarkRateLimitProtection
        repository.saveFilenameFormat = settings.saveFilenameFormat
        viewModelScope.launch {
            preferencesManager.saveAppSettings(settings)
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
        loadHome()
        if (_hasSearched.value) {
            executeSearch(_searchQuery.value, recordHistory = false)
        }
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
        viewModelScope.launch {
            _isLoadingHome.value = true
            try {
                val result = when (_homeFeedMode.value) {
                    HomeFeedMode.RECOMMENDED -> repository.getRecommendedIllusts(_filterOptions.value)
                    HomeFeedMode.FOLLOWING -> repository.getFollowIllusts(_filterOptions.value)
                    HomeFeedMode.MANGA -> repository.getMangaRecommended(_filterOptions.value)
                }
                cacheIllusts(result.illusts)
                homeNextUrl = result.nextUrl
                _homeIllusts.value = result.illusts
            } catch (_: Exception) {
                emitMessage("ホームの取得に失敗しました", true)
            } finally {
                _isLoadingHome.value = false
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
                    HomeFeedMode.RECOMMENDED -> repository.getRecommendedIllusts(_filterOptions.value, nextUrl = next)
                    HomeFeedMode.FOLLOWING -> repository.getFollowIllusts(_filterOptions.value, nextUrl = next)
                    HomeFeedMode.MANGA -> repository.getMangaRecommended(_filterOptions.value, nextUrl = next)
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
        viewModelScope.launch {
            _isLoadingRanking.value = true
            try {
                val result = repository.getRankings(_rankingMode.value, _filterOptions.value)
                cacheIllusts(result.illusts)
                rankingNextUrl = result.nextUrl
                _rankingIsDemo.value = result.isDemo
                _rankingIllusts.value = result.illusts
            } catch (_: Exception) {
                emitMessage("ランキングの取得に失敗しました", true)
            } finally {
                _isLoadingRanking.value = false
            }
        }
    }

    fun loadMoreRankings() {
        val next = rankingNextUrl ?: return
        if (isLoadingMoreRanking || _isLoadingRanking.value) return
        viewModelScope.launch {
            isLoadingMoreRanking = true
            try {
                val result = repository.getRankings(_rankingMode.value, _filterOptions.value, nextUrl = next)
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

        viewModelScope.launch {
            _isDeepSearching.value = true
            _deepSearchProgress.value = "作品を一括取得して人気順比較中..."
            try {
                val result = repository.searchIllusts(
                    query = if (recordHistory) trimmed else trimmed.ifBlank { if (isManga) "漫画" else "オリジナル" },
                    filter = _filterOptions.value,
                    searchTarget = effectiveTarget,
                    mangaOnly = isManga,
                    titlePriority = isTitle,
                    pageBatchLimit = pageLimit
                ) { current, total ->
                    _deepSearchProgress.value = "作品を集計中: $current / $total 件取得"
                }
                cacheIllusts(result.illusts)
                searchNextUrl = result.nextUrl
                _searchIllusts.value = result.illusts
            } catch (e: Exception) {
                emitMessage("検索中にエラーが発生しました: ${e.message}", true)
            } finally {
                _isDeepSearching.value = false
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
                    nextUrl = next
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
        val pool = getAllCachedIllusts().filter { illust ->
            (!_filterOptions.value.safeModeOnly || !illust.isR18)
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
    fun openIllustDetail(illust: Illust) {
        illustCache[illust.id] = illust
        _selectedIllust.value = illust
        viewModelScope.launch {
            repository.recordHistory(illust)
            val related = repository.getRelatedIllusts(illust.id, _filterOptions.value)
            cacheIllusts(related)
            _relatedIllusts.value = related
        }
    }

    fun closeIllustDetail() {
        _selectedIllust.value = null
    }

    fun openAuthorDetail(author: Author) {
        _selectedAuthor.value = author
        _isLoadingAuthor.value = true
        viewModelScope.launch {
            try {
                val works = repository.getUserIllusts(author.id, _filterOptions.value)
                cacheIllusts(works)
                _authorIllusts.value = works
            } finally {
                _isLoadingAuthor.value = false
            }
        }
    }

    fun closeAuthorDetail() {
        _selectedAuthor.value = null
        _authorIllusts.value = emptyList()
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

    // --- Mute Actions ---
    fun muteUser(author: Author) {
        viewModelScope.launch {
            repository.muteUser(author)
            emitMessage("「${author.name}」を非表示にしました（無制限）")
            if (_selectedIllust.value?.author?.id == author.id) {
                closeIllustDetail()
            }
            if (_selectedAuthor.value?.id == author.id) {
                closeAuthorDetail()
            }
            refreshAllTabs()
        }
    }

    fun unmuteUser(userId: Long) {
        viewModelScope.launch {
            repository.unmuteUser(userId)
            emitMessage("ユーザーの非表示を解除しました")
            refreshAllTabs()
        }
    }

    fun muteTag(tagName: String) {
        viewModelScope.launch {
            repository.muteTag(tagName)
            emitMessage("タグ「$tagName」を非表示にしました")
            refreshAllTabs()
        }
    }

    fun unmuteTag(tagName: String) {
        viewModelScope.launch {
            repository.unmuteTag(tagName)
            emitMessage("タグの非表示を解除しました")
            refreshAllTabs()
        }
    }

    fun clearAllMutes() {
        viewModelScope.launch {
            repository.clearAllMutes()
            emitMessage("非表示リストをすべてクリアしました")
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

    private fun updateBookmarkStateEverywhere(id: Long, bookmarked: Boolean) {
        illustCache[id]?.let { illustCache[id] = it.copy(isBookmarked = bookmarked) }
        _homeIllusts.value = _homeIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _rankingIllusts.value = _rankingIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _searchIllusts.value = _searchIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
        _authorIllusts.value = _authorIllusts.value.map { if (it.id == id) it.copy(isBookmarked = bookmarked) else it }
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

    private fun emitMessage(text: String, isError: Boolean = false, replacePrevious: Boolean = true) {
        _messages.tryEmit(UiMessage(text, isError, replacePrevious))
    }

    fun showMessage(text: String, isError: Boolean = false) {
        emitMessage(text, isError, replacePrevious = true)
    }

    fun setGuestMode() {
        authManager.setGuestMode()
        emitMessage("ゲストモードに切り替えました")
    }

    fun logout() {
        viewModelScope.launch {
            clearAccountState()
            authManager.logout()
            emitMessage("ログアウトしました")
        }
    }
}
