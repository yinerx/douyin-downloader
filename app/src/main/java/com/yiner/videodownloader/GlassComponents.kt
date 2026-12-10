package com.yiner.videodownloader

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/**
 * Liquid, slightly bouncy press: scales to 0.965 on a medium-bouncy spring while the glass
 * catches more light (a brief top-weighted gleam). Place it before the glass modifier so the
 * gleam lands on top of the finished surface. [cornerRadius] null means a capsule.
 */
internal fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    cornerRadius: Dp? = null,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val active = pressed && enabled
    val scale by animateFloatAsState(
        targetValue = if (active) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    val gleam by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = if (active) 90 else 260),
        label = "pressGleam",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.drawWithContent {
        drawContent()
        if (gleam > 0.01f) {
            val radius = cornerRadius?.toPx() ?: (size.minDimension / 2f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.20f * gleam),
                    0.45f to Color.White.copy(alpha = 0.07f * gleam),
                    1f to Color.White.copy(alpha = 0.02f * gleam),
                ),
                cornerRadius = CornerRadius(radius.coerceAtMost(size.minDimension / 2f)),
            )
        }
    }
}

internal enum class LiquidButtonKind { Primary, Glass }

/**
 * Full capsule button. [LiquidButtonKind.Primary] is sapphire-tinted liquid glass with an arched
 * top highlight, a bottom reflection and a soft blue glow; [LiquidButtonKind.Glass] is clear glass.
 */
@Composable
internal fun LiquidButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: LiquidButtonKind = LiquidButtonKind.Primary,
    enabled: Boolean = true,
    busy: Boolean = false,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
    backdrop: LiquidBackdrop? = null,
) {
    val palette = liquidPalette
    val interaction = remember { MutableInteractionSource() }
    val primary = kind == LiquidButtonKind.Primary
    val active = enabled || busy
    val fg by animateColorAsState(
        targetValue = when {
            !active -> palette.onDisabled
            primary -> palette.onCta
            else -> palette.inkPrimary
        },
        animationSpec = tween(160),
        label = "liquidButtonInk",
    )
    val tintAlpha by animateFloatAsState(if (primary && active) 1f else 0f, tween(180), label = "liquidButtonTint")
    Row(
        modifier = modifier
            .height(height)
            .pressScale(interaction, enabled = enabled)
            .then(
                if (primary) {
                    Modifier.drawBehind { drawTintedGlass(palette, tintAlpha) }
                } else {
                    Modifier.liquidGlass(palette, height / 2, backdrop, GlassStyle.Clear)
                },
            )
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (primary) Color.White else palette.accent),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp, color = fg)
            Spacer(Modifier.width(9.dp))
        } else if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
        )
    }
}

/** Sapphire CTA body. [amount] fades it into the clear disabled glass. */
private fun DrawScope.drawTintedGlass(palette: LiquidPalette, amount: Float, glow: Boolean = true) {
    val radius = size.height / 2f
    val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius))) }
    // Blue glow beneath.
    if (amount > 0f && glow) {
        val glowColor = palette.ctaGlow.copy(alpha = palette.ctaGlow.alpha * amount)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, glowColor, Color.Transparent), startY = 0f, endY = size.height + 14.dp.toPx()),
            topLeft = Offset(6.dp.toPx(), 5.dp.toPx()),
            size = Size(size.width - 12.dp.toPx(), size.height + 6.dp.toPx()),
            cornerRadius = CornerRadius(radius),
        )
    }
    clipPath(outline) {
        drawRect(palette.disabledFill.copy(alpha = palette.disabledFill.alpha * (1f - amount)))
        if (amount > 0f) {
            drawRect(Brush.verticalGradient(listOf(palette.ctaTop, palette.ctaBottom)), alpha = amount)
            // Inner back-light (stronger in the dark theme).
            drawRect(
                Brush.radialGradient(
                    listOf(palette.ctaGlow.copy(alpha = if (palette.isDark) 0.55f else 0.25f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 1.1f),
                    radius = size.width * 0.55f,
                ),
                alpha = amount,
            )
            // Arched top highlight bar.
            drawOval(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.0f)),
                    startY = 1.5.dp.toPx(),
                    endY = size.height * 0.52f,
                ),
                topLeft = Offset(size.width * 0.06f, 1.5.dp.toPx()),
                size = Size(size.width * 0.88f, size.height * 0.62f),
                alpha = amount,
            )
            // Bottom reflection.
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.32f), Color.Transparent),
                ),
                start = Offset(radius, size.height - 2.dp.toPx()),
                end = Offset(size.width - radius, size.height - 2.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
                alpha = amount,
            )
        }
    }
    drawSpecularRim(palette, radius, strength = 1f)
}

