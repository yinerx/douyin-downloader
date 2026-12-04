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

/** A Liquid Glass card that refracts [backdrop]. */
@Composable
internal fun GlassCard(
    backdrop: LiquidBackdrop?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LiquidRadii.card,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    verticalSpacing: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = liquidPalette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(palette, cornerRadius, backdrop)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content,
    )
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
private fun DrawScope.drawTintedGlass(palette: LiquidPalette, amount: Float) {
    val radius = size.height / 2f
    val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius))) }
    // Blue glow beneath.
    if (amount > 0f) {
        val glow = palette.ctaGlow.copy(alpha = palette.ctaGlow.alpha * amount)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, glow, Color.Transparent), startY = 0f, endY = size.height + 14.dp.toPx()),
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

/** Small clear-glass capsule chip, e.g. 「粘贴」/「清空」. */
@Composable
internal fun GlassChip(
    icon: ImageVector?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    backdrop: LiquidBackdrop? = null,
) {
    val palette = liquidPalette
    val interaction = remember { MutableInteractionSource() }
    val fg = when {
        !enabled -> palette.onDisabled
        emphasized -> palette.accent
        else -> palette.inkSecondary
    }
    Row(
        modifier = modifier
            .height(34.dp)
            .pressScale(interaction, enabled = enabled)
            .liquidGlass(palette, 17.dp, backdrop, GlassStyle.Clear)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = fg),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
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

/** Tinted liquid-glass status capsule: 已保存 / 下载中 / 失败. */
@Composable
internal fun StatusCapsule(
    tint: StatusTint,
    label: String,
    modifier: Modifier = Modifier,
    pulsing: Boolean = false,
) {
    val palette = liquidPalette
    Row(
        modifier = modifier
            .height(24.dp)
            .drawBehind {
                val radius = size.height / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(tint.fillTop, tint.fillBottom)),
                    cornerRadius = CornerRadius(radius),
                )
                if (palette.isDark) {
                    val w = 1.dp.toPx()
                    drawRoundRect(
                        color = tint.rim,
                        topLeft = Offset(w / 2, w / 2),
                        size = Size(size.width - w, size.height - w),
                        cornerRadius = CornerRadius(radius - w / 2),
                        style = Stroke(w),
                    )
                } else {
                    // Glassy top gloss on the saturated light-theme capsule.
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                            endY = size.height * 0.55f,
                        ),
                        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                        size = Size(size.width - 2.dp.toPx(), size.height * 0.5f),
                        cornerRadius = CornerRadius(radius),
                    )
                    drawSpecularRim(palette, radius, strength = 0.8f)
                }
            }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (pulsing) PulsingDot(color = tint.onFill, size = 5.dp)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint.onFill, maxLines = 1)
    }
}

/**
 * Liquid progress bar: recessed clear glass tube with a glowing gradient liquid column and a
 * bright meniscus at the leading edge. `null` progress sweeps an indeterminate slug.
 */
@Composable
internal fun LiquidProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    height: Dp = 7.dp,
) {
    val palette = liquidPalette
    val animated by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "liquidProgress",
    )
    val sweep = if (progress == null) {
        val infinite = rememberInfiniteTransition(label = "liquidSweep")
        infinite.animateFloat(
            initialValue = -0.4f,
            targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Restart),
            label = "liquidSweepPosition",
        ).value
    } else {
        null
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val r = size.height / 2f
        // Recessed tube.
        drawRoundRect(color = palette.wellFill.copy(alpha = palette.wellFill.alpha * 2.2f), cornerRadius = CornerRadius(r))
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(palette.wellShade, Color.Transparent), endY = size.height * 0.6f),
            cornerRadius = CornerRadius(r),
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, palette.wellLight)),
            cornerRadius = CornerRadius(r),
            style = Stroke(0.75.dp.toPx()),
        )
        val (start, width) = if (sweep != null) {
            sweep * size.width to size.width * 0.38f
        } else {
            0f to (size.width * animated).coerceAtLeast(size.height)
        }
        val left = start.coerceAtLeast(0f)
        val right = (start + width).coerceAtMost(size.width)
        if (right <= left) return@Canvas
        val column = Size(right - left, size.height)
        val liquid = Brush.horizontalGradient(listOf(palette.progressStart, palette.progressEnd), startX = 0f, endX = size.width)
        // Glow.
        drawRoundRect(
            brush = liquid,
            topLeft = Offset(left, -size.height * 0.35f),
            size = Size(column.width, size.height * 1.7f),
            cornerRadius = CornerRadius(r * 1.7f),
            alpha = 0.22f,
        )
        drawRoundRect(brush = liquid, topLeft = Offset(left, 0f), size = column, cornerRadius = CornerRadius(r))
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), endY = size.height * 0.55f),
            topLeft = Offset(left + r * 0.5f, size.height * 0.12f),
            size = Size((column.width - r).coerceAtLeast(0f), size.height * 0.36f),
            cornerRadius = CornerRadius(r),
        )
        // Meniscus glow point.
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.9f), palette.progressStart.copy(alpha = 0.5f), Color.Transparent),
                center = Offset(right - r, size.height / 2f),
                radius = size.height * 1.3f,
            ),
            radius = size.height * 1.3f,
            center = Offset(right - r, size.height / 2f),
        )
    }
}

