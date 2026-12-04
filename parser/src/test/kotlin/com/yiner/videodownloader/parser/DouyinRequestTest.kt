package com.yiner.videodownloader.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class DouyinRequestTest {
    private val id = "7445285776618482979"

    @Test
    fun buildsNotePages() {
        assertEquals("https://m.douyin.com/share/note/$id/", DouyinRequest.mobileNotePage(id))
        assertEquals("https://www.iesdouyin.com/share/note/$id/", DouyinRequest.iesNotePage(id))
    }

    @Test
    fun notePageComesFirstForNoteLinksAndVideoPageIsTheFallback() {
        assertEquals(
            listOf("https://m.douyin.com/share/note/$id/", "https://m.douyin.com/share/video/$id/"),
            DouyinRequest.mobilePages(id, preferNote = true),
        )
        assertEquals(
            listOf("https://m.douyin.com/share/video/$id/", "https://m.douyin.com/share/note/$id/"),
            DouyinRequest.mobilePages(id, preferNote = false),
        )
    }

    @Test
    fun ssrPageMatchesTheLinkType() {
        assertEquals("https://www.iesdouyin.com/share/note/$id/", DouyinRequest.ssrPage(id, preferNote = true))
        assertEquals("https://www.iesdouyin.com/share/video/$id/", DouyinRequest.ssrPage(id, preferNote = false))
    }
}
