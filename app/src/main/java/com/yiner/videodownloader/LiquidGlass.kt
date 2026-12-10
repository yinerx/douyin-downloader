package com.yiner.videodownloader

import android.graphics.BlurMaskFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/*
 * Liquid Glass engine (G6「时间线输入」).
 *
 *  ┌ content ─ solid timeline (no glass), recorded into the "scene" backdrop layer
 *  └ glass controls (bottom input capsule, gear / back buttons, snackbar) ─
 *      Modifier.liquidGlass(backdrop = scene): they float over the list and bend what scrolls by.
 *
 * Capture and glass never form a loop: a surface only samples a layer it is not drawn into.
 * Tiers:
 *  - Android 13+: each surface re-draws the slice of the backdrop under it through an AGSL
 *    RuntimeShader (rounded-box SDF lens refraction + chromatic dispersion at the bevel) chained
 *    after a small blur.
 *  - Android 12: the same slice through a RenderEffect blur only (frosted, no lens).
 *  - Android 8–11, no hardware acceleration, or a failed shader: a denser glass body.
 * Every tier keeps the directional specular rim, the inner sheen and the soft ambient shadow, and
 * the glass body is tinted thick enough that the text on it stays legible over any content.
 */

/** A captured backdrop that glass surfaces can refract. */
@Stable
internal class LiquidBackdrop internal constructor(internal val layer: GraphicsLayer) {
    /**
     * Where the source sits. Snapshot state, so a glass surface that drew before the source was
     * positioned (and fell back to plain glass) is redrawn once the source is placed.
     */
    internal var coordinates: LayoutCoordinates? by mutableStateOf(null)
}

@Composable
internal fun rememberLiquidBackdrop(): LiquidBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdrop(layer) }
}

/** Records this node's drawing into [backdrop] and then draws it normally. */
internal fun Modifier.liquidBackdropSource(backdrop: LiquidBackdrop): Modifier =
    if (!LiquidLens.captureSupported) {
        this
    } else {
        this
            .onGloballyPositioned { backdrop.coordinates = it }
            .drawWithContent {
                backdrop.layer.record { this@drawWithContent.drawContent() }
                drawLayer(backdrop.layer)
            }
    }

/** How a surface's glass body is built. */
internal enum class GlassStyle(
    val shadowBlur: Dp,
    val shadowDrop: Dp,
    /** Lens refraction strength multiplier; 0 disables refraction. */
    val refraction: Float,
    val edgeWidth: Dp,
) {
    /** Cards, the input workbench, the floating dock. */
    Surface(shadowBlur = 18.dp, shadowDrop = 6.dp, refraction = 1f, edgeWidth = 16.dp),

    /** Small clear glass controls: chips, round buttons, secondary capsules. */
    Clear(shadowBlur = 10.dp, shadowDrop = 3.dp, refraction = 0.8f, edgeWidth = 10.dp),

    /** The bright lens that slides inside the dock. Stronger bend, almost no body. */
    Lens(shadowBlur = 8.dp, shadowDrop = 2.dp, refraction = 1.5f, edgeWidth = 12.dp),

    /** Dialogs and sheets: own window, nothing to refract, dense body. */
    Panel(shadowBlur = 26.dp, shadowDrop = 10.dp, refraction = 0f, edgeWidth = 0.dp),
}

/**
 * Paints a Liquid Glass body behind this node's content: ambient shadow, refracted backdrop
 * (when [backdrop] is given and the device supports it), glass body, inner sheen, cyan edge tint
 * and the directional specular rim. Content is drawn on top and is not clipped; add
 * `.clip(shape)` after this modifier for ripples.
 */
internal fun Modifier.liquidGlass(
    palette: LiquidPalette,
    cornerRadius: Dp,
    backdrop: LiquidBackdrop? = null,
    style: GlassStyle = GlassStyle.Surface,
): Modifier = this then LiquidGlassElement(palette, cornerRadius, backdrop, style)

