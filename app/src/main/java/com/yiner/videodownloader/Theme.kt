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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Editorial darkroom & archival paper design system ("影匣 · Frame & Paper").
 * Warm paper surfaces and monolith carbon ink in light mode; matte obsidian and
 * chalk ink in dark mode; disciplined cine signal orange for active focal accents.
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

private val LightStudioPalette = StudioPalette(
    isDark = false,
    canvas = Color(0xFFF4F1EA),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceWell = Color(0xFFECE8DF),
    surfaceElevated = Color(0xFFE6E1D6),
    surfaceDisabled = Color(0xFFDDD8CC),
    inkPrimary = Color(0xFF161513),
    inkSecondary = Color(0xFF635F56),
    inkTertiary = Color(0xFF8E897E),
    borderSubtle = Color(0xFFE3DDD1),
    borderStrong = Color(0xFFC4BDB0),
    actionPrimary = Color(0xFF161513),
    onActionPrimary = Color(0xFFFAF8F4),
    brandAccent = Color(0xFFD94E1F),
    onBrandAccent = Color(0xFFFFFFFF),
    brandSoft = Color(0xFFFCECE5),
    onBrandSoft = Color(0xFF8F2D0B),
    brandBorder = Color(0xFFF3C5B3),
    saved = Color(0xFF13734C),
    savedContainer = Color(0xFFE3F3EC),
    savedBorder = Color(0xFFBBE0CF),
    working = Color(0xFF1C5CC9),
    workingContainer = Color(0xFFE5EFFD),
    workingBorder = Color(0xFFBFD6FA),
    failed = Color(0xFFC42838),
    failedContainer = Color(0xFFFCE8EA),
    failedBorder = Color(0xFFF5C1C7),
    scrim = Color(0xFF141311),
)

private val DarkStudioPalette = StudioPalette(
    isDark = true,
    canvas = Color(0xFF0E0E0D),
    surfaceCard = Color(0xFF171715),
    surfaceWell = Color(0xFF201F1C),
    surfaceElevated = Color(0xFF282723),
    surfaceDisabled = Color(0xFF2E2D29),
    inkPrimary = Color(0xFFF2EFE9),
    inkSecondary = Color(0xFF9D988E),
    inkTertiary = Color(0xFF6E6A61),
    borderSubtle = Color(0xFF2A2925),
    borderStrong = Color(0xFF43413B),
    actionPrimary = Color(0xFFF2EFE9),
    onActionPrimary = Color(0xFF141311),
    brandAccent = Color(0xFFFF6E3D),
    onBrandAccent = Color(0xFF1C0B05),
    brandSoft = Color(0xFF331B12),
    onBrandSoft = Color(0xFFFFB599),
    brandBorder = Color(0xFF5C2E1E),
    saved = Color(0xFF4ED49A),
    savedContainer = Color(0xFF112B20),
    savedBorder = Color(0xFF1E4D39),
    working = Color(0xFF6AA6FF),
    workingContainer = Color(0xFF13233D),
    workingBorder = Color(0xFF233F6B),
    failed = Color(0xFFFF6E7C),
    failedContainer = Color(0xFF36151B),
    failedBorder = Color(0xFF5E242E),
    scrim = Color(0xFF000000),
)

private val LightColors = lightColorScheme(
    primary = LightStudioPalette.brandAccent,
    onPrimary = LightStudioPalette.onBrandAccent,
    primaryContainer = LightStudioPalette.brandSoft,
    onPrimaryContainer = LightStudioPalette.onBrandSoft,
    secondary = LightStudioPalette.working,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = LightStudioPalette.workingContainer,
    onSecondaryContainer = LightStudioPalette.working,
    tertiary = LightStudioPalette.saved,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = LightStudioPalette.savedContainer,
    onTertiaryContainer = LightStudioPalette.saved,
    background = LightStudioPalette.canvas,
    onBackground = LightStudioPalette.inkPrimary,
    surface = LightStudioPalette.canvas,
    onSurface = LightStudioPalette.inkPrimary,
    surfaceVariant = LightStudioPalette.surfaceWell,
    onSurfaceVariant = LightStudioPalette.inkSecondary,
    surfaceContainerLowest = LightStudioPalette.surfaceCard,
    surfaceContainerLow = LightStudioPalette.surfaceCard,
    surfaceContainer = LightStudioPalette.surfaceWell,
    surfaceContainerHigh = LightStudioPalette.surfaceElevated,
    surfaceContainerHighest = LightStudioPalette.surfaceDisabled,
    outline = LightStudioPalette.borderStrong,
    outlineVariant = LightStudioPalette.borderSubtle,
    error = LightStudioPalette.failed,
    onError = Color(0xFFFFFFFF),
    errorContainer = LightStudioPalette.failedContainer,
    onErrorContainer = LightStudioPalette.failed,
    inverseSurface = Color(0xFF1E1D1A),
    inverseOnSurface = Color(0xFFF5F2EB),
    inversePrimary = Color(0xFFFF8357),
    scrim = LightStudioPalette.scrim,
)

private val DarkColors = darkColorScheme(
    primary = DarkStudioPalette.brandAccent,
    onPrimary = DarkStudioPalette.onBrandAccent,
    primaryContainer = DarkStudioPalette.brandSoft,
    onPrimaryContainer = DarkStudioPalette.onBrandSoft,
    secondary = DarkStudioPalette.working,
    onSecondary = Color(0xFF091B36),
    secondaryContainer = DarkStudioPalette.workingContainer,
    onSecondaryContainer = DarkStudioPalette.working,
    tertiary = DarkStudioPalette.saved,
    onTertiary = Color(0xFF06291B),
    tertiaryContainer = DarkStudioPalette.savedContainer,
    onTertiaryContainer = DarkStudioPalette.saved,
    background = DarkStudioPalette.canvas,
    onBackground = DarkStudioPalette.inkPrimary,
    surface = DarkStudioPalette.canvas,
    onSurface = DarkStudioPalette.inkPrimary,
    surfaceVariant = DarkStudioPalette.surfaceWell,
    onSurfaceVariant = DarkStudioPalette.inkSecondary,
    surfaceContainerLowest = DarkStudioPalette.canvas,
    surfaceContainerLow = DarkStudioPalette.surfaceCard,
    surfaceContainer = DarkStudioPalette.surfaceWell,
    surfaceContainerHigh = DarkStudioPalette.surfaceElevated,
    surfaceContainerHighest = DarkStudioPalette.surfaceDisabled,
    outline = DarkStudioPalette.borderStrong,
    outlineVariant = DarkStudioPalette.borderSubtle,
    error = DarkStudioPalette.failed,
    onError = Color(0xFF3D0A10),
    errorContainer = DarkStudioPalette.failedContainer,
    onErrorContainer = DarkStudioPalette.failed,
    inverseSurface = Color(0xFFEDEAE3),
    inverseOnSurface = Color(0xFF171614),
    inversePrimary = Color(0xFFC94115),
    scrim = DarkStudioPalette.scrim,
)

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

internal val LocalStudioPalette = staticCompositionLocalOf { LightStudioPalette }

@Composable
internal fun DouyinSaveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkStudioPalette else LightStudioPalette
    val colors: ColorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalStudioPalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content,
        )
    }
}

internal val studioPalette: StudioPalette
    @Composable get() = LocalStudioPalette.current
