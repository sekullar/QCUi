package com.seku.qcy.ui.components

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.AncKind
import com.seku.qcy.ui.theme.GyroTiltState
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import kotlin.math.PI
import kotlin.math.sin

private const val TWO_PI_F = (2.0 * PI).toFloat()

/**
 * ANC atmosferi AGSL fragment shader'ı (API 33+).
 * - ANC (NoiseCancelling): sakin, yoğun, içe doğru nefes alan akustik "ses balonu"
 * - Şeffaf (Transparency): merkezden dışa yayılan berrak ortam dalgaları
 * - Normal (Off/Other): nötr mat yüzey
 * Tüm modlar arası ağırlıklarla pürüzsüz morph yapar; jiroskop eğimi odak noktasını kaydırır.
 */
private const val ANC_ATMOSPHERE_AGSL = """
uniform float2 uResolution;
uniform float uPhase;
uniform float uAncWeight;
uniform float uTransWeight;
uniform float2 uTilt;
uniform float4 uBaseColor;
uniform float4 uAncColor;
uniform float4 uTransColor;
uniform float uIsDark;

half4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;

    // Jiroskop paralaksı: arka atmosfer kulaklıkların ters yönünde hafifçe kayar
    float2 center = float2(0.5, 0.54) + uTilt * float2(0.012, 0.014);
    float2 delta = uv - center;
    float2 p = float2(delta.x * aspect, delta.y);
    float dist = length(p);
    // Yatay akustik saha (kulaklık çiftini saracak biçimde hafif eliptik)
    float ellipDist = length(float2(delta.x * aspect * 0.72, delta.y * 1.12));

    float3 col = uBaseColor.rgb;
    float themeGain = mix(0.85, 1.18, uIsDark);

    // 1. ANC: sakin, yoğun ses balonu + koruyucu eşmerkezli kabuk
    if (uAncWeight > 0.002) {
        float breathe = sin(uPhase) * 0.025;
        float rBubble = 0.44 + breathe;
        // İç yoğun akustik alan
        float core = exp(-ellipDist * ellipDist * 5.2);
        // Sakin kabuk sınırı (ses yalıtım halkası)
        float shell = exp(-pow((ellipDist - rBubble) * 11.5, 2.0));
        float innerShell = exp(-pow((ellipDist - (rBubble * 0.62 - breathe * 0.5)) * 13.0, 2.0));
        float ancStrength = uAncWeight * themeGain * (core * 0.20 + shell * 0.22 + innerShell * 0.10);
        col = mix(col, uAncColor.rgb, clamp(ancStrength, 0.0, 0.48));
    }

    // 2. Şeffaf: merkezden dışa yayılan berrak akustik dalgalar
    if (uTransWeight > 0.002) {
        float tNorm = fract(uPhase / 6.2831853);
        float w1 = fract(tNorm);
        float w2 = fract(tNorm + 0.3333);
        float w3 = fract(tNorm + 0.6666);

        float r1 = 0.10 + w1 * 0.92;
        float r2 = 0.10 + w2 * 0.92;
        float r3 = 0.10 + w3 * 0.92;

        float ring1 = exp(-pow((dist - r1) * 18.0, 2.0)) * (1.0 - w1) * smoothstep(0.0, 0.12, w1);
        float ring2 = exp(-pow((dist - r2) * 18.0, 2.0)) * (1.0 - w2) * smoothstep(0.0, 0.12, w2);
        float ring3 = exp(-pow((dist - r3) * 18.0, 2.0)) * (1.0 - w3) * smoothstep(0.0, 0.12, w3);

        float airyWash = exp(-dist * dist * 2.4) * 0.11;
        float ripples = (ring1 + ring2 + ring3) * 0.24;
        float transStrength = uTransWeight * themeGain * (airyWash + ripples);
        col = mix(col, uTransColor.rgb, clamp(transStrength, 0.0, 0.42));
    }

    return half4(col, 1.0);
}
"""

