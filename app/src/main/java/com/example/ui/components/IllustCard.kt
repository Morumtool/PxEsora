package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.Illust
import com.example.data.model.ImageQuality
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivGold
import com.example.ui.theme.LocalPxThemeExtras
import com.example.ui.theme.PixivPink
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IllustCard(
    illust: Illust,
    onClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onMuteAuthor: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    showMetadata: Boolean = true,
    imageQuality: ImageQuality = ImageQuality.LARGE,
    hapticEnabled: Boolean = true,
    isVisited: Boolean = false,
    onBookmarkWithTags: (() -> Unit)? = null,
    onMuteIllust: (() -> Unit)? = null,
    onReduceAuthorFrequency: (() -> Unit)? = null,
    onOpenAuthor: (() -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val themeExtras = LocalPxThemeExtras.current
    val cardRadius = themeExtras.cardCornerRadius
    val cardBg = if (themeExtras.cardContainerColor != Color.Unspecified) {
        themeExtras.cardContainerColor
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    val thumbUrl = when (imageQuality) {
        ImageQuality.MEDIUM -> illust.mediumUrl.ifEmpty { illust.squareMediumUrl }
        ImageQuality.LARGE, ImageQuality.ORIGINAL -> illust.mediumUrl.ifEmpty { illust.largeUrl }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("illust_card_${illust.id}")
            .clip(RoundedCornerShape(cardRadius))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (hapticEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    showMenu = true
                }
            ),
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // Artwork Image Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(illust.aspectRatio.coerceIn(0.75f, 1.4f))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(thumbUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = illust.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle bottom gradient for readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )

                // Top-Left: Bookmark count badge
                if (showMetadata) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .padding(6.dp)
                            .align(Alignment.TopStart)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "ブックマーク数",
                                tint = PixivGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = formatCount(illust.totalBookmarks),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Top-Right: Badges (R-18, Multi-page, AI, Ugoira, Manga)
                Row(
                    modifier = Modifier
                        .padding(6.dp)
                        .align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (illust.isR18) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFDC2626).copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "R-18",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (illust.type == "ugoira") {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PixivBlue.copy(alpha = 0.9f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "うごイラ",
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text("うごイラ", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else if (illust.type == "manga") {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0F766E).copy(alpha = 0.88f)
                        ) {
                            Text(
                                "マンガ",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (illust.isAi) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF6B21A8).copy(alpha = 0.85f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SmartToy,
                                    contentDescription = "AI作品",
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("AI", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (illust.pageCount > 1) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = "複数ページ",
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "${illust.pageCount}P",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (isVisited) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "既読",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "既読",
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Bottom Section: Title, Author and 1-Tap Bookmark Action
            if (showMetadata) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 2.dp)
                ) {
                    Text(
                        text = illust.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = onOpenAuthor != null) {
                                    onOpenAuthor?.invoke()
                                }
                        ) {
                            AsyncImage(
                                model = illust.author.avatarUrl,
                                contentDescription = illust.author.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = illust.author.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val bookmarkTint by animateColorAsState(
                            targetValue = if (illust.isBookmarked) PixivPink else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "bookmark_tint"
                        )

                        IconButton(
                            onClick = {
                                if (hapticEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onBookmarkToggle()
                            },
                            modifier = Modifier.testTag("bookmark_button_${illust.id}")
                        ) {
                            Icon(
                                imageVector = if (illust.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (illust.isBookmarked) "ブックマーク解除" else "ブックマーク",
                                tint = bookmarkTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "メニュー",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                if (onBookmarkWithTags != null) {
                                    DropdownMenuItem(
                                        text = { Text("タグ・公開設定でブックマーク") },
                                        leadingIcon = {
                                            Icon(Icons.Default.LocalOffer, contentDescription = null, tint = PixivPink)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onBookmarkWithTags()
                                        }
                                    )
                                }
                                if (onOpenAuthor != null) {
                                    DropdownMenuItem(
                                        text = { Text("作者ページを開く") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = PixivBlue)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onOpenAuthor()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("画像を保存") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = PixivBlue)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onDownload()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("作品IDをコピー") },
                                    leadingIcon = {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("illust_id", illust.id.toString()))
                                        Toast.makeText(context, "作品ID「${illust.id}」をコピーしました", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("URLを共有") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Share, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "「${illust.title}」/「${illust.author.name}」\nhttps://www.pixiv.net/artworks/${illust.id}"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "作品を共有"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("ブラウザで開く") },
                                    leadingIcon = {
                                        Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("https://www.pixiv.net/artworks/${illust.id}")
                                                )
                                            )
                                        }
                                    }
                                )
                                if (onMuteIllust != null) {
                                    DropdownMenuItem(
                                        text = { Text("この作品を非表示") },
                                        leadingIcon = {
                                            Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onMuteIllust()
                                        }
                                    )
                                }
                                if (onReduceAuthorFrequency != null) {
                                    DropdownMenuItem(
                                        text = { Text("この作者の出現頻度を減らす") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onReduceAuthorFrequency()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("この作者を非表示 (無制限)") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onMuteAuthor()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatCount(count: Int): String {
    return when {
        count >= 1000 -> String.format(Locale.US, "%.1fk", count / 1000.0)
        else -> count.toString()
    }
}
