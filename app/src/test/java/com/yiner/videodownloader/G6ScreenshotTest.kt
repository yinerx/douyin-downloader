package com.yiner.videodownloader

import android.content.Intent
import android.graphics.Bitmap
import android.os.Looper
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the G6 screens with Robolectric's native (hardware) renderer and writes PNGs.
 * Opt-in only: ./gradlew :app:testDebugUnitTest --tests '*G6ScreenshotTest*' -Pg6Shots=<dir>
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class G6ScreenshotTest {
    @Test
    fun renderScreens() {
        val out = System.getProperty("g6.shots").orEmpty()
        assumeTrue("set -Pg6Shots to render", out.isNotBlank())
        val specs = System.getProperty("g6.scenes").orEmpty().ifBlank { "offer:false" }.split(",")
        specs.forEach { spec ->
            val parts = spec.split(":")
            val scene = parts[0]
            val dark = parts.getOrNull(1) == "true"
            val tier = parts.getOrNull(2)?.toIntOrNull() ?: 33
            val intent = Intent(org.robolectric.RuntimeEnvironment.getApplication(), ScreenshotActivity::class.java)
                .putExtra("scene", scene).putExtra("dark", dark).putExtra("tier", tier)
            val controller = Robolectric.buildActivity(ScreenshotActivity::class.java, intent).setup()
            // Robolectric has no system bars: hand the window phone-like insets so the layout
            // keeps its real top / bottom spacing (status bar 36dp, gesture bar 24dp).
            val density = controller.get().resources.displayMetrics.density
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (36 * density).toInt(), 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (24 * density).toInt()))
                .build()
            ViewCompat.dispatchApplyWindowInsets(controller.get().window.decorView, insets)
            repeat(6) {
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))
            }
            val activity = controller.get()
            val bitmap = composeWindows(activity)
            val name = parts.getOrNull(3) ?: "$scene-" + (if (dark) "dark" else "light")
            File(out).mkdirs()
            File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            controller.pause().stop().destroy()
        }
    }

    /** Draws every window (activity, dialogs, sheets, popups) in z-order, with dim-behind. */
    private fun composeWindows(activity: android.app.Activity): Bitmap {
        val main = activity.window.decorView
        val out = Bitmap.createBitmap(main.width, main.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val global = Class.forName("android.view.WindowManagerGlobal")
        val instance = global.getMethod("getInstance").invoke(null)
        @Suppress("UNCHECKED_CAST")
        val views = (global.getDeclaredField("mViews").apply { isAccessible = true }.get(instance) as List<View>).toList()
        @Suppress("UNCHECKED_CAST")
        val params = (global.getDeclaredField("mParams").apply { isAccessible = true }.get(instance) as List<WindowManager.LayoutParams>).toList()
        views.forEachIndexed { i, root ->
            if (root.width <= 0 || root.height <= 0 || root.visibility != View.VISIBLE) return@forEachIndexed
            val lp = params.getOrNull(i)
            if (root !== main && lp != null && lp.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                canvas.drawColor(android.graphics.Color.argb((lp.dimAmount * 255).toInt(), 0, 0, 0))
            }
            val shot = renderView(root)
            val loc = IntArray(2).also { root.getLocationOnScreen(it) }
            var x = loc[0].toFloat()
            var y = loc[1].toFloat()
            if (root !== main && lp != null && x == 0f && y == 0f) {
                val g = lp.gravity
                x = when {
                    g and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.CENTER_HORIZONTAL -> (out.width - root.width) / 2f
                    g and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.RIGHT -> (out.width - root.width).toFloat()
                    else -> lp.x.toFloat()
                }
                y = when {
                    g and Gravity.VERTICAL_GRAVITY_MASK == Gravity.CENTER_VERTICAL -> (out.height - root.height) / 2f
                    g and Gravity.VERTICAL_GRAVITY_MASK == Gravity.BOTTOM -> (out.height - root.height).toFloat()
                    else -> lp.y.toFloat()
                }
            }
            canvas.drawBitmap(shot, x, y, null)
        }
        return out
    }

    /** Renders one view through the hardware pipeline (keeps RenderEffect / AGSL shaders). */
    private fun renderView(view: View): Bitmap {
        val w = view.width
        val h = view.height
        val reader = ImageReader.newInstance(
            w, h, PixelFormat.RGBA_8888, 1,
            HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT,
        )
        val node = RenderNode("g6-shot")
        node.setPosition(0, 0, w, h)
        val recording = node.beginRecording()
        view.draw(recording)
        node.endRecording()
        val renderer = HardwareRenderer()
        renderer.setSurface(reader.surface)
        renderer.setContentRoot(node)
        renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        val image = reader.acquireNextImage()
        val plane = image.planes[0]
        val padded = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        image.close()
        renderer.destroy()
        reader.close()
        return Bitmap.createBitmap(padded, 0, 0, w, h)
    }
}
