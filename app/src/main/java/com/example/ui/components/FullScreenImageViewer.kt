package com.example.ui.components

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.Illust
import com.example.data.ugoira.UgoiraRepository
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivPink

@Composable
fun FullScreenImageViewer(
    illust: Illust,
    initialPage: Int = 0,
    onClose: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onDownloadPage: (Int) -> Unit,
    onDownloadAll: () -> Unit,
    onSetWallpaper: (Int) -> Unit,
    ugoiraRepository: UgoiraRepository? = null,
    onMessage: ((String, Boolean) -> Unit)? = null
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val totalPages = if (illust.pages.isNotEmpty()) illust.pages.size else 1
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, totalPages - 1),
        pageCount = { totalPages }
    )
    var showChrome by remember { mutableStateOf(true) }
    var isSlideshowPlaying by remember { mutableStateOf(false) }
    var slideshowSeconds by remember { mutableIntStateOf(4) }
    var bgMode by remember { mutableIntStateOf(0) } // 0=Black, 1=DarkGray, 2=White
    val viewerBgColor = when (bgMode) {
        1 -> Color(0xFF1F2128)
        2 -> Color(0xFFF3F4F6)
        else -> Color.Black
    }

    LaunchedEffect(isSlideshowPlaying, slideshowSeconds, totalPages) {
        if (!isSlideshowPlaying || totalPages <= 1) return@LaunchedEffect
        while (true) {
            delay(slideshowSeconds * 1000L)
            val next = (pagerState.currentPage + 1) % totalPages
            pagerState.animateScrollToPage(next)
        }
    }

    // Immersive system bars toggle
    DisposableEffect(showChrome) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (showChrome) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(viewerBgColor)
            .testTag("fullscreen_image_viewer")
    ) {
        if (illust.type == "ugoira" && ugoiraRepository != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                UgoiraPlayer(
                    illust = illust,
                    ugoiraRepository = ugoiraRepository,
                    onMessage = { msg, err -> onMessage?.invoke(msg, err) },
                    showFullscreenButton = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageUrl = if (illust.pages.isNotEmpty() && page < illust.pages.size) {
                    illust.pages[page].originalUrl.ifEmpty { illust.pages[page].largeUrl }
                } else {
                    illust.originalUrl.ifEmpty { illust.largeUrl }
                }

                FullScreenZoomablePage(
                    imageUrl = pageUrl,
                    contentDescription = "${illust.title} - ${page + 1} / $totalPages",
                    onSingleTap = { showChrome = !showChrome }
                )
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("fullscreen_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "閉じる",
                        tint = Color.White
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = illust.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = illust.author.name,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { bgMode = (bgMode + 1) % 3 },
                    modifier = Modifier.testTag("fullscreen_bg_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "背景色を切替",
                        tint = Color.White
                    )
                }

                if (totalPages > 1) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / $totalPages",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Bottom Action Bar + Quick Page Slider
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                        )
                    )
                    .navigationBarsPadding()
            ) {
                if (totalPages > 1 && illust.type != "ugoira") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = "P.${pagerState.currentPage + 1}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = pagerState.currentPage.toFloat(),
                            onValueChange = { target ->
                                val idx = target.toInt().coerceIn(0, totalPages - 1)
                                if (idx != pagerState.currentPage) {
                                    coroutineScope.launch { pagerState.scrollToPage(idx) }
                                }
                            },
                            valueRange = 0f..(totalPages - 1).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = PixivBlue,
                                activeTrackColor = PixivBlue,
                                inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${totalPages}P",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                IconButton(onClick = onBookmarkToggle) {
                    Icon(
                        imageVector = if (illust.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "ブックマーク",
                        tint = if (illust.isBookmarked) PixivPink else Color.White
                    )
                }

                IconButton(onClick = { onDownloadPage(pagerState.currentPage) }) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "このページを保存",
                        tint = PixivBlue
                    )
                }

                if (totalPages > 1) {
                    IconButton(
                        onClick = { isSlideshowPlaying = !isSlideshowPlaying },
                        modifier = Modifier.testTag("fullscreen_slideshow_button")
                    ) {
                        Icon(
                            imageVector = if (isSlideshowPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isSlideshowPlaying) "スライドショー停止" else "スライドショー再生",
                            tint = if (isSlideshowPlaying) PixivBlue else Color.White
                        )
                    }
                    if (isSlideshowPlaying) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.2f),
                            onClick = {
                                slideshowSeconds = when (slideshowSeconds) {
                                    3 -> 5
                                    5 -> 8
                                    else -> 3
                                }
                            }
                        ) {
                            Text(
                                text = "${slideshowSeconds}s",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDownloadAll) {
                        Icon(
                            imageVector = Icons.Default.LibraryAddCheck,
                            contentDescription = "全ページ保存",
                            tint = Color.White
                        )
                    }
                }

                IconButton(onClick = { onSetWallpaper(pagerState.currentPage) }) {
                    Icon(
                        imageVector = Icons.Default.Wallpaper,
                        contentDescription = "壁紙に設定",
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "「${illust.title}」/「${illust.author.name}」のイラスト [pixiv]\nhttps://www.pixiv.net/artworks/${illust.id}"
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "作品を共有"))
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "共有",
                        tint = Color.White
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun FullScreenZoomablePage(
    imageUrl: String,
    contentDescription: String?,
    onSingleTap: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = newScale
        offset = if (newScale > 1f) {
            Offset(
                x = (offset.x + offsetChange.x).coerceIn(-600f * (newScale - 1f), 600f * (newScale - 1f)),
                y = (offset.y + offsetChange.y).coerceIn(-600f * (newScale - 1f), 600f * (newScale - 1f))
            )
        } else {
            Offset.Zero
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .then(if (scale > 1.02f) Modifier.transformable(state = transformState) else Modifier)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.6f
                        }
                    }
                )
            }
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            loading = {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PixivBlue, modifier = Modifier.size(32.dp))
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}
