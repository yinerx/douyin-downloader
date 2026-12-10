package com.yiner.videodownloader

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Semantic colours of one status (已保存 / 下载中 / 失败) rendered as a tinted liquid-glass capsule. */
@Immutable
internal data class StatusTint(
    /** Capsule fill, top → bottom. */
    val fillTop: Color,
    val fillBottom: Color,
    /** Capsule text and icon. Checked against the fill for WCAG ≥ 4.5:1. */
    val onFill: Color,
    /** Coloured rim (dark theme) / glow tone. */
    val rim: Color,
    /** The status colour used as text on a plain glass card (failure reason, progress label). */
    val ink: Color,
)

/**
 * G6「时间线输入」tokens. Content (timeline, sheets, dialogs) is solid; only controls are glass.
 * Two hand-tuned palettes follow the system light / dark mode. No dynamic colour.
 */
@Immutable
internal data class LiquidPalette(
    val isDark: Boolean,
    /** Screen background, solid. */
    val background: Color,
    /** Sheets, dialogs, menus: solid content surfaces. */
    val card: Color,
    /** Hairline separators. */
    val line: Color,
    // Ink
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    // Glass body over the refracted backdrop (API 31+) and the denser fallback body (API 26–30)
    val glassTop: Color,
    val glassBottom: Color,
    val fallbackTop: Color,
    val fallbackBottom: Color,
    /** GlassStyle.Panel body: dialogs and sheets are solid cards. */
    val panelTop: Color,
    val panelBottom: Color,
    // Directional specular rim: brightest at top-left, secondary at bottom-right, soft at the waist.
    val rimBright: Color,
    val rimSide: Color,
    val rimSecondary: Color,
    val sheen: Color,
    val edgeTint: Color,
    val shadow: Color,
    // Accents
    val accent: Color,
    val ctaTop: Color,
    val ctaBottom: Color,
    val ctaGlow: Color,
    val onCta: Color,
    val disabledFill: Color,
    val onDisabled: Color,
    val saved: StatusTint,
    val working: StatusTint,
    val failed: StatusTint,
    val scrim: Color,
)

/** Light: warm paper white, iOS system green go button. */
internal val DaylightPalette = LiquidPalette(
    isDark = false,
    background = Color(0xFFF7F6F3),
    card = Color(0xFFFFFFFF),
    line = Color(0xFF3C3C43).copy(alpha = 0.14f),
    inkPrimary = Color(0xFF1C1C1E),
    inkSecondary = Color(0xFF6C6C70),
    inkTertiary = Color(0xFF8A8A8E),
    glassTop = Color.White.copy(alpha = 0.58f),
    glassBottom = Color.White.copy(alpha = 0.44f),
    fallbackTop = Color.White.copy(alpha = 0.90f),
    fallbackBottom = Color(0xFFFBFBFA).copy(alpha = 0.86f),
    panelTop = Color(0xFFFFFFFF),
    panelBottom = Color(0xFFFFFFFF),
    rimBright = Color.White.copy(alpha = 0.98f),
    rimSide = Color.White.copy(alpha = 0.30f),
    rimSecondary = Color.White.copy(alpha = 0.80f),
    sheen = Color.White.copy(alpha = 0.22f),
    edgeTint = Color.White.copy(alpha = 0.16f),
    shadow = Color(0xFF000000).copy(alpha = 0.10f),
    accent = Color(0xFF248A3D),
    ctaTop = Color(0xFF3FD068).copy(alpha = 0.96f),
    ctaBottom = Color(0xFF2CB04F).copy(alpha = 0.96f),
    ctaGlow = Color(0xFF34C759).copy(alpha = 0.40f),
    onCta = Color.White,
    disabledFill = Color(0xFF787880).copy(alpha = 0.20f),
    onDisabled = Color(0xFF8A8A8E),
    // Fills deepened just enough for white 11.5sp text to stay above 4.5:1.
    saved = StatusTint(
        fillTop = Color(0xFF1E7F35),
        fillBottom = Color(0xFF1A7330),
        onFill = Color.White,
        rim = Color(0xFF34C759),
        ink = Color(0xFF1E7F35),
    ),
    working = StatusTint(
        fillTop = Color(0xFFA35400),
        fillBottom = Color(0xFF944C00),
        onFill = Color.White,
        rim = Color(0xFFFF9F0A),
        ink = Color(0xFF9A5000),
    ),
    failed = StatusTint(
        fillTop = Color(0xFFD70015),
        fillBottom = Color(0xFFC20013),
        onFill = Color.White,
        rim = Color(0xFFFF3B30),
        ink = Color(0xFFD70015),
    ),
    scrim = Color.Black.copy(alpha = 0.30f),
)

