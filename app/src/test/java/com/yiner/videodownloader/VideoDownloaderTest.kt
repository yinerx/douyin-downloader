package com.yiner.videodownloader

import com.yiner.videodownloader.parser.ParseException
import com.yiner.videodownloader.parser.VideoQuality
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDownloaderTest {
    @Test
    fun dropsTheRefererAfterTheServerRejectsIt() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(403).setBody("Unauthorized. "))
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .addHeader("Content-Range", "bytes 0-31/20000")
                .setBody(ftyp(32)),
        )
        server.start()
        try {
            val selected = downloader().select(
                urls = listOf(server.url("/video.mp4").toString()),
                referer = "https://www.douyin.com/",
                alternateReferers = listOf(null),
                statusAware = true,
                minBytes = 1024,
            )
            assertNull(selected.referer)
            assertEquals(20_000L, selected.totalBytes)
            val rejected = server.takeRequest()
            assertEquals("https://www.douyin.com/", rejected.getHeader("Referer"))
            val accepted = server.takeRequest()
            assertNull(accepted.getHeader("Referer"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun selectHonoursTheChosenQualityAndFallsBackWhenMissing() {
        val server = MockWebServer()
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val size = when {
                    "ratio=1080p" in path -> 26_000
                    "ratio=720p" in path -> return MockResponse().setResponseCode(404)
                    else -> 9_000
                }
                return MockResponse().setResponseCode(206).addHeader("Content-Range", "bytes 0-31/$size").setBody(ftyp(32))
            }
        }
        server.start()
        try {
            fun urls() = listOf("1080p", "720p", "default").map { server.url("/play/?ratio=$it").toString() }
            assertEquals(26_000L, downloader().select(urls(), minBytes = 1024, quality = VideoQuality.P1080).totalBytes)
            // 720p is missing: the nearest labelled tier (1080p) wins over the raw upload.
            assertEquals(26_000L, downloader().select(urls(), minBytes = 1024, quality = VideoQuality.P720).totalBytes)
            assertEquals(9_000L, downloader().select(urls(), minBytes = 1024, quality = VideoQuality.SMALLEST).totalBytes)
        } finally {
            server.shutdown()
        }
    }

    /** 2026-12-12 实测：ratio=default 是原始上传文件，比 1080p 大十几倍，不能被当成「最大的 1080p」或「最小档」。 */
    @Test
    fun theHugeRawUploadNeverHijacksTheChosenTier() {
        val sizes = mapOf("1080p" to 1_920_518, "720p" to 1_414_015, "default" to 34_093_606)
        val server = MockWebServer()
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val size = sizes.entries.first { "ratio=${it.key}" in path }.value
                return MockResponse().setResponseCode(206).addHeader("Content-Range", "bytes 0-31/$size").setBody(ftyp(32))
            }
        }
        server.start()
        try {
            fun urls() = listOf("1080p", "720p", "default").map { server.url("/play/?ratio=$it").toString() }
            assertEquals(1_920_518L, downloader().select(urls(), minBytes = 1024, quality = VideoQuality.P1080).totalBytes)
            assertEquals(1_414_015L, downloader().select(urls(), minBytes = 1024, quality = VideoQuality.P720).totalBytes)
            assertEquals(1_414_015L, downloader().select(urls(), minBytes = 1024, quality = VideoQuality.SMALLEST).totalBytes)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun theRawUploadIsTheLastResortWhenBothLabelledTiersFail() {
        val server = MockWebServer()
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse =
                if ("ratio=default" in request.path.orEmpty()) {
                    MockResponse().setResponseCode(206).addHeader("Content-Range", "bytes 0-31/34093606").setBody(ftyp(32))
                } else {
                    MockResponse().setResponseCode(404)
                }
        }
        server.start()
        try {
            val urls = listOf("1080p", "720p", "default").map { server.url("/play/?ratio=$it").toString() }
            assertEquals(34_093_606L, downloader().select(urls, minBytes = 1024, quality = VideoQuality.P1080).totalBytes)
            assertEquals(34_093_606L, downloader().select(urls, minBytes = 1024, quality = VideoQuality.P720).totalBytes)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun saysTheVideoServerRefusedInsteadOfADeadLink() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(403).setBody("Unauthorized. "))
        server.start()
        try {
            val error = runCatching {
                downloader().select(
                    urls = listOf(server.url("/video.mp4").toString()),
                    referer = "https://x.com/",
                    statusAware = true,
                    minBytes = 1024,
                )
            }.exceptionOrNull()
            assertTrue(error is ParseException)
            val parse = error as ParseException
            assertTrue(parse.message!!.contains("拒绝了下载"))
            assertTrue(!parse.message!!.contains("链接已失效"))
            assertTrue(!parse.definitive)
        } finally {
            server.shutdown()
        }
    }

    // ── Images ──────────────────────────────────────────────────────────────

    @Test
    fun recognisesImageMagicNumbers() {
        assertEquals(ImageFormat.JPEG, detectImageFormat(bytes(0xFF, 0xD8, 0xFF, 0xE0)))
        assertEquals(ImageFormat.PNG, detectImageFormat(bytes(0x89) + "PNG\r\n".toByteArray()))
        assertEquals(ImageFormat.WEBP, detectImageFormat("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.ISO_8859_1)))
        assertEquals(ImageFormat.GIF, detectImageFormat("GIF89a".toByteArray()))
        assertEquals(ImageFormat.GIF, detectImageFormat("GIF87a".toByteArray()))
        assertEquals(ImageFormat.HEIC, detectImageFormat(ftypBox("heic")))
        assertEquals(ImageFormat.HEIF, detectImageFormat(ftypBox("mif1")))
        assertEquals(ImageFormat.AVIF, detectImageFormat(ftypBox("avif")))
    }

    @Test
    fun rejectsNonImages() {
        assertNull(detectImageFormat("<!DOCTYPE html><html>".toByteArray()))
        assertNull(detectImageFormat("""{"status_code":403}""".toByteArray()))
        assertNull(detectImageFormat(ftypBox("isom"))) // an MP4 is not a picture
        assertNull(detectImageFormat("RIFF\u0000\u0000\u0000\u0000WAVE".toByteArray(Charsets.ISO_8859_1)))
        assertNull(detectImageFormat(bytes(0xFF, 0xD8)))
        assertNull(detectImageFormat(ByteArray(0)))
        assertEquals("jpg", ImageFormat.JPEG.extension)
        assertEquals("image/webp", ImageFormat.WEBP.mimeType)
    }

    @Test
    fun imageDownloadRetriesWithoutRefererAfter403AndDetectsFormat() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(403).setBody("denied"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(okio.Buffer().write(png(4096))))
        server.start()
        try {
            var lastRead = 0L
            val image = imageDownloader().fetch(
                urls = listOf(server.url("/a.png").toString()),
                onProgress = { read, _ -> lastRead = read },
                referer = "https://m.douyin.com/",
            )
            assertEquals(ImageFormat.PNG, image.format)
            assertEquals(4096, image.bytes.size)
            assertEquals(4096L, lastRead)
            assertEquals("https://m.douyin.com/", server.takeRequest().getHeader("Referer"))
            assertNull(server.takeRequest().getHeader("Referer"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun imageDownloadSkipsErrorPagesAndTinyFilesThenUsesTheNextUrl() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("<html><body>blocked</body></html>".repeat(80)))
        server.enqueue(MockResponse().setResponseCode(200).setBody(okio.Buffer().write(bytes(0xFF, 0xD8, 0xFF, 0xE0) + ByteArray(200))))
        server.enqueue(MockResponse().setResponseCode(200).setBody(okio.Buffer().write(bytes(0xFF, 0xD8, 0xFF, 0xE0) + ByteArray(3000))))
        server.start()
        try {
            val image = imageDownloader().fetch(
                urls = listOf("/html", "/tiny", "/good.jpeg").map { server.url(it).toString() },
            )
            assertEquals(ImageFormat.JPEG, image.format)
            assertTrue(image.url.endsWith("/good.jpeg"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun imageDownloadExplainsWhenEveryCandidateFails() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"error":"not found"}""".repeat(100)))
        server.start()
        try {
            val error = runCatching { imageDownloader().fetch(listOf(server.url("/x").toString())) }.exceptionOrNull()
            assertTrue(error is ParseException)
            assertTrue(error!!.message!!.contains("不是图片"))
        } finally {
            server.shutdown()
        }
    }

    private fun imageDownloader() = ImageDownloader(
        OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        HttpCalls(),
    )

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun ftypBox(brand: String): ByteArray =
        bytes(0, 0, 0, 0x18) + "ftyp$brand".toByteArray(Charsets.ISO_8859_1) + ByteArray(8)

    private fun png(size: Int): ByteArray {
        val head = bytes(0x89) + "PNG\r\n".toByteArray() + bytes(0x1A, 0x0A)
        return head + ByteArray(size - head.size)
    }

    private fun downloader() = VideoDownloader(
        OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
        HttpCalls(),
    )

    private fun ftyp(size: Int): okio.Buffer {
        val bytes = ByteArray(size)
        val marker = "ftypisom".toByteArray(Charsets.ISO_8859_1)
        marker.copyInto(bytes, destinationOffset = 4)
        return okio.Buffer().write(bytes)
    }
}