/** Breathing live indicator. */
@Composable
internal fun PulsingDot(
    color: Color,
    size: Dp = 6.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "pulse")
    val alpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 850, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    Canvas(modifier = modifier.size(size)) {
        drawCircle(color = color.copy(alpha = color.alpha * alpha * 0.35f), radius = this.size.minDimension)
        drawCircle(color = color.copy(alpha = color.alpha * alpha))
    }
}

/** Round liquid check badge used in pickers. */
@Composable
internal fun GlassCheckBadge(
    state: ToggleableState,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    val palette = liquidPalette
    val active = state != ToggleableState.Off
    val fill by animateColorAsState(if (active) palette.accent else Color.Transparent, tween(150), label = "checkFill")
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val r = this.size.minDimension / 2f
                if (!active) drawCircle(Color.Black.copy(alpha = if (palette.isDark) 0.25f else 0.12f))
                drawCircle(fill)
                if (active) {
                    drawCircle(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), endY = r),
                        radius = r * 0.92f,
                    )
                }
                drawSpecularRim(palette, r, strength = if (active) 1f else 1.2f)
            },
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            ToggleableState.On -> Icon(AppIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
            ToggleableState.Indeterminate -> Icon(AppIcons.Minus, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
            ToggleableState.Off -> Unit
        }
    }
}

/** Circular glass badge with a tinted icon, used at the head of dialogs. */
@Composable
internal fun GlassIconBadge(
    icon: ImageVector?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 21.dp,
) {
    val palette = liquidPalette
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                drawCircle(Brush.verticalGradient(listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.10f))))
                drawSpecularRim(palette, this.size.minDimension / 2f)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Recessed (concave) glass well for text fields and previews: darker body, inner top shade,
 * light lower lip. [focused] lights the rim with a liquid sky-blue line.
 */
internal fun Modifier.glassWell(
    palette: LiquidPalette,
    cornerRadius: Dp = LiquidRadii.well,
    focus: Float = 0f,
): Modifier = drawBehind {
    val r = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
    val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
    clipPath(outline) {
        drawRect(palette.wellFill)
        drawRect(Brush.verticalGradient(listOf(palette.wellShade, Color.Transparent), endY = 14.dp.toPx()))
    }
    val w = 1.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(palette.wellShade, palette.wellLight)),
        topLeft = Offset(w / 2, w / 2),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(r - w / 2),
        style = Stroke(w),
    )
    if (focus > 0f) {
        val glowWidth = 5.dp.toPx()
        drawRoundRect(
            color = palette.accent.copy(alpha = 0.16f * focus),
            topLeft = Offset(-glowWidth / 2, -glowWidth / 2),
            size = Size(size.width + glowWidth, size.height + glowWidth),
            cornerRadius = CornerRadius(r + glowWidth / 2),
            style = Stroke(glowWidth),
        )
        val line = 1.5.dp.toPx()
        drawRoundRect(
            brush = Brush.sweepGradient(
                0f to palette.accent.copy(alpha = 0.7f * focus),
                0.6f to palette.progressStart.copy(alpha = focus),
                1f to palette.accent.copy(alpha = 0.7f * focus),
                center = Offset(size.width / 2, size.height / 2),
            ),
            topLeft = Offset(line / 2, line / 2),
            size = Size(size.width - line, size.height - line),
            cornerRadius = CornerRadius(r - line / 2),
            style = Stroke(line),
        )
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
                .navigationBarsPadding()
                // Top room for the Panel shadow, which would otherwise be clipped by the sheet.
                .padding(start = 10.dp, end = 10.dp, top = 20.dp, bottom = 10.dp)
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

/** Specular hairline divider: bright in the middle, fading to both ends. */
@Composable
internal fun GlassDivider(modifier: Modifier = Modifier) {
    val palette = liquidPalette
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp),
    ) {
        drawRect(
            Brush.horizontalGradient(
                listOf(Color.Transparent, palette.inkTertiary.copy(alpha = 0.28f), palette.rimBright.copy(alpha = 0.5f), Color.Transparent),
            ),
        )
    }
}