/** Round clear-glass icon button with a convex lens rim. */
@Composable
internal fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    backdrop: LiquidBackdrop? = null,
) {
    val palette = liquidPalette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .pressScale(interaction)
            .liquidGlass(palette, size / 2, backdrop, GlassStyle.Clear)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = palette.accent),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = palette.inkPrimary, modifier = Modifier.size(iconSize))
    }
}

/**
 * Centered glass dialog (28dp). It lives in its own window, so instead of the in-window lens it
 * asks the system for a cross-window blur of the app behind it (Android 12+).
 */
@Composable
internal fun GlassDialog(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = liquidPalette
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BlurBehindWindow(dim = if (palette.isDark) 0.45f else 0.22f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // The dialog window ends at our bounds: leave room for the Panel shadow
                // (26dp blur, 10dp drop) so it is not cut off at the top and bottom.
                .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 36.dp)
                .liquidGlass(palette, LiquidRadii.dialog, style = GlassStyle.Panel)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun BlurBehindWindow(dim: Float) {
    val view = LocalView.current
    val radius = with(LocalDensity.current) { 22.dp.roundToPx() }
    // Keyed on dim too: the activity handles uiMode itself, so a light/dark switch recomposes an
    // open dialog instead of recreating it.
    DisposableEffect(view, dim, radius) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            window.setDimAmount(dim)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = radius }
            }
        }
        onDispose { }
    }
}

/**
 * Floating glass sheet: a modal bottom sheet whose panel is inset from the screen edges with
 * fully rounded corners, like iOS 26 sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = liquidPalette
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        contentColor = palette.inkPrimary,
        tonalElevation = 0.dp,
        scrimColor = palette.scrim,
        shape = RoundedCornerShape(LiquidRadii.sheet),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                // Near full screen, as in the G6 mockup: the panel starts 120dp from the top of the
                // screen (just below the gear button), leaving the dimmed 记录 title visible.
                .padding(top = 120.dp)
                .navigationBarsPadding()
                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                .liquidGlass(palette, LiquidRadii.sheet, style = GlassStyle.Panel)
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHandle()
            content()
        }
    }
}

@Composable
private fun SheetHandle() {
    val palette = liquidPalette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(5.dp)
                .drawBehind {
                    drawRoundRect(palette.inkTertiary.copy(alpha = 0.45f), cornerRadius = CornerRadius(size.height / 2))
                },
        )
    }
}

/**
 * The round green go button inside a glass capsule: tinted liquid glass with an arched top
 * highlight. [ring] draws a progress ring around it while a download runs ([progress] null spins).
 */
@Composable
internal fun GlassGoButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    ring: Boolean = false,
    progress: Float? = null,
    muted: Boolean = false,
    size: Dp = 50.dp,
) {
    val palette = liquidPalette
    val interaction = remember { MutableInteractionSource() }
    val tint by animateFloatAsState(if (enabled && !muted) 1f else 0f, tween(180), label = "goTint")
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pressScale(interaction, enabled = enabled, pressedScale = 0.92f)
                .drawBehind {
                    // Round button: a tight contact shadow instead of the capsule's long under-glow.
                    drawCircle(Color.Black.copy(alpha = if (palette.isDark) 0.35f else 0.12f * tint + 0.04f), radius = this.size.minDimension / 2f + 1.dp.toPx(), center = center.copy(y = center.y + 1.5.dp.toPx()))
                    drawTintedGlass(palette, tint, glow = false)
                }
                .clip(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(color = Color.White),
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {
            val fg = when {
                muted -> palette.inkPrimary
                enabled -> palette.onCta
                else -> palette.onDisabled
            }
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.2.dp, color = fg)
            } else {
                Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (muted) 20.dp else 24.dp))
            }
        }
        if (ring) {
            val ringColor = palette.working.rim
            if (progress != null) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 3.dp,
                    color = ringColor,
                    trackColor = Color.Transparent,
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.fillMaxSize(), strokeWidth = 3.dp, color = ringColor)
            }
        }
    }
}

/** Round glass check used in pickers: clear glass when off, green tinted glass when on. */
@Composable
internal fun GlassCheck(checked: Boolean, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val palette = liquidPalette
    val tint by animateFloatAsState(if (checked) 1f else 0f, tween(150), label = "checkTint")
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val r = this.size.minDimension / 2f
                if (tint < 1f) {
                    drawCircle(Color.White.copy(alpha = (if (palette.isDark) 0.10f else 0.55f) * (1f - tint)))
                    drawCircle(
                        color = palette.inkTertiary.copy(alpha = 0.55f * (1f - tint)),
                        radius = r - 0.75.dp.toPx(),
                        style = Stroke(1.5.dp.toPx()),
                    )
                }
                if (tint > 0f) drawTintedGlass(palette, tint, glow = false)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(AppIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}
