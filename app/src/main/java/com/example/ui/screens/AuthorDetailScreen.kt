package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Author
import com.example.data.model.Illust
import com.example.data.model.SortOrder
import com.example.ui.components.IllustCard
import com.example.ui.components.formatCount
import com.example.ui.theme.PixivBlue

@Composable
fun AuthorDetailScreen(
    author: Author,
    illusts: List<Illust>,
    isLoading: Boolean,
    isFollowed: Boolean,
    onBack: () -> Unit,
    onFollowToggle: () -> Unit,
    onMuteAuthor: (Author) -> Unit,
    onSelectIllust: (Illust) -> Unit,
    onBookmarkToggle: (Illust) -> Unit,
    onDownload: (Illust) -> Unit
) {
    BackHandler { onBack() }

    var sortOrder by remember { mutableStateOf(SortOrder.NEWEST) }
    val displayedIllusts = remember(illusts, sortOrder) {
        when (sortOrder) {
            SortOrder.POPULARITY_BOOKMARKS -> illusts.sortedByDescending { it.totalBookmarks }
            SortOrder.POPULARITY_LIKES -> illusts.sortedByDescending { it.totalLikes }
            SortOrder.NEWEST -> illusts.sortedByDescending { it.createDate }
            SortOrder.OLDEST -> illusts.sortedBy { it.createDate }
            SortOrder.BOOKMARK_RATE -> illusts.sortedByDescending { it.bookmarkRatePercent }
        }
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
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                }
                Text(
                    text = "ユーザープロフィール",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onMuteAuthor(author) }) {
                    Icon(
                        imageVector = Icons.Default.Block,
                        contentDescription = "このユーザーを非表示",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Profile card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    AsyncImage(
                        model = author.avatarUrl,
                        contentDescription = author.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = author.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "@${author.account} • 作品 ${illusts.size}件",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (author.totalFollowers > 0) {
                            Text(
                                text = "フォロワー ${formatCount(author.totalFollowers)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

            // Quick sort chips for author's works
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                listOf(SortOrder.NEWEST, SortOrder.POPULARITY_BOOKMARKS, SortOrder.BOOKMARK_RATE).forEach { order ->
                    FilterChip(
                        selected = sortOrder == order,
                        onClick = { sortOrder = order },
                        label = { Text(order.shortLabel, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Works grid
            Box(modifier = Modifier.fillMaxSize()) {
                if (isLoading && displayedIllusts.isEmpty()) {
                    CircularProgressIndicator(
                        color = PixivBlue,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (displayedIllusts.isEmpty()) {
                    Text(
                        text = "作品が見つかりませんでした",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(displayedIllusts, key = { it.id }) { illust ->
                            IllustCard(
                                illust = illust,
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
}