private data class LiquidGlassElement(
    val palette: LiquidPalette,
    val cornerRadius: Dp,
    val backdrop: LiquidBackdrop?,
    val style: GlassStyle,
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create() = LiquidGlassNode(palette, cornerRadius, backdrop, style)

    override fun update(node: LiquidGlassNode) {
        node.palette = palette
        node.cornerRadius = cornerRadius
        node.backdrop = backdrop
        node.style = style
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlass"
        properties["cornerRadius"] = cornerRadius
        properties["style"] = style
    }
}

private class LiquidGlassNode(
    var palette: LiquidPalette,
    var cornerRadius: Dp,
    var backdrop: LiquidBackdrop?,
    var style: GlassStyle,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var coordinates: LayoutCoordinates? = null
    private var lensLayer: GraphicsLayer? = null
    private var lens: LiquidLens? = null
    private val shadowPaint = Paint()
    private var shadowBlur = -1f
    private val outline = Path()
    private var outlineWidth = -1f
    private var outlineHeight = -1f
    private var outlineRadius = -1f
    private val rim = SpecularRimCache()

    // Body shaders, rebuilt only when the size, palette, style or refraction state changes.
    private var bodyKey: Any? = null
    private var bodySize = Size.Unspecified
    private var bodyRefracted = false
    private var bodyBrush: Brush? = null
    private var sheenBrush: Brush? = null

    override fun onDetach() {
        lensLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        lensLayer = null
        lens = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        // The refracted slice depends on where we are over the backdrop: redraw on every move.
        if (backdrop != null) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        if (size.minDimension <= 0f) {
            drawContent()
            return
        }
        val radius = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
        if (size.width != outlineWidth || size.height != outlineHeight || radius != outlineRadius) {
            outline.reset()
            outline.addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
            outlineWidth = size.width
            outlineHeight = size.height
            outlineRadius = radius
        }

        drawAmbientShadow(outline, radius)
        val refracted = drawRefraction(outline, radius)
        drawGlassBody(outline, radius, refracted)
        drawContent()
    }

    private fun DrawScope.drawAmbientShadow(outline: Path, radius: Float) {
        val blur = style.shadowBlur.toPx()
        if (blur <= 0f) return
        val drop = style.shadowDrop.toPx()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            // BlurMaskFilter is ignored by the hardware renderer before Android 9 and would paint a
            // hard slab. Fake the falloff with a few faint, widening rounded rects instead.
            val step = palette.shadow.copy(alpha = palette.shadow.alpha * 0.2f)
            clipPath(outline, ClipOp.Difference) {
                for (i in 1..4) {
                    val spread = blur * 0.18f * i
                    drawRoundRect(
                        color = step,
                        topLeft = Offset(-spread * 0.6f, drop * 0.5f - spread * 0.4f),
                        size = Size(size.width + spread * 1.2f, size.height + spread),
                        cornerRadius = CornerRadius(radius + spread * 0.5f),
                    )
                }
            }
            return
        }
        clipPath(outline, ClipOp.Difference) {
            drawIntoCanvas { canvas ->
                val frame = shadowPaint.asFrameworkPaint()
                frame.isAntiAlias = true
                frame.color = palette.shadow.toArgb()
                if (blur != shadowBlur) {
                    frame.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
                    shadowBlur = blur
                }
                canvas.nativeCanvas.drawRoundRect(
                    blur * 0.15f, drop, size.width - blur * 0.15f, size.height + drop * 0.6f,
                    radius, radius, frame,
                )
            }
        }
    }

    /** Returns true when the refracted backdrop was painted. */
    private fun ContentDrawScope.drawRefraction(outline: Path, radius: Float): Boolean {
        val source = backdrop ?: return false
        if (!LiquidLens.captureSupported || style.refraction <= 0f) return false
        val me = coordinates ?: return false
        val origin = source.coordinates ?: return false
        if (!me.isAttached || !origin.isAttached) return false
        val hardware = runCatching { drawContext.canvas.nativeCanvas.isHardwareAccelerated }.getOrDefault(false)
        if (!hardware) return false
        // Android 13+: lens + blur. Android 12: blur only (no RuntimeShader), still frosted glass.
        val effect = lensEffect(radius) ?: frostEffect() ?: return false
        val layer = lensLayer ?: requireGraphicsContext().createGraphicsLayer().also {
            // Clip to our own bounds so the offscreen buffer is card-sized, not the whole backdrop.
            it.clip = true
            lensLayer = it
        }
        val offset = origin.localPositionOf(me, Offset.Zero)
        layer.renderEffect = effect
        layer.record(size = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))) {
            translate(-offset.x, -offset.y) { drawLayer(source.layer) }
        }
        clipPath(outline) { drawLayer(layer) }
        return true
    }

    private fun DrawScope.lensEffect(radius: Float): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val engine = lens ?: LiquidLens.create()?.also { lens = it } ?: return null
        return engine.effect(
            width = size.width,
            height = size.height,
            radius = radius,
            edge = style.edgeWidth.toPx(),
            strength = 7.dp.toPx() * style.refraction,
            dispersion = 1.3.dp.toPx().coerceIn(0.8f, 4.5f),
            blur = if (style == GlassStyle.Lens) 2.dp.toPx() else 5.dp.toPx(),
        )
    }

    private var frost: androidx.compose.ui.graphics.RenderEffect? = null
    private var frostRadius = -1f

    private fun DrawScope.frostEffect(): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val r = (if (style == GlassStyle.Lens) 3.dp else 9.dp).toPx()
        if (frost == null || frostRadius != r) {
            frost = BlurEffect(r, r, TileMode.Clamp)
            frostRadius = r
        }
        return frost
    }

    private fun DrawScope.drawGlassBody(outline: Path, radius: Float, refracted: Boolean) {
        val p = palette
        if (bodyKey !== p || bodySize != size || bodyRefracted != refracted || bodyBrush == null) {
            buildBodyBrushes(p, refracted)
            bodyKey = p
            bodySize = size
            bodyRefracted = refracted
        }
        clipPath(outline) {
            drawRect(bodyBrush!!)
            // Inner specular sheen across the top ~35 %: a slanted cold-white facet.
            drawRect(brush = sheenBrush!!, size = Size(size.width, size.height * 0.38f))
            // Faint cyan colour fringe hugging the bevel.
            val tint = 7.dp.toPx()
            drawPath(outline, p.edgeTint, style = Stroke(width = tint * 2f))
            drawPath(outline, p.edgeTint.copy(alpha = p.edgeTint.alpha * 0.6f), style = Stroke(width = tint))
        }
        drawSpecularRim(p, radius, strength = if (style == GlassStyle.Lens) 1.15f else 1f, cache = rim)
    }

    private fun DrawScope.buildBodyBrushes(p: LiquidPalette, refracted: Boolean) {
        val (top, bottom) = when (style) {
            GlassStyle.Panel -> p.panelTop to p.panelBottom
            GlassStyle.Lens -> if (refracted) {
                p.glassTop.copy(alpha = p.glassTop.alpha * 0.45f) to p.glassBottom.copy(alpha = p.glassBottom.alpha * 0.35f)
            } else {
                p.fallbackTop to p.fallbackBottom
            }
            GlassStyle.Clear -> if (refracted) p.glassTop to p.glassBottom else {
                p.fallbackTop.copy(alpha = p.fallbackTop.alpha * 0.85f) to p.fallbackBottom.copy(alpha = p.fallbackBottom.alpha * 0.85f)
            }
            GlassStyle.Surface -> if (refracted) p.glassTop to p.glassBottom else p.fallbackTop to p.fallbackBottom
        }
        bodyBrush = Brush.verticalGradient(listOf(top, bottom), startY = 0f, endY = size.height)
        sheenBrush = Brush.linearGradient(
            colors = listOf(p.sheen, p.sheen.copy(alpha = p.sheen.alpha * 0.35f), Color.Transparent),
            start = Offset(0f, 0f),
            end = Offset(size.width * 0.55f, size.height * 0.45f),
        )
    }
}

