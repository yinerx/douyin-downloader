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
 * Liquid Glass tokens. Two hand-tuned palettes follow the system light / dark mode:
 * 方案一「晴空琉璃」(light) and 方案二「深海极光」(dark). No dynamic colour.
 */
@Immutable
internal data class LiquidPalette(
    val isDark: Boolean,
    // Ambient silk backdrop
    val canvas: List<Color>,
    val ribbons: List<Color>,
    val silk: Color,
    // Ink
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    // Glass body over the refracted backdrop (API 33+) and the richer fallback body (API 26–32)
    val glassTop: Color,
    val glassBottom: Color,
    val fallbackTop: Color,
    val fallbackBottom: Color,
    /** Dialogs and sheets live in their own window and cannot sample the backdrop: denser body. */
    val panelTop: Color,
    val panelBottom: Color,
    // Directional specular rim: brightest at top-left, secondary at bottom-right, soft at the waist.
    val rimBright: Color,
    val rimSide: Color,
    val rimSecondary: Color,
    val sheen: Color,
    val edgeTint: Color,
    val shadow: Color,
    // Recessed wells (text field, link preview)
    val wellFill: Color,
    val wellShade: Color,
    val wellLight: Color,
    // Accents
    val accent: Color,
    val ctaTop: Color,
    val ctaBottom: Color,
    val ctaGlow: Color,
    val onCta: Color,
    val disabledFill: Color,
    val onDisabled: Color,
    val progressStart: Color,
    val progressEnd: Color,
    val saved: StatusTint,
    val working: StatusTint,
    val failed: StatusTint,
    val scrim: Color,
)

internal val DaylightPalette = LiquidPalette(
    isDark = false,
    canvas = listOf(Color(0xFFF5F9FF), Color(0xFFEAF2FC), Color(0xFFF2F7FF)),
    ribbons = listOf(
        Color(0xFF5CC8FF).copy(alpha = 0.46f), // 天青
        Color(0xFF4B9BFF).copy(alpha = 0.36f), // 亮湖蓝
        Color(0xFF9E95FF).copy(alpha = 0.30f), // 淡薰衣草紫
    ),
    silk = Color.White.copy(alpha = 0.62f),
    inkPrimary = Color(0xFF0B1526),
    inkSecondary = Color(0xFF4E5D73),
    inkTertiary = Color(0xFF66768C),
    glassTop = Color.White.copy(alpha = 0.40f),
    glassBottom = Color.White.copy(alpha = 0.24f),
    fallbackTop = Color.White.copy(alpha = 0.58f),
    fallbackBottom = Color.White.copy(alpha = 0.36f),
    panelTop = Color(0xFFF9FCFF).copy(alpha = 0.94f),
    panelBottom = Color(0xFFEFF6FF).copy(alpha = 0.90f),
    rimBright = Color.White.copy(alpha = 0.96f),
    rimSide = Color.White.copy(alpha = 0.22f),
    rimSecondary = Color(0xFFD8ECFF).copy(alpha = 0.78f),
    sheen = Color.White.copy(alpha = 0.14f),
    edgeTint = Color(0xFF7DD3FC).copy(alpha = 0.16f),
    shadow = Color(0xFF1E50A0).copy(alpha = 0.11f),
    wellFill = Color(0xFF1E3A64).copy(alpha = 0.045f),
    wellShade = Color(0xFF1E3A64).copy(alpha = 0.10f),
    wellLight = Color.White.copy(alpha = 0.85f),
    accent = Color(0xFF2F7CF6),
    ctaTop = Color(0xFF5AA6FF).copy(alpha = 0.92f),
    ctaBottom = Color(0xFF2F7CF6).copy(alpha = 0.90f),
    ctaGlow = Color(0xFF2F7CF6).copy(alpha = 0.30f),
    onCta = Color.White,
    disabledFill = Color.White.copy(alpha = 0.45f),
    onDisabled = Color(0xFF8593A6),
    progressStart = Color(0xFF38BDF8),
    progressEnd = Color(0xFF2563EB),
    // Fills are the spec hues deepened just enough for white 11.5sp text to stay above 4.5:1.
    saved = StatusTint(
        fillTop = Color(0xFF0B8052),
        fillBottom = Color(0xFF086B45),
        onFill = Color.White,
        rim = Color(0xFF12A86E),
        ink = Color(0xFF0A7A4F),
    ),
    working = StatusTint(
        fillTop = Color(0xFF2470E8),
        fillBottom = Color(0xFF1A5FD6),
        onFill = Color.White,
        rim = Color(0xFF2D7FF9),
        ink = Color(0xFF1A5FD6),
    ),
    failed = StatusTint(
        fillTop = Color(0xFFD3304A),
        fillBottom = Color(0xFFC42A3F),
        onFill = Color.White,
        rim = Color(0xFFE53E52),
        ink = Color(0xFFC42A3F),
    ),
    scrim = Color(0xFF0B1526).copy(alpha = 0.28f),
)

