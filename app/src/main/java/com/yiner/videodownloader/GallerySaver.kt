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
