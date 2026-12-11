package tech.devline.scropy_ui.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Unified geometric icons for Aura Control (AR sunglasses aesthetic, zero extra deps). */
internal object AuraIcons {
    private val stroke = SolidColor(Color.Black)

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.linePath(
        width: Float = 1.9f,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        path(
            stroke = stroke,
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    /** Sleek XREAL Aura AR Sunglasses silhouette (two dark lenses + slim nose bridge + temples). */
    val Glasses: ImageVector by lazy {
        icon("AuraArSunglasses") {
            // Left tinted lens (filled translucent silhouette + crisp rim)
            path(
                fill = stroke,
                fillAlpha = 0.24f,
                stroke = stroke,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.2f, 9.2f)
                lineTo(9.8f, 9.2f)
                curveTo(10.7f, 9.2f, 11.2f, 9.9f, 11.0f, 10.9f)
                lineTo(10.5f, 13.4f)
                curveTo(10.1f, 15.0f, 8.9f, 15.8f, 7.3f, 15.8f)
                lineTo(5.2f, 15.8f)
                curveTo(3.7f, 15.8f, 2.7f, 14.8f, 2.6f, 13.2f)
                lineTo(2.4f, 10.2f)
                curveTo(2.35f, 9.6f, 2.7f, 9.2f, 3.2f, 9.2f)
                close()
            }
            // Right tinted lens
            path(
                fill = stroke,
                fillAlpha = 0.24f,
                stroke = stroke,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14.2f, 9.2f)
                lineTo(20.8f, 9.2f)
                curveTo(21.3f, 9.2f, 21.65f, 9.6f, 21.6f, 10.2f)
                lineTo(21.4f, 13.2f)
                curveTo(21.3f, 14.8f, 20.3f, 15.8f, 18.8f, 15.8f)
                lineTo(16.7f, 15.8f)
                curveTo(15.1f, 15.8f, 13.9f, 15.0f, 13.5f, 13.4f)
                lineTo(13.0f, 10.9f)
                curveTo(12.8f, 9.9f, 13.3f, 9.2f, 14.2f, 9.2f)
                close()
            }
            // Slim sunglasses nose bridge & side temples
            linePath(width = 1.9f) {
                moveTo(10.8f, 10.3f)
                curveTo(11.4f, 9.7f, 12.6f, 9.7f, 13.2f, 10.3f)
                moveTo(1.5f, 9.8f)
                lineTo(2.4f, 10.0f)
                moveTo(21.6f, 10.0f)
                lineTo(22.5f, 9.8f)
            }
            // Subtle lens optical reflection diagonal
            linePath(width = 1.3f) {
                moveTo(4.6f, 11.4f)
                lineTo(6.3f, 13.5f)
                moveTo(15.7f, 11.4f)
                lineTo(17.4f, 13.5f)
            }
        }
    }

    val Wifi: ImageVector by lazy {
        icon("AuraWifi") {
            linePath {
                moveTo(2.8f, 9.2f)
                curveTo(8.0f, 4.4f, 16.0f, 4.4f, 21.2f, 9.2f)
            }
            linePath {
                moveTo(6.2f, 12.8f)
                curveTo(9.4f, 9.8f, 14.6f, 9.8f, 17.8f, 12.8f)
            }
            linePath {
                moveTo(9.6f, 16.2f)
                curveTo(11.0f, 15.0f, 13.0f, 15.0f, 14.4f, 16.2f)
            }
            path(fill = stroke) {
                moveTo(12f, 18.2f)
                arcTo(1.3f, 1.3f, 0f, true, true, 11.99f, 18.2f)
                close()
            }
        }
    }

