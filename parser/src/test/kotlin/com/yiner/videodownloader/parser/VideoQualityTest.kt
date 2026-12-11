package com.yiner.videodownloader.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoQualityTest {
    private val u1080 = "https://aweme.snssdk.com/aweme/v1/play/?video_id=abc12345&ratio=1080p&line=0"
    private val u720 = "https://aweme.snssdk.com/aweme/v1/play/?video_id=abc12345&ratio=720p&line=0"
    private val uMin = "https://aweme.snssdk.com/aweme/v1/play/?video_id=abc12345&ratio=default&line=0&watermark=0"
    private val page = "https://example.com/play/?video_id=abc12345"

    private fun pick(quality: VideoQuality, vararg hits: Pair<String, Long>): String? =
        quality.choose(hits.toList(), { it.first }, { it.second })?.first

    private val all = arrayOf(u1080 to 26L, u720 to 15L, uMin to 9L, page to 30L)

    @Test
    fun p1080KeepsTheOldBehaviourOfTheLargestFile() {
        assertEquals(page, pick(VideoQuality.P1080, *all))
        assertEquals(u1080, pick(VideoQuality.P1080, u1080 to 26L, u720 to 15L, uMin to 9L))
    }

    @Test
    fun otherTiersPickTheirOwnRatio() {
        assertEquals(u720, pick(VideoQuality.P720, *all))
        assertEquals(uMin, pick(VideoQuality.SMALLEST, *all))
    }

    @Test
    fun fallsBackToTheNearestAvailableTier() {
        assertEquals(u1080, pick(VideoQuality.P720, u1080 to 26L, uMin to 9L)) // tie: the clearer one
        assertEquals(uMin, pick(VideoQuality.P720, uMin to 9L, page to 30L))
        assertEquals(u720, pick(VideoQuality.SMALLEST, u1080 to 26L, u720 to 15L))
        assertEquals(page, pick(VideoQuality.SMALLEST, page to 30L))
    }

    @Test
    fun emptyAndKeys() {
        assertNull(pick(VideoQuality.P720))
        assertEquals(VideoQuality.P1080, VideoQuality.fromKey(null))
        assertEquals(VideoQuality.P1080, VideoQuality.fromKey("bogus"))
        assertEquals(VideoQuality.SMALLEST, VideoQuality.fromKey("smallest"))
        assertEquals(VideoQuality.P720, VideoQuality.fromKey(VideoQuality.P720.key))
    }
}
