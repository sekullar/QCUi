package com.seku.qcy.ui.theme

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.math.PI

/**
 * Jiroskop tabanlı 3B paralaks eğim durumu (derece cinsinden, ±8° sınırlı).
 * Değerler yalnızca `graphicsLayer` ve `Canvas` çizim fazında okunur (0 recomposition).
 */
@Stable
class GyroTiltState {
    /** Yatay eğim (pitch delta, derece, -8..+8). */
    val tiltXState = mutableFloatStateOf(0f)

    /** Dikey eksen etrafında eğim (roll delta, derece, -8..+8). */
    val tiltYState = mutableFloatStateOf(0f)

    val tiltX: Float get() = tiltXState.floatValue
    val tiltY: Float get() = tiltYState.floatValue

    internal fun update(xDeg: Float, yDeg: Float) {
        tiltXState.floatValue = xDeg
        tiltYState.floatValue = yDeg
    }

    internal fun reset() {
        tiltXState.floatValue = 0f
        tiltYState.floatValue = 0f
    }
}

private const val RAD_TO_DEG = (180.0 / PI).toFloat()
private const val MAX_TILT_DEG = 8f
private const val LOW_PASS_ALPHA = 0.14f
private const val RECENTER_DRIFT = 0.008f

/**
 * `Sensor.TYPE_GAME_ROTATION_VECTOR` ile hafif, düşük geçişli filtreli jiroskop paralaksı.
 * - Uygulama arka plana geçtiğinde (`LocalAppResumed == false`), sekme gizlendiğinde (`active == false`)
 *   veya animasyonlar kapalıyken sensör kaydı tamamen kapatılır (sıfır pil/CPU tüketimi).
 * - İlk okunan telefon tutuş açısını referans alır ve yavaşça merkeze uyum sağlar.
 * - ±8° sert sınırıyla abartısız, "Akustik Hassasiyet" diline uygun gerçek 3B derinlik verir.
 */
@Composable
fun rememberGyroTiltState(
    active: Boolean = true,
): GyroTiltState {
    val state = remember { GyroTiltState() }
    val inspection = LocalInspectionMode.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val appResumed = LocalAppResumed.current
    val screenActive = LocalScreenActive.current

    val shouldListen = !inspection && active && animationsEnabled && appResumed && screenActive
    val context = LocalContext.current

    DisposableEffect(context, shouldListen) {
        if (!shouldListen) {
            state.reset()
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        if (sensorManager == null || sensor == null) {
            state.reset()
            return@DisposableEffect onDispose {}
        }

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var initialized = false
        var basePitch = 0f
        var baseRoll = 0f
        var smoothX = 0f
        var smoothY = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)

                // orientation[1] = pitch (öne/arkaya), orientation[2] = roll (sağa/sola)
                val pitchDeg = orientation[1] * RAD_TO_DEG
                val rollDeg = orientation[2] * RAD_TO_DEG

                if (!initialized) {
                    basePitch = pitchDeg
                    baseRoll = rollDeg
                    initialized = true
                    return
                }

                // Açı sarılmasını (-180..180) güvenli biçimde farka çevir
                val deltaPitch = wrapAngleDelta(pitchDeg - basePitch)
                val deltaRoll = wrapAngleDelta(rollDeg - baseRoll)

                // Telefon farklı bir tutuş açısında uzun süre kalırsa yavaşça yeni merkeze adapte ol
                basePitch += deltaPitch * RECENTER_DRIFT
                baseRoll += deltaRoll * RECENTER_DRIFT

                val targetX = (deltaPitch * 0.42f).coerceIn(-MAX_TILT_DEG, MAX_TILT_DEG)
                val targetY = (deltaRoll * 0.48f).coerceIn(-MAX_TILT_DEG, MAX_TILT_DEG)

                smoothX += (targetX - smoothX) * LOW_PASS_ALPHA
                smoothY += (targetY - smoothY) * LOW_PASS_ALPHA

                state.update(smoothX, smoothY)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    return state
}

private fun wrapAngleDelta(deg: Float): Float {
    var d = deg
    while (d > 180f) d -= 360f
    while (d < -180f) d += 360f
    return d
}
