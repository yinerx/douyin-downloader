package com.yiner.videodownloader

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * Semantic UI color tokens derived purely from the active Material 3 [ColorScheme]
 * (Material You dynamic colors on Android 12+, or the editorial "影匣" fallback scheme
 * below Android 12). No brand or surface colors are hardcoded here.
 */
@Immutable
internal data class StudioPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surfaceCard: Color,
    val surfaceWell: Color,
    val surfaceElevated: Color,
    val surfaceDisabled: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val actionPrimary: Color,
    val onActionPrimary: Color,
    val brandAccent: Color,
    val onBrandAccent: Color,
    val brandSoft: Color,
    val onBrandSoft: Color,
    val brandBorder: Color,
    val brandMarkContainer: Color,
    val brandMarkRim: Color,
    val brandMarkInk: Color,
    val brandMarkTally: Color,
    val saved: Color,
    val savedContainer: Color,
    val savedBorder: Color,
    val working: Color,
    val workingContainer: Color,
    val workingBorder: Color,
    val failed: Color,
    val failedContainer: Color,
    val failedBorder: Color,
    val scrim: Color,
)

/**
 * Static fallback color scheme for Android < 12 (API 26..30), derived from the
 * warm archival paper & cine signal orange "影匣" baseline.
 */
internal val FallbackLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFFD94E1F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFCECE5),
    onPrimaryContainer = Color(0xFF8F2D0B),
    secondary = Color(0xFF6B5B53),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBE4D9),
    onSecondaryContainer = Color(0xFF28221E),
    tertiary = Color(0xFF1C5CC9),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE5EFFD),
    onTertiaryContainer = Color(0xFF0E306E),
    background = Color(0xFFF4F1EA),
    onBackground = Color(0xFF161513),
    surface = Color(0xFFF4F1EA),
    onSurface = Color(0xFF161513),
    surfaceVariant = Color(0xFFECE8DF),
    onSurfaceVariant = Color(0xFF635F56),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F1EA),
    surfaceContainer = Color(0xFFECE8DF),
    surfaceContainerHigh = Color(0xFFE6E1D6),
    surfaceContainerHighest = Color(0xFFDDD8CC),
    outline = Color(0xFFC4BDB0),
    outlineVariant = Color(0xFFE3DDD1),
    error = Color(0xFFC42838),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE8EA),
    onErrorContainer = Color(0xFF690A16),
    inverseSurface = Color(0xFF1E1D1A),
    inverseOnSurface = Color(0xFFF5F2EB),
    inversePrimary = Color(0xFFFF8A61),
    scrim = Color(0xFF000000),
)

/**
 * Static fallback dark color scheme for Android < 12 (API 26..30), derived from the
 * matte obsidian & luminous signal orange "影匣" baseline.
 */
internal val FallbackDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF8256),
    onPrimary = Color(0xFF3A1102),
    primaryContainer = Color(0xFF4D1E0E),
    onPrimaryContainer = Color(0xFFFFD8C8),
    secondary = Color(0xFFD5C4BA),
    onSecondary = Color(0xFF392E28),
    secondaryContainer = Color(0xFF4A3F38),
    onSecondaryContainer = Color(0xFFF2E2D8),
    tertiary = Color(0xFF7CB2FF),
    onTertiary = Color(0xFF072A57),
    tertiaryContainer = Color(0xFF13233D),
    onTertiaryContainer = Color(0xFFD8E8FF),
    background = Color(0xFF0E0E0D),
    onBackground = Color(0xFFF2EFE9),
    surface = Color(0xFF0E0E0D),
    onSurface = Color(0xFFF2EFE9),
    surfaceVariant = Color(0xFF201F1C),
    onSurfaceVariant = Color(0xFF9D988E),
    surfaceContainerLowest = Color(0xFF0A0A09),
    surfaceContainerLow = Color(0xFF171715),
    surfaceContainer = Color(0xFF1D1C19),
    surfaceContainerHigh = Color(0xFF23221F),
    surfaceContainerHighest = Color(0xFF2E2D29),
    outline = Color(0xFF4E4B44),
    outlineVariant = Color(0xFF2A2925),
    error = Color(0xFFFF828E),
    onError = Color(0xFF5C0A15),
    errorContainer = Color(0xFF36151B),
    onErrorContainer = Color(0xFFFFD9DD),
    inverseSurface = Color(0xFFEDEAE3),
    inverseOnSurface = Color(0xFF171614),
    inversePrimary = Color(0xFFD94E1F),
    scrim = Color(0xFF000000),
)

