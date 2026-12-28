package com.example.data.ugoira

import java.io.File

data class UgoiraFrameSpec(
    val fileName: String,
    val delayMs: Int
)

data class UgoiraLoadedData(
    val illustId: Long,
    val framesDir: File,
    val frames: List<UgoiraFrameSpec>,
    val width: Int,
    val height: Int,
    val zipUrl: String
) {
    val totalDurationMs: Long
        get() = frames.sumOf { it.delayMs.toLong().coerceAtLeast(16L) }

    fun frameFile(index: Int): File {
        val safeIdx = index.coerceIn(0, (frames.size - 1).coerceAtLeast(0))
        return File(framesDir, frames[safeIdx].fileName)
    }
}

enum class UgoiraExportFormat(val label: String, val extension: String) {
    GIF("GIFアニメーション", "gif"),
    MP4("MP4動画", "mp4"),
    PNG("現在フレーム (PNG)", "png")
}

enum class UgoiraExportQuality(val label: String, val maxDimension: Int, val bitrateBps: Int) {
    STANDARD("標準", 600, 2_500_000),
    HIGH("高画質", 960, 5_000_000)
}

data class UgoiraExportResult(
    val format: UgoiraExportFormat,
    val displayName: String,
    val uriString: String
)
