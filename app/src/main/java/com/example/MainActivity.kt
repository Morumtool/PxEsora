package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import coil.Coil
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import com.example.data.backup.BackupManager
import com.example.data.model.Author
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.update.AppUpdateDownloader
import com.example.data.update.DownloadUpdateState
import com.example.data.update.UpdateInfo
import com.example.ui.components.BookmarkTagDialog
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.FollowingDialog
import com.example.ui.components.FrequencyWeightSheet
import com.example.ui.components.HistoryDialog
import com.example.ui.components.IllustDetailScreen
import com.example.ui.components.MuteManagerDialog
import com.example.ui.components.PixivLoginDialog
import com.example.ui.components.PixivOAuthWebViewDialog
import com.example.ui.components.UpdateDownloadDialog
import com.example.ui.screens.AuthorDetailScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginGateScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RankingScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.ThemeCustomizerScreen
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PxViewTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import com.example.util.ApkExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
            val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
            PxViewTheme(themeConfig = themeConfig) {
                val snackbarHostState = remember { SnackbarHostState() }
                val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
                val homeFeedMode by viewModel.homeFeedMode.collectAsStateWithLifecycle()
                val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
                val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
                val isSwitchingAccount by viewModel.isSwitchingAccount.collectAsStateWithLifecycle()
                val isSessionLoaded by viewModel.isSessionLoaded.collectAsStateWithLifecycle()
                val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
                val downloadUpdateState by viewModel.downloadUpdateState.collectAsStateWithLifecycle()
                val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
                val lastUpdateStatus by viewModel.lastUpdateStatus.collectAsStateWithLifecycle()
                val rankingMode by viewModel.rankingMode.collectAsStateWithLifecycle()
                val rankingIsDemo by viewModel.rankingIsDemo.collectAsStateWithLifecycle()
                val bookmarkMode by viewModel.bookmarkMode.collectAsStateWithLifecycle()
                val bookmarkSortOrder by viewModel.bookmarkSortOrder.collectAsStateWithLifecycle()
                val bookmarkFilterQuery by viewModel.bookmarkFilterQuery.collectAsStateWithLifecycle()
                val filterOptions by viewModel.filterOptions.collectAsStateWithLifecycle()
                val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
                val autoBackupInfo by viewModel.autoBackupInfo.collectAsStateWithLifecycle()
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
                val selectedRankingDate by viewModel.selectedRankingDate.collectAsStateWithLifecycle()
                val selectedIllust by viewModel.selectedIllust.collectAsStateWithLifecycle()
                val detailBrowseQueue by viewModel.detailBrowseQueue.collectAsStateWithLifecycle()
                val relatedIllusts by viewModel.relatedIllusts.collectAsStateWithLifecycle()
                val illustComments by viewModel.illustComments.collectAsStateWithLifecycle()
                val isLoadingComments by viewModel.isLoadingComments.collectAsStateWithLifecycle()
                val commentsHasMore by viewModel.commentsHasMore.collectAsStateWithLifecycle()
                val selectedAuthor by viewModel.selectedAuthor.collectAsStateWithLifecycle()
                val authorIllusts by viewModel.authorIllusts.collectAsStateWithLifecycle()
                val authorLoadedCount by viewModel.authorLoadedCount.collectAsStateWithLifecycle()
                val authorHasMore by viewModel.authorHasMore.collectAsStateWithLifecycle()
                val isLoadingMoreAuthor by viewModel.isLoadingMoreAuthor.collectAsStateWithLifecycle()
                val authorSearchQuery by viewModel.authorSearchQuery.collectAsStateWithLifecycle()
                val authorSearchTarget by viewModel.authorSearchTarget.collectAsStateWithLifecycle()
                val authorFilterOptions by viewModel.authorFilterOptions.collectAsStateWithLifecycle()
                val authorTagSuggestions by viewModel.authorTagSuggestions.collectAsStateWithLifecycle()
                val authorTopTags by viewModel.authorTopTags.collectAsStateWithLifecycle()
                val isLoadingAuthor by viewModel.isLoadingAuthor.collectAsStateWithLifecycle()

                val isLoadingHome by viewModel.isLoadingHome.collectAsStateWithLifecycle()
                val isLoadingRanking by viewModel.isLoadingRanking.collectAsStateWithLifecycle()
                val isLoadingBookmarks by viewModel.isLoadingBookmarks.collectAsStateWithLifecycle()

                val mutedUsers by viewModel.mutedUsers.collectAsStateWithLifecycle()
                val mutedTags by viewModel.mutedTags.collectAsStateWithLifecycle()
                val mutedIllusts by viewModel.mutedIllusts.collectAsStateWithLifecycle()
                val userFrequencyWeights by viewModel.userFrequencyWeights.collectAsStateWithLifecycle()
                val userFrequencyWeightMap by viewModel.userFrequencyWeightMap.collectAsStateWithLifecycle()
                val viewingHistory by viewModel.viewingHistory.collectAsStateWithLifecycle()
                val visitedIllustIds by viewModel.visitedIllustIds.collectAsStateWithLifecycle()
                val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
                val localBookmarks by viewModel.localBookmarks.collectAsStateWithLifecycle()
                val followedAuthorIds by viewModel.followedAuthorIds.collectAsStateWithLifecycle()

                var showFilterSheet by remember { mutableStateOf(false) }
                var showMuteDialog by remember { mutableStateOf(false) }
                var showLoginDialog by remember { mutableStateOf(false) }
                var showOAuthWebDialog by remember { mutableStateOf(false) }
                var oauthClearCookiesOnStart by remember { mutableStateOf(false) }
                var showHistoryDialog by remember { mutableStateOf(false) }
                var showFollowingDialog by remember { mutableStateOf(false) }
                var showThemeCustomizer by remember { mutableStateOf(false) }
                var frequencySheetAuthor by remember { mutableStateOf<Author?>(null) }
                var bookmarkTagTargetIllust by remember { mutableStateOf<Illust?>(null) }
                var ugoiraCacheSizeBytes by remember { mutableLongStateOf(0L) }
                val filterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

                val exportApkMimeType = remember { ApkExporter.defaultExportMimeType(this@MainActivity) }
                val exportApkLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument(exportApkMimeType)
                ) { targetUri ->
                    if (targetUri != null) {
                        lifecycleScope.launch {
                            viewModel.showMessage("パッケージを書き出し中...")
                            ApkExporter.exportApkToUri(this@MainActivity, targetUri)
                                .onSuccess { result ->
                                    val mb = String.format(Locale.US, "%.1f", result.bytesWritten / (1024.0 * 1024.0))
                                    val msg = if (result.isSplitBundle) {
                                        "Split APK一式 (.apks / ${result.apkCount}ファイル・${mb} MB) を保存しました"
                                    } else {
                                        "APKを保存しました (${mb} MB)"
                                    }
                                    viewModel.showMessage(msg)
                                }
                                .onFailure { e ->
                                    viewModel.showMessage("書き出し失敗: ${e.message}", isError = true)
                                }
                        }
                    }
                }

                val exportBackupLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/json")
                ) { targetUri ->
                    if (targetUri != null) {
                        viewModel.exportBackup(targetUri)
                    }
                }

                val importBackupLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { sourceUri ->
                    if (sourceUri != null) {
                        viewModel.importBackup(sourceUri)
                    }
                }

                var canInstallUnknownApps by remember {
                    mutableStateOf(AppUpdateDownloader.canRequestPackageInstalls(this@MainActivity))
                }
                var autoLaunchedInstallUri by remember { mutableStateOf<Uri?>(null) }

                fun launchApkInstaller(completed: DownloadUpdateState.Completed) {
                    runCatching {
                        startActivity(AppUpdateDownloader.buildInstallIntent(completed.contentUri))
                    }.onFailure { e ->
                        viewModel.showMessage("インストーラー起動失敗: ${e.message}", isError = true)
                    }
                }

                val installPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    val granted = AppUpdateDownloader.canRequestPackageInstalls(this@MainActivity)
                    canInstallUnknownApps = granted
                    val completed = viewModel.downloadUpdateState.value as? DownloadUpdateState.Completed
                    if (granted && completed != null) {
                        autoLaunchedInstallUri = completed.contentUri
                        launchApkInstaller(completed)
                    } else if (!granted && completed != null) {
                        viewModel.showMessage("インストール権限が未許可のまま戻りました", isError = true)
                    }
                }

                DisposableEffect(this@MainActivity) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            canInstallUnknownApps = AppUpdateDownloader.canRequestPackageInstalls(this@MainActivity)
                        }
                    }
                    lifecycle.addObserver(observer)
                    onDispose {
                        lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(downloadUpdateState) {
                    val completed = downloadUpdateState as? DownloadUpdateState.Completed
                    if (completed == null) {
                        if (downloadUpdateState is DownloadUpdateState.Idle) {
                            autoLaunchedInstallUri = null
                        }
                    } else {
                        val granted = AppUpdateDownloader.canRequestPackageInstalls(this@MainActivity)
                        canInstallUnknownApps = granted
                        if (granted && autoLaunchedInstallUri != completed.contentUri) {
                            autoLaunchedInstallUri = completed.contentUri
                            launchApkInstaller(completed)
                        }
                    }
                }

                LaunchedEffect(currentTab) {
                    if (currentTab == AppTab.PROFILE) {
                        ugoiraCacheSizeBytes = withContext(Dispatchers.IO) {
                            viewModel.ugoiraRepository.getCacheSizeBytes()
                        }
                    }
                }

                val isLoggedIn = currentUser != null
                val mutedUserIdSet = remember(mutedUsers) { mutedUsers.map { it.userId }.toSet() }
                val mutedIllustIdSet = remember(mutedIllusts) { mutedIllusts.map { it.illustId }.toSet() }

                // Latest-wins Snackbar listener with Undo action support
                LaunchedEffect(Unit) {
                    viewModel.messages.collect { message ->
                        if (message.replacePrevious) {
                            snackbarHostState.currentSnackbarData?.dismiss()
                        }
                        val label = message.actionLabel ?: if (message.isError) "閉じる" else null
                        val duration = when {
                            message.actionLabel != null -> SnackbarDuration.Long
                            message.isError -> SnackbarDuration.Long
                            else -> SnackbarDuration.Short
                        }
                        val result = snackbarHostState.showSnackbar(
                            message = message.text,
                            actionLabel = label,
                            duration = duration
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            message.onAction?.invoke()
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (!isSessionLoaded) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            CircularProgressIndicator(color = PixivBlue)
                        }
                    } else if (!isLoggedIn) {
                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            modifier = Modifier.fillMaxSize()
                        ) { innerPadding ->
                            LoginGateScreen(
                                onStartBrowserLogin = {
                                    launchExternalBrowserLogin {
                                        showOAuthWebDialog = true
                                    }
                                },
                                onStartOAuthWebLogin = {
                                    oauthClearCookiesOnStart = false
                                    showOAuthWebDialog = true
                                },
                                onLoginWithToken = { token ->
                                    viewModel.loginWithRefreshToken(token)
                                },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    } else {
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
                                        mutedCount = mutedUsers.size + mutedTags.size + mutedIllusts.size,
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
                                        onSelectIllust = { viewModel.openIllustDetail(it, sourceList = homeIllusts) },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) },
                                        onResetFilter = { viewModel.updateFilter(FilterOptions()) },
                                        onMuteIllust = { viewModel.muteIllust(it) },
                                        onReduceAuthorFrequency = { frequencySheetAuthor = it },
                                        onOpenAuthor = { viewModel.openAuthorDetail(it) },
                                        availableUpdate = availableUpdate,
                                        onDownloadUpdate = { openUpdateDownload(it) },
                                        onDismissUpdateBanner = { viewModel.dismissUpdateForSession() },
                                        onSkipUpdateVersion = { viewModel.skipUpdateVersion(it) },
                                        visitedIllustIds = visitedIllustIds,
                                        onBookmarkWithTags = { bookmarkTagTargetIllust = it },
                                        onSelectRegion = { viewModel.setRegionFilter(it) },
                                        savedAccounts = savedAccounts,
                                        onSwitchAccount = { viewModel.switchAccount(it) },
                                        isSwitchingAccount = isSwitchingAccount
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
                                        onSelectIllust = { viewModel.openIllustDetail(it, sourceList = rankingIllusts) },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) },
                                        onMuteIllust = { viewModel.muteIllust(it) },
                                        onReduceAuthorFrequency = { frequencySheetAuthor = it },
                                        onOpenAuthor = { viewModel.openAuthorDetail(it) },
                                        visitedIllustIds = visitedIllustIds,
                                        onBookmarkWithTags = { bookmarkTagTargetIllust = it },
                                        selectedDate = selectedRankingDate,
                                        onSelectDate = { viewModel.setRankingDate(it) },
                                        onShiftDate = { viewModel.shiftRankingDate(it) },
                                        onSelectRegion = { viewModel.setRegionFilter(it) }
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
                                        onSelectIllust = { viewModel.openIllustDetail(it, sourceList = searchIllusts) },
                                        onOpenAuthor = { viewModel.openAuthorDetail(it) },
                                        onFollowToggle = { viewModel.toggleFollowAuthor(it) },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) },
                                        onMuteIllust = { viewModel.muteIllust(it) },
                                        onReduceAuthorFrequency = { frequencySheetAuthor = it },
                                        visitedIllustIds = visitedIllustIds,
                                        onBookmarkWithTags = { bookmarkTagTargetIllust = it },
                                        onSelectRegion = { viewModel.setRegionFilter(it) }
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
                                        mutedIllustIds = mutedIllustIdSet,
                                        strictRegionFilter = filterOptions.strictRegionFilter,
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
                                        onSelectIllust = { selected, visibleList ->
                                            viewModel.openIllustDetail(selected, sourceList = visibleList)
                                        },
                                        onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                        onMuteAuthor = { viewModel.muteUser(it) },
                                        onDownload = { viewModel.downloadImage(it) },
                                        onMuteIllust = { viewModel.muteIllust(it) },
                                        onReduceAuthorFrequency = { frequencySheetAuthor = it },
                                        onOpenAuthor = { viewModel.openAuthorDetail(it) },
                                        visitedIllustIds = visitedIllustIds,
                                        onBookmarkWithTags = { bookmarkTagTargetIllust = it }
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
                                        onResetAllSettings = { viewModel.resetAllSettings() },
                                        ugoiraCacheSizeBytes = ugoiraCacheSizeBytes,
                                        onClearUgoiraCache = {
                                            viewModel.clearUgoiraCache()
                                            ugoiraCacheSizeBytes = 0L
                                        },
                                        availableUpdate = availableUpdate,
                                        isCheckingUpdate = isCheckingUpdate,
                                        lastUpdateStatus = lastUpdateStatus,
                                        onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                        onDownloadUpdate = { openUpdateDownload(it) },
                                        onOpenReleasesPage = { url -> openExternalUrl(url) },
                                        onExportApk = {
                                            exportApkLauncher.launch(
                                                ApkExporter.defaultExportFileName(
                                                    this@MainActivity,
                                                    BuildConfig.VERSION_NAME
                                                )
                                            )
                                        },
                                        onShareApk = { shareInstalledApk() },
                                        onExportBackup = {
                                            exportBackupLauncher.launch(BackupManager.defaultBackupFileName())
                                        },
                                        onImportBackup = {
                                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                        },
                                        autoBackupInfo = autoBackupInfo,
                                        onRunAutoBackupNow = { viewModel.runAutoBackupNow() },
                                        onRestoreAutoBackup = { viewModel.restoreFromLatestAutoBackup() },
                                        themeConfig = themeConfig,
                                        onUpdateThemeConfig = { viewModel.updateThemeConfig(it) },
                                        onOpenThemeCustomizer = { showThemeCustomizer = true },
                                        savedAccounts = savedAccounts,
                                        isSwitchingAccount = isSwitchingAccount,
                                        onSwitchAccount = { viewModel.switchAccount(it) }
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
                                loadedTotalCount = authorLoadedCount,
                                isLoading = isLoadingAuthor,
                                isLoadingMore = isLoadingMoreAuthor,
                                hasMore = authorHasMore,
                                isFollowed = followedAuthorIds.contains(author.id),
                                appearanceWeightPercent = userFrequencyWeightMap[author.id] ?: 100,
                                searchQuery = authorSearchQuery,
                                searchTarget = authorSearchTarget,
                                filterOptions = authorFilterOptions,
                                tagSuggestions = authorTagSuggestions,
                                topTags = authorTopTags,
                                onBack = { viewModel.closeAuthorDetail() },
                                onFollowToggle = { viewModel.toggleFollowAuthor(author.id) },
                                onMuteAuthor = { viewModel.muteUser(it) },
                                onMuteIllust = { viewModel.muteIllust(it) },
                                onUpdateWeight = { a, w -> viewModel.setUserFrequencyWeight(a, w) },
                                onSearchQueryChange = { viewModel.setAuthorSearchQuery(it) },
                                onExecuteSearch = { viewModel.executeAuthorSearch(it) },
                                onApplyTagSuggestion = { viewModel.applyAuthorTagSuggestion(it) },
                                onClearSuggestions = { viewModel.clearAuthorTagSuggestions() },
                                onSearchTargetChange = { viewModel.setAuthorSearchTarget(it) },
                                onUpdateFilter = { viewModel.updateAuthorFilterOptions(it) },
                                onLoadMore = { viewModel.loadMoreAuthorIllusts() },
                                onDeepLoadMore = { viewModel.deepLoadAuthorIllusts() },
                                onRandomPick = { viewModel.openAuthorRandomIllust() },
                                onSelectIllust = { viewModel.openIllustDetail(it, sourceList = authorIllusts) },
                                onBookmarkToggle = { viewModel.toggleBookmark(it) },
                                onDownload = { viewModel.downloadImage(it) },
                                onNotify = { msg -> viewModel.showMessage(msg) },
                                showVisitedBadge = appSettings.showVisitedBadge,
                                visitedIllustIds = visitedIllustIds,
                                onBookmarkWithTags = { bookmarkTagTargetIllust = it }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedIllust != null,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        selectedIllust?.let { illust ->
                            val queueIndex = detailBrowseQueue.indexOfFirst { it.id == illust.id }
                            IllustDetailScreen(
                                illust = illust,
                                isFollowed = followedAuthorIds.contains(illust.author.id),
                                relatedIllusts = relatedIllusts,
                                imageQuality = appSettings.imageQuality,
                                ugoiraRepository = viewModel.ugoiraRepository,
                                authorFrequencyWeightPercent = userFrequencyWeightMap[illust.author.id] ?: 100,
                                onMuteIllust = { viewModel.muteIllust(it) },
                                onUpdateAuthorWeight = { a, w -> viewModel.setUserFrequencyWeight(a, w) },
                                onBack = { viewModel.closeIllustDetail() },
                                onBookmarkToggle = { viewModel.toggleBookmark(illust) },
                                onPrivateBookmark = { viewModel.addPrivateBookmark(illust) },
                                onBookmarkWithTags = { bookmarkTagTargetIllust = illust },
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
                                onNotify = { msg -> viewModel.showMessage(msg) },
                                comments = illustComments,
                                isLoadingComments = isLoadingComments,
                                commentsHasMore = commentsHasMore,
                                onLoadMoreComments = { viewModel.loadMoreIllustComments() },
                                canNavigatePrev = queueIndex > 0,
                                canNavigateNext = queueIndex >= 0 && queueIndex < detailBrowseQueue.lastIndex,
                                onNavigatePrev = { viewModel.navigateDetailRelative(-1) },
                                onNavigateNext = { viewModel.navigateDetailRelative(1) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showThemeCustomizer,
                        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                    ) {
                        ThemeCustomizerScreen(
                            themeConfig = themeConfig,
                            onUpdateTheme = { viewModel.updateThemeConfig(it) },
                            onResetTheme = { viewModel.resetThemeConfig() },
                            onNotify = { msg -> viewModel.showMessage(msg) },
                            onBack = { showThemeCustomizer = false }
                        )
                    }

                    // Modals & Sheets
                    frequencySheetAuthor?.let { targetAuthor ->
                        FrequencyWeightSheet(
                            author = targetAuthor,
                            currentWeightPercent = userFrequencyWeightMap[targetAuthor.id] ?: 100,
                            onApplyWeight = { w -> viewModel.setUserFrequencyWeight(targetAuthor, w) },
                            onDismiss = { frequencySheetAuthor = null }
                        )
                    }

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
                            mutedIllusts = mutedIllusts,
                            userFrequencyWeights = userFrequencyWeights,
                            onDismiss = { showMuteDialog = false },
                            onUnmuteUser = { viewModel.unmuteUser(it) },
                            onUnmuteTag = { viewModel.unmuteTag(it) },
                            onUnmuteIllust = { viewModel.unmuteIllust(it) },
                            onUpdateUserWeight = { a, w -> viewModel.setUserFrequencyWeight(a, w) },
                            onRemoveUserWeight = { viewModel.removeUserFrequencyWeight(it) },
                            onAddMuteUser = { viewModel.muteUser(it) },
                            onAddMuteTag = { viewModel.muteTag(it) },
                            onClearAllMutes = { viewModel.clearAllMutes() }
                        )
                    }

                    if (showLoginDialog) {
                        PixivLoginDialog(
                            currentUser = currentUser,
                            savedAccounts = savedAccounts,
                            isSwitchingAccount = isSwitchingAccount,
                            onDismiss = { showLoginDialog = false },
                            onSwitchAccount = { viewModel.switchAccount(it) },
                            onRemoveAccount = { viewModel.removeSavedAccount(it) },
                            onStartBrowserLogin = {
                                showLoginDialog = false
                                launchExternalBrowserLogin {
                                    oauthClearCookiesOnStart = isLoggedIn
                                    showOAuthWebDialog = true
                                }
                            },
                            onStartOAuthWebLogin = {
                                showLoginDialog = false
                                oauthClearCookiesOnStart = isLoggedIn
                                showOAuthWebDialog = true
                            },
                            onLoginWithToken = { refreshToken ->
                                viewModel.loginWithRefreshToken(refreshToken)
                            },
                            onLogout = {
                                showLoginDialog = false
                                viewModel.logout()
                            }
                        )
                    }

                    } // end else (logged-in main UI)

                    if (showOAuthWebDialog) {
                        PixivOAuthWebViewDialog(
                            clearCookiesOnStart = oauthClearCookiesOnStart,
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

                    if (showHistoryDialog && isLoggedIn) {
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

                    if (showFollowingDialog && isLoggedIn) {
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

                    UpdateDownloadDialog(
                        state = downloadUpdateState,
                        canInstallUnknownApps = canInstallUnknownApps,
                        onRequestInstallPermission = {
                            runCatching {
                                installPermissionLauncher.launch(
                                    AppUpdateDownloader.buildManageUnknownSourcesIntent(this@MainActivity)
                                )
                            }.onFailure { e ->
                                viewModel.showMessage("権限設定を開けませんでした: ${e.message}", isError = true)
                            }
                        },
                        onInstallClick = { completed ->
                            if (AppUpdateDownloader.canRequestPackageInstalls(this@MainActivity)) {
                                launchApkInstaller(completed)
                            } else {
                                canInstallUnknownApps = false
                                runCatching {
                                    installPermissionLauncher.launch(
                                        AppUpdateDownloader.buildManageUnknownSourcesIntent(this@MainActivity)
                                    )
                                }.onFailure { e ->
                                    viewModel.showMessage("権限設定を開けませんでした: ${e.message}", isError = true)
                                }
                            }
                        },
                        onCancelDownload = { viewModel.cancelUpdateDownload() },
                        onOpenBrowserFallback = { url -> openExternalUrl(url) },
                        onOpenDownloadsFolder = { AppUpdateDownloader.openDownloadsFolder(this@MainActivity) },
                        onDismiss = { viewModel.resetDownloadUpdateState() }
                    )

                    bookmarkTagTargetIllust?.let { target ->
                        BookmarkTagDialog(
                            illust = target,
                            existingBookmarkTags = bookmarkTags,
                            defaultPrivate = appSettings.defaultPrivateBookmark,
                            onConfirm = { isPrivate, tags ->
                                viewModel.bookmarkWithTags(target, isPrivate, tags)
                            },
                            onRemoveBookmark = {
                                viewModel.removeBookmarkExplicit(target)
                            },
                            onDismiss = { bookmarkTagTargetIllust = null }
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

    private fun openUpdateDownload(info: UpdateInfo) {
        if (info.apkDownloadUrl != null) {
            viewModel.startDownloadUpdate(info)
        } else {
            openExternalUrl(info.releasePageUrl)
        }
    }

    private fun openExternalUrl(url: String) {
        if (!url.startsWith("https://")) {
            viewModel.showMessage("無効なURLです", isError = true)
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
            viewModel.showMessage("ブラウザを開けませんでした", isError = true)
        }
    }

    private fun shareInstalledApk() {
        lifecycleScope.launch {
            viewModel.showMessage("共有用APKを準備中...")
            ApkExporter.prepareApkShareIntent(this@MainActivity, BuildConfig.VERSION_NAME)
                .onSuccess { shareIntent ->
                    val chooser = Intent.createChooser(shareIntent, "PxEsora APKを共有")
                    startActivity(chooser)
                }
                .onFailure { e ->
                    viewModel.showMessage("APK共有失敗: ${e.message}", isError = true)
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