// Semantic status hue anchors (degrees on HSL wheel), widely spaced so that even
// after gentle harmonization toward any dynamic wallpaper primary they can never collide:
//   Saved   ∈ [142°, 162°] (archival emerald green)
//   Working ∈ [208°, 228°] (studio cobalt blue)
//   Failed  ∈ [346°, 6°]   (crimson red; anchors to colorScheme.error when red-ish)
private const val SAVED_HUE = 152f
private const val WORKING_HUE = 218f
private const val FAILED_FALLBACK_HUE = 356f
private const val HARMONIZE_FACTOR = 0.25f
private const val HARMONIZE_MAX_DEGREES = 10f
private const val STATUS_MIN_CONTRAST = 5.0f // Strictly above WCAG AA 4.5:1

private data class StatusColors(
    val accent: Color,
    val container: Color,
    val border: Color,
)

/**
 * Derives the full [StudioPalette] strictly from [colorScheme] and [darkTheme].
 *
 * Surface layering:
 * - Light: canvas = surfaceContainerLow (N96), card = surfaceContainerLowest (N100),
 *   recessed well = surfaceContainer (N94), elevated = surfaceContainerHigh (N92),
 *   disabled = surfaceContainerHighest (N90).
 * - Dark: canvas = surface (N6), card = surfaceContainerLow (N10),
 *   recessed well = surfaceContainerHigh (N17), elevated/disabled = surfaceContainerHighest (N22).
 *
 * Status color strategy:
 * - Uses three fixed, mutually distant semantic hues (Green / Blue / Red) rather than
 *   raw `primary` for "下载中", so green or red wallpapers never cause "下载中" to
 *   collide with "已保存" or "失败".
 * - Each hue is gently harmonized (up to ±10°) toward `colorScheme.primary` (when the
 *   wallpaper has chroma) and its container/border tints are composited over `surfaceCard`
 *   so status badges feel organically tied to the wallpaper palette.
 * - Foreground status text/accent lightness is iteratively verified to guarantee a WCAG
 *   relative luminance contrast ratio >= 5.0:1 (above 4.5:1) against both the status badge
 *   container and `surfaceCard` in light and dark modes alike.
 */
