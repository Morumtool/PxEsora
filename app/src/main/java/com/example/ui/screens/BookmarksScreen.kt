package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.LocalBookmarkEntity
import com.example.data.model.AppSettings
import com.example.data.model.Author
import com.example.data.model.BookmarkSortOrder
import com.example.data.model.BookmarkTagItem
import com.example.data.model.Illust
import com.example.data.model.IllustRegionClassifier
import com.example.data.model.RegionFilter
import com.example.ui.components.IllustCard
import com.example.ui.theme.LocalPxThemeExtras
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivPink
import com.example.ui.viewmodel.BookmarkTabMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    isLoggedIn: Boolean,
    bookmarkMode: BookmarkTabMode,
    bookmarkSortOrder: BookmarkSortOrder,
    bookmarkFilterQuery: String,
    bookmarkTags: List<BookmarkTagItem>,
    selectedBookmarkTag: String?,
    cloudBookmarks: List<Illust>,
    localBookmarks: List<LocalBookmarkEntity>,
    allIllusts: List<Illust>,
    mutedUserIds: Set<Long>,
    mutedIllustIds: Set<Long> = emptySet(),
    strictRegionFilter: Boolean = false,
    appSettings: AppSettings,
    isLoading: Boolean,
    onSelectMode: (BookmarkTabMode) -> Unit,
    onSelectSortOrder: (BookmarkSortOrder) -> Unit,
    onSelectBookmarkTag: (String?) -> Unit,
    onFilterQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSelectIllust: (Illust, List<Illust>) -> Unit,
    onBookmarkToggle: (Illust) -> Unit,
    onMuteAuthor: (Author) -> Unit,
    onDownload: (Illust) -> Unit,
    onMuteIllust: ((Illust) -> Unit)? = null,
    onReduceAuthorFrequency: ((Author) -> Unit)? = null,
    onOpenAuthor: ((Author) -> Unit)? = null,
    visitedIllustIds: Set<Long> = emptySet(),
    onBookmarkWithTags: ((Illust) -> Unit)? = null
) {
    val gridState = rememberLazyStaggeredGridState()
    val coroutineScope = rememberCoroutineScope()
    var selectedRegion by remember { mutableStateOf(RegionFilter.ALL) }
    var showRegionMenu by remember { mutableStateOf(false) }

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
        if (shouldLoadMore && isLoggedIn) onLoadMore()
    }

    val rawIllusts = if (isLoggedIn) {
        cloudBookmarks
    } else {
        val ids = localBookmarks.filter {
            if (bookmarkMode == BookmarkTabMode.PRIVATE) it.isPrivate else !it.isPrivate
        }.map { it.illustId }.toSet()
        allIllusts.filter { ids.contains(it.id) }.map { it.copy(isBookmarked = true) }
    }

    val displayIllusts = remember(
        rawIllusts,
        bookmarkFilterQuery,
        bookmarkSortOrder,
        selectedRegion,
        strictRegionFilter,
        appSettings.autoHideMutedInBookmarks,
        mutedUserIds,
        mutedIllustIds
    ) {
        val q = bookmarkFilterQuery.trim()
        val filtered = rawIllusts.filter { illust ->
            if (appSettings.autoHideMutedInBookmarks && (mutedUserIds.contains(illust.author.id) || mutedIllustIds.contains(illust.id))) {
                return@filter false
            }
            if (selectedRegion != RegionFilter.ALL && !IllustRegionClassifier.matches(illust, selectedRegion, strictJapan = strictRegionFilter)) {
                return@filter false
            }
            if (q.isNotEmpty()) {
                val match = illust.title.contains(q, ignoreCase = true) ||
                    illust.author.name.contains(q, ignoreCase = true) ||
                    illust.tags.any { it.name.contains(q, ignoreCase = true) }
                if (!match) return@filter false
            }
            if (bookmarkSortOrder == BookmarkSortOrder.MANGA_ONLY && illust.type != "manga" && illust.pageCount <= 1) {
                return@filter false
            }
            if (bookmarkSortOrder == BookmarkSortOrder.UGOIRA_ONLY && illust.type != "ugoira") {
                return@filter false
            }
            true
        }
        when (bookmarkSortOrder) {
            BookmarkSortOrder.POPULARITY -> filtered.sortedByDescending { it.totalBookmarks }
            BookmarkSortOrder.NEWEST -> filtered.sortedByDescending { it.createDate }
            BookmarkSortOrder.ADDED_ORDER, BookmarkSortOrder.MANGA_ONLY, BookmarkSortOrder.UGOIRA_ONLY -> filtered
        }
    }

    // No extra statusBarsPadding here — MainActivity Scaffold already handles status bar insets!
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CollectionsBookmark,
                    contentDescription = null,
                    tint = PixivPink,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "ブックマーク",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isLoggedIn) "pixivアカウント同期 (${displayIllusts.size}件)" else "端末保存 (${displayIllusts.size}件)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (displayIllusts.isNotEmpty()) {
                IconButton(
                    onClick = { onSelectIllust(displayIllusts.random(), displayIllusts) },
                    modifier = Modifier.testTag("bookmarks_random_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "ブックマークからランダム表示",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 公開 / 非公開 tabs
        TabRow(selectedTabIndex = bookmarkMode.ordinal) {
            BookmarkTabMode.values().forEach { mode ->
                Tab(
                    selected = bookmarkMode == mode,
                    onClick = { onSelectMode(mode) },
                    text = {
                        Text(
                            text = mode.label,
                            fontWeight = if (bookmarkMode == mode) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        // Bookmark Search & Sort Bar (Power Feature!)
        OutlinedTextField(
            value = bookmarkFilterQuery,
            onValueChange = onFilterQueryChange,
            placeholder = { Text("ブクマ内をタイトル・タグ・作者で絞り込み", fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (bookmarkFilterQuery.isNotEmpty()) {
                    IconButton(onClick = { onFilterQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "クリア", modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )

        // Account bookmark tags (from v1/user/bookmark-tags/illust)
        if (isLoggedIn && bookmarkTags.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
                FilterChip(
                    selected = selectedBookmarkTag == null,
                    onClick = { onSelectBookmarkTag(null) },
                    label = { Text("タグ: すべて", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White
                    )
                )
                bookmarkTags.forEach { tagItem ->
                    val selected = selectedBookmarkTag == tagItem.name
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBookmarkTag(if (selected) null else tagItem.name) },
                        label = { Text("${tagItem.name} (${tagItem.count})", fontSize = 11.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 2.dp)
        ) {
            Box {
                val isRegionActive = selectedRegion != RegionFilter.ALL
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
                            text = if (isRegionActive) selectedRegion.shortLabel else "全地域",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.testTag("bookmarks_region_filter_chip"),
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
                                if (selectedRegion == region) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PixivBlue)
                                } else {
                                    Icon(Icons.Default.Public, contentDescription = null)
                                }
                            },
                            onClick = {
                                showRegionMenu = false
                                selectedRegion = region
                            },
                            modifier = Modifier.testTag("bookmarks_region_option_${region.name.lowercase()}")
                        )
                    }
                }
            }
            BookmarkSortOrder.values().forEach { order ->
                val selected = bookmarkSortOrder == order
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSortOrder(order) },
                    label = { Text(order.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivPink,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLoading && displayIllusts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PixivBlue)
                    }
                } else if (displayIllusts.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (bookmarkFilterQuery.isNotEmpty()) "条件に一致するブクマがありません" else "ブックマークした作品はありません",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "作品のブックマークアイコンをタップするとここに追加されます。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                        items(displayIllusts, key = { it.id }) { illust ->
                            IllustCard(
                                illust = illust.copy(isBookmarked = true),
                                showMetadata = appSettings.showCardMetadata,
                                imageQuality = appSettings.imageQuality,
                                hapticEnabled = appSettings.hapticFeedback,
                                isVisited = appSettings.showVisitedBadge && visitedIllustIds.contains(illust.id),
                                onClick = { onSelectIllust(illust, displayIllusts) },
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
                        .testTag("bookmarks_scroll_top_fab")
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "先頭に戻る")
                }
            }
        }
    }
}
