package com.yiner.videodownloader

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.yiner.videodownloader.parser.DouyinRequest
import com.yiner.videodownloader.parser.ParseException
import java.io.File
import java.io.OutputStream
import kotlin.coroutines.cancellation.CancellationException

internal class GallerySaver(
    private val context: Context,
    private val downloader: VideoDownloader,
) {
    fun save(
        name: String,
        source: SelectedVideo,
        album: String,
        onProgress: (Long, Long) -> Unit,
        userAgent: String = DouyinRequest.USER_AGENT,
        referer: String? = DouyinRequest.REFERER,
        minBytes: Long = 16 * 1024,
        permit: () -> Boolean = { true },
        retryable: Boolean = false,
    ): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        saveWithMediaStore(name, source, album, onProgress, userAgent, referer, minBytes, permit, retryable)
    } else {
        saveLegacy(name, source, album, onProgress, userAgent, referer, minBytes, permit, retryable)
    }

    private fun saveWithMediaStore(
        name: String,
        source: SelectedVideo,
        album: String,
        onProgress: (Long, Long) -> Unit,
        userAgent: String,
        referer: String?,
        minBytes: Long,
        permit: () -> Boolean,
        retryable: Boolean,
    ): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/$album")
            put(MediaStore.Video.Media.IS_PENDING, 1)
            val now = System.currentTimeMillis() / 1000
            put(MediaStore.Video.Media.DATE_ADDED, now)
            put(MediaStore.Video.Media.DATE_MODIFIED, now)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw ParseException("无法写入相册。")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                downloader.write(source.url, output, source.totalBytes, onProgress, userAgent, referer, minBytes, permit, retryable)
            } ?: throw ParseException("无法写入相册。")
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri.toString()
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun saveLegacy(
        name: String,
        source: SelectedVideo,
        album: String,
        onProgress: (Long, Long) -> Unit,
        userAgent: String,
        referer: String?,
        minBytes: Long,
        permit: () -> Boolean,
        retryable: Boolean,
    ): String {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), album)
        if (!dir.exists() && !dir.mkdirs()) {
            throw ParseException("无法创建 DCIM/$album 目录。")
        }
        val file = File(dir, name)
        try {
            file.outputStream().use { output ->
                downloader.write(source.url, output, source.totalBytes, onProgress, userAgent, referer, minBytes, permit, retryable)
            }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("video/mp4"), null)
            return Uri.fromFile(file).toString()
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }

    /**
     * 把一张已经校验过文件头的图片写进相册的 DCIM/[album]，返回它的 URI。
     * Android 10 起写进 MediaStore.Images（不是 Video 表），写完才去掉 IS_PENDING；
     * 失败或取消时删掉这条半成品记录。Android 8–9 直接写文件再通知媒体库扫描。
     */
    fun saveImage(
        name: String,
        mimeType: String,
        bytes: ByteArray,
        album: String,
        permit: () -> Boolean = { true },
    ): String {
        if (!permit()) throw CancellationException("已取消")
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveImageWithMediaStore(name, mimeType, bytes, album, permit)
        } else {
            saveImageLegacy(name, mimeType, bytes, album, permit)
        }
    }

    private fun saveImageWithMediaStore(
        name: String,
        mimeType: String,
        bytes: ByteArray,
        album: String,
        permit: () -> Boolean,
    ): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/$album")
            put(MediaStore.Images.Media.IS_PENDING, 1)
            val now = System.currentTimeMillis() / 1000
            put(MediaStore.Images.Media.DATE_ADDED, now)
            put(MediaStore.Images.Media.DATE_MODIFIED, now)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw ParseException("无法写入相册。")
        try {
            resolver.openOutputStream(uri)?.use { output -> writeChunks(bytes, output, permit) }
                ?: throw ParseException("无法写入相册。")
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri.toString()
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun saveImageLegacy(
        name: String,
        mimeType: String,
        bytes: ByteArray,
        album: String,
        permit: () -> Boolean,
    ): String {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), album)
        if (!dir.exists() && !dir.mkdirs()) {
            throw ParseException("无法创建 DCIM/$album 目录。")
        }
        val file = File(dir, name)
        try {
            file.outputStream().use { output -> writeChunks(bytes, output, permit) }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
            return Uri.fromFile(file).toString()
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }

    /**
     * 把宿主已经下到缓存里的文件写入 DCIM。kind 以 x 开头进 DCIM/X，其余进 DCIM/Douyin。
     * 视频进 MediaStore.Video，图片进 MediaStore.Images。
     */
    fun importFile(file: File, displayName: String, kind: String): String {
        val album = if (kind.startsWith("x")) "X" else "Douyin"
        val mime = mimeFor(file, kind)
        val name = displayName.ifBlank { file.name }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            importMediaStore(file, name, album, mime)
        } else {
            importLegacy(file, name, album, mime)
        }
    }

    private fun mimeFor(file: File, kind: String): String {
        val lower = file.name.lowercase()
        return when {
            kind.contains("image") && lower.endsWith(".png") -> "image/png"
            kind.contains("image") && lower.endsWith(".webp") -> "image/webp"
            kind.contains("image") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".gif") -> "image/gif"
            else -> "video/mp4"
        }
    }

    private fun importMediaStore(file: File, name: String, album: String, mime: String): String {
        val video = mime.startsWith("video/")
        val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val display = if (video) MediaStore.Video.Media.DISPLAY_NAME else MediaStore.Images.Media.DISPLAY_NAME
        val mimeColumn = if (video) MediaStore.Video.Media.MIME_TYPE else MediaStore.Images.Media.MIME_TYPE
        val relative = if (video) MediaStore.Video.Media.RELATIVE_PATH else MediaStore.Images.Media.RELATIVE_PATH
        val pending = if (video) MediaStore.Video.Media.IS_PENDING else MediaStore.Images.Media.IS_PENDING
        val added = if (video) MediaStore.Video.Media.DATE_ADDED else MediaStore.Images.Media.DATE_ADDED
        val modified = if (video) MediaStore.Video.Media.DATE_MODIFIED else MediaStore.Images.Media.DATE_MODIFIED
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(display, name)
            put(mimeColumn, mime)
            put(relative, "${Environment.DIRECTORY_DCIM}/$album")
            put(pending, 1)
            val now = System.currentTimeMillis() / 1000
            put(added, now)
            put(modified, now)
        }
        val uri = resolver.insert(collection, values) ?: throw ParseException("无法写入相册。")
        try {
            resolver.openOutputStream(uri)?.use { output -> file.inputStream().use { it.copyTo(output) } }
                ?: throw ParseException("无法写入相册。")
            resolver.update(uri, ContentValues().apply { put(pending, 0) }, null, null)
            return uri.toString()
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun importLegacy(file: File, name: String, album: String, mime: String): String {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), album)
        if (!dir.exists() && !dir.mkdirs()) throw ParseException("无法创建 DCIM/$album 目录。")
        val dest = File(dir, name)
        try {
            file.inputStream().use { input -> dest.outputStream().use { input.copyTo(it) } }
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mime), null)
            return Uri.fromFile(dest).toString()
        } catch (error: Exception) {
            dest.delete()
            throw error
        }
    }

    private fun writeChunks(bytes: ByteArray, output: OutputStream, permit: () -> Boolean) {
        var offset = 0
        while (offset < bytes.size) {
            if (!permit()) throw CancellationException("已取消")
            val count = minOf(256 * 1024, bytes.size - offset)
            output.write(bytes, offset, count)
            offset += count
        }
    }
}
