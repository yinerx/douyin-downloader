package com.yiner.videodownloader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom cohesive geometric stroke icon set (1.85dp rounded strokes on a 24dp grid).
 * Avoids default filled Material icons and requires zero external icon dependencies.
 */
internal object AppIcons {

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            // Precision vertical shaft
            moveTo(12f, 4f)
            lineTo(12f, 14.5f)
            // Arrow head
            moveTo(7.75f, 10.75f)
            lineTo(12f, 15f)
            lineTo(16.25f, 10.75f)
            // Open frame tray
            moveTo(4.5f, 16f)
            lineTo(4.5f, 18.25f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6.25f, 20f)
            lineTo(17.75f, 20f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19.5f, 18.25f)
            lineTo(19.5f, 16f)
        }
    }

    val Paste: ImageVector by lazy {
        strokeIcon("Paste") {
            // Clipboard clip
            moveTo(9.25f, 3.5f)
            lineTo(14.75f, 3.5f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16f, 4.75f)
            lineTo(16f, 6.25f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.75f, 7.5f)
            lineTo(9.25f, 7.5f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8f, 6.25f)
            lineTo(8f, 4.75f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.25f, 3.5f)
            close()
            // Board body
            moveTo(16f, 5.5f)
            lineTo(17.75f, 5.5f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.5f, 7.25f)
            lineTo(19.5f, 18.75f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.75f, 20.5f)
            lineTo(6.25f, 20.5f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.5f, 18.75f)
            lineTo(4.5f, 7.25f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.25f, 5.5f)
            lineTo(8f, 5.5f)
            // Content lines
            moveTo(8.5f, 12f)
            lineTo(15.5f, 12f)
            moveTo(8.5f, 15.75f)
            lineTo(13f, 15.75f)
        }
    }

    val Clear: ImageVector by lazy {
        strokeIcon("Clear") {
            moveTo(6.5f, 6.5f)
            lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f)
            lineTo(6.5f, 17.5f)
        }
    }

    val Link: ImageVector by lazy {
        strokeIcon("Link") {
            // Left capsule
            moveTo(10f, 15.5f)
            lineTo(7.5f, 15.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7.5f, 8.5f)
            lineTo(10f, 8.5f)
            // Right capsule
            moveTo(14f, 8.5f)
            lineTo(16.5f, 8.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.5f, 15.5f)
            lineTo(14f, 15.5f)
            // Bridge
            moveTo(8.75f, 12f)
            lineTo(15.25f, 12f)
        }
    }

    val History: ImageVector by lazy {
        strokeIcon("History") {
            // Outer reel arc
            moveTo(4.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 6.7f, 6.7f)
            lineTo(4.5f, 8.8f)
            // Rewind head
            moveTo(4.5f, 5f)
            lineTo(4.5f, 8.8f)
            lineTo(8.3f, 8.8f)
            // Clock hands
            moveTo(12f, 8.25f)
            lineTo(12f, 12.25f)
            lineTo(14.75f, 14f)
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            // Precision horizontal instrument sliders (Braun / Leica inspired)
            // Row 1
            moveTo(4f, 7f)
            lineTo(9.5f, 7f)
            moveTo(14.5f, 7f)
            lineTo(20f, 7f)
            moveTo(12f, 4.75f)
            arcTo(2.25f, 2.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 4.75f)
            close()
            // Row 2
            moveTo(4f, 12f)
            lineTo(14.5f, 12f)
            moveTo(19.5f, 12f)
            lineTo(20f, 12f)
            moveTo(17f, 9.75f)
            arcTo(2.25f, 2.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.99f, 9.75f)
            close()
            // Row 3
            moveTo(4f, 17f)
            lineTo(5.5f, 17f)
            moveTo(10.5f, 17f)
            lineTo(20f, 17f)
            moveTo(8f, 14.75f)
            arcTo(2.25f, 2.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7.99f, 14.75f)
            close()
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            // Front card
            moveTo(10.5f, 8.5f)
            lineTo(18.25f, 8.5f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 10.25f)
            lineTo(20f, 18.25f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.25f, 20f)
            lineTo(10.5f, 20f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8.75f, 18.25f)
            lineTo(8.75f, 10.25f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.5f, 8.5f)
            close()
            // Back card
            moveTo(6f, 15.25f)
            lineTo(5.75f, 15.25f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 13.5f)
            lineTo(4f, 5.75f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.75f, 4f)
            lineTo(13.5f, 4f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.25f, 5.75f)
            lineTo(15.25f, 6f)
        }
    }

    val Retry: ImageVector by lazy {
        strokeIcon("Retry") {
            moveTo(19.25f, 12f)
            arcTo(7.25f, 7.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.1f, 6.85f)
            lineTo(19.5f, 9f)
            moveTo(19.5f, 4.75f)
            lineTo(19.5f, 9f)
            lineTo(15.25f, 9f)
        }
    }

    val Delete: ImageVector by lazy {
        strokeIcon("Delete") {
            // Lid bar
            moveTo(4.5f, 6.5f)
            lineTo(19.5f, 6.5f)
            // Handle
            moveTo(9.25f, 6.5f)
            lineTo(9.25f, 4.75f)
            arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.25f, 3.75f)
            lineTo(13.75f, 3.75f)
            arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.75f, 4.75f)
            lineTo(14.75f, 6.5f)
            // Bin frame
            moveTo(6.5f, 6.5f)
            lineTo(7.35f, 18.6f)
            arcTo(1.65f, 1.65f, 0f, isMoreThanHalf = false, isPositiveArc = false, 9f, 20.15f)
            lineTo(15f, 20.15f)
            arcTo(1.65f, 1.65f, 0f, isMoreThanHalf = false, isPositiveArc = false, 16.65f, 18.6f)
            lineTo(17.5f, 6.5f)
            // Ribs
            moveTo(10.25f, 10.5f)
            lineTo(10.25f, 16f)
            moveTo(13.75f, 10.5f)
            lineTo(13.75f, 16f)
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("Play") {
            moveTo(7.75f, 5.5f)
            lineTo(18.5f, 12f)
            lineTo(7.75f, 18.5f)
            close()
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            // Upward arrow
            moveTo(12f, 14.5f)
            lineTo(12f, 4.25f)
            moveTo(8.25f, 7.75f)
            lineTo(12f, 4f)
            lineTo(15.75f, 7.75f)
            // Open tray
            moveTo(5f, 13.5f)
            lineTo(5f, 18.25f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6.75f, 20f)
            lineTo(17.25f, 20f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19f, 18.25f)
            lineTo(19f, 13.5f)
        }
    }

    val More: ImageVector by lazy {
        ImageVector.Builder(
            name = "More",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            listOf(6.25f, 12f, 17.75f).forEach { cy ->
                path(fill = SolidColor(Color.Black)) {
                    moveTo(12f, cy - 1.55f)
                    arcTo(1.55f, 1.55f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, cy - 1.55f)
                    close()
                }
            }
        }.build()
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check", strokeWidth = 2.2f) {
            moveTo(5.25f, 12.5f)
            lineTo(9.75f, 17f)
            lineTo(18.75f, 7.5f)
        }
    }

    val Minus: ImageVector by lazy {
        strokeIcon("Minus", strokeWidth = 2.2f) {
            moveTo(6.5f, 12f)
            lineTo(17.5f, 12f)
        }
    }

    val CheckCircle: ImageVector by lazy {
        strokeIcon("CheckCircle") {
            moveTo(12f, 3.5f)
            arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 3.5f)
            close()
            moveTo(8.5f, 12.25f)
            lineTo(10.85f, 14.6f)
            lineTo(15.75f, 9.5f)
        }
    }

    val AlertCircle: ImageVector by lazy {
        strokeIcon("AlertCircle") {
            moveTo(12f, 3.5f)
            arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 3.5f)
            close()
            moveTo(12f, 8.25f)
            lineTo(12f, 12.75f)
            moveTo(12f, 15.85f)
            lineTo(12f, 16.05f)
        }
    }

    val ArrowRight: ImageVector by lazy {
        strokeIcon("ArrowRight") {
            moveTo(5.5f, 12f)
            lineTo(18.5f, 12f)
            moveTo(13.5f, 7.25f)
            lineTo(18.5f, 12f)
            lineTo(13.5f, 16.75f)
        }
    }

    val SystemUpdate: ImageVector by lazy {
        strokeIcon("SystemUpdate") {
            // Rounded square frame
            moveTo(6.5f, 4f)
            lineTo(17.5f, 4f)
            arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 6.5f)
            lineTo(20f, 17.5f)
            arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.5f, 20f)
            lineTo(6.5f, 20f)
            arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 17.5f)
            lineTo(4f, 6.5f)
            arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.5f, 4f)
            close()
            // Upward upgrade arrow
            moveTo(12f, 15.5f)
            lineTo(12f, 8.5f)
            moveTo(8.75f, 11.5f)
            lineTo(12f, 8.25f)
            lineTo(15.25f, 11.5f)
        }
    }

    val FilmFrame: ImageVector by lazy {
        strokeIcon("FilmFrame", strokeWidth = 1.65f) {
            moveTo(5.5f, 5.5f)
            lineTo(18.5f, 5.5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 7f)
            lineTo(20f, 17f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.5f, 18.5f)
            lineTo(5.5f, 18.5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 17f)
            lineTo(4f, 7f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.5f, 5.5f)
            close()
            moveTo(10.25f, 9.5f)
            lineTo(15.25f, 12f)
            lineTo(10.25f, 14.5f)
            close()
        }
    }

    /** Picture frame with a sun and a mountain: 查看图片. */
    val Photo: ImageVector by lazy {
        strokeIcon("Photo") {
            moveTo(6.25f, 4.5f)
            lineTo(17.75f, 4.5f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.5f, 6.25f)
            lineTo(19.5f, 17.75f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.75f, 19.5f)
            lineTo(6.25f, 19.5f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.5f, 17.75f)
            lineTo(4.5f, 6.25f)
            arcTo(1.75f, 1.75f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.25f, 4.5f)
            close()
            moveTo(4.75f, 16.5f)
            lineTo(9.25f, 12f)
            lineTo(12.75f, 15.5f)
            lineTo(15f, 13.25f)
            lineTo(19.25f, 17.5f)
            moveTo(15.25f, 8.25f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.24f, 8.25f)
            close()
        }
    }

    /** Two stacked frames: a multi-image post. */
    val Stack: ImageVector by lazy {
        strokeIcon("Stack", strokeWidth = 2f) {
            moveTo(8.5f, 8.5f)
            lineTo(17.5f, 8.5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 10f)
            lineTo(19f, 17.5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.5f, 19f)
            lineTo(10f, 19f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8.5f, 17.5f)
            close()
            moveTo(5f, 15f)
            lineTo(5f, 6.5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.5f, 5f)
            lineTo(15f, 5f)
        }
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back", strokeWidth = 2.2f) {
            moveTo(14.75f, 5.5f)
            lineTo(8.25f, 12f)
            lineTo(14.75f, 18.5f)
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown", strokeWidth = 2.2f) {
            moveTo(7f, 9.75f)
            lineTo(12f, 14.75f)
            lineTo(17f, 9.75f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close", strokeWidth = 2.4f) {
            moveTo(7.5f, 7.5f)
            lineTo(16.5f, 16.5f)
            moveTo(16.5f, 7.5f)
            lineTo(7.5f, 16.5f)
        }
    }

    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.85f,
        build: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = build,
    ).build()
}
