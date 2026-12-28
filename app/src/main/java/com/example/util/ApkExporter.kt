package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ApkInstallInfo(
    val baseFile: File?,
    val splitFiles: List<File>,
    val totalSizeBytes: Long
) {
    val isSplitInstall: Boolean get() = splitFiles.isNotEmpty()
    val splitCount: Int get() = splitFiles.size

    val entryList: List<Pair<String, File>>
        get() = buildList {
            baseFile?.let { add("base.apk" to it) }
            val usedNames = mutableSetOf("base.apk")
            splitFiles.forEachIndexed { index, file ->
                var name = file.name.takeIf { it.endsWith(".apk", ignoreCase = true) }
                    ?: "split_$index.apk"
                if (!usedNames.add(name)) {
                    name = "split_${index}_$name"
                    usedNames.add(name)
                }
                add(name to file)
            }
        }
}

data class ApkExportResult(
    val bytesWritten: Long,
    val isSplitBundle: Boolean,
    val apkCount: Int
)

object ApkExporter {

    private const val SHARE_DIR_NAME = "apk_export"
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val APKS_MIME_TYPE = "application/zip"
    private const val BUFFER_SIZE = 64 * 1024

    fun getInstallInfo(context: Context): ApkInstallInfo {
        val baseFile = getInstalledApkFile(context)
        val splitFiles = context.applicationInfo.splitSourceDirs
            ?.mapNotNull { path ->
                File(path).takeIf { it.exists() && it.canRead() && it.length() > 0L }
            }
            ?: emptyList()
        val totalSize = (baseFile?.length() ?: 0L) + splitFiles.sumOf { it.length() }
        return ApkInstallInfo(
            baseFile = baseFile,
            splitFiles = splitFiles,
            totalSizeBytes = totalSize
        )
    }

    fun isSplitInstall(context: Context): Boolean {
        return getInstallInfo(context).isSplitInstall
    }

    fun defaultExportMimeType(context: Context): String {
        return if (isSplitInstall(context)) APKS_MIME_TYPE else APK_MIME_TYPE
    }

    fun defaultExportFileName(context: Context, versionName: String): String {
        val safeVersion = versionName.trim().replace(Regex("[^0-9A-Za-z._-]"), "_")
        val ext = if (isSplitInstall(context)) "apks" else "apk"
        return "PxEsora_v${safeVersion.ifEmpty { "latest" }}.$ext"
    }

    fun buildAdbInstallCommand(context: Context): String {
        val info = getInstallInfo(context)
        return if (info.isSplitInstall) {
            val names = info.entryList.joinToString(" ") { it.first }
            "adb install-multiple $names"
        } else {
            "adb install PxEsora.apk"
        }
    }

    fun getInstalledApkFile(context: Context): File? {
        val sourcePath = context.applicationInfo.sourceDir ?: return null
        val file = File(sourcePath)
        return file.takeIf { it.exists() && it.canRead() && it.length() > 0L }
    }

    fun getInstalledApkSizeBytes(context: Context): Long {
        return getInstallInfo(context).totalSizeBytes
    }

    suspend fun exportApkToUri(context: Context, targetUri: Uri): Result<ApkExportResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val info = getInstallInfo(context)
                val baseFile = info.baseFile
                    ?: error("インストール済みAPKを取得できませんでした")
                val outputStream = context.contentResolver.openOutputStream(targetUri)
                    ?: error("保存先を開けませんでした")

                outputStream.use { output ->
                    if (info.isSplitInstall) {
                        val written = writeSplitApksBundle(info.entryList, output)
                        ApkExportResult(
                            bytesWritten = written,
                            isSplitBundle = true,
                            apkCount = info.entryList.size
                        )
                    } else {
                        val copied = FileInputStream(baseFile).use { input ->
                            input.copyTo(output, bufferSize = BUFFER_SIZE)
                        }
                        output.flush()
                        if (copied <= 0L) error("APKの書き出しに失敗しました")
                        ApkExportResult(
                            bytesWritten = copied,
                            isSplitBundle = false,
                            apkCount = 1
                        )
                    }
                }
            }
        }

    suspend fun prepareApkShareIntent(context: Context, versionName: String): Result<Intent> =
        withContext(Dispatchers.IO) {
            runCatching {
                val info = getInstallInfo(context)
                val baseFile = info.baseFile
                    ?: error("インストール済みAPKを取得できませんでした")
                val exportDir = File(context.cacheDir, SHARE_DIR_NAME).apply {
                    if (exists()) {
                        listFiles()?.forEach { it.delete() }
                    }
                    mkdirs()
                }
                val fileName = defaultExportFileName(context, versionName)
                val destFile = File(exportDir, fileName)
                FileOutputStream(destFile).use { output ->
                    if (info.isSplitInstall) {
                        writeSplitApksBundle(info.entryList, output)
                    } else {
                        FileInputStream(baseFile).use { input ->
                            input.copyTo(output, bufferSize = BUFFER_SIZE)
                        }
                        output.flush()
                    }
                }
                val mimeType = if (info.isSplitInstall) APKS_MIME_TYPE else APK_MIME_TYPE
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    destFile
                )
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_SUBJECT, fileName)
                    putExtra(
                        Intent.EXTRA_TEXT,
                        if (info.isSplitInstall) {
                            "PxEsora v$versionName Split APKs (.apks — ${info.entryList.size}ファイル)"
                        } else {
                            "PxEsora v$versionName APK"
                        }
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }

    private fun writeSplitApksBundle(
        entries: List<Pair<String, File>>,
        outputStream: OutputStream
    ): Long {
        var totalWritten = 0L
        ZipOutputStream(outputStream).use { zip ->
            zip.setLevel(0)
            val buffer = ByteArray(BUFFER_SIZE)
            entries.forEach { (entryName, file) ->
                val size = file.length()
                val crc = computeCrc32(file, buffer)
                val entry = ZipEntry(entryName).apply {
                    method = ZipEntry.STORED
                    this.size = size
                    this.compressedSize = size
                    this.crc = crc
                }
                zip.putNextEntry(entry)
                FileInputStream(file).use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        zip.write(buffer, 0, read)
                        totalWritten += read
                    }
                }
                zip.closeEntry()
            }
            zip.finish()
            zip.flush()
        }
        return totalWritten
    }

    private fun computeCrc32(file: File, buffer: ByteArray): Long {
        val crc = CRC32()
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                crc.update(buffer, 0, read)
            }
        }
        return crc.value
    }
}
