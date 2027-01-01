package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.SearchHistoryEntity
import com.example.data.model.AppSettings
import com.example.data.model.Author
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.RegionFilter
import com.example.data.model.SearchMode
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.TagSuggestion
import com.example.data.model.TrendingTag
import com.example.data.model.UserSearchResult
import com.example.ui.components.IllustCard
import com.example.ui.theme.LocalPxThemeExtras
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivGold
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    searchQuery: String,
    searchMode: SearchMode,
    searchTarget: SearchTarget,
    hasSearched: Boolean,
    searchHistory: List<SearchHistoryEntity>,
    tagSuggestions: List<TagSuggestion>,
    trendingTags: List<TrendingTag>,
    isLoadingTrending: Boolean,
    illusts: List<Illust>,
    userResults: List<UserSearchResult>,
    followedAuthorIds: Set<Long>,
    isDeepSearching: Boolean,
    deepSearchProgress: String,
    filterOptions: FilterOptions,
    appSettings: AppSettings,
    onQueryChange: (String) -> Unit,
    onSearchModeChange: (SearchMode) -> Unit,
    onTargetChange: (SearchTarget) -> Unit,
    onSearch: (String) -> Unit,
    onApplySuggestion: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRefreshTrending: () -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenFilter: () -> Unit,
    onUpdateFilter: (FilterOptions) -> Unit,
    onSelectIllust: (Illust) -> Unit,
    onOpenAuthor: (Author) -> Unit,
    onFollowToggle: (Long) -> Unit,
    onBookmarkToggle: (Illust) -> Unit,
    onMuteAuthor: (Author) -> Unit,
    onDownload: (Illust) -> Unit,
    onMuteIllust: ((Illust) -> Unit)? = null,
    onReduceAuthorFrequency: ((Author) -> Unit)? = null,
    visitedIllustIds: Set<Long> = emptySet(),
    onBookmarkWithTags: ((Illust) -> Unit)? = null,
    onSelectRegion: (RegionFilter) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyStaggeredGridState()
    val userListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showRegionMenu by remember { mutableStateOf(false) }
    var showMinBookmarksMenu by remember { mutableStateOf(false) }

    val showScrollToTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex >= 6 }
    }

    val shouldLoadMoreGrid by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }

    val shouldLoadMoreUsers by remember {
        derivedStateOf {
            val total = userListState.layoutInfo.totalItemsCount
            val lastVisible = userListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMoreGrid, searchMode) {
        if (shouldLoadMoreGrid && hasSearched && searchMode != SearchMode.USER && searchMode != SearchMode.ID) {
            onLoadMore()
        }
    }

    LaunchedEffect(shouldLoadMoreUsers, searchMode) {
        if (shouldLoadMoreUsers && hasSearched && searchMode == SearchMode.USER) {
            onLoadMore()
        }
    }

    val placeholderText = when (searchMode) {
        SearchMode.ILLUST -> "キーワード・タグ・URLでイラスト検索"
        SearchMode.MANGA -> "マンガをキーワード・タグ検索"
        SearchMode.TITLE -> "作品タイトル・キャプションを検索"
        SearchMode.USER -> "ユーザー名・絵師名で検索"
        SearchMode.ID -> "作品ID / ユーザーID / pixiv URLを入力"
    }

    // No extra statusBarsPadding here — MainActivity Scaffold already handles status bar insets!
    Column(modifier = Modifier.fillMaxSize()) {
        // Search Input Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text(placeholderText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(
                        if (searchMode == SearchMode.USER) Icons.Default.Person else Icons.Default.Search,
                        contentDescription = null,
                        tint = PixivBlue
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "クリア")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search,
                    keyboardType = if (searchMode == SearchMode.ID) KeyboardType.Number else KeyboardType.Text
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        onSearch(searchQuery)
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input_field")
            )

            if (searchQuery.isNotBlank() && searchMode != SearchMode.ID) {
                Spacer(modifier = Modifier.width(6.dp))
                FilledIconButton(
                    onClick = {
                        focusManager.clearFocus()
                        onSearch(searchQuery)
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = PixivBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("search_submit_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "検索を実行"
                    )
                }
            }

            if (searchMode != SearchMode.USER && searchMode != SearchMode.ID) {
                IconButton(
                    onClick = onOpenFilter,
                    modifier = Modifier.testTag("search_filter_button")
                ) {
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
            }
        }

        // Search Mode Tabs: イラスト / マンガ / タイトル / ユーザー / ID
        ScrollableTabRow(
            selectedTabIndex = searchMode.ordinal,
            edgePadding = 10.dp
        ) {
            SearchMode.values().forEach { mode ->
                Tab(
                    selected = searchMode == mode,
                    onClick = { onSearchModeChange(mode) },
                    modifier = Modifier.testTag("search_mode_${mode.name.lowercase()}"),
                    text = {
                        Text(
                            text = mode.label,
                            fontSize = 13.sp,
                            fontWeight = if (searchMode == mode) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        // Live Tag Autocomplete Suggestions (タグ補完)
        if (tagSuggestions.isNotEmpty()) {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    tagSuggestions.take(7).forEach { suggestion ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    onApplySuggestion(suggestion.name)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                Icons.Default.Tag,
                                contentDescription = null,
                                tint = PixivBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = suggestion.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!suggestion.translatedName.isNullOrBlank()) {
                                Text(
                                    text = suggestion.translatedName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }

        // Dedicated ID Lookup helper panel
        if (searchMode == SearchMode.ID) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text("ID / URL ダイレクト検索", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "作品ID（例: 12345678）やユーザーID、pixivのURLをそのまま貼り付けて開けます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onSearch(searchQuery)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PixivBlue),
                            enabled = searchQuery.isNotBlank() && !isDeepSearching,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isDeepSearching) deepSearchProgress else "IDを開く", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return
        }

        // Search target & Popularity sort chips for artwork searches
        if (searchMode in listOf(SearchMode.ILLUST, SearchMode.MANGA)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                SearchTarget.values().forEach { target ->
                    val isSelected = searchTarget == target
                    FilterChip(
                        selected = isSelected,
                        onClick = { onTargetChange(target) },
                        label = { Text(target.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue.copy(alpha = 0.16f),
                            selectedLabelColor = PixivBlue
                        )
                    )
                }
            }
        }

        if (searchMode != SearchMode.USER && hasSearched) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = PixivGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (searchMode == SearchMode.TITLE) "タイトル優先 (${illusts.size}件)" else "人気順比較 (${illusts.size}件)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                val isPopularity = filterOptions.sortOrder == SortOrder.POPULARITY_BOOKMARKS
                FilterChip(
                    selected = isPopularity,
                    onClick = {
                        val next = if (isPopularity) SortOrder.NEWEST else SortOrder.POPULARITY_BOOKMARKS
                        onUpdateFilter(filterOptions.copy(sortOrder = next))
                    },
                    label = { Text(if (isPopularity) "人気順" else "新着順", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (searchMode != SearchMode.USER) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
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
                        modifier = Modifier.testTag("search_region_filter_chip"),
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
                                modifier = Modifier.testTag("search_region_option_${region.name.lowercase()}")
                            )
                        }
                    }
                }
                Box {
                    val isMinBmActive = filterOptions.minBookmarks > 0
                    val bookmarkPresets = remember { listOf(0, 100, 500, 1000, 5000, 10000) }
                    FilterChip(
                        selected = isMinBmActive,
                        onClick = { showMinBookmarksMenu = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (isMinBmActive) Color.White else PixivGold,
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
                                text = if (isMinBmActive) "${filterOptions.minBookmarks}+users" else "ブクマ数",
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier.testTag("search_min_bookmarks_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White,
                            selectedTrailingIconColor = Color.White
                        )
                    )
                    DropdownMenu(
                        expanded = showMinBookmarksMenu,
                        onDismissRequest = { showMinBookmarksMenu = false }
                    ) {
                        bookmarkPresets.forEach { threshold ->
                            val label = if (threshold == 0) "指定なし (すべて)" else "${threshold}users入り以上"
                            DropdownMenuItem(
                                text = { Text(label, fontSize = 13.sp) },
                                leadingIcon = {
                                    if (filterOptions.minBookmarks == threshold) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = PixivBlue)
                                    } else {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = PixivGold)
                                    }
                                },
                                onClick = {
                                    showMinBookmarksMenu = false
                                    onUpdateFilter(filterOptions.copy(minBookmarks = threshold))
                                },
                                modifier = Modifier.testTag("search_min_bookmarks_option_$threshold")
                            )
                        }
                    }
                }
                if (!filterOptions.safeModeOnly) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "R-18表示中",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (filterOptions.activeFilterCount > 0) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            onUpdateFilter(FilterOptions(safeModeOnly = filterOptions.safeModeOnly))
                        },
                        label = {
                            Text(
                                text = "フィルター解除 (${filterOptions.activeFilterCount})",
                                fontSize = 11.sp
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "解除",
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        modifier = Modifier.testTag("search_clear_filters_chip")
                    )
                }
            }
        }

        // Deep search progress bar
        if (isDeepSearching) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = PixivBlue)
                Spacer(modifier = Modifier.height(2.dp))
                Text(deepSearchProgress, fontSize = 11.sp, color = PixivBlue)
            }
        }

        // Before Searching: Search History Grid + Trending Tags Visual Grid (注目のタグ)
        if (!hasSearched) {
            PullToRefreshBox(
                isRefreshing = isLoadingTrending,
                onRefresh = onRefreshTrending,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (searchHistory.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = PixivBlue, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "検索履歴",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(onClick = onClearHistory) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("すべて削除", fontSize = 12.sp)
                                }
                            }
                        }

                        items(searchHistory.chunked(3)) { rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                rowItems.forEach { history ->
                                    VisualTagTile(
                                        title = history.keyword,
                                        subtitle = if (history.resultCount > 0) "${history.resultCount}件" else null,
                                        imageUrl = history.previewImageUrl,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onQueryChange(history.keyword)
                                            onSearch(history.keyword)
                                        },
                                        onDelete = { onDeleteHistory(history.keyword) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Trending Tags (注目のタグ)
                    if (trendingTags.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = PixivGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "注目のタグ",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        items(trendingTags.chunked(3)) { rowTags ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                rowTags.forEach { tag ->
                                    VisualTagTile(
                                        title = "#${tag.tag}",
                                        subtitle = tag.translatedName,
                                        imageUrl = tag.illust?.squareMediumUrl ?: tag.illust?.mediumUrl ?: "",
                                        onClick = {
                                            focusManager.clearFocus()
                                            if (searchMode == SearchMode.USER) {
                                                onSearchModeChange(SearchMode.ILLUST)
                                            }
                                            onQueryChange(tag.tag)
                                            onSearch(tag.tag)
                                        },
                                        onDelete = null,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowTags.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        } else if (searchMode == SearchMode.USER) {
            // User Search Results
            PullToRefreshBox(
                isRefreshing = isDeepSearching,
                onRefresh = { onSearch(searchQuery) },
                modifier = Modifier.fillMaxSize()
            ) {
                if (isDeepSearching && userResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PixivBlue)
                    }
                } else if (userResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("一致するユーザーが見つかりませんでした", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    LazyColumn(
                        state = userListState,
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(userResults, key = { it.author.id }) { item ->
                            UserSearchCard(
                                result = item,
                                isFollowed = followedAuthorIds.contains(item.author.id),
                                onOpenAuthor = { onOpenAuthor(item.author) },
                                onFollowToggle = { onFollowToggle(item.author.id) },
                                onMuteAuthor = { onMuteAuthor(item.author) },
                                onSelectIllust = onSelectIllust
                            )
                        }
                    }
                }
            }
        } else {
            // Artwork / Manga / Title Search Results
            Box(modifier = Modifier.fillMaxSize()) {
                PullToRefreshBox(
                    isRefreshing = isDeepSearching,
                    onRefresh = { onSearch(searchQuery) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (isDeepSearching && illusts.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = PixivBlue)
                        }
                    } else if (illusts.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("該当する作品が見つかりませんでした", style = MaterialTheme.typography.titleMedium)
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
                                    onOpenAuthor = { onOpenAuthor(illust.author) },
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
                            .testTag("search_scroll_top_fab")
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "先頭に戻る")
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualTagTile(
    title: String,
    subtitle: String?,
    imageUrl: String,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
    ) {
        if (imageUrl.isNotEmpty()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                    )
                )
        )
        if (onDelete != null) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .minimumInteractiveComponentSize()
                    .size(22.dp)
                    .clickable { onDelete() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "削除",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UserSearchCard(
    result: UserSearchResult,
    isFollowed: Boolean,
    onOpenAuthor: () -> Unit,
    onFollowToggle: () -> Unit,
    onMuteAuthor: () -> Unit,
    onSelectIllust: (Illust) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenAuthor() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    AsyncImage(
                        model = result.author.avatarUrl,
                        contentDescription = result.author.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = result.author.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${result.author.account} • ID:${result.author.id}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onFollowToggle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowed) MaterialTheme.colorScheme.surface else PixivBlue
                        ),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                    ) {
                        Text(
                            text = if (isFollowed) "フォロー中" else "フォロー",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFollowed) MaterialTheme.colorScheme.onSurface else Color.White
                        )
                    }
                    IconButton(onClick = onMuteAuthor) {
                        Icon(
                            Icons.Default.Block,
                            contentDescription = "非表示",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (result.previewIllusts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    result.previewIllusts.take(3).forEach { illust ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelectIllust(illust) }
                        ) {
                            AsyncImage(
                                model = illust.squareMediumUrl.ifEmpty { illust.mediumUrl },
                                contentDescription = illust.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    repeat(3 - result.previewIllusts.take(3).size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
