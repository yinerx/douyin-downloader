package com.yiner.videodownloader.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoQualityTest {
    private val u1080 = "https://aweme.snssdk.com/aweme/v1/play/?video_id=abc12345&ratio=1080p&line=0"
    private val u720 = "https://aweme.snssdk.com/aweme/v1/play/?video_id=abc12345&ratio=720p&line=0"
    private val raw = "https://aweme.snssdk.com/aweme/v1/play/?video_id=abc12345&ratio=default&line=0&watermark=0"
    private val page = "https://example.com/play/?video_id=abc12345"

    private fun pick(quality: VideoQuality, vararg hits: Pair<String, Long>): String? =
        quality.choose(hits.toList(), { it.first }, { it.second })?.first

    /** 2026-12-12 实测的样子：default 是原始上传文件，比 1080p 大十几倍。 */
    private val realistic = arrayOf(u1080 to 1_920_518L, u720 to 1_414_015L, raw to 34_093_606L)

    @Test
    fun p1080PicksTheLabelledFileNotTheHugeRawUpload() {
        assertEquals(u1080, pick(VideoQuality.P1080, *realistic))
    }

    @Test
    fun p720PicksTheLabelledFileNotTheHugeRawUpload() {
        assertEquals(u720, pick(VideoQuality.P720, *realistic))
    }

    @Test
    fun smallestPicksTheSmallestRealFileIgnoringTheDefaultLabel() {
        assertEquals(u720, pick(VideoQuality.SMALLEST, *realistic))
        // 720p 反而比 1080p 大的视频也一样，看真实体积。
        assertEquals(u1080, pick(VideoQuality.SMALLEST, u1080 to 1_515_474L, u720 to 1_596_218L, raw to 6_243_014L))
        // default 偶尔真的更小，就用它。
        assertEquals(raw, pick(VideoQuality.SMALLEST, u1080 to 26L, u720 to 15L, raw to 9L))
    }

    @Test
    fun rawUploadIsOnlyTheLastResort() {
        assertEquals(raw, pick(VideoQuality.P1080, raw to 34_093_606L))
        assertEquals(raw, pick(VideoQuality.P720, raw to 34_093_606L))
        // 来路不明的地址排在原始文件前面。
        assertEquals(page, pick(VideoQuality.P1080, page to 5L, raw to 34L))
    }

    @Test
    fun fallsBackToTheNearestLabelledTier() {
        assertEquals(u720, pick(VideoQuality.P1080, u720 to 15L, raw to 900L))
        assertEquals(u1080, pick(VideoQuality.P720, u1080 to 26L, raw to 900L))
    }

    @Test
    fun unknownUrlsKeepPickingTheLargestSoXVideosStayAtTheTop() {
        assertEquals("b", pick(VideoQuality.P720, "a" to 10L, "b" to 30L, "c" to 20L))
        assertEquals("b", pick(VideoQuality.P1080, "a" to 10L, "b" to 30L, "c" to 20L))
    }

    @Test
    fun emptyAndKeys() {
        assertNull(pick(VideoQuality.P720))
        assertNull(pick(VideoQuality.SMALLEST))
        assertEquals(VideoQuality.P720, VideoQuality.fromKey(null))
        assertEquals(VideoQuality.P720, VideoQuality.fromKey("bogus"))
        assertEquals(VideoQuality.SMALLEST, VideoQuality.fromKey("smallest"))
        assertEquals(VideoQuality.P720, VideoQuality.fromKey(VideoQuality.P720.key))
    }
}
