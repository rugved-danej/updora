package dev.rugved.updora.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Self-contained 24x24 vector icons so `updora-android` has zero runtime dependency
 * on `androidx.compose.material:material-icons-extended` (safe for standalone AAR consumers
 * and minimal APK footprints).
 */
internal object UpdoraIcons {

    private fun strokedIcon(
        name: String,
        autoMirrored: Boolean = false,
        strokeWidth: Float = 2f,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirrored
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

    private fun filledIcon(
        name: String,
        autoMirrored: Boolean = false,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirrored
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathBuilder = block
        )
    }.build()

    val ArrowForward: ImageVector by lazy {
        strokedIcon("ArrowForward", autoMirrored = true) {
            moveTo(5f, 12f)
            lineTo(19f, 12f)
            moveTo(13f, 6f)
            lineTo(19f, 12f)
            lineTo(13f, 18f)
        }
    }

    val AutoAwesome: ImageVector by lazy {
        strokedIcon("AutoAwesome", strokeWidth = 1.9f) {
            // Main 4-point sparkle
            moveTo(12f, 3f)
            lineTo(13.9f, 9.1f)
            lineTo(20f, 11f)
            lineTo(13.9f, 12.9f)
            lineTo(12f, 19f)
            lineTo(10.1f, 12.9f)
            lineTo(4f, 11f)
            lineTo(10.1f, 9.1f)
            close()
            // Secondary small sparkle
            moveTo(19f, 16f)
            lineTo(19.7f, 18.3f)
            lineTo(22f, 19f)
            lineTo(19.7f, 19.7f)
            lineTo(19f, 22f)
            lineTo(18.3f, 19.7f)
            lineTo(16f, 19f)
            lineTo(18.3f, 18.3f)
            close()
        }
    }

    val BugReport: ImageVector by lazy {
        strokedIcon("BugReport", strokeWidth = 1.9f) {
            // Body capsule
            moveTo(8f, 10f)
            arcTo(4f, 4f, 0f, false, true, 16f, 10f)
            lineTo(16f, 15f)
            arcTo(4f, 4f, 0f, false, true, 8f, 15f)
            close()
            // Head line & antennae
            moveTo(9.5f, 7f)
            lineTo(8f, 4.5f)
            moveTo(14.5f, 7f)
            lineTo(16f, 4.5f)
            // Legs
            moveTo(4f, 10f)
            lineTo(8f, 10f)
            moveTo(16f, 10f)
            lineTo(20f, 10f)
            moveTo(3.5f, 13.5f)
            lineTo(8f, 13.5f)
            moveTo(16f, 13.5f)
            lineTo(20.5f, 13.5f)
            moveTo(4.5f, 17f)
            lineTo(8.5f, 16f)
            moveTo(19.5f, 17f)
            lineTo(15.5f, 16f)
        }
    }

