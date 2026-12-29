package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Author
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.IllustTypeFilter
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.TagSuggestion
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.FrequencyWeightSheet
import com.example.ui.components.IllustCard
import com.example.ui.components.formatCount
import com.example.ui.theme.LocalPxThemeExtras
import com.example.ui.theme.PixivBlue

/**
 * Enhanced Author Profile screen (v3.5) with full in-author tag search matching the main
 * search bar UX (autocomplete, search targets, ID/URL jump), dedicated FilterBottomSheet,
 * top tag chips with counts, content-type/sort chips, appearance frequency control,
 * random pick (gacha), share/copy ID, and infinite pagination across illusts & manga.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorDetailScreen(
    author: Author,
    illusts: List<Illust>,
    loadedTotalCount: Int,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    isFollowed: Boolean,
    appearanceWeightPercent: Int,
    searchQuery: String,
    searchTarget: SearchTarget,
    filterOptions: FilterOptions,
    tagSuggestions: List<TagSuggestion>,
    topTags: List<Pair<String, Int>>,
    onBack: () -> Unit,
    onFollowToggle: () -> Unit,
    onMuteAuthor: (Author) -> Unit,
    onMuteIllust: (Illust) -> Unit,
    onUpdateWeight: (Author, Int) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onExecuteSearch: (String) -> Unit,
    onApplyTagSuggestion: (String) -> Unit,
    onClearSuggestions: () -> Unit,
    onSearchTargetChange: (SearchTarget) -> Unit,
    onUpdateFilter: (FilterOptions) -> Unit,
    onLoadMore: () -> Unit,
    onDeepLoadMore: () -> Unit,
    onRandomPick: () -> Unit,
    onSelectIllust: (Illust) -> Unit,
    onBookmarkToggle: (Illust) -> Unit,
    onDownload: (Illust) -> Unit,
    onNotify: (String) -> Unit,
    showVisitedBadge: Boolean = true,
    visitedIllustIds: Set<Long> = emptySet(),
    onBookmarkWithTags: ((Illust) -> Unit)? = null
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyStaggeredGridState()

    var showFilterSheet by remember { mutableStateOf(false) }
    var showWeightSheet by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showTopTags by remember { mutableStateOf(true) }
    val filterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            hasMore && !isLoadingMore && !isLoading && total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            sheetState = filterSheetState,
            initialFilter = filterOptions,
            onDismiss = { showFilterSheet = false },
            onApply = { updated ->
                showFilterSheet = false
                onUpdateFilter(updated)
            }
        )
    }

    if (showWeightSheet) {
        FrequencyWeightSheet(
            author = author,
            currentWeightPercent = appearanceWeightPercent,
            onApplyWeight = { w -> onUpdateWeight(author, w) },
            onDismiss = { showWeightSheet = false }
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("author_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                }
                Text(
                    text = author.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRandomPick, modifier = Modifier.testTag("author_random_button")) {
                    Icon(Icons.Default.Casino, contentDescription = "作者内ガチャ", tint = PixivBlue)
                }
                IconButton(
                    onClick = { showWeightSheet = true },
                    modifier = Modifier.testTag("author_frequency_button")
                ) {
                    if (appearanceWeightPercent < 100) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = PixivBlue) {
                                    Text("${appearanceWeightPercent}%", fontSize = 9.sp)
                                }
                            }
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "出現頻度を調整", tint = PixivBlue)
                        }
                    } else {
                        Icon(Icons.Default.Tune, contentDescription = "出現頻度を調整")
                    }
                }
                Box {
                    IconButton(onClick = { showHeaderMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "その他")
                    }
                    DropdownMenu(
                        expanded = showHeaderMenu,
                        onDismissRequest = { showHeaderMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (appearanceWeightPercent < 100) "出現頻度を調整 (現在 ${appearanceWeightPercent}%)"
                                    else "出現頻度を減らす (フィード確率)"
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, tint = PixivBlue) },
                            onClick = {
                                showHeaderMenu = false
                                showWeightSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("さらに過去作品を読み込む") },
                            enabled = hasMore && !isLoadingMore,
                            leadingIcon = { Icon(Icons.Default.ExpandMore, contentDescription = null) },
                            onClick = {
                                showHeaderMenu = false
                                onDeepLoadMore()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("ユーザーIDをコピー (${author.id})") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            onClick = {
                                showHeaderMenu = false
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("user_id", author.id.toString()))
                                onNotify("ユーザーID「${author.id}」をコピーしました")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("プロフィールURLを共有") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = {
                                showHeaderMenu = false
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "${author.name} [pixiv]\nhttps://www.pixiv.net/users/${author.id}"
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "作者を共有"))
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("このユーザーを完全に非表示") },
                            leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                showHeaderMenu = false
                                onMuteAuthor(author)
                            }
                        )
                    }
                }
            }

            // Compact Profile Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    AsyncImage(
                        model = author.avatarUrl,
                        contentDescription = author.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = author.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${author.account} • 読込 ${loadedTotalCount}件 (表示 ${illusts.size}件)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (author.totalFollowers > 0) {
                                Text(
                                    text = "フォロワー ${formatCount(author.totalFollowers)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (appearanceWeightPercent < 100) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = PixivBlue.copy(alpha = 0.14f),
                                    modifier = Modifier.clickable { showWeightSheet = true }
                                ) {
                                    Text(
                                        text = "出現頻度 ${appearanceWeightPercent}%",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PixivBlue,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = onFollowToggle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowed) MaterialTheme.colorScheme.surfaceVariant else PixivBlue
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = if (isFollowed) "フォロー中" else "フォロー",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFollowed) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                        )
                    }
                }
            }

            // Full Search Bar matching main SearchScreen UX + Filter button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("この作者内のタグ・タイトル・ID検索", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = PixivBlue) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "クリア")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onExecuteSearch(searchQuery)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PixivBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("author_search_input")
                )

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = { showFilterSheet = true },
                    modifier = Modifier.testTag("author_filter_button")
                ) {
                    val activeCount = filterOptions.activeFilterCount
                    if (activeCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = PixivBlue) {
                                    Text("$activeCount", fontSize = 10.sp)
                                }
                            }
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = "フィルター", tint = PixivBlue)
                        }
                    } else {
                        Icon(Icons.Default.FilterList, contentDescription = "フィルター")
                    }
                }
            }

            // Autocomplete dropdown (creator's own tags + Pixiv API suggestions)
            AnimatedVisibility(visible = tagSuggestions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        tagSuggestions.take(6).forEachIndexed { idx, suggestion ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        onApplyTagSuggestion(suggestion.name)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "#${suggestion.name}",
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = PixivBlue,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!suggestion.translatedName.isNullOrBlank()) {
                                    Text(
                                        text = suggestion.translatedName,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < tagSuggestions.take(6).lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onClearSuggestions) {
                                Text("候補を閉じる", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            // SearchTarget chips (visible when typing/searching)
            AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(SearchTarget.entries) { target ->
                        FilterChip(
                            selected = searchTarget == target,
                            onClick = { onSearchTargetChange(target) },
                            label = { Text(target.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PixivBlue.copy(alpha = 0.16f),
                                selectedLabelColor = PixivBlue
                            )
                        )
                    }
                }
            }

            // Content Type + Sort Chips Row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(IllustTypeFilter.entries) { typeFilter ->
                    val shortLabel = when (typeFilter) {
                        IllustTypeFilter.ALL -> "すべて"
                        IllustTypeFilter.ILLUST -> "イラスト"
                        IllustTypeFilter.MANGA -> "マンガ"
                        IllustTypeFilter.UGOIRA -> "うごイラ"
                    }
                    FilterChip(
                        selected = filterOptions.illustType == typeFilter,
                        onClick = { onUpdateFilter(filterOptions.copy(illustType = typeFilter)) },
                        label = { Text(shortLabel, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                items(
                    listOf(
                        SortOrder.NEWEST,
                        SortOrder.POPULARITY_BOOKMARKS,
                        SortOrder.POPULARITY_LIKES,
                        SortOrder.BOOKMARK_RATE,
                        SortOrder.OLDEST
                    )
                ) { order ->
                    FilterChip(
                        selected = filterOptions.sortOrder == order,
                        onClick = { onUpdateFilter(filterOptions.copy(sortOrder = order)) },
                        label = { Text(order.shortLabel, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }

            // Creator's Top Tags Bar (instant 1-tap tag filtering with counts!)
            if (topTags.isNotEmpty() && showTopTags) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(topTags.take(16)) { (tagName, count) ->
                        val isSelected = searchQuery.split(Regex("[\\s　]+")).any { it.equals(tagName, ignoreCase = true) }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) PixivBlue else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.clickable {
                                focusManager.clearFocus()
                                if (isSelected) {
                                    onSearchQueryChange("")
                                } else {
                                    onSearchQueryChange(tagName)
                                }
                            }
                        ) {
                            Text(
                                text = "#$tagName ($count)",
                                fontSize = 11.sp,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Works grid
            Box(modifier = Modifier.fillMaxSize()) {
                if (isLoading && illusts.isEmpty()) {
                    CircularProgressIndicator(
                        color = PixivBlue,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (illusts.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Text(
                            text = if (searchQuery.isNotEmpty()) "「$searchQuery」に一致する作品が読み込まれていません"
                            else "条件に一致する作品が見つかりませんでした",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        if (hasMore) {
                            OutlinedButton(
                                onClick = onDeepLoadMore,
                                enabled = !isLoadingMore
                            ) {
                                Text(if (isLoadingMore) "読込中..." else "さらに過去作品を読み込んで検索")
                            }
                        }
                    }
                } else {
                    LazyVerticalStaggeredGrid(
                        state = gridState,
                        columns = StaggeredGridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(LocalPxThemeExtras.current.gridSpacing),
                        verticalItemSpacing = LocalPxThemeExtras.current.gridSpacing,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(illusts, key = { it.id }) { illust ->
                            IllustCard(
                                illust = illust,
                                isVisited = showVisitedBadge && visitedIllustIds.contains(illust.id),
                                onClick = { onSelectIllust(illust) },
                                onBookmarkToggle = { onBookmarkToggle(illust) },
                                onBookmarkWithTags = onBookmarkWithTags?.let { cb -> { cb(illust) } },
                                onMuteAuthor = { onMuteAuthor(illust.author) },
                                onMuteIllust = { onMuteIllust(illust) },
                                onReduceAuthorFrequency = { showWeightSheet = true },
                                onDownload = { onDownload(illust) }
                            )
                        }

                        if (hasMore || isLoadingMore) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp)
                                ) {
                                    if (isLoadingMore) {
                                        CircularProgressIndicator(
                                            color = PixivBlue,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    } else {
                                        OutlinedButton(onClick = onDeepLoadMore) {
                                            Text("さらに作品を読み込む（現在 ${loadedTotalCount}件）")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
