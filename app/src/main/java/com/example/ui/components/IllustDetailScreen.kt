package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.Author
import com.example.data.model.Illust
import com.example.data.model.IllustComment
import com.example.data.model.IllustRegionClassifier
import com.example.data.ugoira.UgoiraRepository
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivGold
import com.example.ui.theme.PixivPink
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun IllustDetailScreen(
    illust: Illust,
    isFollowed: Boolean,
    relatedIllusts: List<Illust>,
    onBack: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onPrivateBookmark: () -> Unit,
    onFollowToggle: () -> Unit,
    onOpenAuthor: (Author) -> Unit,
    onMuteAuthor: (Author) -> Unit,
    onMuteTag: (String) -> Unit,
    onSearchTag: (String) -> Unit,
    onDownload: (pageIndex: Int) -> Unit,
    onDownloadAll: () -> Unit,
    onSetWallpaper: (pageIndex: Int) -> Unit,
    onOpenRelated: (Illust) -> Unit,
    onNotify: (String) -> Unit,
    imageQuality: com.example.data.model.ImageQuality = com.example.data.model.ImageQuality.LARGE,
    ugoiraRepository: UgoiraRepository? = null,
    authorFrequencyWeightPercent: Int = 100,
    onMuteIllust: ((Illust) -> Unit)? = null,
    onUpdateAuthorWeight: ((Author, Int) -> Unit)? = null,
    onBookmarkWithTags: (() -> Unit)? = null,
    comments: List<IllustComment> = emptyList(),
    isLoadingComments: Boolean = false,
    commentsHasMore: Boolean = false,
    onLoadMoreComments: () -> Unit = {},
    canNavigatePrev: Boolean = false,
    canNavigateNext: Boolean = false,
    onNavigatePrev: () -> Unit = {},
    onNavigateNext: () -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val totalPages = if (illust.pages.isNotEmpty()) illust.pages.size else 1
    val pagerState = rememberPagerState(pageCount = { totalPages })
    val thumbnailStripState = rememberLazyListState()
    val detailScrollState = rememberScrollState()

    var showMuteAuthorDialog by remember { mutableStateOf(false) }
    var showMuteIllustDialog by remember { mutableStateOf(false) }
    var showWeightSheet by remember { mutableStateOf(false) }
    var selectedTagToMute by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFullScreen by remember { mutableStateOf(false) }
    var fullScreenInitialPage by remember { mutableIntStateOf(0) }
    var isVerticalReaderMode by remember(illust.id) { mutableStateOf(illust.type == "manga" && totalPages > 1) }

    LaunchedEffect(illust.id) {
        detailScrollState.scrollTo(0)
    }

    LaunchedEffect(pagerState.currentPage, totalPages) {
        if (totalPages > 1 && !isVerticalReaderMode) {
            thumbnailStripState.animateScrollToItem(pagerState.currentPage.coerceIn(0, totalPages - 1))
        }
    }

    if (showFullScreen) {
        FullScreenImageViewer(
            illust = illust,
            initialPage = fullScreenInitialPage,
            onClose = { showFullScreen = false },
            onBookmarkToggle = onBookmarkToggle,
            onDownloadPage = onDownload,
            onDownloadAll = onDownloadAll,
            onSetWallpaper = onSetWallpaper,
            ugoiraRepository = ugoiraRepository,
            onMessage = { msg, _ -> onNotify(msg) }
        )
        return
    }

    if (showWeightSheet && onUpdateAuthorWeight != null) {
        FrequencyWeightSheet(
            author = illust.author,
            currentWeightPercent = authorFrequencyWeightPercent,
            onApplyWeight = { w -> onUpdateAuthorWeight(illust.author, w) },
            onDismiss = { showWeightSheet = false }
        )
    }

    if (showMuteIllustDialog && onMuteIllust != null) {
        AlertDialog(
            onDismissRequest = { showMuteIllustDialog = false },
            icon = { Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("この作品を非表示にしますか？") },
            text = {
                Text("「${illust.title}」のみをフィードから非表示にします。作者の他の作品は表示されたままです（管理画面からいつでも解除可能）。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMuteIllustDialog = false
                        onMuteIllust(illust)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("非表示にする")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMuteIllustDialog = false }) {
                    Text("キャンセル")
                }
            }
        )
    }

    if (showMuteAuthorDialog) {
        AlertDialog(
            onDismissRequest = { showMuteAuthorDialog = false },
            icon = { Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("ユーザーを非表示にしますか？") },
            text = {
                Text("「${illust.author.name}」の作品はホーム、ランキング、検索結果から非表示になります（無制限・いつでも解除可能）。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMuteAuthorDialog = false
                        onMuteAuthor(illust.author)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("非表示にする")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMuteAuthorDialog = false }) {
                    Text("キャンセル")
                }
            }
        )
    }

    if (selectedTagToMute != null) {
        val tagToMute = selectedTagToMute!!
        AlertDialog(
            onDismissRequest = { selectedTagToMute = null },
            icon = { Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("タグ「$tagToMute」を非表示") },
            text = {
                Text("このタグが含まれる作品をすべてのフィードから非表示にします（無制限）。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedTagToMute = null
                        onMuteTag(tagToMute)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("非表示にする")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTagToMute = null }) {
                    Text("キャンセル")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(detailScrollState)
        ) {
            // Top App Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                    if (canNavigatePrev || canNavigateNext) {
                        IconButton(
                            onClick = onNavigatePrev,
                            enabled = canNavigatePrev,
                            modifier = Modifier.testTag("detail_prev_illust_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "前の作品"
                            )
                        }
                        IconButton(
                            onClick = onNavigateNext,
                            enabled = canNavigateNext,
                            modifier = Modifier.testTag("detail_next_illust_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "次の作品"
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            fullScreenInitialPage = pagerState.currentPage
                            showFullScreen = true
                        },
                        modifier = Modifier.testTag("detail_fullscreen_button")
                    ) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "全画面表示")
                    }

                    IconButton(
                        onClick = { onDownload(pagerState.currentPage) },
                        modifier = Modifier.testTag("detail_download_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "保存", tint = PixivBlue)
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
                        Icon(Icons.Default.Share, contentDescription = "共有")
                    }

                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "その他メニュー")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            if (onBookmarkWithTags != null) {
                                DropdownMenuItem(
                                    text = { Text("タグ・公開設定でブックマーク") },
                                    leadingIcon = { Icon(Icons.Default.LocalOffer, contentDescription = null, tint = PixivPink) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onBookmarkWithTags()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("非公開でブックマーク") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = PixivPink) },
                                onClick = {
                                    showOverflowMenu = false
                                    onPrivateBookmark()
                                }
                            )
                            if (totalPages > 1) {
                                DropdownMenuItem(
                                    text = { Text("全${totalPages}ページを一括保存") },
                                    leadingIcon = { Icon(Icons.Default.LibraryAddCheck, contentDescription = null, tint = PixivBlue) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onDownloadAll()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("壁紙に設定") },
                                leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onSetWallpaper(pagerState.currentPage)
                                }
                            )
                            if (onMuteIllust != null) {
                                DropdownMenuItem(
                                    text = { Text("この作品を非表示") },
                                    leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showMuteIllustDialog = true
                                    }
                                )
                            }
                            if (onUpdateAuthorWeight != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (authorFrequencyWeightPercent < 100)
                                                "この作者の出現頻度を調整 (${authorFrequencyWeightPercent}%)"
                                            else "この作者の出現頻度を減らす"
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, tint = PixivBlue) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showWeightSheet = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("作品IDをコピー (${illust.id})") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("illust_id", illust.id.toString()))
                                    onNotify("作品ID「${illust.id}」をコピーしました")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("作品URLをコピー") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("illust_url", "https://www.pixiv.net/artworks/${illust.id}"))
                                    onNotify("作品URLをコピーしました")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("pixiv公式ページで開く") },
                                leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    try {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://www.pixiv.net/artworks/${illust.id}")
                                        )
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Artwork Pager / Vertical Manga Reader / live Ugoira Player
            if (illust.type == "ugoira" && ugoiraRepository != null) {
                UgoiraPlayer(
                    illust = illust,
                    ugoiraRepository = ugoiraRepository,
                    onMessage = { msg, _ -> onNotify(msg) },
                    showFullscreenButton = true,
                    onOpenFullscreen = {
                        fullScreenInitialPage = 0
                        showFullScreen = true
                    }
                )
            } else {
                if (totalPages > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !isVerticalReaderMode,
                                onClick = { isVerticalReaderMode = false },
                                leadingIcon = {
                                    Icon(Icons.Default.ViewCarousel, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("横ページ", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PixivBlue,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                ),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("reader_mode_horizontal_chip")
                            )
                            FilterChip(
                                selected = isVerticalReaderMode,
                                onClick = { isVerticalReaderMode = true },
                                leadingIcon = {
                                    Icon(Icons.Default.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("縦読み (${totalPages}P)", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PixivBlue,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                ),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("reader_mode_vertical_chip")
                            )
                        }
                        TextButton(
                            onClick = onDownloadAll,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.LibraryAddCheck, contentDescription = null, modifier = Modifier.size(16.dp), tint = PixivBlue)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("全保存", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PixivBlue)
                        }
                    }
                }

                if (isVerticalReaderMode && totalPages > 1) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black)
                    ) {
                        for (page in 0 until totalPages) {
                            val pageUrl = if (page < illust.pages.size) {
                                when (imageQuality) {
                                    com.example.data.model.ImageQuality.MEDIUM -> illust.pages[page].mediumUrl.ifEmpty { illust.pages[page].largeUrl }
                                    com.example.data.model.ImageQuality.ORIGINAL -> illust.pages[page].originalUrl.ifEmpty { illust.pages[page].largeUrl }
                                    com.example.data.model.ImageQuality.LARGE -> illust.pages[page].largeUrl
                                }
                            } else {
                                illust.largeUrl
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        fullScreenInitialPage = page
                                        showFullScreen = true
                                    }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(pageUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "${illust.title} - ${page + 1}/$totalPages",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "${page + 1} / $totalPages",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(illust.aspectRatio.coerceIn(0.6f, 1.8f))
                            .background(Color.Black)
                            .clickable {
                                fullScreenInitialPage = pagerState.currentPage
                                showFullScreen = true
                            }
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val pageUrl = if (illust.pages.isNotEmpty() && page < illust.pages.size) {
                                when (imageQuality) {
                                    com.example.data.model.ImageQuality.MEDIUM -> illust.pages[page].mediumUrl.ifEmpty { illust.pages[page].largeUrl }
                                    com.example.data.model.ImageQuality.ORIGINAL -> illust.pages[page].originalUrl.ifEmpty { illust.pages[page].largeUrl }
                                    com.example.data.model.ImageQuality.LARGE -> illust.pages[page].largeUrl
                                }
                            } else {
                                when (imageQuality) {
                                    com.example.data.model.ImageQuality.MEDIUM -> illust.mediumUrl.ifEmpty { illust.largeUrl }
                                    com.example.data.model.ImageQuality.ORIGINAL -> illust.originalUrl.ifEmpty { illust.largeUrl }
                                    com.example.data.model.ImageQuality.LARGE -> illust.largeUrl
                                }
                            }
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(pageUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = illust.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (totalPages > 1) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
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

                    if (totalPages > 1 && illust.pages.isNotEmpty()) {
                        LazyRow(
                            state = thumbnailStripState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("page_thumbnail_strip")
                        ) {
                            itemsIndexed(illust.pages) { idx, page ->
                                val isSelected = pagerState.currentPage == idx
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) PixivBlue else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(idx)
                                            }
                                        }
                                ) {
                                    AsyncImage(
                                        model = page.mediumUrl.ifEmpty { page.largeUrl },
                                        contentDescription = "ページ ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = if (isSelected) PixivBlue else Color.Black.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(bottomStart = 6.dp),
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Artist Profile Row (Tap to open author's artwork list!)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clickable { onOpenAuthor(illust.author) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        AsyncImage(
                            model = illust.author.avatarUrl,
                            contentDescription = illust.author.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = illust.author.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "@${illust.author.account} • タップで作品一覧",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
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

                        IconButton(
                            onClick = { showMuteAuthorDialog = true }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = "ユーザーを非表示",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Artwork Metadata
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (illust.isR18) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFDC2626),
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                Text(
                                    text = "R-18",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = illust.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = onBookmarkToggle,
                                onLongClick = { onBookmarkWithTags?.invoke() }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("detail_bookmark_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (illust.isBookmarked) PixivPink else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (illust.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = if (illust.isBookmarked) "ブックマーク解除" else "ブックマーク",
                                    tint = if (illust.isBookmarked) Color.White else PixivPink,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatCount(illust.totalBookmarks),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (illust.isBookmarked) PixivPink else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Stats Row: Bookmarks, Likes, Views, Bookmark Rate, Resolution
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = PixivGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(formatCount(illust.totalBookmarks), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = PixivPink, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(formatCount(illust.totalLikes), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(formatCount(illust.totalViews), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }

                    if (illust.totalViews > 0) {
                        Text(
                            text = "ブクマ率 ${String.format(Locale.US, "%.1f", illust.bookmarkRatePercent)}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = PixivBlue
                        )
                    }

                    Text(
                        text = "${illust.width}×${illust.height}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "ID: ${illust.id}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("illust_id", illust.id.toString()))
                            onNotify("作品ID「${illust.id}」をコピーしました")
                        }
                    )

                    if (illust.createDate.length >= 10) {
                        val dateLabel = if (illust.createDate.length >= 16) {
                            "${illust.createDate.substring(0, 10)} ${illust.createDate.substring(11, 16)}"
                        } else {
                            illust.createDate.substring(0, 10)
                        }
                        Text(
                            text = dateLabel,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val detectedRegion = remember(illust.id) { IllustRegionClassifier.classify(illust) }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PixivBlue.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "言語・地域: ${detectedRegion.label}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = PixivBlue,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Clean HTML-parsed Caption (キャプション)
                if (illust.caption.isNotEmpty()) {
                    Text(
                        text = "キャプション",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    HtmlCaptionText(html = illust.caption)
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Interactive Tags Section
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "タグ（タップで検索・長押しでミュート）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (illust.tags.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val allTags = illust.tags.joinToString(" ") { "#${it.name}" }
                                cm.setPrimaryClip(ClipData.newPlainText("illust_tags", allTags))
                                onNotify("タグ${illust.tags.size}件をコピーしました")
                            },
                            modifier = Modifier.testTag("detail_copy_all_tags_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("全タグをコピー", fontSize = 12.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    illust.tags.forEach { tag ->
                        val translated = tag.translatedName?.takeIf {
                            it.isNotBlank() && !it.equals(tag.name, ignoreCase = true)
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.combinedClickable(
                                onClick = { onSearchTag(tag.name) },
                                onLongClick = { selectedTagToMute = tag.name }
                            )
                        ) {
                            Text(
                                text = if (translated != null) "#${tag.name} ($translated)" else "#${tag.name}",
                                fontSize = 12.sp,
                                color = PixivBlue,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Comments Section (コメント)
                Text(
                    text = if (comments.isNotEmpty()) {
                        "コメント (${comments.size}${if (commentsHasMore) "+" else ""})"
                    } else {
                        "コメント"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (isLoadingComments && comments.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = PixivBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "コメントを読み込み中...",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (comments.isEmpty()) {
                    Text(
                        text = "コメントはまだありません",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        comments.forEach { commentItem ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    AsyncImage(
                                        model = commentItem.author.avatarUrl,
                                        contentDescription = commentItem.author.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable { onOpenAuthor(commentItem.author) }
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = commentItem.author.name,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable { onOpenAuthor(commentItem.author) }
                                            )
                                            if (commentItem.date.length >= 10) {
                                                Text(
                                                    text = commentItem.date.substring(0, 10),
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (commentItem.comment.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = commentItem.comment,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp
                                            )
                                        }
                                        if (!commentItem.stampUrl.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            AsyncImage(
                                                model = commentItem.stampUrl,
                                                contentDescription = "スタンプ",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (commentsHasMore) {
                            OutlinedButton(
                                onClick = onLoadMoreComments,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_load_more_comments_button")
                            ) {
                                Text("コメントをもっと見る", fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Related Works (関連作品)
                if (relatedIllusts.isNotEmpty()) {
                    Text(
                        text = "関連作品",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 3,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        relatedIllusts.forEach { rel ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenRelated(rel) }
                            ) {
                                AsyncImage(
                                    model = rel.squareMediumUrl,
                                    contentDescription = rel.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
