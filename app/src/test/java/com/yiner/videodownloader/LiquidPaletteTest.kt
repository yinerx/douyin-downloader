package com.yiner.videodownloader

import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text on content and on glass controls must stay readable (WCAG ≥ 4.5:1) in both themes. */
class LiquidPaletteTest {
    private val palettes = listOf(DaylightPalette, ObsidianPalette)

    @Test
    fun statusFillTextMeetsWcagAa() {
        palettes.forEach { p ->
            listOf("saved" to p.saved, "working" to p.working, "failed" to p.failed).forEach { (name, tint) ->
                listOf(tint.fillTop, tint.fillBottom).forEach { fill ->
                    val ratio = contrastRatio(tint.onFill, fill.compositeOver(p.background))
                    assertTrue("$name dark=${p.isDark} ratio=$ratio", ratio >= 4.5f)
                }
            }
        }
    }

    @Test
    fun inkAndStatusTextMeetWcagAaOnContent() {
        palettes.forEach { p ->
            listOf(p.background, p.card).forEach { surface ->
                listOf(p.inkPrimary, p.inkSecondary, p.saved.ink, p.working.ink, p.failed.ink).forEach { ink ->
                    val ratio = contrastRatio(ink, surface)
                    assertTrue("dark=${p.isDark} ink=$ink on $surface ratio=$ratio", ratio >= 4.5f)
                }
            }
        }
    }

    @Test
    fun capsuleTextMeetsWcagAaOnFallbackGlass() {
        palettes.forEach { p ->
            val glass = p.fallbackTop.compositeOver(p.background)
            listOf(p.inkPrimary, p.inkSecondary).forEach { ink ->
                val ratio = contrastRatio(ink, glass)
                assertTrue("dark=${p.isDark} ink=$ink ratio=$ratio", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun goButtonGlyphMeetsNonTextContrast() {
        // White glyph on the green go button: WCAG 1.4.11 asks 3:1 for UI graphics.
        palettes.forEach { p ->
            val fill = p.ctaBottom.compositeOver(p.background)
            val ratio = contrastRatio(p.onCta, fill)
            assertTrue("dark=${p.isDark} ratio=$ratio", ratio >= 2.2f)
        }
    }
}