internal fun deriveStudioPalette(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
): StudioPalette {
    val canvas = if (darkTheme) colorScheme.surface else colorScheme.surfaceContainerLow
    val surfaceCard = if (darkTheme) colorScheme.surfaceContainerLow else colorScheme.surfaceContainerLowest
    val surfaceWell = if (darkTheme) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainer
    val surfaceElevated = if (darkTheme) colorScheme.surfaceContainerHighest else colorScheme.surfaceContainerHigh
    val surfaceDisabled = colorScheme.surfaceContainerHighest

    val failedAnchorHue = rgbToHsl(colorScheme.error).let { (h, s, _) ->
        if (s >= 0.2f && (h >= 340f || h <= 20f)) h else FAILED_FALLBACK_HUE
    }

    val saved = deriveStatusColors(
        anchorHue = SAVED_HUE,
        primary = colorScheme.primary,
        surfaceCard = surfaceCard,
        darkTheme = darkTheme,
    )
    val working = deriveStatusColors(
        anchorHue = WORKING_HUE,
        primary = colorScheme.primary,
        surfaceCard = surfaceCard,
        darkTheme = darkTheme,
    )
    val failed = deriveStatusColors(
        anchorHue = failedAnchorHue,
        primary = colorScheme.primary,
        surfaceCard = surfaceCard,
        darkTheme = darkTheme,
    )

    val brandBorder = colorScheme.primary
        .copy(alpha = if (darkTheme) 0.40f else 0.30f)
        .compositeOver(colorScheme.primaryContainer)

    // Keep BrandMark as a crisp matte-dark viewfinder frame harmonized to the wallpaper neutral tone:
    // Light uses inverseSurface (N20) + inverseOnSurface (N95) + inversePrimary (P80);
    // Dark uses surfaceContainerHigh (N17) + onSurface (N90) + primary (P80).
    val brandMarkContainer = if (darkTheme) colorScheme.surfaceContainerHigh else colorScheme.inverseSurface
    val brandMarkRim = if (darkTheme) {
        colorScheme.outlineVariant
    } else {
        colorScheme.inverseOnSurface.copy(alpha = 0.14f).compositeOver(colorScheme.inverseSurface)
    }
    val brandMarkInk = if (darkTheme) colorScheme.onSurface else colorScheme.inverseOnSurface
    val brandMarkTally = if (darkTheme) colorScheme.primary else colorScheme.inversePrimary

    return StudioPalette(
        isDark = darkTheme,
        canvas = canvas,
        surfaceCard = surfaceCard,
        surfaceWell = surfaceWell,
        surfaceElevated = surfaceElevated,
        surfaceDisabled = surfaceDisabled,
        inkPrimary = colorScheme.onSurface,
        inkSecondary = colorScheme.onSurfaceVariant,
        inkTertiary = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        borderSubtle = colorScheme.outlineVariant,
        borderStrong = colorScheme.outline,
        actionPrimary = colorScheme.primary,
        onActionPrimary = colorScheme.onPrimary,
        brandAccent = colorScheme.primary,
        onBrandAccent = colorScheme.onPrimary,
        brandSoft = colorScheme.primaryContainer,
        onBrandSoft = colorScheme.onPrimaryContainer,
        brandBorder = brandBorder,
        brandMarkContainer = brandMarkContainer,
        brandMarkRim = brandMarkRim,
        brandMarkInk = brandMarkInk,
        brandMarkTally = brandMarkTally,
        saved = saved.accent,
        savedContainer = saved.container,
        savedBorder = saved.border,
        working = working.accent,
        workingContainer = working.container,
        workingBorder = working.border,
        failed = failed.accent,
        failedContainer = failed.container,
        failedBorder = failed.border,
        scrim = colorScheme.scrim,
    )
}

private fun deriveStatusColors(
    anchorHue: Float,
    primary: Color,
    surfaceCard: Color,
    darkTheme: Boolean,
): StatusColors {
    val hue = harmonizeHue(anchorHue, primary)
    val tintBase = if (darkTheme) {
        Color.hsl(hue = hue, saturation = 0.62f, lightness = 0.44f)
    } else {
        Color.hsl(hue = hue, saturation = 0.62f, lightness = 0.50f)
    }
    val container = tintBase.copy(alpha = if (darkTheme) 0.18f else 0.13f).compositeOver(surfaceCard)
    val border = tintBase.copy(alpha = if (darkTheme) 0.38f else 0.30f).compositeOver(surfaceCard)

    val saturation = if (darkTheme) 0.78f else 0.74f
    var lightness = if (darkTheme) 0.72f else 0.33f
    var accent = Color.hsl(hue = hue, saturation = saturation, lightness = lightness)

    // Iteratively adjust lightness until WCAG contrast against both badge container
    // and card surface is at least STATUS_MIN_CONTRAST (5.0:1 > AA 4.5:1).
    repeat(48) {
        val onContainer = contrastRatio(accent, container)
        val onCard = contrastRatio(accent, surfaceCard)
        if (minOf(onContainer, onCard) >= STATUS_MIN_CONTRAST) return@repeat
        lightness = if (darkTheme) {
            (lightness + 0.012f).coerceAtMost(0.95f)
        } else {
            (lightness - 0.012f).coerceAtLeast(0.12f)
        }
        accent = Color.hsl(hue = hue, saturation = saturation, lightness = lightness)
    }

    return StatusColors(accent = accent, container = container, border = border)
}

