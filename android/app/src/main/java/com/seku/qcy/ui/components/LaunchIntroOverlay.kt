package com.seku.qcy.ui.components

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.seku.qcy.ui.theme.LocalAnimationsEnabled

private const val PREFS_NAME = "qcy_ui_intro_prefs"
private const val KEY_SEEN_INTRO = "seen_launch_intro"

private val IntroTealTop = Color(0xFF0E8A94)
private val IntroTealBottom = Color(0xFF05383D)
private val IntroAmberDot = Color(0xFFF2A65A)

/**
 * Uygulama açılış introsu (≤ 860 ms, dokunarak atlanabilir).
 * - İlk açılışta: launcher logosu (Q halkası + kuyruk + kehribar nokta) ikiye ayrılıp
 *   sol ve sağ kulaklık siluetine dönüşür, ardından canlı uygulamaya çözünür.
 * - Sonraki açılışlarda: çok kısa (280 ms) pürüzsüz bir logo nefesiyle açılır.
 * - `LocalAnimationsEnabled == false` ise hiç oynatılmadan anında biter.
 * - Tüm çizim tek `Canvas`/`drawWithCache` bloğunda yapılır (0 recomposition, 0 per-frame allocation).
 */
@Composable
fun LaunchIntroOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val inspection = LocalInspectionMode.current
    val context = LocalContext.current

    if (!animationsEnabled || inspection) {
        LaunchedEffect(Unit) { onFinished() }
        return
    }

    val isQuickRepeat = remember(context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getBoolean(KEY_SEEN_INTRO, false)
        if (!seen) {
            prefs.edit().putBoolean(KEY_SEEN_INTRO, true).apply()
        }
        seen
    }

    var skipped by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(skipped, isQuickRepeat) {
        if (skipped) {
            progress.animateTo(1f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
            onFinished()
            return@LaunchedEffect
        }
        val durationMs = if (isQuickRepeat) 280 else 840
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
        )
        onFinished()
    }

    val surfaceTarget = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { skipped = true }
            }
            .graphicsLayer {
                // Son %28'de temiz çözünme (0 recomposition)
                val p = progress.value
                val fadeT = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                val easedFade = easeOutCubic(fadeT)
                alpha = 1f - easedFade
            }
            .semantics {
                contentDescription = "QCUi açılıyor"
            },
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val cy = h * 0.48f
                    val unit = (size.minDimension * 0.145f).coerceIn(42.dp.toPx(), 72.dp.toPx())

                    val bgBrush = Brush.linearGradient(
                        colors = listOf(IntroTealTop, IntroTealBottom),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                    val amberGlowBrush = Brush.radialGradient(
                        0f to IntroAmberDot.copy(alpha = 0.55f),
                        0.45f to IntroAmberDot.copy(alpha = 0.16f),
                        1f to Color.Transparent,
                        center = Offset.Zero,
                        radius = 1f,
                    )
                    val ringStrokeWidth = unit * 0.22f
                    val ringStroke = Stroke(width = ringStrokeWidth, cap = StrokeCap.Round)
                    val waveStroke = Stroke(width = 2.dp.toPx())
                    val accentStroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)

                    onDrawBehind {
                        val p = progress.value

                        // Arka plan: başlangıçta ikondaki derin petrol-teal gradyan, sona doğru tema zeminine yakınlaşır
                        drawRect(brush = bgBrush)
                        if (p > 0.65f) {
                            val blend = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                            drawRect(color = surfaceTarget.copy(alpha = blend * 0.35f))
                        }

                        if (isQuickRepeat) {
                            // Sonraki açılışlar: kısa, rafine Q logosu nefesi + akustik halka
                            val scale = 0.92f + easeOutCubic(p) * 0.12f
                            val ringR = unit * 0.72f * scale

                            drawCircle(
                                color = Color.White.copy(alpha = 0.95f),
                                radius = ringR,
                                center = Offset(cx, cy),
                                style = ringStroke,
                            )
                            val tailStart = Offset(cx + ringR * 0.48f, cy + ringR * 0.48f)
                            val tailEnd = Offset(cx + ringR * 1.04f, cy + ringR * 1.04f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.95f),
                                start = tailStart,
                                end = tailEnd,
                                strokeWidth = ringStrokeWidth,
                                cap = StrokeCap.Round,
                            )
                            val dotCenter = Offset(cx + ringR * 1.15f, cy - ringR * 0.68f)
                            drawCircle(
                                color = IntroAmberDot,
                                radius = unit * 0.18f * scale,
                                center = dotCenter,
                            )
                            val waveR = ringR * (1.05f + p * 0.85f)
                            drawCircle(
                                color = IntroAmberDot.copy(alpha = (1f - p) * 0.45f),
                                radius = waveR,
                                center = Offset(cx, cy),
                                style = waveStroke,
                            )
                            return@onDrawBehind
                        }

                        // İlk açılış: Faz 1 (0..0.30) Q halkası + kehribar nokta parlaması
                        // Faz 2 (0.28..0.74) Halka ikiye ayrılıp sol/sağ kulaklık siluetine dönüşür
                        // Faz 3 (0.72..1.00) Kulaklıklar hafifçe süzülerek açılır
                        val introScaleT = easeOutBack((p / 0.28f).coerceIn(0f, 1f))
                        val splitT = easeInOutCubic(((p - 0.26f) / 0.46f).coerceIn(0f, 1f))
                        val liftT = easeOutCubic(((p - 0.70f) / 0.30f).coerceIn(0f, 1f))

                        val baseR = unit * 0.74f * (0.82f + 0.18f * introScaleT) * (1f + liftT * 0.06f)

                        // Kehribar noktadan yayılan ince akustik dalga halkası
                        if (p > 0.16f) {
                            val waveT = ((p - 0.16f) / 0.60f).coerceIn(0f, 1f)
                            val waveR = baseR * (0.9f + easeOutCubic(waveT) * 1.85f)
                            val waveAlpha = (1f - waveT) * 0.42f
                            drawCircle(
                                color = IntroAmberDot.copy(alpha = waveAlpha),
                                radius = waveR,
                                center = Offset(cx, cy),
                                style = waveStroke,
                            )
                        }

                        // Q halkası -> Sol & Sağ iki yay olarak ayrılır ve kulaklık kapsülüne dönüşür
                        val separation = splitT * unit * 0.96f
                        val budY = cy - splitT * unit * 0.16f - liftT * unit * 0.08f

                        // Halka yayları ayrılırken daralıp kulaklık üst başlığına oturur
                        val arcAlpha = (1f - ((splitT - 0.55f) / 0.45f).coerceIn(0f, 1f))
                        if (arcAlpha > 0.01f) {
                            val arcRadius = baseR * (1f - splitT * 0.36f)
                            val arcTopLeftLeft = Offset(cx - separation - arcRadius, budY - arcRadius)
                            val arcTopLeftRight = Offset(cx + separation - arcRadius, budY - arcRadius)
                            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                            // Sol yarım yay (90° -> 270°)
                            drawArc(
                                color = Color.White.copy(alpha = 0.96f * arcAlpha),
                                startAngle = 92f - (1f - splitT) * 4f,
                                sweepAngle = 176f + (1f - splitT) * 8f,
                                useCenter = false,
                                topLeft = arcTopLeftLeft,
                                size = arcSize,
                                style = ringStroke,
                            )
                            // Sağ yarım yay (-88° -> 88°)
                            drawArc(
                                color = Color.White.copy(alpha = 0.96f * arcAlpha),
                                startAngle = -88f - (1f - splitT) * 4f,
                                sweepAngle = 176f + (1f - splitT) * 8f,
                                useCenter = false,
                                topLeft = arcTopLeftRight,
                                size = arcSize,
                                style = ringStroke,
                            )
                        }

                        // Q kuyruğu: ilk fazda görünür, ayrılma sırasında sağ kulaklık sapına katlanarak söner
                        val tailAlpha = (1f - (splitT * 2.2f).coerceIn(0f, 1f)) * introScaleT.coerceIn(0f, 1f)
                        if (tailAlpha > 0.01f) {
                            val tailStart = Offset(cx + baseR * 0.48f, cy + baseR * 0.48f)
                            val tailEnd = Offset(
                                cx + baseR * (0.48f + 0.56f * introScaleT),
                                cy + baseR * (0.48f + 0.56f * introScaleT),
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.95f * tailAlpha),
                                start = tailStart,
                                end = tailEnd,
                                strokeWidth = ringStrokeWidth,
                                cap = StrokeCap.Round,
                            )
                        }

                        // Morphing sol ve sağ kulaklık siluetleri (splitT 0.25 -> 1.0)
                        val budMorph = ((splitT - 0.20f) / 0.80f).coerceIn(0f, 1f)
                        if (budMorph > 0.01f) {
                            val budScale = 0.76f + 0.24f * easeOutCubic(budMorph)
                            val headRx = unit * 0.34f * budScale
                            val headRy = unit * 0.28f * budScale
                            val stemW = unit * 0.19f * budScale
                            val stemH = unit * 0.72f * easeOutCubic(budMorph)

                            for (side in -1..1 step 2) {
                                val fSide = side.toFloat() // -1 = Sol, +1 = Sağ
                                val budCx = cx + fSide * separation
                                val tiltDeg = fSide * (1f - budMorph) * 18f

                                withTransform({
                                    rotate(degrees = tiltDeg, pivot = Offset(budCx, budY))
                                }) {
                                    // Kulaklık sapı (stem)
                                    val stemX = budCx - stemW * 0.5f - fSide * headRx * 0.24f
                                    val stemTop = budY + headRy * 0.18f
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.94f * budMorph),
                                        topLeft = Offset(stemX, stemTop),
                                        size = Size(stemW, stemH),
                                        cornerRadius = CornerRadius(stemW * 0.5f, stemW * 0.5f),
                                    )

                                    // Üst kapsül (kulaklık başı)
                                    drawOval(
                                        color = Color.White.copy(alpha = 0.96f * budMorph),
                                        topLeft = Offset(budCx - headRx, budY - headRy),
                                        size = Size(headRx * 2f, headRy * 2f),
                                    )

                                    // Silikon uç vurgusu
                                    val tipCx = budCx + fSide * headRx * 0.82f
                                    drawOval(
                                        color = lerp(IntroAmberDot, Color.White, 0.25f).copy(alpha = 0.85f * budMorph),
                                        topLeft = Offset(tipCx - headRx * 0.34f, budY - headRy * 0.46f),
                                        size = Size(headRx * 0.68f, headRy * 0.92f),
                                    )

                                    // Sap üzerinde ince kehribar/teal akustik çizgi
                                    val lineX = stemX + stemW * 0.5f
                                    drawLine(
                                        color = IntroTealTop.copy(alpha = 0.85f * budMorph),
                                        start = Offset(lineX, stemTop + stemH * 0.22f),
                                        end = Offset(lineX, stemTop + stemH * 0.54f),
                                        strokeWidth = accentStroke.width,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }

                        // Kehribar vurgu noktası (başta Q sağ üst köşede, sonra merkeze kayıp akustik ışık olarak çözünür)
                        val dotAlpha = (1f - ((splitT - 0.35f) / 0.50f).coerceIn(0f, 1f)) * introScaleT.coerceIn(0f, 1f)
                        if (dotAlpha > 0.01f) {
                            val dotX = cx + baseR * 1.15f * (1f - splitT * 0.85f)
                            val dotY = cy - baseR * 0.68f * (1f - splitT * 0.85f)
                            val dotR = unit * 0.19f * (1f + splitT * 0.35f)

                            withTransform({
                                translate(left = dotX, top = dotY)
                                scale(scaleX = dotR * 3.2f, scaleY = dotR * 3.2f, pivot = Offset.Zero)
                            }) {
                                drawCircle(
                                    brush = amberGlowBrush,
                                    radius = 1f,
                                    center = Offset.Zero,
                                    alpha = dotAlpha,
                                )
                            }
                            drawCircle(
                                color = IntroAmberDot.copy(alpha = dotAlpha),
                                radius = dotR,
                                center = Offset(dotX, dotY),
                            )
                        }
                    }
                },
        )
    }
}

private fun easeOutCubic(t: Float): Float {
    val inv = 1f - t
    return 1f - inv * inv * inv
}

private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f

private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}
