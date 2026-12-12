package com.yiner.videodownloader

import com.yiner.videodownloader.parser.AwemeIds
import com.yiner.videodownloader.parser.DouyinRequest
import com.yiner.videodownloader.parser.ParseException
import com.yiner.videodownloader.parser.RouterJson
import com.yiner.videodownloader.parser.VideoQuality
import com.yiner.videodownloader.parser.XMediaErrors
import kotlin.coroutines.cancellation.CancellationException
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private sealed class ProbeResult
private class ProbeHit(val video: SelectedVideo) : ProbeResult()
private class ProbeHttp(val code: Int) : ProbeResult()
private object ProbeNotVideo : ProbeResult()

/** Tracks the in-flight OkHttp call so 「取消」 can abort it and drop a half-written file. */
internal class HttpCalls {
    private val lock = Any()
    private val active = mutableSetOf<Call>()

    fun <T> execute(
        permit: () -> Boolean,
        client: OkHttpClient,
        request: Request,
        block: (Response) -> T,
    ): T {
        if (!permit()) throw CancellationException("已取消")
        val call = client.newCall(request)
        synchronized(lock) {
            if (!permit()) {
                call.cancel()
                throw CancellationException("已取消")
            }
            active += call
        }
        try {
            return call.execute().use { response ->
                if (!permit()) throw CancellationException("已取消")
                block(response)
            }
        } catch (error: IOException) {
            if (call.isCanceled() || !permit()) throw CancellationException("已取消", error)
            throw error
        } finally {
            synchronized(lock) { active -= call }
        }
    }

    fun cancel() {
        synchronized(lock) {
            active.forEach { it.cancel() }
        }
    }
}

internal class LinkResolver(
    private val client: OkHttpClient,
    private val http: HttpCalls,
) {
    // 短链只需要 302 的 Location，不必真的把跳转后的分享页再请求一遍（SSR 那一步会请求它）。
    private val noFollow = client.newBuilder().followRedirects(false).followSslRedirects(false).build()

    fun resolve(url: String, permit: () -> Boolean = { true }): String {
        if (AwemeIds.fromUrl(url) != null) return url
        var current = url
        repeat(MAX_HOPS) {
            val request = Request.Builder()
                .url(current)
                .header("User-Agent", DouyinRequest.USER_AGENT)
                .build()
            val next = http.execute(permit, noFollow, request) { response ->
                if (response.isRedirect) {
                    response.header("Location")?.let { response.request.url.resolve(it)?.toString() }
                } else if (!response.isSuccessful && AwemeIds.fromUrl(current) == null) {
                    throw ParseException("短链接打不开（HTTP ${response.code}）。请换一条分享链接。")
                } else {
                    null
                }
            } ?: return current
            if (AwemeIds.fromUrl(next) != null) return next
            current = next
        }
        return current
    }

    private companion object {
        const val MAX_HOPS = 6
    }
}

internal class HttpSharePage(
    private val client: OkHttpClient,
    private val http: HttpCalls,
) {
    /** 读服务端渲染的分享页 [pageUrl]（视频或图文页），返回其中的 _ROUTER_DATA。 */
    fun fetch(pageUrl: String, permit: () -> Boolean = { true }): String? {
        val request = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", DouyinRequest.USER_AGENT)
            .header("Referer", DouyinRequest.REFERER)
            .build()
        return http.execute(permit, client, request) { response ->
            if (!response.isSuccessful) return@execute null
            val html = response.body?.string().orEmpty()
            RouterJson.fromHtml(html)
        }
    }
}

internal data class SelectedVideo(
    val url: String,
    val totalBytes: Long,
    /** 探测成功时用的 Referer。空字符串表示不要带 Referer，video.twimg.com 对错误的来源会直接 403。 */
    val referer: String? = DouyinRequest.REFERER,
)

/** 往相册 / 文件里写失败（存储满、MediaStore 出错），和网络断开分开，不会被当成断网去续传。 */
internal class StorageWriteException(cause: IOException) : IOException(cause.message, cause)

