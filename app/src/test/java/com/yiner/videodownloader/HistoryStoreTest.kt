package com.yiner.videodownloader

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric only because HistoryStore uses Android's org.json.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HistoryStoreTest {
    private lateinit var file: File
    private lateinit var store: HistoryStore

    private fun entry(id: String, uri: String? = "content://media/external/video/media/$id", at: Long = id.toLong()) =
        HistoryEntry(id, "视频$id", "作者", at, uri != null, "已保存到相册", uri)

    @Before
    fun setUp() {
        file = File(Files.createTempDirectory("history").toFile(), "history.json")
        store = HistoryStore(file)
    }

    @Test
    fun missingPlatformReadsAsDouyinAndXRoundTrips() {
        file.writeText(
            """[{"awemeId":"1","title":"旧记录","author":"甲","savedAt":1,"success":true,"message":"已保存到相册","contentUri":"content://old"}]""",
        )
        assertEquals("抖音", store.load().single().platform)
        store.add(entry("2").copy(platform = "X"))
        assertEquals(listOf("X", "抖音"), HistoryStore(file).load().map { it.platform })
    }

    @Test
    fun removeDropsOnlyMatchingEntriesAndKeepsOrder() {
        listOf("1", "2", "3", "4").forEach { store.add(entry(it)) }
        assertEquals(2, store.remove(listOf(entry("2"), entry("4"))))
        assertEquals(listOf(entry("3"), entry("1")), store.load())
        // Survives a fresh instance reading the same file.
        assertEquals(listOf(entry("3"), entry("1")), HistoryStore(file).load())
    }

    @Test
    fun removeAllClearsHistory() {
        listOf("1", "2").forEach { store.add(entry(it)) }
        assertEquals(2, store.remove(store.load()))
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun removeHandlesEntriesWithoutFile() {
        store.add(entry("1", uri = null))
        store.add(entry("2"))
        assertEquals(1, store.remove(listOf(entry("1", uri = null))))
        assertEquals(listOf(entry("2")), store.load())
    }

    @Test
    fun removeUnknownEntryIsNoOp() {
        store.add(entry("1"))
        val before = file.readText()
        assertEquals(0, store.remove(listOf(entry("9"))))
        assertEquals(0, store.remove(emptyList()))
        assertEquals(before, file.readText())
    }

    @Test
    fun removeOnMissingOrCorruptFileDoesNotCrash() {
        assertEquals(0, store.remove(listOf(entry("1"))))
        file.writeText("{ not json")
        assertEquals(0, store.remove(listOf(entry("1"))))
    }

    @Test
    fun sourceUrlRoundTripsAndUpdateKeepsTheSameRow() {
        store.add(
            entry("1").copy(
                id = "row-1",
                sourceUrl = "https://x.com/animel7316/status/2125245578590531786?a=1&s=20",
                success = false,
                message = "下载失败",
            ),
        )
        val updated = store.update("row-1") { it.copy(success = true, message = "已保存到相册") }
        assertEquals(true, updated?.success)
        val loaded = store.load().single()
        assertEquals("row-1", loaded.id)
        assertEquals("https://x.com/animel7316/status/2125245578590531786?a=1&s=20", loaded.sourceUrl)
        assertEquals("已保存到相册", loaded.message)
        assertEquals(1, store.load().size)
    }

    @Test
    fun removeMatchesAChangedCopyOfTheSameId() {
        store.add(entry("1").copy(id = "row-1", message = "失败"))
        assertEquals(1, store.remove(listOf(entry("1").copy(id = "row-1", message = "正在下载…"))))
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun addStillCapsAtThirtyNewestFirst() {
        (1..35).forEach { store.add(entry("$it")) }
        val loaded = store.load()
        assertEquals(30, loaded.size)
        assertEquals(entry("35"), loaded.first())
        assertEquals(entry("6"), loaded.last())
    }

    @Test
    fun restorePutsSingleEntryBackInPlace() {
        listOf("1", "2", "3").forEach { store.add(entry(it)) }
        val snapshot = store.load() // 3, 2, 1
        store.remove(listOf(entry("2")))
        store.restore(snapshot, listOf(entry("2")))
        assertEquals(snapshot, store.load())
        assertEquals(snapshot, HistoryStore(file).load())
    }

    @Test
    fun restoreAfterClearBringsEverythingBack() {
        listOf("1", "2", "3").forEach { store.add(entry(it)) }
        val snapshot = store.load()
        store.remove(snapshot)
        assertTrue(store.load().isEmpty())
        store.restore(snapshot, snapshot)
        assertEquals(snapshot, store.load())
    }

    @Test
    fun restoreKeepsNewDownloadOnTop() {
        listOf("1", "2").forEach { store.add(entry(it)) }
        val snapshot = store.load()
        store.remove(listOf(entry("1")))
        store.add(entry("3"))
        store.restore(snapshot, listOf(entry("1")))
        assertEquals(listOf(entry("3"), entry("2"), entry("1")), store.load())
    }

    @Test
    fun restoringTwiceDoesNotDuplicate() {
        listOf("1", "2").forEach { store.add(entry(it)) }
        val snapshot = store.load()
        store.remove(listOf(entry("1")))
        store.restore(snapshot, listOf(entry("1")))
        store.restore(snapshot, listOf(entry("1")))
        assertEquals(snapshot, store.load())
    }

    @Test
    fun restoreNothingLeavesFileUntouched() {
        store.add(entry("1"))
        val before = file.readText()
        store.restore(store.load(), emptyList())
        assertEquals(before, file.readText())
    }

    @Test
    fun oldHistoryWithoutMediaFieldsReadsAsSingleVideo() {
        // Exactly what 1.2.9 wrote: no mediaType / itemCount / contentUris / thumbnailUri.
        file.writeText(
            """[{"awemeId":"7624728488368732900","title":"旧视频","author":"甲","savedAt":5,"success":true,
                "message":"已保存到相册","contentUri":"content://media/external/video/media/9","platform":"抖音",
                "sourceUrl":"https://v.douyin.com/J4IQiholWbo/","id":"row-9"}]""",
        )
        val old = store.load().single()
        assertEquals(MEDIA_VIDEO, old.mediaType)
        assertEquals(1, old.itemCount)
        assertEquals(emptyList<String>(), old.contentUris)
        assertNull(old.thumbnailUri)
        assertFalse(old.isImage)
        assertEquals(listOf("content://media/external/video/media/9"), old.savedUris)
        assertEquals("row-9", old.id)
        assertEquals("https://v.douyin.com/J4IQiholWbo/", old.sourceUrl)
        // Rewriting keeps the old row intact next to a new one.
        store.add(entry("2"))
        assertEquals(old, HistoryStore(file).load().last())
    }

    @Test
    fun imagePostRoundTripsAsOneRow() {
        val uris = (1..9).map { "content://media/external/images/media/$it" }
        val post = HistoryEntry(
            awemeId = "7445285776618482979",
            title = "春天的花",
            author = "摄影师",
            savedAt = 42L,
            success = true,
            message = "已保存到相册",
            contentUri = uris.first(),
            id = "post-1",
            mediaType = MEDIA_IMAGE,
            itemCount = 9,
            contentUris = uris,
            thumbnailUri = uris.first(),
        )
        store.add(post)
        val loaded = HistoryStore(file).load().single()
        assertEquals(post, loaded)
        assertTrue(loaded.isImage)
        assertEquals(uris, loaded.savedUris)
    }

    @Test
    fun videoCoverThumbnailRoundTrips() {
        store.add(entry("1").copy(thumbnailUri = "https://p3.douyinpic.com/cover.jpeg"))
        assertEquals("https://p3.douyinpic.com/cover.jpeg", HistoryStore(file).load().single().thumbnailUri)
    }

    @Test
    fun unknownMediaTypeAndBadCountFallBackSafely() {
        file.writeText(
            """[{"awemeId":"1","title":"x","savedAt":1,"success":true,"contentUri":"content://a",
                "mediaType":"gallery","itemCount":0,"contentUris":["", "content://a"],"thumbnailUri":""}]""",
        )
        val loaded = store.load().single()
        assertEquals(MEDIA_VIDEO, loaded.mediaType)
        assertEquals(1, loaded.itemCount)
        assertEquals(listOf("content://a"), loaded.contentUris)
        assertNull(loaded.thumbnailUri)
    }
}