/** Dark: near-black, iOS dark green go button. */
internal val ObsidianPalette = LiquidPalette(
    isDark = true,
    background = Color(0xFF0E0E0F),
    card = Color(0xFF1C1C1E),
    line = Color.White.copy(alpha = 0.12f),
    inkPrimary = Color(0xFFF5F5F7),
    inkSecondary = Color(0xFF98989F),
    inkTertiary = Color(0xFF7C7C82),
    glassTop = Color(0xFF48484E).copy(alpha = 0.56f),
    glassBottom = Color(0xFF3A3A40).copy(alpha = 0.48f),
    fallbackTop = Color(0xFF2E2E32).copy(alpha = 0.94f),
    fallbackBottom = Color(0xFF26262A).copy(alpha = 0.92f),
    panelTop = Color(0xFF1C1C1E),
    panelBottom = Color(0xFF1C1C1E),
    rimBright = Color.White.copy(alpha = 0.50f),
    rimSide = Color.White.copy(alpha = 0.08f),
    rimSecondary = Color.White.copy(alpha = 0.26f),
    sheen = Color.White.copy(alpha = 0.07f),
    edgeTint = Color.White.copy(alpha = 0.05f),
    shadow = Color(0xFF000000).copy(alpha = 0.50f),
    accent = Color(0xFF30D158),
    ctaTop = Color(0xFF36D660).copy(alpha = 0.96f),
    ctaBottom = Color(0xFF26AE48).copy(alpha = 0.96f),
    ctaGlow = Color(0xFF30D158).copy(alpha = 0.36f),
    onCta = Color.White,
    disabledFill = Color.White.copy(alpha = 0.10f),
    onDisabled = Color(0xFF7C7C82),
    saved = StatusTint(
        fillTop = Color(0xFF0F3D1E),
        fillBottom = Color(0xFF0B3118),
        onFill = Color(0xFF30D158),
        rim = Color(0xFF30D158),
        ink = Color(0xFF30D158),
    ),
    working = StatusTint(
        fillTop = Color(0xFF4A2E00),
        fillBottom = Color(0xFF3D2600),
        onFill = Color(0xFFFF9F0A),
        rim = Color(0xFFFF9F0A),
        ink = Color(0xFFFF9F0A),
    ),
    failed = StatusTint(
        fillTop = Color(0xFF4A1210),
        fillBottom = Color(0xFF3D0E0C),
        onFill = Color(0xFFFF6961),
        rim = Color(0xFFFF453A),
        ink = Color(0xFFFF6961),
    ),
    scrim = Color.Black.copy(alpha = 0.55f),
)

/** WCAG 2.1 contrast ratio. Translucent foregrounds are composited over [background] first. */
internal fun contrastRatio(foreground: Color, background: Color): Float {
    val fg = if (foreground.alpha < 1f) foreground.compositeOver(background) else foreground
    val l1 = fg.luminance()
    val l2 = background.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

internal object LiquidRadii {
    val chip = 10.dp
    val thumb = 14.dp
    val well = 16.dp
    val tile = 18.dp
    val row = 22.dp
    val card = 26.dp
    val dialog = 28.dp
    val sheet = 32.dp
}

internal object LiquidType {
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

private val LiquidShapes = Shapes(
    extraSmall = RoundedCornerShape(LiquidRadii.chip),
    small = RoundedCornerShape(LiquidRadii.thumb),
    medium = RoundedCornerShape(LiquidRadii.well),
    large = RoundedCornerShape(LiquidRadii.row),
    extraLarge = RoundedCornerShape(LiquidRadii.dialog),
)

private val LiquidTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(
            fontSize = 34.sp,
            lineHeight = 41.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
        ),
        titleLarge = base.titleLarge.copy(
            fontSize = 19.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.25).sp,
        ),
        titleMedium = base.titleMedium.copy(
            fontSize = 16.5.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.15).sp,
        ),
        titleSmall = base.titleSmall.copy(
            fontSize = 15.5.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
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
            lineHeight = 17.sp,
            fontWeight = FontWeight.Normal,
            fontFeatureSettings = "tnum",
        ),
        labelLarge = base.labelLarge.copy(
            fontSize = 15.5.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.1.sp,
        ),
        labelMedium = base.labelMedium.copy(
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.sp,
        ),
        labelSmall = base.labelSmall.copy(
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.15.sp,
        ),
    )
}

/** Material 3 defaults (switch, menus, text selection) tuned to the palette. */
private fun materialScheme(p: LiquidPalette): ColorScheme = if (p.isDark) {
    darkColorScheme(
        primary = p.accent,
        onPrimary = Color.Black,
        background = p.background,
        onBackground = p.inkPrimary,
        surface = p.card,
        onSurface = p.inkPrimary,
        surfaceVariant = Color(0xFF2C2C2E),
        onSurfaceVariant = p.inkSecondary,
        surfaceContainer = p.card,
        surfaceContainerHigh = p.card,
        outline = Color(0xFF48484A),
        outlineVariant = Color(0xFF38383A),
        error = p.failed.ink,
        scrim = Color.Black,
    )
} else {
    lightColorScheme(
        primary = p.accent,
        onPrimary = Color.White,
        background = p.background,
        onBackground = p.inkPrimary,
        surface = p.card,
        onSurface = p.inkPrimary,
        surfaceVariant = Color(0xFFEFEEEA),
        onSurfaceVariant = p.inkSecondary,
        surfaceContainer = p.card,
        surfaceContainerHigh = p.card,
        outline = Color(0xFFC6C6C8),
        outlineVariant = Color(0xFFE2E1DD),
        error = p.failed.ink,
        scrim = Color.Black,
    )
}

internal val LocalLiquidPalette = staticCompositionLocalOf { DaylightPalette }

private val DaylightScheme = materialScheme(DaylightPalette)
private val ObsidianScheme = materialScheme(ObsidianPalette)

/** Follows the system light / dark mode; there is no in-app switch. */
@Composable
internal fun DouyinSaveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) ObsidianPalette else DaylightPalette
    CompositionLocalProvider(LocalLiquidPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) ObsidianScheme else DaylightScheme,
            typography = LiquidTypography,
            shapes = LiquidShapes,
            content = content,
        )
    }
}

internal val liquidPalette: LiquidPalette
    @Composable get() = LocalLiquidPalette.current