internal class VideoDownloader(
    private val client: OkHttpClient,
    private val http: HttpCalls,
) {
    fun select(
        urls: List<String>,
        userAgent: String = DouyinRequest.USER_AGENT,
        referer: String? = DouyinRequest.REFERER,
        alternateReferers: List<String?> = emptyList(),
        emptyMessage: String = "无水印地址无法下载。抖音 CDN 拒绝了请求，或播放接口已变更。",
        statusAware: Boolean = false,
        minBytes: Long = 16 * 1024,
        permit: () -> Boolean = { true },
        quality: VideoQuality = VideoQuality.Default,
    ): SelectedVideo {
        val referers = (listOf(referer) + alternateReferers).distinct()
        val httpCodes = java.util.Collections.synchronizedList(mutableListOf<Int>())
        val networkFlag = AtomicBoolean(false)
        val notVideoFlag = AtomicBoolean(false)

        fun probeCandidate(url: String): SelectedVideo? {
            for (candidate in referers) {
                try {
                    when (val outcome = probe(url, userAgent, candidate, minBytes, permit)) {
                        is ProbeHit -> return outcome.video
                        is ProbeHttp -> httpCodes += outcome.code
                        ProbeNotVideo -> notVideoFlag.set(true)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    networkFlag.set(true)
                }
            }
            return null
        }

        // 各清晰度的探测互不依赖，同时发出去；原先逐个串行，每个都要多等一次 302 跳转 + CDN 往返。
        val probes = if (urls.size <= 1) {
            urls.mapNotNull(::probeCandidate)
        } else {
            val pool = Executors.newFixedThreadPool(urls.size)
            try {
                urls.map { url -> pool.submit(Callable { probeCandidate(url) }) }.mapNotNull { future ->
                    try {
                        future.get()
                    } catch (error: ExecutionException) {
                        throw error.cause ?: error
                    }
                }
            } finally {
                pool.shutdownNow()
            }
        }
        return quality.choose(probes, { it.url }, { it.totalBytes }) ?: throw ParseException(
            if (statusAware) XMediaErrors.message(httpCodes.toList(), networkFlag.get(), notVideoFlag.get()) else emptyMessage,
            definitive = false,
        )
    }

    /**
     * 把视频流写进 [output]。中途网络断了（连接被重置、流被取消、对端提前收尾、读超时），
     * 就用 `Range: bytes=已写字节-` 接着下，输出流不动，进度也不会往回跳；不用整个重来。
     * 写输出流本身失败（存储满、相册写入出错）不是网络问题，不续传，抛 [StorageWriteException]。
     * 没收到过任何字节就失败（连不上、域名解析失败等）照旧直接抛，让上层给出准确的提示。
     */
    fun write(
        url: String,
        output: OutputStream,
        totalHint: Long,
        onProgress: (Long, Long) -> Unit,
        userAgent: String = DouyinRequest.USER_AGENT,
        referer: String? = DouyinRequest.REFERER,
        minBytes: Long = 16 * 1024,
        permit: () -> Boolean = { true },
        retryable: Boolean = false,
        pause: (Long) -> Unit = { Thread.sleep(it) },
    ) {
        var written = 0L
        var expected = 0L
        var checked = false
        var noProgressFailures = 0
        var resumes = 0
        val buffer = ByteArray(256 * 1024)
        while (true) {
            val before = written
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .apply { if (written > 0) header("Range", "bytes=$written-") }
                .build()
            try {
                val finished = http.execute(permit, client, request) { response ->
                    val resuming = before > 0
                    var toSkip = 0L
                    when {
                        response.code == 206 -> {
                            val range = parseContentRange(response.header("Content-Range"))
                            if (resuming && (range == null || range.first != before)) {
                                throw IOException("续传位置和服务器不一致。")
                            }
                            val size = range?.second ?: 0L
                            if (size > 0) {
                                if (expected > 0 && size != expected) {
                                    throw ParseException("视频在下载中途变了，请重新下载。", definitive = false)
                                }
                                expected = size
                            }
                        }
                        response.code == 200 -> {
                            val length = response.body?.contentLength() ?: -1L
                            if (length > 0) {
                                if (expected > 0 && length != expected) {
                                    throw ParseException("视频在下载中途变了，请重新下载。", definitive = false)
                                }
                                expected = length
                            }
                            // 服务器没理会 Range，从头发了一遍：丢掉已经写过的前面一段。
                            toSkip = before
                        }
                        response.code == 416 && resuming && expected > 0 && before >= expected -> return@execute true
                        else -> {
                            val message = if (resuming) {
                                "下载中断后无法续传（HTTP ${response.code}）。"
                            } else if (retryable) {
                                XMediaErrors.message(listOf(response.code), network = false, notVideo = false)
                            } else {
                                "下载被拒绝（HTTP ${response.code}）。"
                            }
                            throw ParseException(message, definitive = !retryable && !resuming)
                        }
                    }
                    val body = response.body ?: throw ParseException("下载内容为空。")
                    val total = expected.takeIf { it > 0 } ?: totalHint
                    body.byteStream().use { input ->
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            var offset = 0
                            if (toSkip > 0) {
                                val drop = minOf(toSkip, count.toLong()).toInt()
                                toSkip -= drop
                                offset = drop
                                if (offset == count) continue
                            }
                            if (!checked) {
                                if (!isFtyp(buffer, count)) {
                                    throw ParseException("下载到的不是视频文件。播放接口可能已经变更。")
                                }
                                checked = true
                            }
                            try {
                                output.write(buffer, offset, count - offset)
                            } catch (error: IOException) {
                                throw StorageWriteException(error)
                            }
                            written += count - offset
                            onProgress(written, total)
                        }
                    }
                    if (toSkip > 0) throw EOFException("续传时服务器给的内容比已下的还短。")
                    // 流正常收尾但字节数不够：当成断线接着下，不能把半截文件当成功。
                    if (expected > 0 && written < expected) {
                        throw EOFException("下载提前结束（$written / $expected）。")
                    }
                    true
                }
                if (finished) {
                    if (written < minBytes) throw ParseException("下载到的文件太小，可能不是完整视频。")
                    return
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: StorageWriteException) {
                throw error
            } catch (error: IOException) {
                if (written == 0L) throw error
                if (written > before) noProgressFailures = 0 else noProgressFailures++
                resumes++
                if (noProgressFailures > MAX_STALLED_RESUMES || resumes > MAX_RESUMES) throw error
                pause(minOf(RESUME_BACKOFF_MS * (noProgressFailures + 1), 4_000L))
                if (!permit()) throw CancellationException("已取消")
            }
        }
    }

    private fun parseContentRange(header: String?): Pair<Long, Long>? {
        val match = Regex("""bytes\s+(\d+)-\d+/(\d+)""").find(header.orEmpty()) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val size = match.groupValues[2].toLongOrNull() ?: return null
        return start to size
    }

    private fun probe(
        url: String,
        userAgent: String,
        referer: String?,
        minBytes: Long,
        permit: () -> Boolean,
    ): ProbeResult {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
            .header("Range", "bytes=0-31")
            .build()
        return http.execute(permit, client, request) { response ->
            if (response.code != 200 && response.code != 206) return@execute ProbeHttp(response.code)
            val bytes = response.body?.bytes() ?: return@execute ProbeNotVideo
            if (!isFtyp(bytes, bytes.size)) return@execute ProbeNotVideo
            val total = totalBytes(response) ?: minBytes
            if (total < minBytes) return@execute ProbeNotVideo
            ProbeHit(SelectedVideo(url, total, referer))
        }
    }

    private fun totalBytes(response: Response): Long? {
        val range = response.header("Content-Range")
        val fromRange = range?.substringAfterLast('/')?.toLongOrNull()
        if (fromRange != null && fromRange > 0) return fromRange
        if (response.code == 200) {
            val length = response.header("Content-Length")?.toLongOrNull()
            if (length != null && length > 0) return length
        }
        return null
    }

    private companion object {
        /** 连续几次一个字节都没有多收到，就不再续传。 */
        const val MAX_STALLED_RESUMES = 3
        /** 一次下载里最多续传几次，防止一条极不稳的网络无限循环。 */
        const val MAX_RESUMES = 40
        const val RESUME_BACKOFF_MS = 600L
    }
}

internal fun isFtyp(bytes: ByteArray, length: Int): Boolean {
    val head = bytes.copyOfRange(0, minOf(length, bytes.size, 32))
    return "ftyp" in head.toString(Charsets.ISO_8859_1)
}

/** 图片的真实格式，由文件头决定，不信任地址后缀和 Content-Type。 */
internal enum class ImageFormat(val mimeType: String, val extension: String) {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp"),
    GIF("image/gif", "gif"),
    HEIC("image/heic", "heic"),
    HEIF("image/heif", "heif"),
    AVIF("image/avif", "avif"),
}

/** 看前 16 个字节认出图片格式。HTML、JSON 错误页和其他内容返回 null。 */
internal fun detectImageFormat(bytes: ByteArray, length: Int = bytes.size): ImageFormat? {
    val size = minOf(length, bytes.size)
    fun byte(index: Int): Int = if (index < size) bytes[index].toInt() and 0xFF else -1
    fun ascii(from: Int, text: String): Boolean =
        from + text.length <= size && text.indices.all { byte(from + it) == text[it].code }
    return when {
        byte(0) == 0xFF && byte(1) == 0xD8 && byte(2) == 0xFF -> ImageFormat.JPEG
        byte(0) == 0x89 && ascii(1, "PNG") -> ImageFormat.PNG
        ascii(0, "RIFF") && ascii(8, "WEBP") -> ImageFormat.WEBP
        ascii(0, "GIF87a") || ascii(0, "GIF89a") -> ImageFormat.GIF
        ascii(4, "ftyp") -> when {
            listOf("heic", "heix", "hevc", "hevx").any { ascii(8, it) } -> ImageFormat.HEIC
            listOf("mif1", "msf1", "heim", "heis").any { ascii(8, it) } -> ImageFormat.HEIF
            listOf("avif", "avis").any { ascii(8, it) } -> ImageFormat.AVIF
            else -> null
        }
        else -> null
    }
}

internal class FetchedImage(val bytes: ByteArray, val format: ImageFormat, val url: String)

/**
 * 下载抖音图文的一张图：按顺序试每个候选地址，先带 Referer，被 403 拒绝时再不带 Referer 试一次。
 * 只接受文件头是图片、且不小于 [minBytes] 的响应，错误页不会被当成图片存进相册。
 */
internal class ImageDownloader(
    private val client: OkHttpClient,
    private val http: HttpCalls,
) {
    fun fetch(
        urls: List<String>,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        userAgent: String = DouyinRequest.USER_AGENT,
        referer: String? = DouyinRequest.REFERER,
        minBytes: Int = 1024,
        permit: () -> Boolean = { true },
    ): FetchedImage {
        var lastProblem = "图片地址都打不开。"
        for (url in urls) {
            for (candidate in listOf(referer, null).distinct()) {
                if (!permit()) throw CancellationException("已取消")
                val outcome = try {
                    attempt(url, userAgent, candidate, minBytes, onProgress, permit)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: IOException) {
                    lastProblem = "网络中断，图片没有下完。"
                    break
                }
                when (outcome) {
                    is Attempt.Done -> return outcome.image
                    is Attempt.Http -> {
                        lastProblem = "图片服务器拒绝了下载（HTTP ${outcome.code}）。"
                        if (outcome.code != 403) break
                    }
                    is Attempt.Bad -> {
                        lastProblem = outcome.reason
                        break
                    }
                }
            }
        }
        throw ParseException(lastProblem)
    }

    private sealed class Attempt {
        class Done(val image: FetchedImage) : Attempt()
        class Http(val code: Int) : Attempt()
        class Bad(val reason: String) : Attempt()
    }

    private fun attempt(
        url: String,
        userAgent: String,
        referer: String?,
        minBytes: Int,
        onProgress: (Long, Long) -> Unit,
        permit: () -> Boolean,
    ): Attempt {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "image/jpeg,image/png,image/webp,image/*;q=0.8,*/*;q=0.5")
            .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
            .build()
        return http.execute(permit, client, request) { response ->
            if (response.code != 200) return@execute Attempt.Http(response.code)
            val body = response.body ?: return@execute Attempt.Bad("图片内容为空。")
            val total = body.contentLength()
            if (total > MAX_IMAGE_BYTES) return@execute Attempt.Bad("图片太大，已跳过。")
            val output = ByteArrayOutputStream(if (total in 1..MAX_IMAGE_BYTES) total.toInt() else 256 * 1024)
            var format: ImageFormat? = null
            body.byteStream().use { input ->
                val buffer = ByteArray(32 * 1024)
                var read = 0L
                while (true) {
                    if (!permit()) throw CancellationException("已取消")
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    read += count
                    if (read > MAX_IMAGE_BYTES) return@execute Attempt.Bad("图片太大，已跳过。")
                    if (format == null && read >= HEADER_BYTES) {
                        val head = output.toByteArray()
                        format = detectImageFormat(head, head.size)
                            ?: return@execute Attempt.Bad("下载到的不是图片，可能是错误页。")
                    }
                    onProgress(read, total)
                }
            }
            val bytes = output.toByteArray()
            val detected = format ?: detectImageFormat(bytes, bytes.size)
                ?: return@execute Attempt.Bad("下载到的不是图片，可能是错误页。")
            if (bytes.size < minBytes) return@execute Attempt.Bad("下载到的图片不完整。")
            Attempt.Done(FetchedImage(bytes, detected, url))
        }
    }

    private companion object {
        const val HEADER_BYTES = 16
        const val MAX_IMAGE_BYTES = 64L * 1024 * 1024
    }
}
