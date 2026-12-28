package com.example.data.update

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.network.PixivNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.coroutineContext

sealed interface DownloadUpdateState {
    data object Idle : DownloadUpdateState
    data class Downloading(
        val info: UpdateInfo,
        val bytesRead: Long,
        val totalBytes: Long,
        val progress: Float
    ) : DownloadUpdateState
    data class Completed(
        val info: UpdateInfo,
        val localApkFile: File,
        val contentUri: Uri,
        val mediaStoreUri: Uri?,
        val totalBytes: Long
    ) : DownloadUpdateState
    data class Error(
        val info: UpdateInfo,
        val message: String
    ) : DownloadUpdateState
}

object AppUpdateDownloader {

    private const val UPDATES_DIR = "apk_updates"
    private const val BUFFER_SIZE = 64 * 1024

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (bytesRead: Long, totalBytes: Long, progress: Float) -> Unit
    ): Result<DownloadUpdateState.Completed> = withContext(Dispatchers.IO) {
        runCatching {
            val downloadUrl = info.apkDownloadUrl
                ?: error("このリリースには直接取得可能な.apkアセットが含まれていません")

            val updatesDir = File(context.cacheDir, UPDATES_DIR).apply {
                if (exists()) {
                    listFiles()?.forEach { it.delete() }
                }
                mkdirs()
            }
            val fileName = "PxEsora_v${info.versionName}.apk"
            val targetFile = File(updatesDir, fileName)

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "PxEsora/${info.versionName}")
                .header("Accept", "application/octet-stream")
                .get()
                .build()

            val response = PixivNetworkClient.okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                throw IOException("APKダウンロードに失敗しました (HTTP ${response.code})")
            }
            val body = response.body ?: throw IOException("レスポンスデータが空でした")
            val totalBytes = if (body.contentLength() > 0L) body.contentLength() else info.apkSizeBytes

            var bytesRead = 0L
            val buffer = ByteArray(BUFFER_SIZE)

            FileOutputStream(targetFile).use { fileOut ->
                body.byteStream().use { input ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        fileOut.write(buffer, 0, read)
                        bytesRead += read
                        val progress = if (totalBytes > 0L) {
                            (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        onProgress(bytesRead, totalBytes, progress)
                    }
                    fileOut.flush()
                }
            }

            if (targetFile.length() <= 0L) {
                throw IOException("ダウンロードされたAPKファイルが空です")
            }

            // Also save a copy to public Downloads/PxEsora/ so user has the APK preserved on device
            val mediaStoreUri = runCatching {
                saveToPublicDownloads(context, targetFile, fileName)
            }.getOrNull()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )

            DownloadUpdateState.Completed(
                info = info,
                localApkFile = targetFile,
                contentUri = contentUri,
                mediaStoreUri = mediaStoreUri,
                totalBytes = bytesRead
            )
        }
    }

    private fun saveToPublicDownloads(context: Context, sourceFile: File, fileName: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PxEsora")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(out)
                out.flush()
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildManageUnknownSourcesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun buildInstallIntent(contentUri: Uri): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openDownloadsFolder(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(MediaStore.Downloads.EXTERNAL_CONTENT_URI, "resource/folder")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
