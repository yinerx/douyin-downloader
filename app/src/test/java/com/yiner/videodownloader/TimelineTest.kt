package com.yiner.videodownloader

import com.yiner.videodownloader.parser.Platform
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 11)

    private fun at(date: LocalDate, hour: Int, minute: Int) =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun entry(id: String, savedAt: Long) = HistoryEntry(
        awemeId = id, title = id, author = "", savedAt = savedAt, success = true, message = "", contentUri = null, id = id,
    )

    @Test
    fun groupsByDayAndKeepsOrder() {
        val rows = listOf(
            entry("a", at(today, 21, 36)),
            entry("b", at(today, 9, 1)),
            entry("c", at(today.minusDays(1), 23, 5)),
            entry("d", at(LocalDate.of(2026, 12, 8), 9, 14)),
            entry("e", at(LocalDate.of(2025, 12, 31), 8, 0)),
            entry("f", 0L),
        )
        val days = timelineDays(rows, zone, today)
        assertEquals(listOf("今天", "昨天", "12月8日", "2025年12月31日", "更早"), days.map { it.label })
        assertEquals(listOf("a", "b"), days.first().entries.map { it.id })
        assertEquals("21:36", clockOf(rows.first().savedAt, zone))
        assertEquals("", clockOf(0L, zone))
    }

    @Test
    fun capsuleShowsOneStateAtATime() {
        val offer = ClipboardOffer("x", "https://v.douyin.com/abc/", Platform.DOUYIN)
        assertEquals(CapsuleMode.Idle, capsuleMode(UiState(), editing = false))
        assertEquals(CapsuleMode.Editing, capsuleMode(UiState(), editing = true))
        assertEquals(CapsuleMode.Editing, capsuleMode(UiState(input = "abc"), editing = false))
        assertEquals(CapsuleMode.Offer, capsuleMode(UiState(clipboard = offer), editing = false))
        // Tapping the text area of an offer turns the capsule into a text field.
        assertEquals(CapsuleMode.Editing, capsuleMode(UiState(clipboard = offer), editing = true))
        assertEquals(CapsuleMode.Working, capsuleMode(UiState(phase = Phase.Working, clipboard = offer), editing = true))
        assertEquals(CapsuleMode.Done, capsuleMode(UiState(phase = Phase.Success, input = "abc"), editing = false))
        assertEquals(CapsuleMode.Failed, capsuleMode(UiState(phase = Phase.Error), editing = false))
        // A link copied after a finished download takes over the capsule.
        assertEquals(CapsuleMode.Offer, capsuleMode(UiState(phase = Phase.Success, clipboard = offer), editing = false))
    }
}
