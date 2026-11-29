package com.yiner.videodownloader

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Custom architectural Brand Mark ("影匣"):
 * Matte obsidian frame with chalk-white viewfinder brackets, precision capture arrow,
 * and a signature cine signal orange tally dot in the top-right aperture corner.
 */
@Composable
internal fun BrandMark(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val palette = studioPalette
    val cornerRadius = size * 0.26f
    val containerColor = if (palette.isDark) Color(0xFF22211E) else Color(0xFF161513)
    val rimColor = if (palette.isDark) Color(0xFF3A3833) else Color(0xFF2A2825)
    val inkColor = Color(0xFFFAF8F4)
    val signalColor = palette.brandAccent

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .border(1.dp, rimColor, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(
                width = w * 0.068f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

            // Viewfinder brackets (top-left, bottom-left, bottom-right)
            val m = w * 0.22f
            val leg = w * 0.16f
            val bracketPath = Path().apply {
                // Top-left
                moveTo(m, m + leg)
                lineTo(m, m)
                lineTo(m + leg, m)
                // Bottom-left
                moveTo(m, h - m - leg)
                lineTo(m, h - m)
                lineTo(m + leg, h - m)
                // Bottom-right
                moveTo(w - m - leg, h - m)
                lineTo(w - m, h - m)
                lineTo(w - m, h - m - leg)
            }
            drawPath(bracketPath, color = inkColor.copy(alpha = 0.72f), style = stroke)

            // Top-right cine REC tally dot
            drawCircle(
                color = signalColor,
                radius = w * 0.068f,
                center = Offset(w - m - w * 0.02f, m + w * 0.02f),
            )

            // Center downward capture arrow
            val cx = w * 0.50f
            val arrowTop = h * 0.30f
            val arrowTip = h * 0.68f
            val wing = w * 0.145f
            val arrowPath = Path().apply {
                moveTo(cx, arrowTop)
                lineTo(cx, arrowTip)
                moveTo(cx - wing, arrowTip - wing * 0.92f)
                lineTo(cx, arrowTip)
                lineTo(cx + wing, arrowTip - wing * 0.92f)
            }
            drawPath(
                arrowPath,
                color = inkColor,
                style = Stroke(
                    width = w * 0.078f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

/**
 * Tactile spring press scale modifier for crisp hardware-like button feel.
 */
internal fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Hairline-bordered architectural surface card.
 */
@Composable
internal fun StudioCard(
    modifier: Modifier = Modifier,
    borderColor: Color = studioPalette.borderSubtle,
    containerColor: Color = studioPalette.surfaceCard,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    verticalSpacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(StudioRadii.card),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            content = content,
        )
    }
}

/**
 * Bespoke centered editorial dialog shell with hairline rim and optional top signal strip.
 */
@Composable
internal fun StudioDialog(
    onDismissRequest: () -> Unit,
    accentStripeColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = studioPalette
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            shape = RoundedCornerShape(StudioRadii.dialog),
            color = palette.surfaceCard,
            border = BorderStroke(1.dp, palette.borderStrong),
            shadowElevation = if (palette.isDark) 0.dp else 14.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (accentStripeColor != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(accentStripeColor),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    content = content,
                )
            }
        }
    }
}

/**
 * Framed dialog icon badge for consistent visual anchoring across modals.
 */
@Composable
internal fun StudioIconBadge(
    icon: ImageVector,
    containerColor: Color,
    borderColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(StudioRadii.md))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(StudioRadii.md)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * High-contrast architectural primary button (supports monochrome ink monolith or signal accent).
 */
