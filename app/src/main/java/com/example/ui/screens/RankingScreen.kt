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
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppSettings
import com.example.data.model.Author
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.RankingMode
import com.example.ui.components.IllustCard
import com.example.ui.theme.LocalPxThemeExtras
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankingScreen(
    illusts: List<Illust>,
    selectedMode: RankingMode,
    isLoading: Boolean,
    isDemo: Boolean,
    filterOptions: FilterOptions,
    appSettings: AppSettings,
    onSelectMode: (RankingMode) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFilter: () -> Unit,
    onSelectIllust: (Illust) -> Unit,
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

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = PixivGold,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "ランキング",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isDemo) "${selectedMode.displayName}（下に引いて再読込）" else selectedMode.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = onOpenFilter, modifier = Modifier.testTag("ranking_filter_button")) {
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RankingMode.values().forEach { mode ->
                val isSelected = selectedMode == mode
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectMode(mode) },
                    label = {
                        Text(
                            text = mode.displayName,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        PullToRefreshBox(
            isRefreshing = isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            if (isLoading && illusts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PixivBlue)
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
                    itemsIndexed(illusts, key = { _, illust -> illust.id }) { index, illust ->
                        Box {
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

                            val rank = index + 1
                            val badgeColor = when (rank) {
                                1 -> PixivGold
                                2 -> Color(0xFFB0B8C1)
                                3 -> Color(0xFFCD7F32)
                                else -> Color.Black.copy(alpha = 0.65f)
                            }

                            Surface(
                                shape = CircleShape,
                                color = badgeColor,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(24.dp)
                                    .align(Alignment.TopStart)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$rank",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
