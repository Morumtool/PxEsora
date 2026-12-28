package com.example.data.ugoira

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.network.PixivNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Fetches ugoira metadata, safely downloads and extracts frame ZIP archives into app cache
 * (with Zip Slip protection and cache eviction), and exports animations to GIF/MP4/PNG via MediaStore.
 */
class UgoiraRepository(
    private val context: Context,
    private val accessTokenProvider: () -> String?
) {
    companion object {
        private const val MAX_FRAME_COUNT = 300
        private const val MAX_ZIP_BYTES = 80L * 1024L * 1024L
        private const val MAX_UNZIPPED_BYTES = 160L * 1024L * 1024L
        private const val MAX_CACHE_BYTES = 200L * 1024L * 1024L
        private const val META_FILE_NAME = "meta.json"
    }

    private val cacheRoot: File
        get() = File(context.cacheDir, "ugoira").apply { if (!exists()) mkdirs() }

    suspend fun loadUgoira(
        illustId: Long,
        onProgress: (Float) -> Unit = {}
    ): Result<UgoiraLoadedData> = withContext(Dispatchers.IO) {
        try {
            val targetDir = File(cacheRoot, illustId.toString())
            val metaFile = File(targetDir, META_FILE_NAME)

            // Fast path: reuse valid cached frames
            if (metaFile.exists()) {
                readCachedMeta(illustId, targetDir, metaFile)?.let { cached ->
                    targetDir.setLastModified(System.currentTimeMillis())
                    onProgress(1f)
                    return@withContext Result.success(cached)
                }
            }

            val token = accessTokenProvider()
            if (token.isNullOrBlank()) {
                return@withContext Result.failure(IOException("うごイラの再生にはPixivログインが必要です"))
            }

            onProgress(0.05f)
            val metaResp = PixivNetworkClient.apiService.getUgoiraMetadata(
                authHeader = "Bearer $token",
                illustId = illustId
            )
            if (!metaResp.isSuccessful) {
                return@withContext Result.failure(
                    IOException("うごイラ情報の取得に失敗しました (HTTP ${metaResp.code()})")
                )
            }
            val meta = metaResp.body()?.ugoiraMetadata
                ?: return@withContext Result.failure(IOException("うごイラのメタデータが空です"))

            val zipUrl = meta.zipUrls?.medium
                ?: return@withContext Result.failure(IOException("うごイラのZIP URLが見つかりません"))
            val frames = meta.frames.map {
                UgoiraFrameSpec(
                    fileName = File(it.file).name,
                    delayMs = it.delay.coerceAtLeast(16)
                )
            }
            if (frames.isEmpty()) {
                return@withContext Result.failure(IOException("フレーム情報が見つかりません"))
            }
            if (frames.size > MAX_FRAME_COUNT) {
                return@withContext Result.failure(IOException("フレーム数が多すぎます (${frames.size})"))
            }

            // Clean old directory if partial
            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()

            // Download ZIP using OkHttpClient (already adds Referer: https://app-api.pixiv.net/)
            val req = Request.Builder().url(zipUrl).build()
            val zipFile = File(targetDir, "archive.zip")
            PixivNetworkClient.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("うごイラデータのダウンロードに失敗しました (HTTP ${resp.code})")
                    )
                }
                val body = resp.body ?: return@withContext Result.failure(IOException("応答ボディが空です"))
                val totalLen = body.contentLength()
                if (totalLen > MAX_ZIP_BYTES) {
                    return@withContext Result.failure(IOException("ファイルサイズが大きすぎます"))
                }
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(zipFile).use { out ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n <= 0) break
                            downloaded += n
                            if (downloaded > MAX_ZIP_BYTES) {
                                throw IOException("ZIPサイズ上限を超過しました")
                            }
                            out.write(buf, 0, n)
                            if (totalLen > 0) {
                                onProgress(0.1f + 0.65f * (downloaded.toFloat() / totalLen.toFloat()))
                            }
                        }
                    }
                }
            }

            // Extract with strict Zip Slip verification
            onProgress(0.8f)
            val canonicalRoot = targetDir.canonicalPath + File.separator
            var unzippedBytes = 0L
            var extractedCount = 0
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }
                    val safeName = File(entry.name).name
                    if (safeName.isBlank()) {
                        zis.closeEntry()
                        continue
                    }
                    val outFile = File(targetDir, safeName)
                    if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                        throw SecurityException("不正なZIPパスを検出しました: ${entry.name}")
                    }
                    extractedCount++
                    if (extractedCount > MAX_FRAME_COUNT + 4) {
                        throw IOException("展開ファイル数が上限を超過しました")
                    }
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val n = zis.read(buf)
                            if (n <= 0) break
                            unzippedBytes += n
                            if (unzippedBytes > MAX_UNZIPPED_BYTES) {
                                throw IOException("展開サイズ上限を超過しました")
                            }
                            fos.write(buf, 0, n)
                        }
                    }
                    zis.closeEntry()
                }
            }
            zipFile.delete()

            val firstFrameFile = File(targetDir, frames.first().fileName)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(firstFrameFile.absolutePath, bounds)
            val width = bounds.outWidth.coerceAtLeast(1)
            val height = bounds.outHeight.coerceAtLeast(1)

            // Save meta.json for instant replay caching
            val json = JSONObject().apply {
                put("zipUrl", zipUrl)
                put("width", width)
                put("height", height)
                put("frames", JSONArray().apply {
                    frames.forEach { f ->
                        put(JSONObject().apply {
                            put("file", f.fileName)
                            put("delay", f.delayMs)
                        })
                    }
                })
            }
            metaFile.writeText(json.toString())
            pruneCacheIfNeeded()

            onProgress(1f)
            Result.success(
                UgoiraLoadedData(
                    illustId = illustId,
                    framesDir = targetDir,
                    frames = frames,
                    width = width,
                    height = height,
                    zipUrl = zipUrl
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToGif(
        data: UgoiraLoadedData,
        title: String,
        quality: UgoiraExportQuality,
        loopCount: Int = 0,
        onProgress: (Float) -> Unit = {}
    ): Result<UgoiraExportResult> = withContext(Dispatchers.IO) {
        val loadedBitmaps = ArrayList<Pair<Bitmap, Int>>(data.frames.size)
        var insertedUri: Uri? = null
        try {
            val maxDim = quality.maxDimension
            val scale = if (max(data.width, data.height) > maxDim) {
                maxDim.toFloat() / max(data.width, data.height).toFloat()
            } else 1f
            val targetW = max(16, (data.width * scale).roundToInt())
            val targetH = max(16, (data.height * scale).roundToInt())

            data.frames.forEachIndexed { idx, spec ->
                coroutineContext.ensureActive()
                val raw = BitmapFactory.decodeFile(File(data.framesDir, spec.fileName).absolutePath)
                    ?: throw IOException("フレーム画像の読み込みに失敗しました: ${spec.fileName}")
                val scaled = if (raw.width != targetW || raw.height != targetH) {
                    Bitmap.createScaledBitmap(raw, targetW, targetH, true).also { raw.recycle() }
                } else raw
                loadedBitmaps.add(scaled to spec.delayMs)
                onProgress((idx + 1).toFloat() / data.frames.size.toFloat() * 0.2f)
            }

            val safeTitle = sanitizeFileName(title.ifBlank { "ugoira_${data.illustId}" })
            val displayName = "${safeTitle}_${data.illustId}.gif"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PxEsora")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("保存先の作成に失敗しました")
            insertedUri = uri

            resolver.openOutputStream(uri)?.use { out ->
                UgoiraGifEncoder.encode(
                    frames = loadedBitmaps,
                    outputStream = out,
                    loopCount = loopCount,
                    onProgress = { p -> onProgress(0.2f + p * 0.8f) }
                )
            } ?: throw IOException("出力ストリームを開けませんでした")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null
                )
            }

            Result.success(
                UgoiraExportResult(
                    format = UgoiraExportFormat.GIF,
                    displayName = displayName,
                    uriString = uri.toString()
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            insertedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            throw e
        } catch (e: Exception) {
            insertedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            Result.failure(e)
        } finally {
            loadedBitmaps.forEach { (bmp, _) -> if (!bmp.isRecycled) bmp.recycle() }
        }
    }

    suspend fun exportToMp4(
        data: UgoiraLoadedData,
        title: String,
        quality: UgoiraExportQuality,
        loopCount: Int = 1,
        onProgress: (Float) -> Unit = {}
    ): Result<UgoiraExportResult> = withContext(Dispatchers.IO) {
        val loadedBitmaps = ArrayList<Pair<Bitmap, Int>>(data.frames.size)
        val tempFile = File(context.cacheDir, "export_${data.illustId}_${System.currentTimeMillis()}.mp4")
        var insertedUri: Uri? = null
        try {
            val maxDim = quality.maxDimension
            val scale = if (max(data.width, data.height) > maxDim) {
                maxDim.toFloat() / max(data.width, data.height).toFloat()
            } else 1f
            val targetW = max(16, (((data.width * scale).roundToInt() / 2) * 2))
            val targetH = max(16, (((data.height * scale).roundToInt() / 2) * 2))

            data.frames.forEachIndexed { idx, spec ->
                coroutineContext.ensureActive()
                val raw = BitmapFactory.decodeFile(File(data.framesDir, spec.fileName).absolutePath)
                    ?: throw IOException("フレーム画像の読み込みに失敗しました: ${spec.fileName}")
                val scaled = if (raw.width != targetW || raw.height != targetH) {
                    Bitmap.createScaledBitmap(raw, targetW, targetH, true).also { raw.recycle() }
                } else raw
                loadedBitmaps.add(scaled to spec.delayMs)
                onProgress((idx + 1).toFloat() / data.frames.size.toFloat() * 0.2f)
            }

            UgoiraMp4Encoder.encode(
                frames = loadedBitmaps,
                outputFile = tempFile,
                loopCount = loopCount.coerceIn(1, 5),
                bitrateBps = quality.bitrateBps,
                maxDimension = maxDim,
                onProgress = { p -> onProgress(0.2f + p * 0.72f) }
            )

            val safeTitle = sanitizeFileName(title.ifBlank { "ugoira_${data.illustId}" })
            val displayName = "${safeTitle}_${data.illustId}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/PxEsora")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("動画保存先の作成に失敗しました")
            insertedUri = uri

            resolver.openOutputStream(uri)?.use { out ->
                tempFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: throw IOException("動画出力ストリームを開けませんでした")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) },
                    null,
                    null
                )
            }
            onProgress(1f)
            Result.success(
                UgoiraExportResult(
                    format = UgoiraExportFormat.MP4,
                    displayName = displayName,
                    uriString = uri.toString()
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            insertedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            throw e
        } catch (e: Exception) {
            insertedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            Result.failure(e)
        } finally {
            loadedBitmaps.forEach { (bmp, _) -> if (!bmp.isRecycled) bmp.recycle() }
            if (tempFile.exists()) tempFile.delete()
        }
    }

    suspend fun saveFramePng(
        data: UgoiraLoadedData,
        title: String,
        frameIndex: Int
    ): Result<UgoiraExportResult> = withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        var insertedUri: Uri? = null
        try {
            val file = data.frameFile(frameIndex)
            bitmap = BitmapFactory.decodeFile(file.absolutePath)
                ?: throw IOException("フレーム画像を読み込めません")
            val safeTitle = sanitizeFileName(title.ifBlank { "ugoira_${data.illustId}" })
            val displayName = "${safeTitle}_${data.illustId}_f${frameIndex + 1}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PxEsora")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("PNG保存先の作成に失敗しました")
            insertedUri = uri

            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("PNG圧縮に失敗しました")
                }
            } ?: throw IOException("PNG出力ストリームを開けませんでした")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null
                )
            }
            Result.success(
                UgoiraExportResult(
                    format = UgoiraExportFormat.PNG,
                    displayName = displayName,
                    uriString = uri.toString()
                )
            )
        } catch (e: Exception) {
            insertedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            Result.failure(e)
        } finally {
            bitmap?.recycle()
        }
    }

    private fun readCachedMeta(
        illustId: Long,
        targetDir: File,
        metaFile: File
    ): UgoiraLoadedData? {
        return try {
            val json = JSONObject(metaFile.readText())
            val zipUrl = json.optString("zipUrl", "")
            val width = json.optInt("width", 1)
            val height = json.optInt("height", 1)
            val arr = json.getJSONArray("frames")
            val frames = ArrayList<UgoiraFrameSpec>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val name = obj.getString("file")
                val delay = obj.optInt("delay", 60)
                if (!File(targetDir, name).exists()) return null
                frames.add(UgoiraFrameSpec(name, delay))
            }
            if (frames.isEmpty()) return null
            UgoiraLoadedData(
                illustId = illustId,
                framesDir = targetDir,
                frames = frames,
                width = width,
                height = height,
                zipUrl = zipUrl
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun pruneCacheIfNeeded() {
        val dirs = cacheRoot.listFiles()?.filter { it.isDirectory } ?: return
        var total = dirs.sumOf { dirSize(it) }
        if (total <= MAX_CACHE_BYTES) return
        dirs.sortedBy { it.lastModified() }.forEach { dir ->
            if (total <= MAX_CACHE_BYTES * 0.7) return
            val s = dirSize(dir)
            if (dir.deleteRecursively()) total -= s
        }
    }

    fun getCacheSizeBytes(): Long {
        return if (cacheRoot.exists()) dirSize(cacheRoot) else 0L
    }

    fun clearCache() {
        if (cacheRoot.exists()) {
            cacheRoot.listFiles()?.forEach { it.deleteRecursively() }
        }
    }

    private fun dirSize(dir: File): Long {
        return dir.listFiles()?.sumOf { if (it.isDirectory) dirSize(it) else it.length() } ?: 0L
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(40).ifBlank { "ugoira" }
    }
}