/**
 * Remembers the two rim shaders for one surface so redrawing on every scroll frame does not
 * allocate new native shaders.
 */
internal class SpecularRimCache {
    private var palette: LiquidPalette? = null
    private var size = Size.Unspecified
    private var strength = Float.NaN
    var rim: Brush? = null
        private set
    var reflection: Brush? = null
        private set

    fun update(palette: LiquidPalette, size: Size, strength: Float) {
        if (palette === this.palette && size == this.size && strength == this.strength && rim != null) return
        rim = rimBrush(palette, size, strength)
        reflection = reflectionBrush(palette, size)
        this.palette = palette
        this.size = size
        this.strength = strength
    }
}

/**
 * Directional specular rim (1.25dp): brightest at the top-left, secondary at the bottom-right,
 * fading along the waist, plus a hairline inner reflection along the top edge.
 * Never a uniform single-colour border.
 */
internal fun DrawScope.drawSpecularRim(
    palette: LiquidPalette,
    radius: Float,
    strength: Float = 1f,
    cache: SpecularRimCache? = null,
) {
    val rimBrush: Brush
    val reflectionBrush: Brush
    if (cache != null) {
        cache.update(palette, size, strength)
        rimBrush = cache.rim!!
        reflectionBrush = cache.reflection!!
    } else {
        rimBrush = rimBrush(palette, size, strength)
        reflectionBrush = reflectionBrush(palette, size)
    }
    // Rounded-rect strokes: no Path is built, so nothing native is allocated per frame.
    val width = 1.25.dp.toPx()
    val half = width / 2f
    drawRoundRect(
        brush = rimBrush,
        topLeft = Offset(half, half),
        size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius((radius - half).coerceAtLeast(0f)),
        style = Stroke(width),
    )
    // Inner reflection hairline, top edge only.
    val inner = 1.dp.toPx() + width
    drawRoundRect(
        brush = reflectionBrush,
        topLeft = Offset(inner, inner),
        size = Size(size.width - inner * 2f, size.height - inner * 2f),
        cornerRadius = CornerRadius((radius - inner).coerceAtLeast(0f)),
        style = Stroke(0.75.dp.toPx()),
    )
}

