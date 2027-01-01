package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AppSettings
import com.example.data.model.Author
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.PixivUser
import com.example.data.model.RegionFilter
import com.example.data.model.SavedAccountSummary
import com.example.data.model.SortOrder
import com.example.data.update.UpdateInfo
import com.example.ui.components.IllustCard
import com.example.ui.components.UpdateBannerCard
import com.example.ui.theme.LocalPxThemeExtras
import com.example.ui.theme.PixivBlue
import com.example.ui.viewmodel.HomeFeedMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    illusts: List<Illust>,
    homeFeedMode: HomeFeedMode,
    isLoading: Boolean,
    currentUser: PixivUser?,
    filterOptions: FilterOptions,
    appSettings: AppSettings,
    mutedCount: Int,
    bookmarkQueueCount: Int,
    bookmarkCooldownActive: Boolean,
    onSelectFeedMode: (HomeFeedMode) -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onOpenFilter: () -> Unit,
    onOpenMuteManager: () -> Unit,
    onOpenLogin: () -> Unit,
    onRandomIllust: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSelectIllust: (Illust) -> Unit,
    onBookmarkToggle: (Illust) -> Unit,
    onMuteAuthor: (Author) -> Unit,
    onDownload: (Illust) -> Unit,
    onResetFilter: () -> Unit,
    onMuteIllust: ((Illust) -> Unit)? = null,
    onReduceAuthorFrequency: ((Author) -> Unit)? = null,
    onOpenAuthor: ((Author) -> Unit)? = null,
    availableUpdate: UpdateInfo? = null,
    onDownloadUpdate: (UpdateInfo) -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onSkipUpdateVersion: (String) -> Unit = {},
    visitedIllustIds: Set<Long> = emptySet(),
    onBookmarkWithTags: ((Illust) -> Unit)? = null,
    onSelectRegion: (RegionFilter) -> Unit = {},
    savedAccounts: List<SavedAccountSummary> = emptyList(),
    onSwitchAccount: (Long) -> Unit = {},
    isSwitchingAccount: Boolean = false
) {
    val gridState = rememberLazyStaggeredGridState()
    val coroutineScope = rememberCoroutineScope()
    var showRegionMenu by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }

    val showScrollToTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex >= 6 }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    // No extra statusBarsPadding here — MainActivity Scaffold already supplies status bar insets!
    Column(modifier = Modifier.fillMaxSize()) {
        // Minimal PxEsora Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onOpenLogin() }
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = "PxEsora",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = PixivBlue
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = currentUser?.name ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRandomIllust,
                    modifier = Modifier.testTag("home_random_button")
                ) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = "おまかせランダム表示",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onOpenMuteManager, modifier = Modifier.testTag("home_mute_manager_button")) {
                    BadgedBox(
                        badge = {
                            if (mutedCount > 0) {
                                Badge(containerColor = MaterialTheme.colorScheme.error) {
                                    Text(mutedCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.Block,
                            contentDescription = "ミュート設定",
                            tint = if (mutedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(onClick = onOpenFilter, modifier = Modifier.testTag("home_filter_button")) {
                    BadgedBox(
                        badge = {
                            if (filterOptions.activeFilterCount > 0) {
                                Badge(containerColor = PixivBlue) {
                                    Text(filterOptions.activeFilterCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.FilterAlt,
                            contentDescription = "絞り込み",
                            tint = if (filterOptions.activeFilterCount > 0) PixivBlue else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = {
                            if (savedAccounts.size >= 2) {
                                showAccountMenu = true
                            } else {
                                onOpenLogin()
                            }
                        },
                        modifier = Modifier.testTag("home_login_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (savedAccounts.size >= 2) {
                                    Badge(containerColor = PixivBlue) {
                                        Text(savedAccounts.size.toString())
                                    }
                                }
                            }
                        ) {
                            if (!currentUser?.avatarUrl.isNullOrEmpty()) {
                                AsyncImage(
                                    model = currentUser?.avatarUrl,
                                    contentDescription = currentUser?.name ?: "アカウント切替",
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(Icons.Default.AccountCircle, contentDescription = "アカウント切替", tint = PixivBlue)
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showAccountMenu,
                        onDismissRequest = { showAccountMenu = false }
                    ) {
                        savedAccounts.forEach { entry ->
                            val isActive = entry.isActive || entry.user.id == currentUser?.id
                            DropdownMenuItem(
                                enabled = !isSwitchingAccount,
                                text = {
                                    Text(
                                        text = entry.user.name.ifBlank { "@${entry.user.account}" },
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                },
                                leadingIcon = {
                                    if (isActive) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = PixivBlue)
                                    } else if (entry.user.avatarUrl.isNotEmpty()) {
                                        AsyncImage(
                                            model = entry.user.avatarUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Icon(Icons.Default.AccountCircle, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    showAccountMenu = false
                                    if (!isActive) {
                                        onSwitchAccount(entry.user.id)
                                    }
                                },
                                modifier = Modifier.testTag("home_quick_switch_${entry.user.id}")
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("アカウント管理・追加", fontSize = 13.sp, color = PixivBlue, fontWeight = FontWeight.SemiBold) },
                            leadingIcon = {
                                Icon(Icons.Default.ManageAccounts, contentDescription = null, tint = PixivBlue)
                            },
                            onClick = {
                                showAccountMenu = false
                                onOpenLogin()
                            },
                            modifier = Modifier.testTag("home_open_account_manager")
                        )
                    }
                }
            }
        }

        // Home Sub-tabs: おすすめ / フォロー新着 / マンガ
        TabRow(selectedTabIndex = homeFeedMode.ordinal) {
            HomeFeedMode.values().forEach { mode ->
                Tab(
                    selected = homeFeedMode == mode,
                    onClick = { onSelectFeedMode(mode) },
                    modifier = Modifier.testTag("home_tab_${mode.name.lowercase()}"),
                    text = {
                        Text(
                            text = mode.label,
                            fontWeight = if (homeFeedMode == mode) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        // Subtle bookmark safe-sync chip (instead of toast spam!)
        if (bookmarkQueueCount > 0 || bookmarkCooldownActive) {
            Surface(
                color = PixivBlue.copy(alpha = 0.1f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, tint = PixivBlue, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (bookmarkCooldownActive) {
                            "連続ブックマークを保護中…（自動で再試行します・残り${bookmarkQueueCount}件）"
                        } else {
                            "ブックマークを安全に同期中…（残り${bookmarkQueueCount}件）"
                        },
                        fontSize = 11.sp,
                        color = PixivBlue
                    )
                }
            }
        }

        // Non-intrusive GitHub Release Update Banner
        UpdateBannerCard(
            updateInfo = availableUpdate,
            onDownloadClick = onDownloadUpdate,
            onDismissSession = onDismissUpdateBanner,
            onSkipVersion = onSkipUpdateVersion
        )

        // Quick Sort Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            listOf(
                SortOrder.POPULARITY_BOOKMARKS,
                SortOrder.NEWEST,
                SortOrder.BOOKMARK_RATE,
                SortOrder.OLDEST
            ).forEach { order ->
                val isSelected = filterOptions.sortOrder == order
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectSortOrder(order) },
                    label = { Text(order.shortLabel, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White
                    )
                )
            }
            Box {
                val isRegionActive = filterOptions.regionFilter != RegionFilter.ALL
                FilterChip(
                    selected = isRegionActive,
                    onClick = { showRegionMenu = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (isRegionActive) "地域: ${filterOptions.regionFilter.shortLabel}" else "全地域",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.testTag("home_region_filter_chip"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        selectedTrailingIconColor = Color.White
                    )
                )
                DropdownMenu(
                    expanded = showRegionMenu,
                    onDismissRequest = { showRegionMenu = false }
                ) {
                    RegionFilter.values().forEach { region ->
                        DropdownMenuItem(
                            text = { Text(region.label, fontSize = 13.sp) },
                            leadingIcon = {
                                if (filterOptions.regionFilter == region) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PixivBlue)
                                } else {
                                    Icon(Icons.Default.Public, contentDescription = null)
                                }
                            },
                            onClick = {
                                showRegionMenu = false
                                onSelectRegion(region)
                            },
                            modifier = Modifier.testTag("home_region_option_${region.name.lowercase()}")
                        )
                    }
                }
            }
            if (!filterOptions.safeModeOnly) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFDC2626).copy(alpha = 0.14f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenFilter() }
                ) {
                    Text(
                        text = "R-18表示中",
                        fontSize = 10.sp,
                        color = Color(0xFFDC2626),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
            if (filterOptions.activeFilterCount > 0) {
                Text(
                    text = "詳細条件(${filterOptions.activeFilterCount})",
                    fontSize = 11.sp,
                    color = PixivBlue,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenFilter() }
                        .padding(horizontal = 6.dp)
                )
            }
        }

        // Pull-to-refresh Staggered Grid + Scroll-to-Top FAB
        Box(modifier = Modifier.fillMaxSize()) {
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLoading && illusts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PixivBlue)
                    }
                } else if (illusts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "該当する作品が見つかりませんでした",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onResetFilter) { Text("絞り込みをリセット") }
                        }
                    }
                } else {
                    LazyVerticalStaggeredGrid(
                        state = gridState,
                        columns = StaggeredGridCells.Fixed(appSettings.gridColumns.coerceIn(2, 3)),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 84.dp),
                        horizontalArrangement = Arrangement.spacedBy(LocalPxThemeExtras.current.gridSpacing),
                        verticalItemSpacing = LocalPxThemeExtras.current.gridSpacing,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(illusts, key = { it.id }) { illust ->
                            IllustCard(
                                illust = illust,
                                showMetadata = appSettings.showCardMetadata,
                                imageQuality = appSettings.imageQuality,
                                hapticEnabled = appSettings.hapticFeedback,
                                isVisited = appSettings.showVisitedBadge && visitedIllustIds.contains(illust.id),
                                onClick = { onSelectIllust(illust) },
                                onBookmarkToggle = { onBookmarkToggle(illust) },
                                onBookmarkWithTags = onBookmarkWithTags?.let { cb -> { cb(illust) } },
                                onMuteAuthor = { onMuteAuthor(illust.author) },
                                onMuteIllust = onMuteIllust?.let { cb -> { cb(illust) } },
                                onReduceAuthorFrequency = onReduceAuthorFrequency?.let { cb -> { cb(illust.author) } },
                                onOpenAuthor = onOpenAuthor?.let { cb -> { cb(illust.author) } },
                                onDownload = { onDownload(illust) }
                            )
                        }
                    }
                }
            }

            if (showScrollToTop) {
                SmallFloatingActionButton(
                    onClick = {
                        coroutineScope.launch {
                            gridState.animateScrollToItem(0)
                        }
                    },
                    containerColor = PixivBlue,
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp)
                        .testTag("home_scroll_top_fab")
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "先頭に戻る")
                }
            }
        }
    }
}
