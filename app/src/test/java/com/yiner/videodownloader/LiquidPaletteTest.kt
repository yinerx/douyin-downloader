package com.yiner.videodownloader

import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertTrue
import org.junit.Test

/** Status capsules and body text must stay readable (WCAG ≥ 4.5:1) in both themes. */
class LiquidPaletteTest {
    private val palettes = listOf(DaylightPalette, ObsidianPalette)

    @Test
    fun statusCapsuleTextMeetsWcagAa() {
        palettes.forEach { p ->
            val canvas = p.canvas[1]
            listOf("saved" to p.saved, "working" to p.working, "failed" to p.failed).forEach { (name, tint) ->
                listOf(tint.fillTop, tint.fillBottom).forEach { fill ->
                    val ratio = contrastRatio(tint.onFill, fill.compositeOver(canvas))
                    assertTrue("$name dark=${p.isDark} ratio=$ratio", ratio >= 4.5f)
                }
            }
        }
    }

    @Test
    fun inkAndStatusTextMeetWcagAaOnGlass() {
        palettes.forEach { p ->
            val glass = p.fallbackTop.compositeOver(p.canvas[1])
            listOf(p.inkPrimary, p.inkSecondary, p.saved.ink, p.working.ink, p.failed.ink).forEach { ink ->
                val ratio = contrastRatio(ink, glass)
                assertTrue("dark=${p.isDark} ink=$ink ratio=$ratio", ratio >= 4.5f)
            }
        }
    }
}