private fun rimBrush(palette: LiquidPalette, size: Size, strength: Float): Brush {
    val bright = palette.rimBright.copy(alpha = (palette.rimBright.alpha * strength).coerceAtMost(1f))
    val side = palette.rimSide
    val second = palette.rimSecondary
    val seam = lerp(side, second, 0.45f)
    // Sweep angles start at 3 o'clock and run clockwise: 45° = bottom-right, 225° = top-left.
    return Brush.sweepGradient(
        0f to seam,
        0.125f to second,
        0.33f to side,
        0.625f to bright,
        0.85f to side,
        1f to seam,
        center = Offset(size.width / 2f, size.height / 2f),
    )
}

private fun reflectionBrush(palette: LiquidPalette, size: Size): Brush = Brush.verticalGradient(
    0f to palette.rimBright.copy(alpha = palette.rimBright.alpha * 0.32f),
    0.22f to Color.Transparent,
    1f to Color.Transparent,
    startY = 0f,
    endY = size.height,
)

/**
 * AGSL lens for one surface. Uniforms differ per surface, so every surface owns one shader.
 * Created lazily, only on API 33+; any failure (old WebView-less ROMs, driver bugs, shader
 * compile errors) disables refraction for good and the fallback glass is used.
 */
internal class LiquidLens private constructor(private val impl: Any) {
    private val key = FloatArray(7) { Float.NaN }
    private var cached: androidx.compose.ui.graphics.RenderEffect? = null

