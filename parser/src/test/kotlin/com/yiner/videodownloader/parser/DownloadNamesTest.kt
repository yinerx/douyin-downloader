package com.yiner.videodownloader.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadNamesTest {
    @Test
    fun stripsIllegalCharactersAndKeepsId() {
        assertEquals(
            "爱情公寓 第三季_7624728488368732900.mp4",
            DownloadNames.fileName("爱情公寓/第三季", "7624728488368732900"),
        )
    }

    @Test
    fun usesIdWhenTitleIsBlank() {
        assertEquals("7624728488368732900.mp4", DownloadNames.fileName("   \n", "7624728488368732900"))
    }

    @Test
    fun namesXFilesByAuthorAndAddsIndexFromTheSecondVideo() {
        assertEquals(
            "SpaceX_2121715216597827756.mp4",
            DownloadNames.xFileName("SpaceX", "2121715216597827756", index = 1, videoCount = 1),
        )
        assertEquals(
            "Ultima Shadow_1577719286659006464.mp4",
            DownloadNames.xFileName("Ultima/Shadow", "1577719286659006464", index = 1, videoCount = 4),
        )
        assertEquals(
            "Ultima_1577719286659006464_2.mp4",
            DownloadNames.xFileName("Ultima", "1577719286659006464", index = 2, videoCount = 4),
        )
        assertEquals(
            "1577719286659006464_3.mp4",
            DownloadNames.xFileName("   ", "1577719286659006464", index = 3, videoCount = 4),
        )
    }

    @Test
    fun singleImageHasNoIndex() {
        assertEquals(
            "春天_7445285776618482979.jpg",
            DownloadNames.douyinImageFileName("春天", "7445285776618482979", index = 1, imageCount = 1, extension = "jpg"),
        )
    }

    @Test
    fun multipleImagesArePaddedToTwoDigits() {
        assertEquals(
            "春天 花_7445285776618482979_01.webp",
            DownloadNames.douyinImageFileName("春天/花", "7445285776618482979", index = 1, imageCount = 9, extension = "webp"),
        )
        assertEquals(
            "7445285776618482979_09.png",
            DownloadNames.douyinImageFileName("  ", "7445285776618482979", index = 9, imageCount = 9, extension = ".PNG"),
        )
    }

    @Test
    fun paddingGrowsWithTheImageCount() {
        assertEquals(
            "a_7445285776618482979_007.gif",
            DownloadNames.douyinImageFileName("a", "7445285776618482979", index = 7, imageCount = 120, extension = "gif"),
        )
    }

    @Test
    fun blankOrOddExtensionFallsBackToJpg() {
        assertEquals("a_1234567890.jpg", DownloadNames.douyinImageFileName("a", "1234567890", 1, 1, "  "))
        assertEquals("a_1234567890.heic", DownloadNames.douyinImageFileName("a", "1234567890", 1, 1, "he/ic"))
    }
}
