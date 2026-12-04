package com.yiner.videodownloader.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoInfoParserTest {
    private fun video(payload: String, id: String? = null): ResolvedVideo =
        VideoInfoParser.parseMedia(payload, id) as ResolvedVideo

    private fun imagePost(payload: String, id: String? = null): ResolvedImagePost {
        val media = VideoInfoParser.parseMedia(payload, id)
        assertTrue("expected an image post but got $media", media is ResolvedImagePost)
        return media as ResolvedImagePost
    }

    @Test
    fun parsesNestedRouterAndPicksTheRequestedVideo() {
        val payload = """
            {
              "loaderData": {
                "video_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [
                      {
                        "aweme_id": "1111111111111111111",
                        "desc": "其他",
                        "author": {"nickname": "别人"},
                        "video": {
                          "play_addr": {
                            "uri": "v0200aaaaaaaa",
                            "url_list": ["https://aweme.snssdk.com/aweme/v1/playwm/?video_id=v0200aaaaaaaa&ratio=720p&line=0"]
                          }
                        }
                      },
                      {
                        "aweme_id": "7624728488368732900",
                        "desc": "爱情公寓｜第三季｜第257集",
                        "author": {"nickname": "韭韭不能平静"},
                        "video": {
                          "play_addr": {
                            "uri": "v0d00fg10000d787jq7og65p3g4j12r0",
                            "url_list": ["https://aweme.snssdk.com/aweme/v1/playwm/?line=0&ratio=720p&video_id=v0d00fg10000d787jq7og65p3g4j12r0"]
                          }
                        }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()
        val video = video(payload, "7624728488368732900")
        assertEquals("7624728488368732900", video.awemeId)
        assertEquals("爱情公寓｜第三季｜第257集", video.title)
        assertEquals("韭韭不能平静", video.author)
        assertEquals("v0d00fg10000d787jq7og65p3g4j12r0", video.videoUri)
        assertTrue(video.downloadUrls.none { "playwm" in it })
        assertTrue(video.downloadUrls.first().contains("ratio=1080p"))
        assertNull(video.coverUrl)
    }

    @Test
    fun readsNumericAwemeIdAndVideoIdFromUrl() {
        val payload = """
            {"aweme_id":7624728488368732900,"desc":"只有地址","author":{"nickname":"甲"},
             "video":{"play_addr":{"url_list":["https://aweme.snssdk.com/aweme/v1/playwm/?video_id=v0d00fg10000d787jq7og65p3g4j12r0&ratio=720p&line=0"]}}}
        """.trimIndent()
        val video = video(payload)
        assertEquals("7624728488368732900", video.awemeId)
        assertEquals("v0d00fg10000d787jq7og65p3g4j12r0", video.videoUri)
    }

    @Test
    fun videoCoverPrefersOriginCoverThenCoverThenDynamic() {
        fun payload(video: String) =
            """{"aweme_id":"7624728488368732900","video":{"play_addr":{"uri":"v0d00fg10000d787jq7og65p3g4j12r0"},$video}}"""
        assertEquals(
            "https://p3.douyinpic.com/origin.jpeg",
            video(
                payload(
                    """"origin_cover":{"url_list":["http://insecure/x.jpeg","https://p3.douyinpic.com/origin.jpeg"]},
                       "cover":{"url_list":["https://p3.douyinpic.com/cover.jpeg"]}""",
                ),
            ).coverUrl,
        )
        assertEquals(
            "https://p3.douyinpic.com/cover.jpeg",
            video(payload(""""origin_cover":{"url_list":[]},"cover":{"url_list":["https://p3.douyinpic.com/cover.jpeg"]}""")).coverUrl,
        )
        assertEquals(
            "https://p3.douyinpic.com/dynamic.webp",
            video(payload(""""dynamic_cover":{"url_list":["https://p3.douyinpic.com/dynamic.webp"]}""")).coverUrl,
        )
    }

    @Test
    fun parsesMultiImagePostInOrderWithSizes() {
        val payload = """
            {"loaderData":{"note_(id)/page":{"videoInfoRes":{"item_list":[{
              "aweme_id":"7445285776618482979",
              "desc":"春天的花",
              "author":{"nickname":"摄影师"},
              "images":[
                {"url_list":["https://p3.douyinpic.com/a~tplv-dy-aweme-images:q75.webp?x=1","https://p9.douyinpic.com/a~tplv-dy-aweme-images:q75.jpeg?x=1"],
                 "download_url_list":["https://p3.douyinpic.com/a~tplv-dy-aweme-images-water-v2:q75.jpeg?x=1"],
                 "width":1080,"height":1440},
                {"url_list":["https://p3.douyinpic.com/b.jpeg"],"width":"720","height":960},
                {"url_list":["https://p3.douyinpic.com/c.png","https://p3.douyinpic.com/c.png"]}
              ],
              "video":{}
            }]}}}}
        """.trimIndent()
        val post = imagePost(payload, "7445285776618482979")
        assertEquals("春天的花", post.title)
        assertEquals("摄影师", post.author)
        assertEquals(listOf(1, 2, 3), post.images.map { it.index })
        val first = post.images.first()
        // jpeg ahead of webp; the watermarked download_url_list entry is dropped.
        assertEquals(
            listOf(
                "https://p9.douyinpic.com/a~tplv-dy-aweme-images:q75.jpeg?x=1",
                "https://p3.douyinpic.com/a~tplv-dy-aweme-images:q75.webp?x=1",
            ),
            first.urls,
        )
        assertEquals(1080, first.width)
        assertEquals(1440, first.height)
        assertEquals(720, post.images[1].width)
        assertEquals(listOf("https://p3.douyinpic.com/c.png"), post.images[2].urls)
        assertNull(post.images[2].width)
        assertEquals(first.urls.first(), post.coverUrl)
    }

    @Test
    fun parsesSingleImagePostAndKeepsWebpAsOnlyCandidate() {
        val post = imagePost(
            """{"aweme_id":"7445285776618482979","desc":"","images":[{"url_list":["https://p3.douyinpic.com/only.webp"]}]}""",
        )
        assertEquals(1, post.images.size)
        assertEquals("抖音图文", post.title)
        assertEquals(listOf("https://p3.douyinpic.com/only.webp"), post.images.single().urls)
    }

    @Test
    fun cleanDownloadUrlListIsUsedAfterUrlList() {
        val post = imagePost(
            """{"aweme_id":"7445285776618482979","images":[{
                "url_list":["https://p3.douyinpic.com/x.webp"],
                "download_url_list":["https://p3.douyinpic.com/x-origin.jpeg"]}]}""",
        )
        assertEquals(
            listOf("https://p3.douyinpic.com/x-origin.jpeg", "https://p3.douyinpic.com/x.webp"),
            post.images.single().urls,
        )
    }

    @Test
    fun imagePostWithBackgroundMusicIsStillAnImagePost() {
        val payload = """
            {"aweme_id":"7445285776618482979","desc":"带音乐的图文",
             "images":[{"url_list":["https://p3.douyinpic.com/1.jpeg"]},{"url_list":["https://p3.douyinpic.com/2.jpeg"]}],
             "video":{"play_addr":{"uri":"v0d00fg10000d787jq7og65p3g4j12r0",
                "url_list":["https://aweme.snssdk.com/aweme/v1/playwm/?video_id=v0d00fg10000d787jq7og65p3g4j12r0"]},
                "cover":{"url_list":["https://p3.douyinpic.com/cover.jpeg"]}}}
        """.trimIndent()
        val post = imagePost(payload, "7445285776618482979")
        assertEquals(2, post.images.size)
        assertEquals("https://p3.douyinpic.com/1.jpeg", post.coverUrl)
    }

    @Test
    fun readsImagePostInfoDisplayImages() {
        val post = imagePost(
            """{"aweme_id":"7445285776618482979","image_post_info":{"images":[
                {"display_image":{"url_list":["https://p3.douyinpic.com/d1.jpeg"],"width":800,"height":600}}]}}""",
        )
        assertEquals("https://p3.douyinpic.com/d1.jpeg", post.images.single().urls.single())
        assertEquals(800, post.images.single().width)
    }

    @Test
    fun richerDuplicateOfTheSameIdWins() {
        // statistics often repeats aweme_id; the item that actually carries images must be chosen.
        val post = imagePost(
            """{"list":[{"statistics":{"aweme_id":"7445285776618482979"}},
                {"aweme_id":"7445285776618482979","images":[{"url_list":["https://p3.douyinpic.com/1.jpeg"]}]}]}""",
            "7445285776618482979",
        )
        assertEquals(1, post.images.size)
    }

    @Test
    fun nullOrEmptyImagesFallBackToVideo() {
        val nullImages = video(
            """{"aweme_id":"1234567890123456789","images":null,"video":{"play_addr":{"uri":"v0d00fg10000d787jq7og65p3g4j12r0"}}}""",
        )
        assertEquals("v0d00fg10000d787jq7og65p3g4j12r0", nullImages.videoUri)
        val emptyImages = video(
            """{"aweme_id":"1234567890123456789","images":[],"video":{"play_addr":{"uri":"v0d00fg10000d787jq7og65p3g4j12r0"}}}""",
        )
        assertEquals("v0d00fg10000d787jq7og65p3g4j12r0", emptyImages.videoUri)
    }

    @Test
    fun imagesWithoutUsableUrlsAreReported() {
        val message = expectParseError {
            VideoInfoParser.parseMedia(
                """{"aweme_id":"1234567890123456789","images":[{"url_list":["ftp://x/1.jpeg"]},{"url_list":[]},
                    {"download_url_list":["https://p3.douyinpic.com/1~tplv-dy-water:q75.jpeg"]}],
                    "video":{"play_addr":{"uri":"v0d00fg10000d787jq7og65p3g4j12r0"}}}""",
            )
        }
        assertTrue(message, message.contains("图片都没有可用地址"))
    }

    @Test
    fun cleartextImageUrlsAreUpgradedToHttps() {
        // The app forbids cleartext traffic, so an http:// candidate must not be handed out as is.
        val post = imagePost(
            """{"aweme_id":"1234567890123456789","images":[{"url_list":["http://p3.douyinpic.com/a.jpeg","https://p3.douyinpic.com/a.jpeg"]}]}""",
        )
        assertEquals(listOf("https://p3.douyinpic.com/a.jpeg"), post.images.single().urls)
    }

    @Test
    fun watermarkFilterOnlyDropsWatermarkMarkers() {
        val post = imagePost(
            """{"aweme_id":"1234567890123456789","images":[{"url_list":[
                "https://p3.douyinpic.com/tos-cn-i/waterfall_sunset~tplv-dy-aweme-images:q75.jpeg",
                "https://p3.douyinpic.com/b~tplv-dy-water:q75.jpeg",
                "https://p3.douyinpic.com/c~tplv-dy-aweme-images-water-v2:q75.jpeg",
                "https://p3.douyinpic.com/d_watermark.jpeg",
                "https://p3.douyinpic.com/obj/wm/e.jpeg"]}]}""",
        )
        assertEquals(
            listOf("https://p3.douyinpic.com/tos-cn-i/waterfall_sunset~tplv-dy-aweme-images:q75.jpeg"),
            post.images.single().urls,
        )
    }

    @Test
    fun emptyRouterExplainsTheFailure() {
        val message = expectParseError {
            VideoInfoParser.parseMedia("""{"loaderData":{"video_(id)/page":{"videoInfoRes":null}}}""")
        }
        assertTrue(message.contains("没有作品数据"))
    }

    @Test
    fun itemWithNeitherImagesNorVideoIsReported() {
        val message = expectParseError {
            VideoInfoParser.parseMedia("""{"aweme_id":"1234567890123456789","video":{}}""")
        }
        assertTrue(message.contains("没有找到播放地址"))
    }

    @Test
    fun invalidJsonAndBlankPayloadHaveClearErrors() {
        assertTrue(expectParseError { VideoInfoParser.parseMedia("  ") }.contains("没有作品数据"))
        assertTrue(expectParseError { VideoInfoParser.parseMedia("{") }.contains("不是合法的 JSON"))
    }

    @Test
    fun mismatchedIdIsReported() {
        val message = expectParseError {
            VideoInfoParser.parseMedia(
                """{"aweme_id":"1234567890123456789","video":{"play_addr":{"uri":"v0d00fg10000d787jq7og65p3g4j12r0"}}}""",
                expectedAwemeId = "9999999999999999999",
            )
        }
        assertTrue(message.contains("不一致"))
        val imageMessage = expectParseError {
            VideoInfoParser.parseMedia(
                """{"aweme_id":"1234567890123456789","images":[{"url_list":["https://p3.douyinpic.com/1.jpeg"]}]}""",
                expectedAwemeId = "9999999999999999999",
            )
        }
        assertTrue(imageMessage.contains("不一致"))
    }

    @Test
    fun formatRankPrefersCommonFormats() {
        assertEquals(0, VideoInfoParser.formatRank("https://a/b.JPEG?x=1.webp"))
        assertEquals(0, VideoInfoParser.formatRank("https://a/b.png"))
        assertEquals(1, VideoInfoParser.formatRank("https://a/b"))
        assertEquals(2, VideoInfoParser.formatRank("https://a/b~tplv:q75.webp"))
        assertEquals(3, VideoInfoParser.formatRank("https://a/b.heic"))
    }
}