    fun effect(
        width: Float,
        height: Float,
        radius: Float,
        edge: Float,
        strength: Float,
        dispersion: Float,
        blur: Float,
    ): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (cached != null && key[0] == width && key[1] == height && key[2] == radius && key[3] == edge &&
            key[4] == strength && key[5] == dispersion && key[6] == blur
        ) {
            return cached
        }
        key[0] = width; key[1] = height; key[2] = radius; key[3] = edge
        key[4] = strength; key[5] = dispersion; key[6] = blur
        cached = try {
            Api33.build(impl as RuntimeShader, key)
        } catch (error: Throwable) {
            Log.w("LiquidGlass", "lens disabled", error)
            broken = true
            null
        }
        return cached
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object Api33 {
        fun shader(): RuntimeShader = RuntimeShader(LENS_AGSL)

        fun build(shader: RuntimeShader, v: FloatArray): androidx.compose.ui.graphics.RenderEffect {
            shader.setFloatUniform("size", v[0], v[1])
            shader.setFloatUniform("radius", v[2])
            shader.setFloatUniform("edge", v[3].coerceAtLeast(1f))
            shader.setFloatUniform("strength", v[4])
            shader.setFloatUniform("dispersion", v[5])
            val lens = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
            val soft = android.graphics.RenderEffect.createBlurEffect(v[6], v[6], Shader.TileMode.CLAMP)
            // inner (blur) runs first, then the lens bends the softened backdrop.
            return android.graphics.RenderEffect.createChainEffect(lens, soft).asComposeRenderEffect()
        }
    }

    companion object {
        @Volatile
        private var broken = false

        /** API 33+ and the shader has not failed before. */
        val supported: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !broken &&
                forcedTier.let { if (it == null) !isRobolectric else it >= 33 }

        /**
         * Backdrop capture + RenderEffect blur work from Android 12. Below that, glass paints the
         * denser fallback body over the solid content.
         */
        val captureSupported: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                forcedTier.let { if (it == null) !isRobolectric else it >= 31 }

        /**
         * Debug screenshots only: force a tier (26 = fallback, 31 = blur only, 33 = lens), also under
         * Robolectric's native renderer. Never set in production code.
         */
        @Volatile
        internal var forcedTier: Int? = null

        private val isRobolectric: Boolean = "robolectric" == Build.FINGERPRINT

        fun create(): LiquidLens? {
            if (!supported) return null
            return try {
                LiquidLens(Api33.shader())
            } catch (error: Throwable) {
                Log.w("LiquidGlass", "lens shader unavailable", error)
                broken = true
                null
            }
        }

        /**
         * Rounded-box SDF lens. Inside the bevel band (distance to the edge < edge) the sample point
         * is pushed inward along the surface normal with a circular-bevel profile, so the backdrop
         * bends and magnifies toward the rim. R and B are sampled slightly apart along the normal
         * for chromatic dispersion. The centre is returned untouched: crisp and clear, never grey.
         */
        const val LENS_AGSL = """
            uniform shader content;
            uniform float2 size;
            uniform float radius;
            uniform float edge;
            uniform float strength;
            uniform float dispersion;

            float roundedBox(float2 p, float2 b, float r) {
                float2 q = abs(p) - b + float2(r, r);
                return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0, 0.0))) - r;
            }

            half4 main(float2 coord) {
                float2 halfSize = size * 0.5;
                float2 p = coord - halfSize;
                float r = min(radius, min(halfSize.x, halfSize.y));
                float inside = -roundedBox(p, halfSize, r);
                if (inside >= edge || inside < 0.0) {
                    return content.eval(coord);
                }
                float2 dx = float2(1.0, 0.0);
                float2 dy = float2(0.0, 1.0);
                float2 grad = float2(
                    roundedBox(p + dx, halfSize, r) - roundedBox(p - dx, halfSize, r),
                    roundedBox(p + dy, halfSize, r) - roundedBox(p - dy, halfSize, r)
                );
                float len = length(grad);
                float2 n = len > 0.0001 ? grad / len : float2(0.0, 0.0);
                float t = clamp(1.0 - inside / edge, 0.0, 1.0);
                float bend = 1.0 - sqrt(max(1.0 - t * t, 0.0));
                float2 base = coord - n * (strength * bend);
                float spread = dispersion * t * t;
                half4 red = content.eval(base - n * spread);
                half4 green = content.eval(base);
                half4 blue = content.eval(base + n * spread);
                return half4(red.r, green.g, blue.b, green.a);
            }
        """
    }
}