/**
 * Hero sahnesi arkasındaki canlı ANC atmosfer katmanı.
 * - API 33+ (Android 13+): AGSL `RuntimeShader` ile düşük maliyetli, sıfır-tahsisli GPU yüzeyi.
 * - API 29–32 ve animasyon kapalı mod: önceden önbelleğe alınmış radyal gradyan + halka yedeği.
 * - Tüm animasyon değerleri yalnızca çizim fazında okunur (0 recomposition, 0 per-frame allocation).
 */
@Composable
fun AncAtmosphereBackground(
    ancKind: AncKind?,
    phaseState: State<Float>,
    gyroTilt: GyroTiltState?,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val inspection = LocalInspectionMode.current

    val spec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatParallax)
    val ancWeightState = animateFloatAsState(
        targetValue = if (ancKind == AncKind.NoiseCancelling) 1f else 0f,
        animationSpec = spec,
        label = "ancAtmosphereWeight",
    )
    val transWeightState = animateFloatAsState(
        targetValue = if (ancKind == AncKind.Transparency) 1f else 0f,
        animationSpec = spec,
        label = "transAtmosphereWeight",
    )

    val baseColor = MaterialTheme.colorScheme.surfaceContainerLow
    val ancColor = MaterialTheme.colorScheme.primary
    val transColor = MaterialTheme.colorScheme.secondary
    val isDark = baseColor.luminance() < 0.4f

    val useShader = !inspection && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    if (useShader) {
        AncAtmosphereShaderLayer(
            phaseState = phaseState,
            ancWeightState = ancWeightState,
            transWeightState = transWeightState,
            gyroTilt = gyroTilt,
            baseColor = baseColor,
            ancColor = ancColor,
            transColor = transColor,
            isDark = isDark,
            animationsEnabled = animationsEnabled,
            modifier = modifier,
        )
    } else {
        AncAtmosphereFallbackLayer(
            phaseState = phaseState,
            ancWeightState = ancWeightState,
            transWeightState = transWeightState,
            gyroTilt = gyroTilt,
            baseColor = baseColor,
            ancColor = ancColor,
            transColor = transColor,
            isDark = isDark,
            animationsEnabled = animationsEnabled,
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AncAtmosphereShaderLayer(
    phaseState: State<Float>,
    ancWeightState: State<Float>,
    transWeightState: State<Float>,
    gyroTilt: GyroTiltState?,
    baseColor: Color,
    ancColor: Color,
    transColor: Color,
    isDark: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val shader = remember {
        runCatching { RuntimeShader(ANC_ATMOSPHERE_AGSL) }.getOrNull()
    }
    if (shader == null) {
        AncAtmosphereFallbackLayer(
            phaseState = phaseState,
            ancWeightState = ancWeightState,
            transWeightState = transWeightState,
            gyroTilt = gyroTilt,
            baseColor = baseColor,
            ancColor = ancColor,
            transColor = transColor,
            isDark = isDark,
            animationsEnabled = animationsEnabled,
            modifier = modifier,
        )
        return
    }

    val nativePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val darkFlag = if (isDark) 1f else 0f

            // Sabit renk ve çözünürlük üniformalarını yalnızca boyut/tema değiştiğinde güncelle
            shader.setFloatUniform("uResolution", w, h)
            shader.setFloatUniform("uBaseColor", baseColor.red, baseColor.green, baseColor.blue, 1f)
            shader.setFloatUniform("uAncColor", ancColor.red, ancColor.green, ancColor.blue, 1f)
            shader.setFloatUniform("uTransColor", transColor.red, transColor.green, transColor.blue, 1f)
            shader.setFloatUniform("uIsDark", darkFlag)

            onDrawBehind {
                val ancW = ancWeightState.value
                val transW = transWeightState.value
                if (ancW <= 0.002f && transW <= 0.002f) {
                    drawRect(color = baseColor)
                    return@onDrawBehind
                }

                val phase = if (animationsEnabled) phaseState.value else 0.7f
                val tiltY = gyroTilt?.tiltY ?: 0f
                val tiltX = gyroTilt?.tiltX ?: 0f

                shader.setFloatUniform("uPhase", phase)
                shader.setFloatUniform("uAncWeight", ancW)
                shader.setFloatUniform("uTransWeight", transW)
                shader.setFloatUniform("uTilt", tiltY, tiltX)

                nativePaint.shader = shader
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(0f, 0f, w, h, nativePaint)
                }
            }
        },
    )
}