    val WifiOff: ImageVector by lazy {
        icon("AuraWifiOff") {
            linePath {
                moveTo(4.0f, 4.0f)
                lineTo(20.0f, 20.0f)
            }
            linePath {
                moveTo(2.8f, 9.2f)
                curveTo(5.0f, 7.2f, 7.6f, 6.0f, 10.3f, 5.7f)
                moveTo(14.5f, 6.0f)
                curveTo(17.0f, 6.5f, 19.3f, 7.6f, 21.2f, 9.2f)
            }
            linePath {
                moveTo(6.2f, 12.8f)
                curveTo(7.8f, 11.3f, 9.8f, 10.5f, 11.8f, 10.5f)
            }
            path(fill = stroke) {
                moveTo(12f, 18.2f)
                arcTo(1.3f, 1.3f, 0f, true, true, 11.99f, 18.2f)
                close()
            }
        }
    }

    val Usb: ImageVector by lazy {
        icon("AuraUsb") {
            linePath {
                moveTo(12f, 19.5f)
                lineTo(12f, 5.5f)
            }
            linePath {
                moveTo(9.5f, 7.8f)
                lineTo(12f, 4.8f)
                lineTo(14.5f, 7.8f)
            }
            linePath {
                moveTo(12f, 14.5f)
                lineTo(7.5f, 11.8f)
                lineTo(7.5f, 9.5f)
            }
            linePath {
                moveTo(12f, 13.2f)
                lineTo(16.5f, 10.8f)
                lineTo(16.5f, 8.8f)
            }
            path(fill = stroke) {
                moveTo(12f, 18.2f)
                arcTo(1.7f, 1.7f, 0f, true, true, 11.99f, 18.2f)
                close()
            }
        }
    }

    val Cast: ImageVector by lazy {
        icon("AuraCast") {
            linePath {
                moveTo(3f, 8f)
                lineTo(3f, 6.5f)
                curveTo(3f, 5.4f, 3.9f, 4.5f, 5f, 4.5f)
                lineTo(19f, 4.5f)
                curveTo(20.1f, 4.5f, 21f, 5.4f, 21f, 6.5f)
                lineTo(21f, 17.5f)
                curveTo(21f, 18.6f, 20.1f, 19.5f, 19f, 19.5f)
                lineTo(14f, 19.5f)
            }
            linePath {
                moveTo(3f, 15.5f)
                curveTo(5.2f, 15.5f, 7f, 17.3f, 7f, 19.5f)
            }
            linePath {
                moveTo(3f, 11.8f)
                curveTo(7.3f, 11.8f, 10.7f, 15.2f, 10.7f, 19.5f)
            }
            path(fill = stroke) {
                moveTo(3.8f, 18.7f)
                arcTo(1.1f, 1.1f, 0f, true, true, 3.79f, 18.7f)
                close()
            }
        }
    }

    val Terminal: ImageVector by lazy {
        icon("AuraTerminal") {
            linePath {
                moveTo(4f, 6.5f)
                curveTo(4f, 5.4f, 4.9f, 4.5f, 6f, 4.5f)
                lineTo(18f, 4.5f)
                curveTo(19.1f, 4.5f, 20f, 5.4f, 20f, 6.5f)
                lineTo(20f, 17.5f)
                curveTo(20f, 18.6f, 19.1f, 19.5f, 18f, 19.5f)
                lineTo(6f, 19.5f)
                curveTo(4.9f, 19.5f, 4f, 18.6f, 4f, 17.5f)
                close()
            }
            linePath {
                moveTo(7.5f, 9.5f)
                lineTo(10.5f, 12f)
                lineTo(7.5f, 14.5f)
            }
            linePath {
                moveTo(12.5f, 14.5f)
                lineTo(16.5f, 14.5f)
            }
        }
    }

    val Back: ImageVector by lazy {
        icon("AuraBack") {
            linePath {
                moveTo(15f, 5.5f)
                lineTo(8.5f, 12f)
                lineTo(15f, 18.5f)
            }
        }
    }

