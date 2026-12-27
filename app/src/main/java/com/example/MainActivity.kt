package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import coil.Coil
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import com.example.data.model.FilterOptions
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.FollowingDialog
import com.example.ui.components.HistoryDialog
import com.example.ui.components.IllustDetailScreen
import com.example.ui.components.MuteManagerDialog
import com.example.ui.components.PixivLoginDialog
import com.example.ui.components.PixivOAuthWebViewDialog
import com.example.ui.screens.AuthorDetailScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RankingScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PxViewTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalCoilApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val imageLoader = ImageLoader.Builder(this)
            .okHttpClient(viewModel.repository.okHttpClient)
            .respectCacheHeaders(false)
            .build()
        Coil.setImageLoader(imageLoader)

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            PxViewTheme {
                val snackbarHostState = remember { SnackbarHostState() }
                val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
                val homeFeedMode by viewModel.homeFeedMode.collectAsStateWithLifecycle()
                val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
                val rankingMode by viewModel.rankingMode.collectAsStateWithLifecycle()
                val rankingIsDemo by viewModel.rankingIsDemo.collectAsStateWithLifecycle()
                val bookmarkMode by viewModel.bookmarkMode.collectAsStateWithLifecycle()
                val bookmarkSortOrder by viewModel.bookmarkSortOrder.collectAsStateWithLifecycle()
                val bookmarkFilterQuery by viewModel.bookmarkFilterQuery.collectAsStateWithLifecycle()
                val filterOptions by viewModel.filterOptions.collectAsStateWithLifecycle()
                val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
                val bookmarkQueueCount by viewModel.bookmarkQueueCount.collectAsStateWithLifecycle()
                val bookmarkCooldownActive by viewModel.bookmarkCooldownActive.collectAsStateWithLifecycle()

                val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                val searchMode by viewModel.searchMode.collectAsStateWithLifecycle()
                val searchTarget by viewModel.searchTarget.collectAsStateWithLifecycle()
                val hasSearched by viewModel.hasSearched.collectAsStateWithLifecycle()
                val tagSuggestions by viewModel.tagSuggestions.collectAsStateWithLifecycle()
                val trendingTags by viewModel.trendingTags.collectAsStateWithLifecycle()
                val isLoadingTrending by viewModel.isLoadingTrending.collectAsStateWithLifecycle()
                val userSearchResults by viewModel.userSearchResults.collectAsStateWithLifecycle()
                val isDeepSearching by viewModel.isDeepSearching.collectAsStateWithLifecycle()
                val deepSearchProgress by viewModel.deepSearchProgress.collectAsStateWithLifecycle()

                val homeIllusts by viewModel.homeIllusts.collectAsStateWithLifecycle()
                val rankingIllusts by viewModel.rankingIllusts.collectAsStateWithLifecycle()
                val searchIllusts by viewModel.searchIllusts.collectAsStateWithLifecycle()
                val cloudBookmarks by viewModel.cloudBookmarks.collectAsStateWithLifecycle()
                val bookmarkTags by viewModel.bookmarkTags.collectAsStateWithLifecycle()
                val selectedBookmarkTag by viewModel.selectedBookmarkTag.collectAsStateWithLifecycle()
                val accountBrowsingHistory by viewModel.accountBrowsingHistory.collectAsStateWithLifecycle()
                val isLoadingAccountHistory by viewModel.isLoadingAccountHistory.collectAsStateWithLifecycle()
                val followingUsers by viewModel.followingUsers.collectAsStateWithLifecycle()
                val isLoadingFollowing by viewModel.isLoadingFollowing.collectAsStateWithLifecycle()
                val accountStats by viewModel.accountStats.collectAsStateWithLifecycle()
                val selectedIllust by viewModel.selectedIllust.collectAsStateWithLifecycle()
                val relatedIllusts by viewModel.relatedIllusts.collectAsStateWithLifecycle()
                val selectedAuthor by viewModel.selectedAuthor.collectAsStateWithLifecycle()
                val authorIllusts by viewModel.authorIllusts.collectAsStateWithLifecycle()
                val isLoadingAuthor by viewModel.isLoadingAuthor.collectAsStateWithLifecycle()

                val isLoadingHome by viewModel.isLoadingHome.collectAsStateWithLifecycle()
                val isLoadingRanking by viewModel.isLoadingRanking.collectAsStateWithLifecycle()
                val isLoadingBookmarks by viewModel.isLoadingBookmarks.collectAsStateWithLifecycle()

                val mutedUsers by viewModel.mutedUsers.collectAsStateWithLifecycle()
                val mutedTags by viewModel.mutedTags.collectAsStateWithLifecycle()
                val viewingHistory by viewModel.viewingHistory.collectAsStateWithLifecycle()
                val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
                val localBookmarks by viewModel.localBookmarks.collectAsStateWithLifecycle()
                val followedAuthorIds by viewModel.followedAuthorIds.collectAsStateWithLifecycle()

                var showFilterSheet by remember { mutableStateOf(false) }
                var showMuteDialog by remember { mutableStateOf(false) }
                var showLoginDialog by remember { mutableStateOf(false) }
                var showOAuthWebDialog by remember { mutableStateOf(false) }
                var showHistoryDialog by remember { mutableStateOf(false) }
                var showFollowingDialog by remember { mutableStateOf(false) }
                val filterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

                val isLoggedIn = currentUser != null && currentUser?.isGuest == false
                val mutedUserIdSet = remember(mutedUsers) { mutedUsers.map { it.userId }.toSet() }

                // Latest-wins Snackbar listener — dismisses previous toast immediately so toasts NEVER pile up!
                LaunchedEffect(Unit) {
                    viewModel.messages.collect { message ->
                        if (message.replacePrevious) {
                            snackbarHostState.currentSnackbarData?.dismiss()
                        }
                        snackbarHostState.showSnackbar(
                            message = message.text,
                            actionLabel = if (message.isError) "閉じる" else null,
                            duration = if (message.isError) SnackbarDuration.Long else SnackbarDuration.Short
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (selectedIllust == null && selectedAuthor == null) {
                                NavigationBar(
                                    modifier = Modifier
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                        .testTag("main_bottom_nav"),
                                    tonalElevation = 8.dp
                                ) {
                                    NavigationBarItem(
                                        selected = currentTab == AppTab.HOME,
                                        onClick = { viewModel.setTab(AppTab.HOME) },
                                        icon = {
                                            Icon(
                                                if (currentTab == AppTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                                contentDescription = "ホーム"
                                            )
                                        },
                                        label = { Text("ホーム", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(selectedIconColor = PixivBlue),
                                        modifier = Modifier.testTag("nav_tab_home")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == AppTab.RANKING,
                                        onClick = { viewModel.setTab(AppTab.RANKING) },
                                        icon = {
                                            Icon(
                                                if (currentTab == AppTab.RANKING) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents,
                                                contentDescription = "ランキング"
                                            )
                                        },
                                        label = { Text("ランキング", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(selectedIconColor = PixivBlue),
                                        modifier = Modifier.testTag("nav_tab_ranking")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == AppTab.SEARCH,
                                        onClick = { viewModel.setTab(AppTab.SEARCH) },
                                        icon = {
                                            Icon(
                                                if (currentTab == AppTab.SEARCH) Icons.Filled.Search else Icons.Outlined.Search,
                                                contentDescription = "検索"
                                            )
                                        },
                                        label = { Text("検索", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(selectedIconColor = PixivBlue),
                                        modifier = Modifier.testTag("nav_tab_search")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == AppTab.BOOKMARKS,
                                        onClick = { viewModel.setTab(AppTab.BOOKMARKS) },
                                        icon = {
                                            Icon(
                                                if (currentTab == AppTab.BOOKMARKS) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                contentDescription = "ブックマーク"
                                            )
                                        },
                                        label = { Text("ブクマ", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(selectedIconColor = PixivBlue),
                                        modifier = Modifier.testTag("nav_tab_bookmarks")
                                    )

                                    NavigationBarItem(
                                        selected = currentTab == AppTab.PROFILE,
                                        onClick = { viewModel.setTab(AppTab.PROFILE) },
                                        icon = {
                                            Icon(
                                                if (currentTab == AppTab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                                contentDescription = "マイページ"
                                            )
                                        },
                                        label = { Text("マイページ", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(selectedIconColor = PixivBlue),
                                        modifier = Modifier.testTag("nav_tab_profile")
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when (currentTab) {
                                AppTab.HOME -> {
                                    HomeScreen(
                                        illusts = homeIllusts,
                                        homeFeedMode = homeFeedMode,
                                        isLoading = isLoadingHome,
                                        currentUser = currentUser,
                                        filterOptions = filterOptions,
                                        appSettings = appSettings,
                                        mutedCount = mutedUsers.size + mutedTags.size,
                                        bookmarkQueueCount = bookmarkQueueCount,
                                        bookmarkCooldownActive = bookmarkCooldownActive,
                                        onSelectFeedMode = { viewModel.setHomeFeedMode(it) },
                                        onSelectSortOrder = { viewModel.setSortOrder(it) },
                                        onOpenFilter = { showFilterSheet = true },
                                        onOpenMuteManager = { showMuteDialog = true },
                                        onOpenLogin = { showLoginDialog = true },
                                        onRandomIllust = { viewModel.openRandomIllust() },
                                        onRefresh = { viewModel.loadHome() },
                                        onLoadMore = { viewModel.loadMoreHome() },
                                        onSelectIllust = { viewModel.openIllustDetail(it) },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) },
                                        onResetFilter = { viewModel.updateFilter(FilterOptions()) }
                                    )
                                }

                                AppTab.RANKING -> {
                                    RankingScreen(
                                        illusts = rankingIllusts,
                                        selectedMode = rankingMode,
                                        isLoading = isLoadingRanking,
                                        isDemo = rankingIsDemo,
                                        filterOptions = filterOptions,
                                        appSettings = appSettings,
                                        onSelectMode = { viewModel.setRankingMode(it) },
                                        onRefresh = { viewModel.loadRankings() },
                                        onLoadMore = { viewModel.loadMoreRankings() },
                                        onOpenFilter = { showFilterSheet = true },
                                        onSelectIllust = { viewModel.openIllustDetail(it) },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) }
                                    )
                                }

                                AppTab.SEARCH -> {
                                    SearchScreen(
                                        searchQuery = searchQuery,
                                        searchMode = searchMode,
                                        searchTarget = searchTarget,
                                        hasSearched = hasSearched,
                                        searchHistory = searchHistory,
                                        tagSuggestions = tagSuggestions,
                                        trendingTags = trendingTags,
                                        isLoadingTrending = isLoadingTrending,
                                        illusts = searchIllusts,
                                        userResults = userSearchResults,
                                        followedAuthorIds = followedAuthorIds,
                                        isDeepSearching = isDeepSearching,
                                        deepSearchProgress = deepSearchProgress,
                                        filterOptions = filterOptions,
                                        appSettings = appSettings,
                                        onQueryChange = { viewModel.setSearchQuery(it) },
                                        onSearchModeChange = { viewModel.setSearchMode(it) },
                                        onTargetChange = { viewModel.setSearchTarget(it) },
                                        onSearch = { viewModel.executeSearch(it) },
                                        onApplySuggestion = { viewModel.applyTagSuggestion(it) },
                                        onLoadMore = { viewModel.loadMoreSearch() },
                                        onRefreshTrending = { viewModel.loadTrendingTags() },
                                        onDeleteHistory = { viewModel.deleteSearchHistory(it) },
                                        onClearHistory = { viewModel.clearSearchHistory() },
                                        onOpenFilter = { showFilterSheet = true },
                                        onUpdateFilter = { viewModel.updateFilter(it) },
                                        onSelectIllust = { viewModel.openIllustDetail(it) },
                                        onOpenAuthor = { viewModel.openAuthorDetail(it) },
                                        onFollowToggle = { viewModel.toggleFollowAuthor(it) },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) }
                                    )
                                }

                                AppTab.BOOKMARKS -> {
                                    BookmarksScreen(
                                        isLoggedIn = isLoggedIn,
                                        bookmarkMode = bookmarkMode,
                                        bookmarkSortOrder = bookmarkSortOrder,
                                        bookmarkFilterQuery = bookmarkFilterQuery,
                                        bookmarkTags = bookmarkTags,
                                        selectedBookmarkTag = selectedBookmarkTag,
                                        cloudBookmarks = cloudBookmarks,
                                        localBookmarks = localBookmarks,
                                        allIllusts = viewModel.getAllCachedIllusts(),
                                        mutedUserIds = mutedUserIdSet,
                                        appSettings = appSettings,
                                        isLoading = isLoadingBookmarks,
                                        onSelectMode = { viewModel.setBookmarkMode(it) },
                                        onSelectSortOrder = { viewModel.setBookmarkSortOrder(it) },
                                        onSelectBookmarkTag = { viewModel.selectBookmarkTag(it) },
                                        onFilterQueryChange = { viewModel.setBookmarkFilterQuery(it) },
                                        onRefresh = {
                                            viewModel.loadBookmarks()
                                            viewModel.loadBookmarkTags()
                                        },
                                        onLoadMore = { viewModel.loadMoreBookmarks() },
                                        onSelectIllust = { viewModel.openIllustDetail(it) },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) }
                                    )
                                }

                                AppTab.PROFILE -> {
                                    ProfileScreen(
                                        currentUser = currentUser,
                                        accountStats = accountStats,
                                        followingCount = followingUsers.size,
                                        accountHistoryCount = accountBrowsingHistory.size,
                                        mutedUsersCount = mutedUsers.size,
                                        mutedTagsCount = mutedTags.size,
                                        historyCount = viewingHistory.size,
                                        searchHistoryCount = searchHistory.size,
                                        filterOptions = filterOptions,
                                        appSettings = appSettings,
                                        onOpenLoginDialog = { showLoginDialog = true },
                                        onOpenMyWorks = {
                                            val uid = currentUser?.id ?: 0L
                                            if (uid > 0L) viewModel.openAuthorById(uid)
                                        },
                                        onOpenFollowing = {
                                            viewModel.loadFollowingUsers()
                                            showFollowingDialog = true
                                        },
                                        onSyncAccountData = { viewModel.syncAllAccountData() },
                                        onOpenMuteManager = { showMuteDialog = true },
                                        onOpenHistory = {
                                            if (isLoggedIn) viewModel.loadAccountHistory()
                                            showHistoryDialog = true
                                        },
                                        onRandomIllust = { viewModel.openRandomIllust() },
                                        onUpdateFilter = { viewModel.updateFilter(it) },
                                        onUpdateSettings = { viewModel.updateAppSettings(it) },
                                        onClearHistory = { viewModel.clearHistory() },
                                        onClearSearchHistory = { viewModel.clearSearchHistory() },
                                        onClearImageCache = {
                                            Coil.imageLoader(this@MainActivity).diskCache?.clear()
                                            Coil.imageLoader(this@MainActivity).memoryCache?.clear()
                                            viewModel.showMessage("画像キャッシュを削除しました")
                                        },
                                        onResetAllSettings = { viewModel.resetAllSettings() }
                                    )
                                }
                            }
                        }
                    }

                    // Overlays sit OUTSIDE Scaffold innerPadding so statusBarsPadding() is applied EXACTLY once!
                    AnimatedVisibility(
                        visible = selectedAuthor != null,
                        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                    ) {
                        selectedAuthor?.let { author ->
                            AuthorDetailScreen(
                                author = author,
                                illusts = authorIllusts,
                                isLoading = isLoadingAuthor,
                                isFollowed = followedAuthorIds.contains(author.id),
                                onBack = { viewModel.closeAuthorDetail() },
                                onFollowToggle = { viewModel.toggleFollowAuthor(author.id) },
                                onMuteAuthor = { viewModel.muteUser(it) },
                                onSelectIllust = { viewModel.openIllustDetail(it) },
                                onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                onDownload = { viewModel.downloadImage(it) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedIllust != null,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        selectedIllust?.let { illust ->
                            IllustDetailScreen(
                                illust = illust,
                                isFollowed = followedAuthorIds.contains(illust.author.id),
                                relatedIllusts = relatedIllusts,
                                imageQuality = appSettings.imageQuality,
                                onBack = { viewModel.closeIllustDetail() },
                                onBookmarkToggle = { viewModel.toggleBookmark(illust) },
                                onPrivateBookmark = { viewModel.addPrivateBookmark(illust) },
                                onFollowToggle = { viewModel.toggleFollowAuthor(illust.author.id) },
                                onOpenAuthor = { author ->
                                    viewModel.closeIllustDetail()
                                    viewModel.openAuthorDetail(author)
                                },
                                onMuteAuthor = { viewModel.muteUser(it) },
                                onMuteTag = { viewModel.muteTag(it) },
                                onSearchTag = { tag ->
                                    viewModel.closeIllustDetail()
                                    viewModel.closeAuthorDetail()
                                    viewModel.setTab(AppTab.SEARCH)
                                    viewModel.setSearchQuery(tag)
                                    viewModel.executeSearch(tag)
                                },
                                onDownload = { pageIndex -> viewModel.downloadImage(illust, pageIndex) },
                                onDownloadAll = { viewModel.downloadAllPages(illust) },
                                onSetWallpaper = { pageIndex -> viewModel.setWallpaper(illust, pageIndex) },
                                onOpenRelated = { viewModel.openIllustDetail(it) },
                                onNotify = { msg -> viewModel.showMessage(msg) }
                            )
                        }
                    }

                    // Modals & Sheets
                    if (showFilterSheet) {
                        FilterBottomSheet(
                            sheetState = filterSheetState,
                            initialFilter = filterOptions,
                            onDismiss = { showFilterSheet = false },
                            onApply = { newFilter ->
                                showFilterSheet = false
                                viewModel.updateFilter(newFilter)
                            }
                        )
                    }

                    if (showMuteDialog) {
                        MuteManagerDialog(
                            mutedUsers = mutedUsers,
                            mutedTags = mutedTags,
                            onDismiss = { showMuteDialog = false },
                            onUnmuteUser = { viewModel.unmuteUser(it) },
                            onUnmuteTag = { viewModel.unmuteTag(it) },
                            onAddMuteUser = { viewModel.muteUser(it) },
                            onAddMuteTag = { viewModel.muteTag(it) },
                            onClearAllMutes = { viewModel.clearAllMutes() }
                        )
                    }

                    if (showLoginDialog) {
                        PixivLoginDialog(
                            currentUser = currentUser,
                            onDismiss = { showLoginDialog = false },
                            onStartBrowserLogin = {
                                showLoginDialog = false
                                launchExternalBrowserLogin {
                                    showOAuthWebDialog = true
                                }
                            },
                            onStartOAuthWebLogin = {
                                showLoginDialog = false
                                showOAuthWebDialog = true
                            },
                            onLoginWithToken = { refreshToken ->
                                viewModel.loginWithRefreshToken(refreshToken)
                            },
                            onSwitchGuestMode = { viewModel.setGuestMode() },
                            onLogout = { viewModel.logout() }
                        )
                    }

                    if (showOAuthWebDialog) {
                        PixivOAuthWebViewDialog(
                            onDismiss = { showOAuthWebDialog = false },
                            onSuccess = { code, codeVerifier ->
                                showOAuthWebDialog = false
                                viewModel.loginWithOAuthCode(code, codeVerifier)
                            },
                            onError = { errorMsg ->
                                showOAuthWebDialog = false
                                viewModel.showMessage("認証エラー: $errorMsg", isError = true)
                            }
                        )
                    }

                    if (showHistoryDialog) {
                        HistoryDialog(
                            isLoggedIn = isLoggedIn,
                            accountHistory = accountBrowsingHistory,
                            isLoadingAccountHistory = isLoadingAccountHistory,
                            localHistoryList = viewingHistory,
                            onDismiss = { showHistoryDialog = false },
                            onRefreshAccountHistory = { viewModel.loadAccountHistory() },
                            onLoadMoreAccountHistory = { viewModel.loadMoreAccountHistory() },
                            onSelectAccountIllust = { illust ->
                                showHistoryDialog = false
                                viewModel.openIllustDetail(illust)
                            },
                            onSelectLocalHistoryItem = { illustId ->
                                showHistoryDialog = false
                                val illust = viewModel.findIllustById(illustId)
                                if (illust != null) {
                                    viewModel.openIllustDetail(illust)
                                } else {
                                    viewModel.openIllustById(illustId)
                                }
                            },
                            onDeleteLocalItem = { viewModel.deleteHistoryItem(it) },
                            onClearAllLocal = { viewModel.clearHistory() }
                        )
                    }

                    if (showFollowingDialog) {
                        FollowingDialog(
                            isLoggedIn = isLoggedIn,
                            followingUsers = followingUsers,
                            isLoading = isLoadingFollowing,
                            onDismiss = { showFollowingDialog = false },
                            onRefresh = { viewModel.loadFollowingUsers() },
                            onLoadMore = { viewModel.loadMoreFollowingUsers() },
                            onOpenAuthor = { author ->
                                showFollowingDialog = false
                                viewModel.openAuthorDetail(author)
                            },
                            onSelectIllust = { illust ->
                                showFollowingDialog = false
                                viewModel.openIllustDetail(illust)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        when {
            data.scheme?.lowercase() == "pixiv" && data.host?.lowercase() == "account" -> {
                viewModel.handleOAuthRedirectUri(data)
            }
            data.scheme?.lowercase() == "https" &&
                (data.host?.lowercase() == "www.pixiv.net" || data.host?.lowercase() == "pixiv.net") -> {
                val url = data.toString()
                val illustId = Regex("""artworks/(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()
                val userId = Regex("""users/(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()
                when {
                    illustId != null -> viewModel.openIllustById(illustId)
                    userId != null -> viewModel.openAuthorById(userId)
                }
            }
        }
    }

    private fun launchExternalBrowserLogin(onFallbackWebView: () -> Unit) {
        lifecycleScope.launch {
            val loginUrl = viewModel.prepareBrowserOAuthUrl()
            try {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(loginUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(browserIntent)
            } catch (_: Exception) {
                viewModel.showMessage("外部ブラウザを開けないため、アプリ内認証に切り替えます", isError = true)
                onFallbackWebView()
            }
        }
    }
}