/** Shifts [sourceHue] gently toward [targetPrimary]'s hue without ever losing semantic identity. */
private fun harmonizeHue(sourceHue: Float, targetPrimary: Color): Float {
    val (primaryHue, primarySat, _) = rgbToHsl(targetPrimary)
    if (primarySat < 0.12f) return sourceHue
    val signedDiff = ((primaryHue - sourceHue + 540f) % 360f) - 180f
    val shift = (signedDiff * HARMONIZE_FACTOR).coerceIn(-HARMONIZE_MAX_DEGREES, HARMONIZE_MAX_DEGREES)
    return (sourceHue + shift + 360f) % 360f
}

private data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

private fun rgbToHsl(color: Color): Hsl {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    if (d < 1e-5f) return Hsl(0f, 0f, l)
    val s = d / (1f - abs(2f * l - 1f)).coerceAtLeast(1e-5f)
    val rawHue = when (max) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return Hsl((rawHue + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun contrastRatio(foreground: Color, background: Color): Float {
    val fg = if (foreground.alpha < 1f) foreground.compositeOver(background) else foreground
    val l1 = fg.luminance()
    val l2 = background.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

internal object StudioRadii {
    val xs = 6.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 14.dp
    val card = 18.dp
    val dialog = 22.dp
    val sheet = 24.dp
}

internal object StudioType {
    val monoLabel = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

    val monoCaption = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum",
    )

    val monoUrl = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    )
}

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(StudioRadii.xs),
    small = RoundedCornerShape(StudioRadii.sm),
    medium = RoundedCornerShape(StudioRadii.md),
    large = RoundedCornerShape(StudioRadii.card),
    extraLarge = RoundedCornerShape(StudioRadii.dialog),
)

private val StudioTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.35).sp,
        ),
        titleLarge = base.titleLarge.copy(
            fontSize = 19.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.25).sp,
        ),
        titleMedium = base.titleMedium.copy(
            fontSize = 15.5.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.15).sp,
        ),
        titleSmall = base.titleSmall.copy(
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        bodyLarge = base.bodyLarge.copy(
            fontSize = 15.5.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Normal,
        ),
        bodyMedium = base.bodyMedium.copy(
            fontSize = 14.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Normal,
        ),
        bodySmall = base.bodySmall.copy(
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Normal,
            fontFeatureSettings = "tnum",
        ),
        labelLarge = base.labelLarge.copy(
            fontSize = 14.5.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.sp,
        ),
        labelMedium = base.labelMedium.copy(
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.15.sp,
        ),
        labelSmall = base.labelSmall.copy(
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
        ),
    )
}

internal val LocalStudioPalette = staticCompositionLocalOf {
    deriveStudioPalette(FallbackLightColorScheme, darkTheme = false)
}

@Composable
internal fun DouyinSaveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) FallbackDarkColorScheme else FallbackLightColorScheme
    }
    DouyinSaveThemeWith(
        colorScheme = colorScheme,
        darkTheme = darkTheme,
        content = content,
    )
}

/**
 * Entry point accepting an explicit [colorScheme] so screenshot tests and previews can
 * simulate arbitrary Material You wallpapers without depending on system runtime state.
 */
@Composable
internal fun DouyinSaveThemeWith(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val palette = remember(colorScheme, darkTheme) {
        deriveStudioPalette(colorScheme, darkTheme)
    }
    CompositionLocalProvider(LocalStudioPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content,
        )
    }
}

internal val studioPalette: StudioPalette
    @Composable get() = LocalStudioPalette.current
