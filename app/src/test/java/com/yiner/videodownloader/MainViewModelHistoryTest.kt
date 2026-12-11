package com.yiner.videodownloader

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainViewModelHistoryTest {
    private lateinit var app: Application
    private lateinit var vm: MainViewModel

    private fun e(id: Int) = HistoryEntry("$id", "视频$id", "作者", id.toLong(), true, "已保存到相册", "content://media/$id")

    private val history get() = vm.state.value.history

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        val store = HistoryStore(app)
        (1..4).forEach { store.add(e(it)) } // newest first: 4, 3, 2, 1
        vm = MainViewModel(app)
    }

    @Test
    fun deleteRemovesOnlyThatRecordAndOffersUndo() {
        vm.deleteHistory(listOf(e(3)))
        assertEquals(listOf(e(4), e(2), e(1)), history)
        assertEquals("已删除 1 条记录", vm.state.value.historyUndo?.message)
        // Persisted, not just in memory.
        assertEquals(listOf(e(4), e(2), e(1)), HistoryStore(app).load())
    }

    @Test
    fun undoRestoresOriginalPosition() {
        vm.deleteHistory(listOf(e(3)))
        vm.undoDelete(vm.state.value.historyUndo!!.id)
        assertEquals(listOf(e(4), e(3), e(2), e(1)), history)
        assertNull(vm.state.value.historyUndo)
        assertEquals(history, HistoryStore(app).load())
    }

    @Test
    fun clearEmptiesHistoryAndUndoBringsAllBack() {
        vm.clearHistory()
        assertTrue(history.isEmpty())
        assertEquals("已清空 4 条记录", vm.state.value.historyUndo?.message)
        vm.undoDelete(vm.state.value.historyUndo!!.id)
        assertEquals(listOf(e(4), e(3), e(2), e(1)), history)
    }

    @Test
    fun clearOnEmptyHistoryDoesNothing() {
        vm.clearHistory()
        val id = vm.state.value.historyUndo!!.id
        vm.undoDismissed(id)
        vm.clearHistory()
        assertNull(vm.state.value.historyUndo)
    }

    @Test
    fun undoAfterSnackbarDismissedIsIgnored() {
        vm.deleteHistory(listOf(e(2)))
        val id = vm.state.value.historyUndo!!.id
        vm.undoDismissed(id)
        assertNull(vm.state.value.historyUndo)
        vm.undoDelete(id)
        assertEquals(listOf(e(4), e(3), e(1)), history)
    }

    @Test
    fun onlyLatestDeleteCanBeUndone() {
        vm.deleteHistory(listOf(e(4)))
        val first = vm.state.value.historyUndo!!.id
        vm.deleteHistory(listOf(e(1)))
        val second = vm.state.value.historyUndo!!.id
        vm.undoDelete(first)
        assertEquals(listOf(e(3), e(2)), history)
        vm.undoDelete(second)
        assertEquals(listOf(e(3), e(2), e(1)), history)
    }

    @Test
    fun staleDismissDoesNotCancelNewerUndo() {
        vm.deleteHistory(listOf(e(4)))
        val first = vm.state.value.historyUndo!!.id
        vm.deleteHistory(listOf(e(1)))
        val second = vm.state.value.historyUndo!!.id
        vm.undoDismissed(first)
        assertEquals(second, vm.state.value.historyUndo?.id)
        vm.undoDelete(second)
        assertEquals(listOf(e(3), e(2), e(1)), history)
    }

    @Test
    fun deletingUnknownEntryIsNoOp() {
        vm.deleteHistory(listOf(e(9)))
        vm.deleteHistory(emptyList())
        assertEquals(listOf(e(4), e(3), e(2), e(1)), history)
        assertNull(vm.state.value.historyUndo)
    }

    @Test
    fun undoTwiceDoesNotDuplicate() {
        vm.deleteHistory(listOf(e(3)))
        val id = vm.state.value.historyUndo!!.id
        vm.undoDelete(id)
        vm.undoDelete(id)
        assertEquals(listOf(e(4), e(3), e(2), e(1)), history)
    }

    @Test
    fun copyingALinkDoesNotOfferItBackFromTheClipboard() {
        val url = "https://x.com/animel7316/status/2125245578590531786?a=1pY7pvdvyCZcA3wT3hc&s=20"
        vm.suppressOwnClipboard(url)
        vm.offerClipboard(url)
        assertNull(vm.state.value.clipboard)
        vm.offerClipboard("https://v.douyin.com/J4IQiholWbo/")
        assertEquals("https://v.douyin.com/J4IQiholWbo/", vm.state.value.clipboard?.url)
    }

    @Test
    fun retryUpdatesTheSameFailedRow() {
        val url = "https://x.com/animel7316/status/2125245578590531786?a=1&s=20"
        val failed = HistoryEntry(
            awemeId = "",
            title = url.take(40),
            author = "",
            savedAt = 9L,
            success = false,
            message = "下载失败",
            contentUri = null,
            platform = "X",
            sourceUrl = url,
            id = "failed-1",
        )
        HistoryStore(app).add(failed)
        vm = MainViewModel(app)
        vm.retryHistory(failed)
        val rows = vm.state.value.history.filter { it.id == "failed-1" }
        assertEquals(1, rows.size)
        assertEquals(url, rows.single().sourceUrl)
        assertEquals(false, rows.single().success)
    }

    @Test
    fun deletingSeveralUsesCount() {
        vm.deleteHistory(listOf(e(1), e(2)))
        assertEquals("已删除 2 条记录", vm.state.value.historyUndo?.message)
        assertEquals(listOf(e(4), e(3)), history)
    }

    @Test
    fun videoQualityDefaultsTo720pAndIsPersisted() {
        assertEquals(com.yiner.videodownloader.parser.VideoQuality.P720, vm.state.value.videoQuality)
        vm.setVideoQuality(com.yiner.videodownloader.parser.VideoQuality.P1080)
        assertEquals(com.yiner.videodownloader.parser.VideoQuality.P1080, vm.state.value.videoQuality)
        assertEquals(com.yiner.videodownloader.parser.VideoQuality.P1080, MainViewModel(app).state.value.videoQuality)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainViewModelMediaTest {
    private lateinit var app: Application

    private fun video(id: Int) = HistoryEntry("$id", "视频$id", "作者", id.toLong(), true, "已保存到相册", "content://media/video/$id", id = "v$id")

    private fun post(id: Int, count: Int): HistoryEntry {
        val uris = (1..count).map { "content://media/images/$id-$it" }
        return HistoryEntry(
            awemeId = "$id",
            title = "图文$id",
            author = "作者",
            savedAt = id.toLong(),
            success = true,
            message = "已保存到相册",
            contentUri = uris.first(),
            id = "p$id",
            mediaType = MEDIA_IMAGE,
            itemCount = count,
            contentUris = uris,
            thumbnailUri = uris.first(),
        )
    }

    private val failed = HistoryEntry("", "https://v.douyin.com/abc/", "", 9L, false, "下载失败", null, sourceUrl = "https://v.douyin.com/abc/", id = "f1")

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        HistoryStore(app).remove(HistoryStore(app).load())
        val store = HistoryStore(app)
        listOf(video(1), post(2, 9), video(3), post(4, 1), failed).forEach(store::add)
    }

    @Test
    fun filterSplitsVideosAndImagePosts() {
        val all = HistoryStore(app).load()
        assertEquals(5, all.filteredBy(HistoryFilter.All).size)
        assertEquals(listOf("f1", "v3", "v1"), all.filteredBy(HistoryFilter.Video).map { it.id })
        assertEquals(listOf("p4", "p2"), all.filteredBy(HistoryFilter.Image).map { it.id })
    }

    @Test
    fun viewModelKeepsTheSelectedFilter() {
        val vm = MainViewModel(app)
        assertEquals(HistoryFilter.All, vm.state.value.historyFilter)
        vm.setHistoryFilter(HistoryFilter.Image)
        assertEquals(HistoryFilter.Image, vm.state.value.historyFilter)
        assertEquals(listOf("p4", "p2"), vm.state.value.history.filteredBy(vm.state.value.historyFilter).map { it.id })
    }

    @Test
    fun nineImagePostIsOneHistoryRowAndSharesEveryPicture() {
        val rows = HistoryStore(app).load().filter { it.awemeId == "2" }
        assertEquals(1, rows.size)
        val row = rows.single()
        assertEquals(9, row.itemCount)
        assertEquals(9, row.savedUris.size)
        assertEquals(row.contentUri, row.savedUris.first())
        assertEquals("image/*", shareMimeType(listOf(row)))
        assertEquals("video/mp4", shareMimeType(listOf(video(1))))
        assertEquals("*/*", shareMimeType(listOf(row, video(1))))
    }

    @Test
    fun deletingAnImagePostAndUndoingKeepsItsPictures() {
        val vm = MainViewModel(app)
        val target = vm.state.value.history.first { it.id == "p2" }
        vm.deleteHistory(listOf(target))
        assertTrue(vm.state.value.history.none { it.id == "p2" })
        vm.undoDelete(vm.state.value.historyUndo!!.id)
        assertEquals(target, vm.state.value.history.first { it.id == "p2" })
    }

    @Test
    fun pickerActionsAreIgnoredOutsideThePicker() {
        val vm = MainViewModel(app)
        vm.invertChoices()
        vm.toggleAllChoices()
        vm.confirmChoices()
        assertEquals(Phase.Idle, vm.state.value.phase)
        assertTrue(vm.state.value.selected.isEmpty())
    }

    @Test
    fun tagsDescribePlatformAndMediaType() {
        assertEquals(listOf("抖音 · 视频"), mediaTags(video(1)))
        assertEquals(listOf("X · 视频"), mediaTags(video(1).copy(platform = "X")))
        assertEquals(listOf("抖音", "图文 · 9张"), mediaTags(post(2, 9)))
        assertEquals(listOf("抖音"), mediaTags(failed))
    }

    @Test
    fun legacyFileUrisAreOpenedThroughTheFileProvider() {
        // On a device the public DCIM folder is <external storage>/DCIM. Robolectric puts it
        // elsewhere, so build the device layout explicitly.
        val dir = java.io.File(android.os.Environment.getExternalStorageDirectory(), "DCIM/Douyin")
        dir.mkdirs()
        val file = java.io.File(dir, "春天_7445285776618482979_01.jpg").apply { writeBytes(ByteArray(4)) }
        val shared = shareableUri(app, android.net.Uri.fromFile(file).toString())
        assertEquals("content", shared.scheme)
        assertEquals("${app.packageName}.fileprovider", shared.authority)
        // MediaStore URIs (Android 10+) are passed through untouched.
        val store = "content://media/external/images/media/12"
        assertEquals(store, shareableUri(app, store).toString())
    }

    @Test
    fun rowProgressIsReadFromTheStatusMessage() {
        assertEquals(0.38f, progressOf("正在下载第 4/9 张 (38%)")!!, 0.001f)
        assertEquals(0.45f, progressOf("正在下载 45%")!!, 0.001f)
        assertNull(progressOf("正在打开分享页…"))
    }
}
