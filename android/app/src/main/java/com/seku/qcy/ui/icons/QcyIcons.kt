package com.seku.qcy.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Tümü 24dp viewport ve tutarlı 1.8dp yuvarlatılmış çizgi ağırlığıyla çizilmiş özel ikon seti.
 * material-icons-extended bağımlılığı gerektirmez.
 */
object QcyIcons {
    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.85f,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }.build()

    val Home: ImageVector by lazy {
        strokeIcon("Home") {
            // Kulaklık kontrol kalkanı / ana kontrol simgesi
            moveTo(4f, 11f)
            lineTo(12f, 4.5f)
            lineTo(20f, 11f)
            moveTo(6.5f, 9.5f)
            verticalLineTo(19f)
            curveTo(6.5f, 19.8f, 7.2f, 20.5f, 8f, 20.5f)
            horizontalLineTo(16f)
            curveTo(16.8f, 20.5f, 17.5f, 19.8f, 17.5f, 19f)
            verticalLineTo(9.5f)
            moveTo(10f, 20.5f)
            verticalLineTo(15f)
            horizontalLineTo(14f)
            verticalLineTo(20.5f)
        }
    }

    val Equalizer: ImageVector by lazy {
        strokeIcon("Equalizer") {
            moveTo(5.5f, 4.5f)
            verticalLineTo(19.5f)
            moveTo(12f, 4.5f)
            verticalLineTo(19.5f)
            moveTo(18.5f, 4.5f)
            verticalLineTo(19.5f)
            // Sürgü başları
            moveTo(3.5f, 14f)
            horizontalLineTo(7.5f)
            moveTo(10f, 8.5f)
            horizontalLineTo(14f)
            moveTo(16.5f, 12.5f)
            horizontalLineTo(20.5f)
        }
    }

    val TouchGesture: ImageVector by lazy {
        strokeIcon("TouchGesture") {
            // Dokunuş halkaları ve parmak ucu
            moveTo(12f, 11.5f)
            verticalLineTo(18.5f)
            curveTo(12f, 19.9f, 13.1f, 21f, 14.5f, 21f)
            horizontalLineTo(16f)
            curveTo(17.7f, 21f, 19f, 19.7f, 19f, 18f)
            verticalLineTo(14.5f)
            curveTo(19f, 13.4f, 18.1f, 12.5f, 17f, 12.5f)
            horizontalLineTo(14.5f)
            moveTo(12f, 11.5f)
            verticalLineTo(8.5f)
            curveTo(12f, 7.4f, 11.1f, 6.5f, 10f, 6.5f)
            curveTo(8.9f, 6.5f, 8f, 7.4f, 8f, 8.5f)
            verticalLineTo(14f)
            lineTo(6.2f, 13.1f)
            curveTo(5.3f, 12.7f, 4.4f, 13.5f, 4.8f, 14.4f)
            lineTo(7.3f, 19.2f)
            curveTo(8f, 20.3f, 9.2f, 21f, 10.5f, 21f)
            horizontalLineTo(14.5f)
            // Üst dokunuş dalgası
            moveTo(6f, 6f)
            curveTo(7f, 4.2f, 8.5f, 3.2f, 10.2f, 3.2f)
            curveTo(11.9f, 3.2f, 13.4f, 4.2f, 14.4f, 6f)
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            moveTo(12f, 9f)
            arcTo(3f, 3f, 0f, true, true, 11.99f, 9f)
            moveTo(19.4f, 15f)
            arcTo(1.65f, 1.65f, 0f, false, false, 19.73f, 16.82f)
            lineTo(19.79f, 16.88f)
            arcTo(2f, 2f, 0f, false, true, 16.96f, 19.71f)
            lineTo(16.9f, 19.65f)
            arcTo(1.65f, 1.65f, 0f, false, false, 15.08f, 19.32f)
            arcTo(1.65f, 1.65f, 0f, false, false, 14.08f, 20.83f)
            verticalLineTo(21f)
            arcTo(2f, 2f, 0f, false, true, 10.08f, 21f)
            verticalLineTo(20.91f)
            arcTo(1.65f, 1.65f, 0f, false, false, 9f, 19.4f)
            arcTo(1.65f, 1.65f, 0f, false, false, 7.18f, 19.73f)
            lineTo(7.12f, 19.79f)
            arcTo(2f, 2f, 0f, false, true, 4.29f, 16.96f)
            lineTo(4.35f, 16.9f)
            arcTo(1.65f, 1.65f, 0f, false, false, 4.68f, 15.08f)
            arcTo(1.65f, 1.65f, 0f, false, false, 3.17f, 14.08f)
            horizontalLineTo(3f)
            arcTo(2f, 2f, 0f, false, true, 3f, 10.08f)
            horizontalLineTo(3.09f)
            arcTo(1.65f, 1.65f, 0f, false, false, 4.6f, 9f)
            arcTo(1.65f, 1.65f, 0f, false, false, 4.27f, 7.18f)
            lineTo(4.21f, 7.12f)
            arcTo(2f, 2f, 0f, false, true, 7.04f, 4.29f)
            lineTo(7.1f, 4.35f)
            arcTo(1.65f, 1.65f, 0f, false, false, 8.92f, 4.68f)
            horizontalLineTo(9f)
            arcTo(1.65f, 1.65f, 0f, false, false, 9.92f, 3.17f)
            verticalLineTo(3f)
            arcTo(2f, 2f, 0f, false, true, 13.92f, 3f)
            verticalLineTo(3.09f)
            arcTo(1.65f, 1.65f, 0f, false, false, 14.92f, 4.6f)
            arcTo(1.65f, 1.65f, 0f, false, false, 16.74f, 4.27f)
            lineTo(16.8f, 4.21f)
            arcTo(2f, 2f, 0f, false, true, 19.63f, 7.04f)
            lineTo(19.57f, 7.1f)
            arcTo(1.65f, 1.65f, 0f, false, false, 19.24f, 8.92f)
            verticalLineTo(9f)
            arcTo(1.65f, 1.65f, 0f, false, false, 20.75f, 9.92f)
            horizontalLineTo(21f)
            arcTo(2f, 2f, 0f, false, true, 21f, 13.92f)
            horizontalLineTo(20.91f)
            arcTo(1.65f, 1.65f, 0f, false, false, 19.4f, 15f)
            close()
        }
    }

    val AncNoiseCancelling: ImageVector by lazy {
        strokeIcon("AncNoiseCancelling") {
            // Akustik kalkan + bastırılmış dış dalga
            moveTo(12f, 3.5f)
            lineTo(18.5f, 6.2f)
            verticalLineTo(11.8f)
            curveTo(18.5f, 16f, 15.7f, 19.2f, 12f, 20.5f)
            curveTo(8.3f, 19.2f, 5.5f, 16f, 5.5f, 11.8f)
            verticalLineTo(6.2f)
            close()
            moveTo(9.2f, 12f)
            horizontalLineTo(14.8f)
        }
    }

    val AncTransparency: ImageVector by lazy {
        strokeIcon("AncTransparency") {
            // Açık ses dalgaları
            moveTo(12f, 9.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 11.99f, 9.5f)
            moveTo(7.8f, 7.8f)
            curveTo(6.3f, 9.3f, 6.3f, 14.7f, 7.8f, 16.2f)
            moveTo(16.2f, 7.8f)
            curveTo(17.7f, 9.3f, 17.7f, 14.7f, 16.2f, 16.2f)
            moveTo(4.7f, 5.4f)
            curveTo(2.5f, 8.2f, 2.5f, 15.8f, 4.7f, 18.6f)
            moveTo(19.3f, 5.4f)
            curveTo(21.5f, 8.2f, 21.5f, 15.8f, 19.3f, 18.6f)
        }
    }

    val AncOff: ImageVector by lazy {
        strokeIcon("AncOff") {
            moveTo(12f, 4.5f)
            arcTo(7.5f, 7.5f, 0f, true, true, 11.99f, 4.5f)
            moveTo(8.5f, 12f)
            horizontalLineTo(15.5f)
        }
    }

    val AncOther: ImageVector by lazy {
        strokeIcon("AncOther") {
            moveTo(4f, 12f)
            horizontalLineTo(7f)
            lineTo(9.5f, 6.5f)
            lineTo(14.5f, 17.5f)
            lineTo(17f, 12f)
            horizontalLineTo(20f)
        }
    }

    val Bluetooth: ImageVector by lazy {
        strokeIcon("Bluetooth") {
            moveTo(7f, 7.5f)
            lineTo(16.5f, 16.5f)
            lineTo(12f, 20.5f)
            verticalLineTo(3.5f)
            lineTo(16.5f, 7.5f)
            lineTo(7f, 16.5f)
        }
    }

    val BluetoothOff: ImageVector by lazy {
        strokeIcon("BluetoothOff") {
            moveTo(12f, 7.5f)
            verticalLineTo(3.5f)
            lineTo(16.5f, 7.5f)
            lineTo(14.3f, 9.5f)
            moveTo(12f, 12.8f)
            verticalLineTo(20.5f)
            lineTo(16.2f, 16.8f)
            moveTo(4f, 4f)
            lineTo(20f, 20f)
            moveTo(7f, 16.5f)
            lineTo(11f, 13f)
        }
    }

    val Bolt: ImageVector by lazy {
        strokeIcon("Bolt", strokeWidth = 1.9f) {
            moveTo(13.5f, 2.5f)
            lineTo(6.5f, 13f)
            horizontalLineTo(12f)
            lineTo(10.5f, 21.5f)
            lineTo(17.5f, 11f)
            horizontalLineTo(12f)
            close()
        }
    }

    val FindSound: ImageVector by lazy {
        strokeIcon("FindSound") {
            moveTo(5f, 10f)
            horizontalLineTo(8.5f)
            lineTo(13f, 6f)
            verticalLineTo(18f)
            lineTo(8.5f, 14f)
            horizontalLineTo(5f)
            close()
            moveTo(16.2f, 9.2f)
            curveTo(17.5f, 10.6f, 17.5f, 13.4f, 16.2f, 14.8f)
            moveTo(18.8f, 6.8f)
            curveTo(21.2f, 9.6f, 21.2f, 14.4f, 18.8f, 17.2f)
        }
    }

    val EarbudLeft: ImageVector by lazy {
        strokeIcon("EarbudLeft") {
            moveTo(10.5f, 4.5f)
            curveTo(7.5f, 4.5f, 5.5f, 6.7f, 5.5f, 9.5f)
            curveTo(5.5f, 12.1f, 7.4f, 14f, 10f, 14.2f)
            verticalLineTo(19.5f)
            curveTo(10f, 20.3f, 10.7f, 21f, 11.5f, 21f)
            curveTo(12.3f, 21f, 13f, 20.3f, 13f, 19.5f)
            verticalLineTo(13.5f)
            curveTo(14.5f, 12.7f, 15.5f, 11.2f, 15.5f, 9.5f)
            curveTo(15.5f, 6.7f, 13.3f, 4.5f, 10.5f, 4.5f)
            close()
            moveTo(15.5f, 9.5f)
            horizontalLineTo(18f)
        }
    }

    val EarbudRight: ImageVector by lazy {
        strokeIcon("EarbudRight") {
            moveTo(13.5f, 4.5f)
            curveTo(16.5f, 4.5f, 18.5f, 6.7f, 18.5f, 9.5f)
            curveTo(18.5f, 12.1f, 16.6f, 14f, 14f, 14.2f)
            verticalLineTo(19.5f)
            curveTo(14f, 20.3f, 13.3f, 21f, 12.5f, 21f)
            curveTo(11.7f, 21f, 11f, 20.3f, 11f, 19.5f)
            verticalLineTo(13.5f)
            curveTo(9.5f, 12.7f, 8.5f, 11.2f, 8.5f, 9.5f)
            curveTo(8.5f, 6.7f, 10.7f, 4.5f, 13.5f, 4.5f)
            close()
            moveTo(8.5f, 9.5f)
            horizontalLineTo(6f)
        }
    }

    val ChargingCase: ImageVector by lazy {
        strokeIcon("ChargingCase") {
            moveTo(6.5f, 5.5f)
            horizontalLineTo(17.5f)
            curveTo(19.2f, 5.5f, 20.5f, 6.8f, 20.5f, 8.5f)
            verticalLineTo(15.5f)
            curveTo(20.5f, 17.2f, 19.2f, 18.5f, 17.5f, 18.5f)
            horizontalLineTo(6.5f)
            curveTo(4.8f, 18.5f, 3.5f, 17.2f, 3.5f, 15.5f)
            verticalLineTo(8.5f)
            curveTo(3.5f, 6.8f, 4.8f, 5.5f, 6.5f, 5.5f)
            close()
            moveTo(3.5f, 10.5f)
            horizontalLineTo(20.5f)
            moveTo(10.5f, 13.5f)
            horizontalLineTo(13.5f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            moveTo(19.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, true, true, 17.3f, 6.7f)
            moveTo(17.3f, 4f)
            verticalLineTo(7.2f)
            horizontalLineTo(14.1f)
        }
    }

    val Disconnect: ImageVector by lazy {
        strokeIcon("Disconnect") {
            moveTo(15f, 7f)
            horizontalLineTo(17f)
            arcTo(5f, 5f, 0f, false, true, 17f, 17f)
            horizontalLineTo(15f)
            moveTo(9f, 17f)
            horizontalLineTo(7f)
            arcTo(5f, 5f, 0f, false, true, 7f, 7f)
            horizontalLineTo(9f)
            moveTo(4f, 4f)
            lineTo(20f, 20f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            moveTo(9.5f, 6.5f)
            lineTo(15f, 12f)
            lineTo(9.5f, 17.5f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check", strokeWidth = 2.1f) {
            moveTo(5.5f, 12.5f)
            lineTo(10f, 17f)
            lineTo(18.5f, 7.5f)
        }
    }

    val Warning: ImageVector by lazy {
        strokeIcon("Warning") {
            moveTo(12f, 4f)
            lineTo(20.5f, 19f)
            horizontalLineTo(3.5f)
            close()
            moveTo(12f, 10f)
            verticalLineTo(13.8f)
            moveTo(12f, 16.6f)
            verticalLineTo(16.8f)
        }
    }

    val Reset: ImageVector by lazy {
        strokeIcon("Reset") {
            moveTo(5f, 12f)
            arcTo(7f, 7f, 0f, true, false, 7.2f, 6.9f)
            moveTo(5f, 4.5f)
            verticalLineTo(7.5f)
            horizontalLineTo(8f)
            moveTo(12f, 9f)
            verticalLineTo(12.5f)
            lineTo(14.5f, 14f)
        }
    }

    val Rename: ImageVector by lazy {
        strokeIcon("Rename") {
            moveTo(15.5f, 4.5f)
            lineTo(19.5f, 8.5f)
            lineTo(9f, 19f)
            horizontalLineTo(5f)
            verticalLineTo(15f)
            close()
            moveTo(13.5f, 6.5f)
            lineTo(17.5f, 10.5f)
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            moveTo(12f, 4f)
            arcTo(8f, 8f, 0f, true, true, 11.99f, 4f)
            moveTo(12f, 11f)
            verticalLineTo(16f)
            moveTo(12f, 8.1f)
            verticalLineTo(8.3f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6.5f, 6.5f)
            lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f)
            lineTo(6.5f, 17.5f)
        }
    }

    val ShieldCheck: ImageVector by lazy {
        strokeIcon("ShieldCheck") {
            moveTo(12f, 3.5f)
            lineTo(19f, 6.2f)
            verticalLineTo(11.8f)
            curveTo(19f, 16.2f, 16f, 19.4f, 12f, 20.8f)
            curveTo(8f, 19.4f, 5f, 16.2f, 5f, 11.8f)
            verticalLineTo(6.2f)
            close()
            moveTo(9f, 12.2f)
            lineTo(11.1f, 14.3f)
            lineTo(15.2f, 9.8f)
        }
    }

    val Balance: ImageVector by lazy {
        strokeIcon("Balance") {
            moveTo(4f, 12f)
            horizontalLineTo(20f)
            moveTo(12f, 7f)
            verticalLineTo(17f)
            moveTo(6.5f, 9.5f)
            verticalLineTo(14.5f)
            moveTo(17.5f, 9.5f)
            verticalLineTo(14.5f)
        }
    }

    val Call: ImageVector by lazy {
        strokeIcon("Call") {
            moveTo(6.5f, 4.5f)
            horizontalLineTo(9.5f)
            lineTo(10.8f, 8.3f)
            lineTo(8.8f, 9.8f)
            curveTo(9.8f, 12f, 12f, 14.2f, 14.2f, 15.2f)
            lineTo(15.7f, 13.2f)
            lineTo(19.5f, 14.5f)
            verticalLineTo(17.5f)
            curveTo(19.5f, 18.6f, 18.6f, 19.5f, 17.5f, 19.5f)
            curveTo(10.2f, 19.1f, 4.9f, 13.8f, 4.5f, 6.5f)
            curveTo(4.5f, 5.4f, 5.4f, 4.5f, 6.5f, 4.5f)
            close()
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            moveTo(4.5f, 7f)
            horizontalLineTo(19.5f)
            moveTo(9.5f, 7f)
            verticalLineTo(4.8f)
            horizontalLineTo(14.5f)
            verticalLineTo(7f)
            moveTo(7f, 7f)
            lineTo(7.8f, 19f)
            curveTo(7.9f, 19.9f, 8.6f, 20.5f, 9.5f, 20.5f)
            horizontalLineTo(14.5f)
            curveTo(15.4f, 20.5f, 16.1f, 19.9f, 16.2f, 19f)
            lineTo(17f, 7f)
        }
    }
}
