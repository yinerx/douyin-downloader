package com.yiner.videodownloader

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import androidx.core.content.FileProvider
import com.longbridge.nsh.NshHostReply
import com.longbridge.nsh.NshView
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * NSH 界面通过 host.call 使用的五个宿主能力。处理函数在界面线程被调用，下载和安装改到协程里做。
 * 进度用 nsh.send 送回 TS：download.progress / download.done / download.error，以及 update.progress。
 */
internal class NshHost(
    private val activity: Activity,
    private val nsh: NshView,
    private val scope: CoroutineScope,
    private val updater: AppUpdater,
) {
    private val client = OkHttpClient.Builder().followRedirects(true).followSslRedirects(true).build()
    private val jobs = ConcurrentHashMap<String, Job>()
    private val calls = ConcurrentHashMap<String, okhttp3.Call>()
    private val cancelled = ConcurrentHashMap<String, AtomicBoolean>()

    fun attach() {
        nsh.handle("download.start", ::startDownload)
        nsh.handle("download.cancel", ::cancelDownload)
        nsh.handle("gallery.save", ::saveGallery)
        nsh.handle("share", ::share)
        nsh.handle("update.installApk", ::installApk)
    }

    private fun startDownload(data: Any?, reply: NshHostReply) {
        val args = asMap(data)
        val url = args.string("url")
        val fileName = args.string("fileName") ?: "download.bin"
        if (url == null || !url.startsWith("https://")) {
            reply.reject("只下载 https 地址。")
            return
        }
        val id = UUID.randomUUID().toString()
        val dir = File(activity.cacheDir, "nsh").apply { mkdirs() }
        val file = File(dir, "$id-${sanitize(fileName)}")
        val stop = AtomicBoolean(false)
        cancelled[id] = stop
        val job = scope.launch(Dispatchers.IO) {
            try {
                stream(id, url, args.headers(), file, stop)
                if (stop.get()) {
                    file.delete()
                    nsh.send("download.error", mapOf("id" to id, "message" to "已取消"))
                } else {
                    nsh.send("download.done", mapOf("id" to id, "path" to file.absolutePath, "bytes" to file.length()))
                }
            } catch (error: Exception) {
                file.delete()
                val message = if (stop.get()) "已取消" else (error.message ?: "下载失败。")
                nsh.send("download.error", mapOf("id" to id, "message" to message))
            } finally {
                jobs.remove(id)
                calls.remove(id)
                cancelled.remove(id)
            }
        }
        jobs[id] = job
        reply.resolve(mapOf("id" to id))
    }

    private fun stream(id: String, url: String, headers: Map<String, String>, file: File, stop: AtomicBoolean) {
        val builder = Request.Builder().url(url)
        headers.forEach { (name, value) ->
            if (name.isNotBlank() && !name.contains("\n") && !value.contains("\n")) builder.header(name, value)
        }
        val call = client.newCall(builder.build())
        calls[id] = call
        call.execute().use { response ->
            if (stop.get()) return
            if (!response.isSuccessful) {
                throw IllegalStateException("下载失败（HTTP ${response.code}）。")
            }
            val body = response.body ?: throw IllegalStateException("下载内容是空的。")
            val total = body.contentLength()
            body.byteStream().use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var received = 0L
                    while (!stop.get()) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        nsh.send(
                            "download.progress",
                            mapOf("id" to id, "received" to received, "total" to total),
                        )
                    }
                }
            }
        }
    }

    private fun cancelDownload(data: Any?, reply: NshHostReply) {
        val id = asMap(data).string("id")
        if (id == null) {
            reply.reject("缺少下载编号。")
            return
        }
        cancelled[id]?.set(true)
        calls.remove(id)?.cancel()
        jobs.remove(id)?.cancel()
        reply.resolve(mapOf("id" to id, "cancelled" to true))
    }

    private fun saveGallery(data: Any?, reply: NshHostReply) {
        val args = asMap(data)
        val path = args.string("path")
        val kind = args.string("kind") ?: "video"
        if (path == null) {
            reply.reject("缺少文件路径。")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                val file = ownFile(path)
                val uri = GallerySaver(activity, unusedDownloader()).importFile(file, file.name, kind)
                reply.resolve(mapOf("uri" to uri, "kind" to kind))
            } catch (error: Exception) {
                reply.reject(error.message ?: "无法写入相册。")
            }
        }
    }

    private fun share(data: Any?, reply: NshHostReply) {
        val args = asMap(data)
        val mime = args.string("mime") ?: "application/octet-stream"
        val path = args.string("path")
        val url = args.string("url")
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                if (path != null) {
                    val file = ownFile(path)
                    val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri("media", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else if (url != null) {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, url)
                } else {
                    reply.reject("缺少要分享的文件或链接。")
                    return
                }
            }
            activity.startActivity(Intent.createChooser(intent, "分享"))
            reply.resolve(mapOf("ok" to true))
        } catch (error: Exception) {
            reply.reject(error.message ?: "无法分享。")
        }
    }

    private fun installApk(data: Any?, reply: NshHostReply) {
        val url = asMap(data).string("url")
        if (url == null || !url.startsWith("https://")) {
            reply.reject("只安装 https 上的更新包。")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                val file = updater.download(url) { fraction ->
                    nsh.send("update.progress", mapOf("fraction" to fraction))
                }
                withContext(Dispatchers.Main) {
                    if (!UpdateInstaller.canInstall(activity)) {
                        UpdateInstaller.openInstallPermission(activity)
                        reply.reject("需要允许安装未知来源应用。")
                    } else {
                        UpdateInstaller.install(activity, file)
                        reply.resolve(mapOf("path" to file.absolutePath))
                    }
                }
            } catch (error: Exception) {
                reply.reject(error.message ?: "安装失败。")
            }
        }
    }

    private fun ownFile(path: String): File {
        val file = File(path).canonicalFile
        val roots = listOfNotNull(activity.cacheDir, activity.filesDir, activity.getExternalFilesDir(null))
            .map { it.canonicalFile }
        val allowed = roots.any { root -> file.path == root.path || file.path.startsWith(root.path + File.separator) }
        if (!allowed || !file.isFile) throw IllegalArgumentException("只能读取应用自己的缓存文件。")
        return file
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "download.bin" }

    /** importFile 不走网络，下载器不会被调用。 */
    private fun unusedDownloader(): VideoDownloader = VideoDownloader(client, HttpCalls())
}

private fun asMap(data: Any?): Map<*, *> = data as? Map<*, *> ?: emptyMap<String, Any?>()

private fun Map<*, *>.string(key: String): String? = this[key] as? String

@Suppress("UNCHECKED_CAST")
private fun Map<*, *>.headers(): Map<String, String> {
    val raw = this["headers"] as? Map<*, *> ?: return emptyMap()
    val headers = LinkedHashMap<String, String>()
    raw.forEach { (key, value) ->
        if (key is String && value is String) headers[key] = value
    }
    return headers
}