    val CheckCircle: ImageVector by lazy {
        strokedIcon("CheckCircle") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 3f, 12f)
            arcTo(9f, 9f, 0f, true, true, 21f, 12f)
            moveTo(8.5f, 12.2f)
            lineTo(11f, 14.7f)
            lineTo(16f, 9.7f)
        }
    }

    val Close: ImageVector by lazy {
        strokedIcon("Close") {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val Download: ImageVector by lazy {
        strokedIcon("Download") {
            moveTo(12f, 4f)
            lineTo(12f, 15f)
            moveTo(7.5f, 10.5f)
            lineTo(12f, 15f)
            lineTo(16.5f, 10.5f)
            moveTo(5f, 19f)
            lineTo(19f, 19f)
        }
    }

    val ErrorOutline: ImageVector by lazy {
        strokedIcon("ErrorOutline") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 3f, 12f)
            arcTo(9f, 9f, 0f, true, true, 21f, 12f)
            moveTo(12f, 8f)
            lineTo(12f, 12.5f)
            moveTo(12f, 16f)
            lineTo(12f, 16.2f)
        }
    }

    val ExpandMore: ImageVector by lazy {
        strokedIcon("ExpandMore") {
            moveTo(6f, 9.5f)
            lineTo(12f, 15.5f)
            lineTo(18f, 9.5f)
        }
    }

    val History: ImageVector by lazy {
        strokedIcon("History") {
            moveTo(3.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, true, false, 6f, 6f)
            lineTo(3.5f, 8.5f)
            moveTo(3.5f, 4f)
            lineTo(3.5f, 8.5f)
            lineTo(8f, 8.5f)
            moveTo(12f, 7.5f)
            lineTo(12f, 12.2f)
            lineTo(15.5f, 14.2f)
        }
    }

    val HourglassEmpty: ImageVector by lazy {
        strokedIcon("HourglassEmpty") {
            moveTo(6.5f, 3.5f)
            lineTo(17.5f, 3.5f)
            moveTo(6.5f, 20.5f)
            lineTo(17.5f, 20.5f)
            moveTo(7.5f, 3.5f)
            lineTo(7.5f, 7f)
            lineTo(12f, 12f)
            lineTo(16.5f, 7f)
            lineTo(16.5f, 3.5f)
            moveTo(7.5f, 20.5f)
            lineTo(7.5f, 17f)
            lineTo(12f, 12f)
            lineTo(16.5f, 17f)
            lineTo(16.5f, 20.5f)
        }
    }

    val InstallMobile: ImageVector by lazy {
        strokedIcon("InstallMobile", strokeWidth = 1.9f) {
            moveTo(13f, 3f)
            lineTo(8f, 3f)
            arcTo(2f, 2f, 0f, false, false, 6f, 5f)
            lineTo(6f, 19f)
            arcTo(2f, 2f, 0f, false, false, 8f, 21f)
            lineTo(16f, 21f)
            arcTo(2f, 2f, 0f, false, false, 18f, 19f)
            lineTo(18f, 14f)
            moveTo(11f, 17.5f)
            lineTo(13f, 17.5f)
            moveTo(17.5f, 3f)
            lineTo(17.5f, 10.5f)
            moveTo(14.5f, 7.5f)
            lineTo(17.5f, 10.5f)
            lineTo(20.5f, 7.5f)
        }
    }

    val KeyboardArrowDown: ImageVector get() = ExpandMore

    val Notes: ImageVector by lazy {
        strokedIcon("Notes", autoMirrored = true) {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(4f, 12f)
            lineTo(20f, 12f)
            moveTo(4f, 17f)
            lineTo(14f, 17f)
        }
    }

    val OpenInNew: ImageVector by lazy {
        strokedIcon("OpenInNew", autoMirrored = true) {
            moveTo(14f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 10f)
            moveTo(20f, 4f)
            lineTo(11f, 13f)
            moveTo(19f, 14f)
            lineTo(19f, 18.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 17.5f, 20f)
            lineTo(5.5f, 20f)
            arcTo(1.5f, 1.5f, 0f, false, true, 4f, 18.5f)
            lineTo(4f, 6.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 5f)
            lineTo(10f, 5f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokedIcon("Refresh") {
            moveTo(20f, 12f)
            arcTo(8f, 8f, 0f, true, true, 17.6f, 6.3f)
            lineTo(20f, 8.5f)
            moveTo(20f, 4f)
            lineTo(20f, 8.5f)
            lineTo(15.5f, 8.5f)
        }
    }

    val Shield: ImageVector by lazy {
        strokedIcon("Shield", strokeWidth = 1.9f) {
            moveTo(12f, 3f)
            lineTo(19f, 6f)
            lineTo(19f, 11.5f)
            curveTo(19f, 16f, 15.8f, 19.6f, 12f, 21f)
            curveTo(8.2f, 19.6f, 5f, 16f, 5f, 11.5f)
            lineTo(5f, 6f)
            close()
            moveTo(9f, 12f)
            lineTo(11f, 14f)
            lineTo(15.2f, 9.8f)
        }
    }

    val Speed: ImageVector by lazy {
        strokedIcon("Speed") {
            moveTo(4.5f, 17.5f)
            arcTo(8.5f, 8.5f, 0f, true, true, 19.5f, 17.5f)
            moveTo(12f, 14f)
            lineTo(16.2f, 9.5f)
            moveTo(12f, 14.5f)
            arcTo(0.8f, 0.8f, 0f, true, true, 11.9f, 14.5f)
        }
    }

    val SystemUpdate: ImageVector by lazy {
        strokedIcon("SystemUpdate", strokeWidth = 1.9f) {
            moveTo(8f, 3f)
            lineTo(16f, 3f)
            arcTo(2f, 2f, 0f, false, true, 18f, 5f)
            lineTo(18f, 19f)
            arcTo(2f, 2f, 0f, false, true, 16f, 21f)
            lineTo(8f, 21f)
            arcTo(2f, 2f, 0f, false, true, 6f, 19f)
            lineTo(6f, 5f)
            arcTo(2f, 2f, 0f, false, true, 8f, 3f)
            close()
            moveTo(12f, 8f)
            lineTo(12f, 14.5f)
            moveTo(9.3f, 11.8f)
            lineTo(12f, 14.5f)
            lineTo(14.7f, 11.8f)
        }
    }

    val Tune: ImageVector by lazy {
        strokedIcon("Tune") {
            moveTo(4f, 7f)
            lineTo(10f, 7f)
            moveTo(14f, 7f)
            lineTo(20f, 7f)
            moveTo(10f, 5f)
            lineTo(10f, 9f)
            moveTo(4f, 12f)
            lineTo(14f, 12f)
            moveTo(18f, 12f)
            lineTo(20f, 12f)
            moveTo(14f, 10f)
            lineTo(14f, 14f)
            moveTo(4f, 17f)
            lineTo(8f, 17f)
            moveTo(12f, 17f)
            lineTo(20f, 17f)
            moveTo(8f, 15f)
            lineTo(8f, 19f)
        }
    }

    val Warning: ImageVector by lazy {
        filledIcon("Warning") {
            moveTo(12f, 3.2f)
            lineTo(21.5f, 19.6f)
            curveTo(21.9f, 20.3f, 21.4f, 21f, 20.6f, 21f)
            lineTo(3.4f, 21f)
            curveTo(2.6f, 21f, 2.1f, 20.3f, 2.5f, 19.6f)
            close()
            moveTo(11.1f, 9.5f)
            lineTo(11.1f, 14f)
            lineTo(12.9f, 14f)
            lineTo(12.9f, 9.5f)
            close()
            moveTo(11.1f, 16f)
            lineTo(11.1f, 18f)
            lineTo(12.9f, 18f)
            lineTo(12.9f, 16f)
            close()
        }
    }
}
