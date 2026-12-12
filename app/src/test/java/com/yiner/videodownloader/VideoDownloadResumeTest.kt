package com.yiner.videodownloader

import com.yiner.videodownloader.parser.ParseException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 视频下载中途断线（「网络中断，请重试」）时，用 Range 接着下，不整个重来。 */
class VideoDownloadResumeTest {
    private val size = 900_000
    private val content = ByteArray(size) { (it * 31 + 7).toByte() }.also {
        "ftypisom".toByteArray(Charsets.ISO_8859_1).copyInto(it, destinationOffset = 4)
    }

    /** 前 [dropFirst] 个请求在响应体中途断开；[ignoreRange] 为真时无视 Range 一律整个返回 200。 */
    private inner class Cdn(
        private val dropFirst: Int = 0,
        private val ignoreRange: Boolean = false,
        private val onResume: (RecordedRequest, Int) -> MockResponse? = { _, _ -> null },
    ) : Dispatcher() {
        val requests = mutableListOf<RecordedRequest>()

        @Synchronized
        override fun dispatch(request: RecordedRequest): MockResponse {
            requests += request
            val index = requests.size - 1
            val range = request.getHeader("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toIntOrNull()
            if (range != null && !ignoreRange) onResume(request, index)?.let { return it }
            val start = if (ignoreRange) 0 else range ?: 0
            val body = okio.Buffer().write(content, start, size - start)
            val response = if (start > 0) {
                MockResponse().setResponseCode(206)
                    .addHeader("Content-Range", "bytes $start-${size - 1}/$size")
            } else {
                MockResponse().setResponseCode(200)
            }
            response.addHeader("Accept-Ranges", "bytes").setBody(body)
            if (index < dropFirst) response.setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
            return response
        }
    }

    private class Result(val saved: ByteArray, val progress: List<Pair<Long, Long>>, val pauses: List<Long>)

    private fun run(server: MockWebServer, output: OutputStream = ByteArrayOutputStream(), permit: () -> Boolean = { true }): Result {
        val progress = mutableListOf<Pair<Long, Long>>()
        val pauses = mutableListOf<Long>()
        VideoDownloader(client(), HttpCalls()).write(
            url = server.url("/play/?ratio=720p").toString(),
            output = output,
            totalHint = size.toLong(),
            onProgress = { read, total -> progress += read to total },
            minBytes = 1024,
            permit = permit,
            pause = { pauses += it },
        )
        return Result((output as? ByteArrayOutputStream)?.toByteArray() ?: ByteArray(0), progress, pauses)
    }

    private fun client() = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private fun serve(cdn: Cdn): MockWebServer = MockWebServer().also {
        it.dispatcher = cdn
        it.start()
    }

    @Test
    fun resumesWithRangeAfterAMidStreamDropAndSavesTheWholeFile() {
        val cdn = Cdn(dropFirst = 1)
        val server = serve(cdn)
        try {
            val result = run(server)
            assertArrayEquals(content, result.saved)
            assertEquals(2, cdn.requests.size)
            assertEquals(null, cdn.requests[0].getHeader("Range"))
            val resumedFrom = cdn.requests[1].getHeader("Range")!!.removePrefix("bytes=").removeSuffix("-").toLong()
            assertTrue("resumed from $resumedFrom", resumedFrom in 1 until size)
            // 进度只增不减，最后正好是 100%。
            val reads = result.progress.map { it.first }
            assertEquals(reads.sorted(), reads)
            assertEquals(size.toLong(), reads.last())
            assertTrue(result.progress.all { it.second == size.toLong() })
            assertEquals(1, result.pauses.size)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun survivesSeveralDropsInARow() {
        val cdn = Cdn(dropFirst = 3)
        val server = serve(cdn)
        try {
            val result = run(server)
            assertArrayEquals(content, result.saved)
            assertEquals(4, cdn.requests.size)
            val starts = cdn.requests.drop(1).map { it.getHeader("Range")!!.removePrefix("bytes=").removeSuffix("-").toLong() }
            assertEquals(starts.sorted(), starts)
            assertEquals(starts.distinct(), starts)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun skipsTheAlreadyWrittenPartWhenTheServerIgnoresRange() {
        val cdn = Cdn(dropFirst = 1, ignoreRange = true)
        val server = serve(cdn)
        try {
            val result = run(server)
            assertArrayEquals(content, result.saved)
            assertEquals(2, cdn.requests.size)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun givesUpWithTheNetworkErrorWhenResumingNeverGetsAnyFurther() {
        val cdn = Cdn(
            dropFirst = 1,
            onResume = { request, _ ->
                val from = request.getHeader("Range")!!.removePrefix("bytes=").removeSuffix("-")
                MockResponse().setResponseCode(206)
                    .addHeader("Content-Range", "bytes $from-${size - 1}/$size")
                    .setBody(okio.Buffer().write(content, from.toInt(), size - from.toInt()))
                    .setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            },
        )
        val server = serve(cdn)
        try {
            val error = runCatching { run(server) }.exceptionOrNull()
            assertTrue("was $error", error is IOException)
            assertFalse(error is StorageWriteException)
            assertEquals("网络中断，请重试。", userMessage(error!!))
            // 第一次下了一半，之后连续 4 次一个字节都没多收到就放弃：1 + 4 个请求，而不是无限重试。
            assertEquals(5, cdn.requests.size)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun aDropBeforeAnyByteArrivesStillFailsFastWithoutRetrying() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        server.start()
        try {
            val error = runCatching { run(server) }.exceptionOrNull()
            assertTrue(error is IOException)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun explainsWhenResumingIsRefused() {
        val cdn = Cdn(dropFirst = 1, onResume = { _, _ -> MockResponse().setResponseCode(403) })
        val server = serve(cdn)
        try {
            val error = runCatching { run(server) }.exceptionOrNull()
            assertTrue("was $error", error is ParseException)
            assertTrue(error!!.message!!.contains("无法续传"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun refusesToStitchTogetherTwoDifferentFiles() {
        val cdn = Cdn(
            dropFirst = 1,
            onResume = { request, _ ->
                val from = request.getHeader("Range")!!.removePrefix("bytes=").removeSuffix("-")
                MockResponse().setResponseCode(206)
                    .addHeader("Content-Range", "bytes $from-${size + 99}/${size + 100}")
                    .setBody(okio.Buffer().write(ByteArray(size + 100 - from.toInt())))
            },
        )
        val server = serve(cdn)
        try {
            val error = runCatching { run(server) }.exceptionOrNull()
            assertTrue("was $error", error is ParseException)
            assertTrue(error!!.message!!.contains("变了"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun aResumeThatStartsAtTheWrongOffsetIsNotAppended() {
        val cdn = Cdn(
            dropFirst = 1,
            onResume = { _, _ ->
                MockResponse().setResponseCode(206)
                    .addHeader("Content-Range", "bytes 0-${size - 1}/$size")
                    .setBody(okio.Buffer().write(content))
            },
        )
        val server = serve(cdn)
        try {
            val output = ByteArrayOutputStream()
            val error = runCatching { run(server, output) }.exceptionOrNull()
            assertTrue("was $error", error is IOException)
            // 错位的那一段没被写进去：输出里只有第一次断线前收到的内容，且是原文件的前缀。
            val written = output.toByteArray()
            assertTrue(written.size < size)
            assertArrayEquals(content.copyOf(written.size), written)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun aFullDownloadWithoutAnyDropMakesASingleRequest() {
        val cdn = Cdn()
        val server = serve(cdn)
        try {
            val result = run(server)
            assertArrayEquals(content, result.saved)
            assertEquals(1, cdn.requests.size)
            assertTrue(result.pauses.isEmpty())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun aSlowButSteadyDownloadIsNotCutOffByATotalTimeLimit() {
        // 整个下载比 readTimeout 长很多，但数据一直在来：不能被超时打断，也不用续传。
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setBody(okio.Buffer().write(content, 0, 300_000)).throttleBody(100_000, 300, TimeUnit.MILLISECONDS),
        )
        server.start()
        try {
            val output = ByteArrayOutputStream()
            val quick = OkHttpClient.Builder().readTimeout(500, TimeUnit.MILLISECONDS).build()
            val started = System.nanoTime()
            VideoDownloader(quick, HttpCalls()).write(
                url = server.url("/v.mp4").toString(),
                output = output,
                totalHint = 300_000,
                onProgress = { _, _ -> },
                minBytes = 1024,
                pause = { error("should not pause") },
            )
            assertEquals(300_000, output.size())
            assertEquals(1, server.requestCount)
            assertTrue(System.nanoTime() - started > 500_000_000L)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun aFullStorageIsReportedAsStorageNotAsNetworkAndNeverRetried() {
        val cdn = Cdn()
        val server = serve(cdn)
        try {
            val full = object : OutputStream() {
                override fun write(b: Int) = throw IOException("write failed: ENOSPC (No space left on device)")
                override fun write(b: ByteArray, off: Int, len: Int) = throw IOException("write failed: ENOSPC (No space left on device)")
            }
            val error = runCatching { run(server, full) }.exceptionOrNull()
            assertTrue("was $error", error is StorageWriteException)
            assertEquals(1, cdn.requests.size)
            assertEquals("手机存储空间不足，清理一些空间后再试。", userMessage(error!!))
            assertEquals("写入相册失败，请重试。", userMessage(StorageWriteException(IOException("EIO"))))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun cancellingWhileWaitingToResumeStopsTheDownload() {
        val cdn = Cdn(dropFirst = 5)
        val server = serve(cdn)
        try {
            var calls = 0
            val error = runCatching { run(server, permit = { ++calls < 12 }) }.exceptionOrNull()
            assertTrue("was $error", error is CancellationException)
        } finally {
            server.shutdown()
        }
    }
}
