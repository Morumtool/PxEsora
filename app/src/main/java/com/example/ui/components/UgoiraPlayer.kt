package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Illust
import com.example.data.ugoira.UgoiraExportFormat
import com.example.data.ugoira.UgoiraExportQuality
import com.example.data.ugoira.UgoiraExportResult
import com.example.data.ugoira.UgoiraLoadedData
import com.example.data.ugoira.UgoiraRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Interactive animated player for Pixiv ugoira artworks with exact per-frame timing,
 * speed control, frame scrubbing/stepping, loop toggle, and built-in GIF/MP4/PNG export.
 */
@Composable
fun UgoiraPlayer(
    illust: Illust,
    ugoiraRepository: UgoiraRepository,
    onMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showFullscreenButton: Boolean = true,
    onOpenFullscreen: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()

    var loadedData by remember(illust.id) { mutableStateOf<UgoiraLoadedData?>(null) }
    var isLoading by remember(illust.id) { mutableStateOf(true) }
    var loadProgress by remember(illust.id) { mutableFloatStateOf(0f) }
    var loadError by remember(illust.id) { mutableStateOf<String?>(null) }
    var retryCounter by remember(illust.id) { mutableIntStateOf(0) }

    var currentFrameIndex by remember(illust.id) { mutableIntStateOf(0) }
    var currentBitmap by remember(illust.id) { mutableStateOf<Bitmap?>(null) }
    var isPlaying by remember(illust.id) { mutableStateOf(true) }
    var isLooping by remember(illust.id) { mutableStateOf(true) }
    var speedMultiplier by remember(illust.id) { mutableFloatStateOf(1f) }
    var showExportDialog by remember(illust.id) { mutableStateOf(false) }

    // Fetch & extract ugoira frames
    LaunchedEffect(illust.id, retryCounter) {
        isLoading = true
        loadError = null
        loadProgress = 0.02f
        val result = ugoiraRepository.loadUgoira(illust.id) { p ->
            loadProgress = p
        }
        result.onSuccess { data ->
            loadedData = data
            currentFrameIndex = 0
            isPlaying = true
            isLoading = false
        }.onFailure { err ->
            loadError = err.message ?: "うごイラの読み込みに失敗しました"
            isLoading = false
        }
    }

    // Small LRU bitmap cache for smooth playback without OOM
    val frameCache = remember(illust.id) {
        object : LinkedHashMap<Int, Bitmap>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Bitmap>?): Boolean {
                return size > 40
            }
        }
    }
    DisposableEffect(illust.id) {
        onDispose {
            frameCache.clear()
        }
    }

    // Decode displayed frame whenever index changes
    LaunchedEffect(loadedData, currentFrameIndex) {
        val data = loadedData ?: return@LaunchedEffect
        val safeIdx = currentFrameIndex.coerceIn(0, data.frames.lastIndex)
        val cached = frameCache[safeIdx]
        if (cached != null && !cached.isRecycled) {
            currentBitmap = cached
        } else {
            val bmp = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(data.frameFile(safeIdx).absolutePath)
            }
            if (bmp != null) {
                frameCache[safeIdx] = bmp
                currentBitmap = bmp
            }
        }
        // Preload next frame in background for silky transitions
        val nextIdx = (safeIdx + 1) % data.frames.size
        if (!frameCache.containsKey(nextIdx)) {
            withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(data.frameFile(nextIdx).absolutePath)?.let { nextBmp ->
                    frameCache[nextIdx] = nextBmp
                }
            }
        }
    }

    // Playback timing loop using exact Pixiv frame delayMs
    LaunchedEffect(loadedData, isPlaying, isLooping, speedMultiplier) {
        val data = loadedData ?: return@LaunchedEffect
        if (!isPlaying || data.frames.size <= 1) return@LaunchedEffect
        while (isActive && isPlaying) {
            val delayMs = (data.frames[currentFrameIndex.coerceIn(0, data.frames.lastIndex)].delayMs / speedMultiplier)
                .roundToInt()
                .coerceAtLeast(16)
            delay(delayMs.toLong())
            val next = currentFrameIndex + 1
            if (next < data.frames.size) {
                currentFrameIndex = next
            } else if (isLooping) {
                currentFrameIndex = 0
            } else {
                isPlaying = false
            }
        }
    }

    val safeAspect = remember(illust.aspectRatio) {
        illust.aspectRatio.coerceIn(0.6f, 1.9f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(safeAspect)
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (loadedData != null) isPlaying = !isPlaying
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = currentBitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = illust.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = illust.largeUrl.ifBlank { illust.mediumUrl },
                    contentDescription = illust.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Loading / Buffering overlay
            androidx.compose.animation.AnimatedVisibility(visible = isLoading) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            progress = { loadProgress.coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "うごイラ読込中 ${(loadProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            // Error overlay with retry
            if (!isLoading && loadError != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = loadError ?: "再生できませんでした",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = { retryCounter++ }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("再試行", color = Color.White)
                        }
                    }
                }
            }

            // Top-left ugoira status badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val total = loadedData?.frames?.size
                    Text(
                        text = if (total != null) "うごイラ ${currentFrameIndex + 1}/$total" else "うごイラ",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Optional fullscreen button
            if (showFullscreenButton && onOpenFullscreen != null) {
                IconButton(
                    onClick = onOpenFullscreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .testTag("ugoira_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = "全画面表示",
                        tint = Color.White
                    )
                }
            }

            // Paused center indicator
            if (!isLoading && loadedData != null && !isPlaying) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "再生",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }

        // Control Bar below animation
        val data = loadedData
        if (data != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    // Frame scrubber
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${currentFrameIndex + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(28.dp)
                        )
                        Slider(
                            value = currentFrameIndex.toFloat(),
                            onValueChange = {
                                isPlaying = false
                                currentFrameIndex = it.roundToInt().coerceIn(0, data.frames.lastIndex)
                            },
                            valueRange = 0f..(data.frames.lastIndex.coerceAtLeast(1)).toFloat(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ugoira_frame_slider")
                        )
                        Text(
                            text = "${data.frames.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(28.dp)
                        )
                    }

                    // Primary playback & export actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    isPlaying = false
                                    currentFrameIndex = if (currentFrameIndex > 0) currentFrameIndex - 1 else data.frames.lastIndex
                                },
                                modifier = Modifier.testTag("ugoira_prev_frame")
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "前のフレーム")
                            }
                            IconButton(
                                onClick = { isPlaying = !isPlaying },
                                modifier = Modifier.testTag("ugoira_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "一時停止" else "再生",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    isPlaying = false
                                    currentFrameIndex = if (currentFrameIndex < data.frames.lastIndex) currentFrameIndex + 1 else 0
                                },
                                modifier = Modifier.testTag("ugoira_next_frame")
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "次のフレーム")
                            }
                            IconButton(
                                onClick = { isLooping = !isLooping },
                                modifier = Modifier.testTag("ugoira_loop_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isLooping) Icons.Rounded.Repeat else Icons.Rounded.RepeatOne,
                                    contentDescription = if (isLooping) "ループON" else "ループOFF",
                                    tint = if (isLooping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val speeds = listOf(0.5f, 1f, 1.5f, 2f)
                            TextButton(
                                onClick = {
                                    val nextIdx = (speeds.indexOfFirst { it == speedMultiplier } + 1) % speeds.size
                                    speedMultiplier = speeds[nextIdx]
                                },
                                modifier = Modifier.testTag("ugoira_speed_button")
                            ) {
                                Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${speedMultiplier}x")
                            }
                            Button(
                                onClick = { showExportDialog = true },
                                modifier = Modifier.testTag("ugoira_export_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("GIF/MP4")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog && loadedData != null) {
        UgoiraExportDialog(
            illust = illust,
            data = loadedData!!,
            currentFrameIndex = currentFrameIndex,
            ugoiraRepository = ugoiraRepository,
            onDismiss = { showExportDialog = false },
            onExportFinished = { result ->
                showExportDialog = false
                val dest = if (result.format == UgoiraExportFormat.MP4) "Movies/PxEsora" else "Pictures/PxEsora"
                onMessage("${result.format.label}を保存しました ($dest/${result.displayName})", false)
            },
            onExportError = { msg ->
                onMessage("保存エラー: $msg", true)
            },
            scope = scope
        )
    }
}

@Composable
private fun UgoiraExportDialog(
    illust: Illust,
    data: UgoiraLoadedData,
    currentFrameIndex: Int,
    ugoiraRepository: UgoiraRepository,
    onDismiss: () -> Unit,
    onExportFinished: (UgoiraExportResult) -> Unit,
    onExportError: (String) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
) {
    var selectedFormat by remember { mutableStateOf(UgoiraExportFormat.GIF) }
    var selectedQuality by remember { mutableStateOf(UgoiraExportQuality.HIGH) }
    var mp4LoopCount by remember { mutableIntStateOf(1) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportJob by remember { mutableStateOf<Job?>(null) }

    AlertDialog(
        onDismissRequest = {
            if (!isExporting) onDismiss()
        },
        title = {
            Text("うごイラを保存", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${data.frames.size}フレーム・${data.width}×${data.height}・約${(data.totalDurationMs / 1000f).let { "%.1f".format(it) }}秒",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Format selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("保存形式", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedFormat == UgoiraExportFormat.GIF,
                            onClick = { if (!isExporting) selectedFormat = UgoiraExportFormat.GIF },
                            label = { Text("GIF") },
                            enabled = !isExporting
                        )
                        FilterChip(
                            selected = selectedFormat == UgoiraExportFormat.MP4,
                            onClick = { if (!isExporting) selectedFormat = UgoiraExportFormat.MP4 },
                            label = { Text("MP4") },
                            enabled = !isExporting
                        )
                        FilterChip(
                            selected = selectedFormat == UgoiraExportFormat.PNG,
                            onClick = { if (!isExporting) selectedFormat = UgoiraExportFormat.PNG },
                            label = { Text("PNG(1枚)") },
                            enabled = !isExporting
                        )
                    }
                }

                // Quality selection (GIF / MP4)
                if (selectedFormat != UgoiraExportFormat.PNG) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("画質・サイズ", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UgoiraExportQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = selectedQuality == q,
                                    onClick = { if (!isExporting) selectedQuality = q },
                                    label = { Text("${q.label} (~${q.maxDimension}px)") },
                                    enabled = !isExporting
                                )
                            }
                        }
                    }
                }

                // Loop count for MP4
                if (selectedFormat == UgoiraExportFormat.MP4) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("繰り返し回数", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3).forEach { count ->
                                FilterChip(
                                    selected = mp4LoopCount == count,
                                    onClick = { if (!isExporting) mp4LoopCount = count },
                                    label = { Text("${count}回") },
                                    enabled = !isExporting
                                )
                            }
                        }
                    }
                }

                if (isExporting) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { exportProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${selectedFormat.label}を生成中... ${(exportProgress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isExporting,
                onClick = {
                    isExporting = true
                    exportProgress = 0f
                    exportJob = scope.launch {
                        val res = when (selectedFormat) {
                            UgoiraExportFormat.GIF -> ugoiraRepository.exportToGif(
                                data = data,
                                title = illust.title,
                                quality = selectedQuality,
                                loopCount = 0,
                                onProgress = { exportProgress = it }
                            )
                            UgoiraExportFormat.MP4 -> ugoiraRepository.exportToMp4(
                                data = data,
                                title = illust.title,
                                quality = selectedQuality,
                                loopCount = mp4LoopCount,
                                onProgress = { exportProgress = it }
                            )
                            UgoiraExportFormat.PNG -> ugoiraRepository.saveFramePng(
                                data = data,
                                title = illust.title,
                                frameIndex = currentFrameIndex
                            )
                        }
                        isExporting = false
                        res.onSuccess(onExportFinished)
                            .onFailure { err -> onExportError(err.message ?: "不明なエラー") }
                    }
                }
            ) {
                Text("保存開始")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    exportJob?.cancel()
                    isExporting = false
                    onDismiss()
                }
            ) {
                Text(if (isExporting) "キャンセル" else "閉じる")
            }
        }
    )
}