@Composable
private fun AncAtmosphereFallbackLayer(
    phaseState: State<Float>,
    ancWeightState: State<Float>,
    transWeightState: State<Float>,
    gyroTilt: GyroTiltState?,
    baseColor: Color,
    ancColor: Color,
    transColor: Color,
    isDark: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val baseGain = if (isDark) 1.15f else 0.85f

            // Birim radyal gradyanlar (drawWithCache içinde bir kez oluşturulur, 0 allocation/frame)
            val ancBubbleBrush = Brush.radialGradient(
                0f to ancColor.copy(alpha = 0.24f * baseGain),
                0.55f to ancColor.copy(alpha = 0.11f * baseGain),
                0.85f to ancColor.copy(alpha = 0.04f * baseGain),
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = 1f,
            )
            val transWashBrush = Brush.radialGradient(
                0f to transColor.copy(alpha = 0.18f * baseGain),
                0.65f to transColor.copy(alpha = 0.06f * baseGain),
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = 1f,
            )
            val shellStroke = Stroke(width = 1.4.dp.toPx())
            val rippleStroke = Stroke(width = 1.6.dp.toPx())
            val tiltScaleX = 1.4.dp.toPx()
            val tiltScaleY = 1.0.dp.toPx()

            onDrawBehind {
                drawRect(color = baseColor)

                val ancW = ancWeightState.value
                val transW = transWeightState.value
                if (ancW <= 0.002f && transW <= 0.002f) return@onDrawBehind

                val phase = if (animationsEnabled) phaseState.value else 0.6f
                val cx = w * 0.5f + (gyroTilt?.tiltY ?: 0f) * tiltScaleX
                val cy = h * 0.54f + (gyroTilt?.tiltX ?: 0f) * tiltScaleY

                // ANC: sakin yoğun ses balonu
                if (ancW > 0.002f) {
                    val breathe = if (animationsEnabled) sin(phase) * 0.035f else 0f
                    val rx = w * (0.42f + breathe)
                    val ry = h * (0.62f + breathe)
                    withTransform({
                        translate(left = cx, top = cy)
                        scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
                    }) {
                        drawCircle(
                            brush = ancBubbleBrush,
                            radius = 1f,
                            center = Offset.Zero,
                            alpha = ancW,
                        )
                    }
                    // Koruyucu kabuk halkası
                    val ringRx = w * (0.36f + breathe * 0.8f)
                    val ringRy = h * (0.48f + breathe * 0.8f)
                    drawOval(
                        color = ancColor.copy(alpha = 0.22f * ancW * baseGain),
                        topLeft = Offset(cx - ringRx, cy - ringRy),
                        size = androidx.compose.ui.geometry.Size(ringRx * 2f, ringRy * 2f),
                        style = shellStroke,
                    )
                }

                // Şeffaf: dışa yayılan ortam dalgaları
                if (transW > 0.002f) {
                    val washR = w * 0.48f
                    withTransform({
                        translate(left = cx, top = cy)
                        scale(scaleX = washR, scaleY = h * 0.65f, pivot = Offset.Zero)
                    }) {
                        drawCircle(
                            brush = transWashBrush,
                            radius = 1f,
                            center = Offset.Zero,
                            alpha = transW,
                        )
                    }

                    val tNorm = ((phase % TWO_PI_F) / TWO_PI_F).let { if (it < 0f) it + 1f else it }
                    val maxR = w * 0.52f
                    val minR = h * 0.16f
                    val ringCount = if (animationsEnabled) 3 else 1
                    for (i in 0 until ringCount) {
                        val p = if (animationsEnabled) (tNorm + i / 3f) % 1f else 0.45f
                        val r = minR + (maxR - minR) * p
                        val fadeInEdge = (p / 0.14f).coerceIn(0f, 1f)
                        val alpha = (1f - p) * fadeInEdge * 0.26f * transW * baseGain
                        if (alpha > 0.005f) {
                            drawCircle(
                                color = transColor.copy(alpha = alpha),
                                radius = r,
                                center = Offset(cx, cy),
                                style = rippleStroke,
                            )
                        }
                    }
                }
            }
        },
    )
}
