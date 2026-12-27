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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.data.model.SortOrder
import com.example.ui.components.IllustCard
import com.example.ui.theme.PixivBlue
import com.example.ui.viewmodel.HomeFeedMode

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
    onResetFilter: () -> Unit
) {
    val gridState = rememberLazyStaggeredGridState()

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "PxEsora",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = PixivBlue
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (currentUser?.isGuest == true) "ゲスト" else currentUser?.name ?: "",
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

                IconButton(onClick = onOpenLogin, modifier = Modifier.testTag("home_login_button")) {
                    if (currentUser?.avatarUrl?.isNotEmpty() == true && !currentUser.isGuest) {
                        AsyncImage(
                            model = currentUser.avatarUrl,
                            contentDescription = currentUser.name,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(Icons.Default.AccountCircle, contentDescription = "ログイン", tint = PixivBlue)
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

        // Login Banner for Guest
        if (currentUser?.isGuest == true) {
            Surface(
                color = PixivBlue.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("pixivにログイン", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PixivBlue)
                        Text(
                            "ブラウザで連携するとおすすめ・フォロー新着・マンガ・ブクマを自動同期します",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenLogin,
                        colors = ButtonDefaults.buttonColors(containerColor = PixivBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("ログイン", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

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
            if (filterOptions.activeFilterCount > 0) {
                Text(
                    text = "詳細条件(${filterOptions.activeFilterCount})",
                    fontSize = 11.sp,
                    color = PixivBlue,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { onOpenFilter() }
                        .padding(horizontal = 6.dp)
                )
            }
        }

        // Pull-to-refresh Staggered Grid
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
                            text = if (homeFeedMode == HomeFeedMode.FOLLOWING && currentUser?.isGuest == true)
                                "フォロー新着を見るにはログインが必要です"
                            else
                                "該当する作品が見つかりませんでした",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (homeFeedMode == HomeFeedMode.FOLLOWING && currentUser?.isGuest == true) {
                            Button(onClick = onOpenLogin) { Text("ログインする") }
                        } else {
                            Button(onClick = onResetFilter) { Text("絞り込みをリセット") }
                        }
                    }
                }
            } else {
                LazyVerticalStaggeredGrid(
                    state = gridState,
                    columns = StaggeredGridCells.Fixed(appSettings.gridColumns.coerceIn(2, 3)),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 84.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 10.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(illusts, key = { it.id }) { illust ->
                        IllustCard(
                            illust = illust,
                            showMetadata = appSettings.showCardMetadata,
                            imageQuality = appSettings.imageQuality,
                            hapticEnabled = appSettings.hapticFeedback,
                            onClick = { onSelectIllust(illust) },
                            onBookmarkToggle = { onBookmarkToggle(illust) },
                            onMuteAuthor = { onMuteAuthor(illust.author) },
                            onDownload = { onDownload(illust) }
                        )
                    }
                }
            }
        }
    }
}