internal val ObsidianPalette = LiquidPalette(
    isDark = true,
    canvas = listOf(Color(0xFF040710), Color(0xFF081020), Color(0xFF050914)),
    ribbons = listOf(
        Color(0xFF00D8EC).copy(alpha = 0.34f), // 极光青
        Color(0xFF1A5BFF).copy(alpha = 0.42f), // 电光钴蓝
        Color(0xFF4928D4).copy(alpha = 0.30f), // 深邃靛紫
    ),
    silk = Color(0xFF8CE8FF).copy(alpha = 0.36f),
    inkPrimary = Color(0xFFF8FAFC),
    inkSecondary = Color(0xFF94A3B8),
    inkTertiary = Color(0xFF7A8BA3),
    glassTop = Color(0xFF16203A).copy(alpha = 0.46f),
    glassBottom = Color(0xFF0C1426).copy(alpha = 0.34f),
    fallbackTop = Color(0xFF162034).copy(alpha = 0.52f),
    fallbackBottom = Color(0xFF162034).copy(alpha = 0.28f),
    panelTop = Color(0xFF141E34).copy(alpha = 0.95f),
    panelBottom = Color(0xFF0B1326).copy(alpha = 0.93f),
    rimBright = Color(0xFFE8F6FF).copy(alpha = 0.82f),
    rimSide = Color(0xFF7AB8FF).copy(alpha = 0.14f),
    rimSecondary = Color(0xFF8CE8FF).copy(alpha = 0.55f),
    sheen = Color(0xFFCFE8FF).copy(alpha = 0.08f),
    edgeTint = Color(0xFF22D3EE).copy(alpha = 0.12f),
    shadow = Color(0xFF000000).copy(alpha = 0.45f),
    wellFill = Color(0xFF02050C).copy(alpha = 0.40f),
    wellShade = Color.Black.copy(alpha = 0.35f),
    wellLight = Color(0xFF8CE8FF).copy(alpha = 0.16f),
    accent = Color(0xFF38BDF8),
    ctaTop = Color(0xFF1D86FF).copy(alpha = 0.94f),
    ctaBottom = Color(0xFF0E55E8).copy(alpha = 0.92f),
    ctaGlow = Color(0xFF38BDF8).copy(alpha = 0.34f),
    onCta = Color.White,
    disabledFill = Color.White.copy(alpha = 0.07f),
    onDisabled = Color(0xFF64748B),
    progressStart = Color(0xFF22D3EE),
    progressEnd = Color(0xFF3B82F6),
    saved = StatusTint(
        fillTop = Color(0xFF0E3B2A).copy(alpha = 0.86f),
        fillBottom = Color(0xFF082A1E).copy(alpha = 0.86f),
        onFill = Color(0xFF4ADE80),
        rim = Color(0xFF4ADE80).copy(alpha = 0.70f),
        ink = Color(0xFF4ADE80),
    ),
    working = StatusTint(
        fillTop = Color(0xFF0B3550).copy(alpha = 0.88f),
        fillBottom = Color(0xFF07253D).copy(alpha = 0.88f),
        onFill = Color(0xFF22D3EE),
        rim = Color(0xFF0EA5E9).copy(alpha = 0.80f),
        ink = Color(0xFF22D3EE),
    ),
    failed = StatusTint(
        fillTop = Color(0xFF4A1420).copy(alpha = 0.86f),
        fillBottom = Color(0xFF350D17).copy(alpha = 0.86f),
        onFill = Color(0xFFFB7185),
        rim = Color(0xFFFB7185).copy(alpha = 0.70f),
        ink = Color(0xFFFB7185),
    ),
    scrim = Color.Black.copy(alpha = 0.50f),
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
            fontSize = 23.sp,
            lineHeight = 29.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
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

/** Material 3 defaults (switch, menus, text selection) tuned to the glass palette. */
private fun materialScheme(p: LiquidPalette): ColorScheme {
    val surface = p.panelTop.copy(alpha = 1f)
    return if (p.isDark) {
        darkColorScheme(
            primary = p.accent,
            onPrimary = Color(0xFF04121F),
            primaryContainer = Color(0xFF0B3550),
            onPrimaryContainer = Color(0xFFD7F2FF),
            background = p.canvas[1],
            onBackground = p.inkPrimary,
            surface = surface,
            onSurface = p.inkPrimary,
            surfaceVariant = Color(0xFF1B2640),
            onSurfaceVariant = p.inkSecondary,
            surfaceContainer = surface,
            surfaceContainerHigh = surface,
            outline = Color(0xFF3A4A66),
            outlineVariant = Color(0xFF243250),
            error = p.failed.ink,
            scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = p.accent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCEBFF),
            onPrimaryContainer = Color(0xFF0B3B8C),
            background = p.canvas[1],
            onBackground = p.inkPrimary,
            surface = surface,
            onSurface = p.inkPrimary,
            surfaceVariant = Color(0xFFE3EDFA),
            onSurfaceVariant = p.inkSecondary,
            surfaceContainer = surface,
            surfaceContainerHigh = surface,
            outline = Color(0xFFB9C8DC),
            outlineVariant = Color(0xFFD8E3F1),
            error = p.failed.ink,
            scrim = Color.Black,
        )
    }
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