    val Add: ImageVector by lazy {
        icon("AuraAdd") {
            linePath {
                moveTo(12f, 5.5f)
                lineTo(12f, 18.5f)
            }
            linePath {
                moveTo(5.5f, 12f)
                lineTo(18.5f, 12f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        icon("AuraEdit") {
            linePath {
                moveTo(15.5f, 5f)
                lineTo(19f, 8.5f)
                lineTo(8.8f, 18.7f)
                lineTo(4.5f, 19.5f)
                lineTo(5.3f, 15.2f)
                close()
            }
        }
    }

    val Delete: ImageVector by lazy {
        icon("AuraDelete") {
            linePath {
                moveTo(4.5f, 7f)
                lineTo(19.5f, 7f)
            }
            linePath {
                moveTo(9.5f, 4.5f)
                lineTo(14.5f, 4.5f)
            }
            linePath {
                moveTo(6.5f, 7f)
                lineTo(7.4f, 18.2f)
                curveTo(7.5f, 19.1f, 8.2f, 19.8f, 9.1f, 19.8f)
                lineTo(14.9f, 19.8f)
                curveTo(15.8f, 19.8f, 16.5f, 19.1f, 16.6f, 18.2f)
                lineTo(17.5f, 7f)
            }
            linePath {
                moveTo(10.2f, 10.5f)
                lineTo(10.2f, 16.2f)
            }
            linePath {
                moveTo(13.8f, 10.5f)
                lineTo(13.8f, 16.2f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("AuraCheck") {
            linePath {
                moveTo(5f, 12.5f)
                lineTo(9.8f, 17.2f)
                lineTo(19f, 7.2f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("AuraClose") {
            linePath {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
            linePath {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val Info: ImageVector by lazy {
        icon("AuraInfo") {
            linePath {
                moveTo(12f, 3.2f)
                arcTo(8.8f, 8.8f, 0f, true, true, 11.99f, 3.2f)
            }
            linePath {
                moveTo(12f, 11f)
                lineTo(12f, 16.5f)
            }
            path(fill = stroke) {
                moveTo(12f, 7.2f)
                arcTo(1.1f, 1.1f, 0f, true, true, 11.99f, 7.2f)
                close()
            }
        }
    }

    /** Globe icon for language selector. */
    val Globe: ImageVector by lazy {
        icon("AuraGlobe") {
            linePath {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
            }
            linePath(width = 1.6f) {
                moveTo(3.8f, 12f)
                lineTo(20.2f, 12f)
                moveTo(12f, 3.5f)
                curveTo(14.8f, 6.2f, 14.8f, 17.8f, 12f, 20.5f)
                moveTo(12f, 3.5f)
                curveTo(9.2f, 6.2f, 9.2f, 17.8f, 12f, 20.5f)
            }
        }
    }

    /** Display / resolution monitor icon. */
    val Display: ImageVector by lazy {
        icon("AuraDisplay") {
            linePath {
                moveTo(3.5f, 6.5f)
                curveTo(3.5f, 5.4f, 4.4f, 4.5f, 5.5f, 4.5f)
                lineTo(18.5f, 4.5f)
                curveTo(19.6f, 4.5f, 20.5f, 5.4f, 20.5f, 6.5f)
                lineTo(20.5f, 15.0f)
                curveTo(20.5f, 16.1f, 19.6f, 17.0f, 18.5f, 17.0f)
                lineTo(5.5f, 17.0f)
                curveTo(4.4f, 17.0f, 3.5f, 16.1f, 3.5f, 15.0f)
                close()
                moveTo(8.5f, 20.0f)
                lineTo(15.5f, 20.0f)
                moveTo(12f, 17.0f)
                lineTo(12f, 20.0f)
            }
        }
    }

    /** Speedometer / frame-rate gauge icon. */
    val Gauge: ImageVector by lazy {
        icon("AuraGauge") {
            linePath {
                moveTo(4.5f, 17.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 19.5f, 17.5f)
            }
            linePath {
                moveTo(12f, 14.5f)
                lineTo(16.2f, 10.3f)
            }
            path(fill = stroke) {
                moveTo(12f, 13.5f)
                arcTo(1.3f, 1.3f, 0f, true, true, 11.99f, 13.5f)
                close()
            }
        }
    }

    /** Lightning bolt icon for Smooth / 60fps. */
    val Bolt: ImageVector by lazy {
        icon("AuraBolt") {
            linePath {
                moveTo(13.2f, 3.5f)
                lineTo(6.2f, 13.2f)
                lineTo(11.6f, 13.2f)
                lineTo(10.8f, 20.5f)
                lineTo(17.8f, 10.8f)
                lineTo(12.4f, 10.8f)
                close()
            }
        }
    }

    /** Leaf / eco icon for 30fps cool & low-power mode. */
    val Eco: ImageVector by lazy {
        icon("AuraEco") {
            linePath {
                moveTo(19.2f, 4.8f)
                curveTo(11.2f, 4.8f, 5.5f, 8.8f, 5.5f, 16.2f)
                curveTo(5.5f, 17.4f, 5.8f, 18.2f, 6.2f, 18.8f)
                curveTo(13.2f, 19.2f, 19.2f, 14.2f, 19.2f, 4.8f)
                close()
            }
            linePath {
                moveTo(5.2f, 19.2f)
                curveTo(8.5f, 15.8f, 11.5f, 12.8f, 15.2f, 9.8f)
            }
        }
    }

    /** Quality tier bars (1, 2, or 3 bars) to distinguish Low / Medium / High at a glance. */
    val TierLow: ImageVector by lazy { qualityBarsIcon("AuraTierLow", active = 1) }
    val TierMid: ImageVector by lazy { qualityBarsIcon("AuraTierMid", active = 2) }
    val TierHigh: ImageVector by lazy { qualityBarsIcon("AuraTierHigh", active = 3) }

    private fun qualityBarsIcon(name: String, active: Int): ImageVector = icon(name) {
        val bars = listOf(
            Triple(5.5f, 14.0f, 18.5f),
            Triple(12.0f, 10.0f, 18.5f),
            Triple(18.5f, 5.5f, 18.5f),
        )
        bars.forEachIndexed { idx, (x, top, bottom) ->
            path(
                stroke = stroke,
                strokeAlpha = if (idx < active) 1f else 0.28f,
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(x, top)
                lineTo(x, bottom)
            }
        }
    }

    /** Floating cast screen + control hand mark matching the launcher icon. */
    val CastHand: ImageVector by lazy {
        icon("AuraCastHand") {
            linePath {
                moveTo(3f, 8.8f)
                lineTo(3f, 6.2f)
                curveTo(3f, 5.1f, 3.9f, 4.2f, 5f, 4.2f)
                lineTo(18.5f, 4.2f)
                curveTo(19.6f, 4.2f, 20.5f, 5.1f, 20.5f, 6.2f)
                lineTo(20.5f, 13.5f)
                curveTo(20.5f, 14.5f, 19.7f, 15.3f, 18.7f, 15.4f)
            }
            linePath {
                moveTo(3f, 12.2f)
                curveTo(5.6f, 12.2f, 7.8f, 14.4f, 7.8f, 17f)
            }
            linePath {
                moveTo(3f, 15.2f)
                curveTo(4.0f, 15.2f, 4.8f, 16.0f, 4.8f, 17f)
            }
            linePath {
                moveTo(13.8f, 10.2f)
                lineTo(13.8f, 15.6f)
                lineTo(12.2f, 14.4f)
                curveTo(11.4f, 13.8f, 10.4f, 14.6f, 10.9f, 15.5f)
                lineTo(12.7f, 18.6f)
                curveTo(13.3f, 19.6f, 14.3f, 20.2f, 15.4f, 20.2f)
                lineTo(17.0f, 20.2f)
                curveTo(18.7f, 20.2f, 20.0f, 18.8f, 20.0f, 17.1f)
                lineTo(20.0f, 14.8f)
                curveTo(20.0f, 13.7f, 19.1f, 13.1f, 18.1f, 13.3f)
                curveTo(17.8f, 12.4f, 16.8f, 12.1f, 16.0f, 12.5f)
                lineTo(16.0f, 10.2f)
                curveTo(16.0f, 9.2f, 13.8f, 9.2f, 13.8f, 10.2f)
                close()
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("AuraChevronRight") {
            linePath {
                moveTo(9f, 5.5f)
                lineTo(15.5f, 12f)
                lineTo(9f, 18.5f)
            }
        }
    }
}