@Composable
internal fun StudioPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    icon: ImageVector? = null,
    useBrandAccent: Boolean = false,
    height: Dp = 50.dp,
) {
    val palette = studioPalette
    val interactionSource = remember { MutableInteractionSource() }
    val activeBg = if (useBrandAccent) palette.brandAccent else palette.actionPrimary
    val activeFg = if (useBrandAccent) palette.onBrandAccent else palette.onActionPrimary

    val bgColor by animateColorAsState(
        targetValue = if (enabled) activeBg else palette.surfaceDisabled,
        animationSpec = tween(160),
        label = "primaryBtnBg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (enabled) activeFg else palette.inkTertiary,
        animationSpec = tween(160),
        label = "primaryBtnFg",
    )

    Row(
        modifier = modifier
            .height(height)
            .pressScale(interactionSource, enabled = enabled)
            .clip(RoundedCornerShape(StudioRadii.lg))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = activeFg),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = fgColor,
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = fgColor,
            maxLines = 1,
        )
    }
}

/**
 * Hairline-bordered secondary/ghost button for modal and bottom-sheet actions.
 */
@Composable
internal fun StudioSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 48.dp,
    containerColor: Color = studioPalette.surfaceWell,
    borderColor: Color = studioPalette.borderSubtle,
    contentColor: Color = studioPalette.inkPrimary,
) {
    val palette = studioPalette
    val interactionSource = remember { MutableInteractionSource() }
    val fg = if (enabled) contentColor else palette.inkTertiary
    val bg = if (enabled) containerColor else palette.surfaceWell.copy(alpha = 0.6f)

    Row(
        modifier = modifier
            .height(height)
            .pressScale(interactionSource, enabled = enabled)
            .clip(RoundedCornerShape(StudioRadii.lg))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(StudioRadii.lg))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Precision linear progress bar supporting smooth determinate progress and
 * a crisp sweeping indeterminate studio bar.
 */
@Composable
internal fun StudioProgressBar(
    progress: Float?,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = studioPalette.surfaceWell,
    height: Dp = 6.dp,
) {
    val shape = RoundedCornerShape(height / 2)
    if (progress != null) {
        val animated by animateFloatAsState(
            targetValue = progress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "studioProgress",
        )
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(trackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated.coerceAtLeast(0.02f))
                    .clip(shape)
                    .background(color),
            )
        }
    } else {
        val infinite = rememberInfiniteTransition(label = "indeterminateSweep")
        val sweep by infinite.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "sweepPosition",
        )
        Canvas(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(trackColor),
        ) {
            val segWidth = size.width * 0.36f
            val startX = sweep * size.width
            drawRoundRect(
                color = color,
                topLeft = Offset(startX, 0f),
                size = Size(segWidth, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
        }
    }
}

/**
 * Gentle breathing live tally indicator dot for active background/in-progress states.
 */
@Composable
internal fun PulsingDot(
    color: Color,
    size: Dp = 6.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "tallyPulse")
    val alpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tallyAlpha",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * Custom geometric checkbox aligned with architectural radii and signal orange fill.
 */
@Composable
internal fun StudioCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    StudioTriStateCheckbox(
        state = if (checked) ToggleableState.On else ToggleableState.Off,
        modifier = modifier,
    )
}

@Composable
internal fun StudioTriStateCheckbox(
    state: ToggleableState,
    modifier: Modifier = Modifier,
) {
    val palette = studioPalette
    val active = state != ToggleableState.Off
    val bg by animateColorAsState(
        targetValue = if (active) palette.brandAccent else Color.Transparent,
        animationSpec = tween(150),
        label = "checkboxBg",
    )
    val border by animateColorAsState(
        targetValue = if (active) palette.brandAccent else palette.borderStrong,
        animationSpec = tween(150),
        label = "checkboxBorder",
    )
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            ToggleableState.On -> Icon(
                imageVector = AppIcons.Check,
                contentDescription = null,
                tint = palette.onBrandAccent,
                modifier = Modifier.size(14.dp),
            )
            ToggleableState.Indeterminate -> Icon(
                imageVector = AppIcons.Minus,
                contentDescription = null,
                tint = palette.onBrandAccent,
                modifier = Modifier.size(14.dp),
            )
            ToggleableState.Off -> Unit
        }
    }
}

/**
 * Custom crisp drag handle for ModalBottomSheet.
 */
@Composable
internal fun StudioSheetHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(studioPalette.borderStrong),
        )
    }
}
