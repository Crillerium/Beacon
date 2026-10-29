package com.example.beacon.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PhotoCleanupReport(
    val removedPending: Int = 0,
    val removedUndo: Int = 0,
    val removedOrphans: Int = 0,
    val removedExports: Int = 0,
)

class PhotoFileStore internal constructor(
    appFilesDirectory: File,
    appCacheDirectory: File,
    private val exportUriProvider: (File) -> Uri,
) : PhotoStore {
    constructor(context: Context) : this(
        appFilesDirectory = context.filesDir,
        appCacheDirectory = context.cacheDir,
        exportUriProvider = { file ->
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        },
    )

    private val root = File(appFilesDirectory, "beacon")
    val photosDirectory = File(root, "photos")
    val pendingDirectory = File(root, "pending")
    private val undoDirectory = File(root, "undo")
    private val exportDirectory = File(appCacheDirectory, "exports")

    fun ensureDirectories() {
        listOf(root, photosDirectory, pendingDirectory, undoDirectory, exportDirectory)
            .forEach { directory ->
                check(directory.exists() || directory.mkdirs()) {
                    "无法创建本地照片目录"
                }
            }
    }

    fun createRawCaptureFile(): File {
        ensureDirectories()
        return File(pendingDirectory, "raw-${UUID.randomUUID()}.jpg")
    }

    fun createRenderedPendingFile(): File {
        ensureDirectories()
        return File(pendingDirectory, "ready-${UUID.randomUUID()}.jpg")
    }

    fun currentFile(fileName: String): File? =
        fileName.takeIf { it.isNotBlank() }?.let { File(photosDirectory, it) }

    override fun exists(fileName: String): Boolean =
        currentFile(fileName)?.let { it.isFile && it.length() > 0L } == true

    override suspend fun copyToCurrent(pendingFile: File): String = withContext(Dispatchers.IO) {
        require(pendingFile.isFile && pendingFile.length() > 0L) { "待保存照片不存在" }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(pendingFile.absolutePath, options)
        require(options.outWidth > 0 && options.outHeight > 0) { "照片文件无效" }

        ensureDirectories()
        val newName = "item-${UUID.randomUUID()}.jpg"
        val target = File(photosDirectory, newName)
        try {
            pendingFile.copyTo(target, overwrite = false)
            check(target.isFile && target.length() > 0L) { "照片写入失败" }
            newName
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
    }

    override suspend fun moveToUndo(photoFileName: String, itemId: String): String? =
        withContext(Dispatchers.IO) {
            if (photoFileName.isBlank()) return@withContext null
            val source = currentFile(photoFileName) ?: return@withContext null
            if (!source.isFile) return@withContext null
            ensureDirectories()
            val undoName = "${itemId}-${UUID.randomUUID()}-$photoFileName"
            val target = File(undoDirectory, undoName)
            val moved = source.renameTo(target) || runCatching {
                source.copyTo(target, overwrite = false)
                source.delete()
            }.isSuccess
            if (moved && target.isFile && target.length() > 0L) undoName else null
        }

    override suspend fun restoreFromUndo(
        undoFileName: String,
        targetPhotoFileName: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val source = File(undoDirectory, undoFileName)
            val target = currentFile(targetPhotoFileName) ?: return@withContext false
            if (!source.isFile || source.length() <= 0L) return@withContext false
            runCatching {
                source.copyTo(target, overwrite = true)
                target.isFile && target.length() > 0L
            }.getOrDefault(false)
        }

    override suspend fun deleteCurrent(photoFileName: String) = withContext(Dispatchers.IO) {
        currentFile(photoFileName)?.delete()
        Unit
    }

    override suspend fun deleteUndo(undoFileName: String?) = withContext(Dispatchers.IO) {
        if (undoFileName != null) {
            File(undoDirectory, undoFileName).delete()
        }
        Unit
    }

    suspend fun deletePending(file: File?) = withContext(Dispatchers.IO) {
        file?.delete()
        Unit
    }

    override suspend fun cleanupStartup(referencedPhotoNames: Set<String>): PhotoCleanupReport =
        withContext(Dispatchers.IO) {
            ensureDirectories()
            val pending = pendingDirectory.listFiles()?.count { it.delete() } ?: 0
            val undo = undoDirectory.listFiles()?.count { it.delete() } ?: 0
            val orphans = photosDirectory.listFiles()
                ?.filter { it.isFile && it.name !in referencedPhotoNames }
                ?.count { it.delete() }
                ?: 0
            val exports = exportDirectory.listFiles()?.count { it.delete() } ?: 0
            PhotoCleanupReport(
                removedPending = pending,
                removedUndo = undo,
                removedOrphans = orphans,
                removedExports = exports,
            )
        }

    override suspend fun createShareCopy(photoFileName: String): Uri? = withContext(Dispatchers.IO) {
        val source = currentFile(photoFileName) ?: return@withContext null
        if (!source.isFile) return@withContext null
        ensureDirectories()

        val bitmap = BitmapFactory.decodeFile(source.absolutePath) ?: return@withContext null
        val export = File(exportDirectory, "share-${UUID.randomUUID()}.jpg")
        try {
            FileOutputStream(export).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                    "导出照片失败"
                }
            }
            // Re-encoding through Bitmap intentionally drops all source EXIF, including GPS.
            ExifInterface(export).apply {
                setAttribute(ExifInterface.TAG_GPS_LATITUDE, null)
                setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null)
                saveAttributes()
            }
            exportUriProvider(export)
        } catch (error: Throwable) {
            export.delete()
            throw error
        } finally {
            bitmap.recycle()
        }
    }

    override suspend fun clearExports() = withContext(Dispatchers.IO) {
        exportDirectory.listFiles()?.forEach { it.delete() }
        Unit
    }
}
