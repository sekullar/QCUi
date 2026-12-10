package com.seku.qcy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.rememberQcyHaptics
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Ekolayzır frekans yanıt eğrisi.
 * - Hazır ayar değişimlerinde her bant noktası yaylanan (spring) fizikle pürüzsüz morph yapar.
 * - Eğrinin altındaki alan çok katmanlı gradyanla parlar; dokunulan/sürüklenen bant ışık sütunu ve hale ile vurgulanır.
 * - `drawWithCache` içinde tüm `Path`, `Brush`, `Stroke`, `FloatArray` ve `PathEffect` nesneleri önbelleğe alınır
 *   (kare başına 0 tahsis, `Modifier.blur` kullanılmaz).
 */
@Composable
fun EqCurveCanvas(
    gains: List<Float>,
    minDb: Float,
    maxDb: Float,
    modifier: Modifier = Modifier,
    height: Dp = 156.dp,
    interactive: Boolean = false,
    showNodes: Boolean = true,
    showGrid: Boolean = true,
    highlightedBand: Int = -1,
    onActiveBandChange: ((Int) -> Unit)? = null,
    onDragGain: ((bandIndex: Int, newDb: Float) -> Unit)? = null,
    onCommit: (() -> Unit)? = null,
) {
    val count = gains.size
    if (count == 0) return

    val animationsEnabled = LocalAnimationsEnabled.current
    val haptics = rememberQcyHaptics()
    val safeRange = (maxDb - minDb).takeIf { it > 0f } ?: 16f
    val animatables = remember(count) { List(count) { idx -> Animatable(gains.getOrElse(idx) { 0f }) } }

    var internalDraggingBand by remember { mutableIntStateOf(-1) }
    val activeBand = if (internalDraggingBand >= 0) internalDraggingBand else highlightedBand

    val bandHighlightSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatSnappy)
    val activeHighlightAlpha = animateFloatAsState(
        targetValue = if (activeBand in 0 until count) 1f else 0f,
        animationSpec = bandHighlightSpec,
        label = "eqActiveBandGlow",
    )

    val morphSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatBouncy)
    LaunchedEffect(gains, internalDraggingBand, animationsEnabled) {
        gains.forEachIndexed { index, target ->
            if (index < animatables.size) {
                val anim = animatables[index]
                if (!animationsEnabled || internalDraggingBand == index) {
                    anim.snapTo(target)
                } else {
                    launch {
                        anim.animateTo(target, animationSpec = morphSpec)
                    }
                }
            }
        }
    }

    val latestOnDrag by rememberUpdatedState(onDragGain)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val latestOnActiveBand by rememberUpdatedState(onActiveBandChange)

    val lineColor = MaterialTheme.colorScheme.primary
    val nodeSurface = MaterialTheme.colorScheme.surface
    val ext = QcyTheme.extendedColors

    val gestureModifier = if (interactive && onDragGain != null) {
        Modifier.pointerInput(count, minDb, maxDb) {
            var lastBand = -1
            var lastSnappedDb = Float.NaN

            fun handleTouch(offset: Offset) {
                val padH = 14.dp.toPx()
                val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                val step = if (count > 1) usableW / (count - 1) else usableW
                val nearest = ((offset.x - padH) / step).roundToInt().coerceIn(0, count - 1)
                if (internalDraggingBand != nearest) {
                    internalDraggingBand = nearest
                    latestOnActiveBand?.invoke(nearest)
                }
                val padV = 14.dp.toPx()
                val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                val norm = 1f - ((offset.y - padV) / usableH).coerceIn(0f, 1f)
                val db = (minDb + norm * safeRange).coerceIn(minDb, maxDb)
                val snapped = (db * 2f).roundToInt() / 2f

                if (nearest != lastBand || snapped != lastSnappedDb) {
                    if (snapped == 0f && lastSnappedDb != 0f) {
                        haptics.confirm()
                    } else if (abs(snapped - lastSnappedDb) >= 1f || nearest != lastBand) {
                        haptics.tick()
                    }
                    lastBand = nearest
                    lastSnappedDb = snapped
                }
                latestOnDrag?.invoke(nearest, snapped)
            }

            detectDragGestures(
                onDragStart = { offset ->
                    lastBand = -1
                    lastSnappedDb = Float.NaN
                    handleTouch(offset)
                },
                onDrag = { change, _ ->
                    change.consume()
                    handleTouch(change.position)
                },
                onDragEnd = {
                    internalDraggingBand = -1
                    latestOnActiveBand?.invoke(-1)
                    latestOnCommit?.invoke()
                },
                onDragCancel = {
                    internalDraggingBand = -1
                    latestOnActiveBand?.invoke(-1)
                    latestOnCommit?.invoke()
                },
            )
        }
    } else {
        Modifier
    }

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(gestureModifier)
            .semantics {
                contentDescription = "Ekolayzır frekans yanıt eğrisi"
            }
            .drawWithCache {
                val padH = if (showNodes) 14.dp.toPx() else 6.dp.toPx()
                val padV = if (showNodes) 14.dp.toPx() else 6.dp.toPx()
                val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                val bottomY = size.height - padV

                // Önbellekli veri ve çizim nesneleri (0 allocation/frame)
                val xs = FloatArray(count) { i ->
                    if (count == 1) size.width / 2f else padH + (usableW * i / (count - 1))
                }
                val ys = FloatArray(count)
                val curvePath = Path()
                val fillPath = Path()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                val fillBrush = Brush.verticalGradient(
                    0f to ext.eqFillTop.copy(alpha = (ext.eqFillTop.alpha * 1.45f).coerceAtMost(0.45f)),
                    0.55f to ext.eqFillTop.copy(alpha = ext.eqFillTop.alpha * 0.65f),
                    1f to ext.eqFillBottom,
                    startY = padV,
                    endY = bottomY,
                )

                val beamWidth = if (count > 1) (usableW / (count - 1)).coerceIn(22.dp.toPx(), 42.dp.toPx()) else 36.dp.toPx()
                val beamBrush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.5f to lineColor.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                    startX = -beamWidth / 2f,
                    endX = beamWidth / 2f,
                )
                val nodeGlowBrush = Brush.radialGradient(
                    0f to lineColor.copy(alpha = 0.42f),
                    0.55f to lineColor.copy(alpha = 0.14f),
                    1f to Color.Transparent,
                    center = Offset.Zero,
                    radius = 1f,
                )

                val gridStrokePx = 1.dp.toPx()
                val outerGlowStroke = Stroke(
                    width = if (showNodes) 9.5.dp.toPx() else 6.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val innerGlowStroke = Stroke(
                    width = if (showNodes) 5.dp.toPx() else 3.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val mainStroke = Stroke(
                    width = if (showNodes) 2.8.dp.toPx() else 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val activeNodeRingStroke = Stroke(width = 1.5.dp.toPx())
                val normalOuterR = 4.2.dp.toPx()
                val normalInnerR = 2.1.dp.toPx()
                val activeOuterR = 6.8.dp.toPx()
                val activeInnerR = 3.2.dp.toPx()
                val activeGlowR = 19.dp.toPx()

                val zeroNorm = ((0f - minDb) / safeRange).coerceIn(0f, 1f)
                val zeroY = padV + (1f - zeroNorm) * usableH

                onDrawBehind {
                    // 1. Arka plan akustik ızgarası
                    if (showGrid) {
                        drawLine(
                            color = ext.eqGridLine,
                            start = Offset(padH, padV),
                            end = Offset(size.width - padH, padV),
                            strokeWidth = gridStrokePx,
                        )
                        drawLine(
                            color = ext.eqGridLine,
                            start = Offset(padH, bottomY),
                            end = Offset(size.width - padH, bottomY),
                            strokeWidth = gridStrokePx,
                        )
                        drawLine(
                            color = ext.eqZeroLine,
                            start = Offset(padH, zeroY),
                            end = Offset(size.width - padH, zeroY),
                            strokeWidth = gridStrokePx,
                            pathEffect = dashEffect,
                        )
                    }

                    // 2. Güncel bant Y koordinatlarını doldur
                    for (i in 0 until count) {
                        val db = animatables[i].value
                        val norm = ((db - minDb) / safeRange).coerceIn(0f, 1f)
                        ys[i] = padV + (1f - norm) * usableH
                    }

                    // 3. Dikey bant kılavuzları + dokunulan bandın ışık sütunu
                    val glowA = activeHighlightAlpha.value
                    if (activeBand in 0 until count && glowA > 0.01f) {
                        val bx = xs[activeBand]
                        withTransform({
                            translate(left = bx, top = 0f)
                        }) {
                            drawRect(
                                brush = beamBrush,
                                topLeft = Offset(-beamWidth / 2f, padV),
                                size = Size(beamWidth, usableH),
                                alpha = glowA,
                            )
                        }
                    }

                    if (showGrid) {
                        for (i in 0 until count) {
                            val isBandHot = i == activeBand && glowA > 0.01f
                            drawLine(
                                color = if (isBandHot) {
                                    lineColor.copy(alpha = 0.48f * glowA + 0.15f)
                                } else {
                                    ext.eqGridLine.copy(alpha = 0.55f)
                                },
                                start = Offset(xs[i], padV),
                                end = Offset(xs[i], bottomY),
                                strokeWidth = if (isBandHot) gridStrokePx * 1.6f else gridStrokePx,
                            )
                        }
                    }

                    // 4. Kübik Bezier eğrisi (Path.reset ile sıfır tahsis)
                    curvePath.reset()
                    curvePath.moveTo(xs[0], ys[0])
                    for (i in 0 until count - 1) {
                        val midX = (xs[i] + xs[i + 1]) * 0.5f
                        curvePath.cubicTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1])
                    }

                    // 5. Eğri altı ışıklı alan dolgusu
                    fillPath.reset()
                    fillPath.addPath(curvePath)
                    fillPath.lineTo(xs[count - 1], bottomY)
                    fillPath.lineTo(xs[0], bottomY)
                    fillPath.close()

                    drawPath(path = fillPath, brush = fillBrush)

                    // 6. Blur kullanmadan çok katmanlı eğri ışıltısı + ana eğri çizgisi
                    drawPath(
                        path = curvePath,
                        color = lineColor.copy(alpha = 0.11f),
                        style = outerGlowStroke,
                    )
                    drawPath(
                        path = curvePath,
                        color = lineColor.copy(alpha = 0.24f),
                        style = innerGlowStroke,
                    )
                    drawPath(
                        path = curvePath,
                        color = lineColor,
                        style = mainStroke,
                    )

                    // 7. Bant noktaları (dokunulan bant parlak hale ile vurgulanır)
                    if (showNodes) {
                        for (i in 0 until count) {
                            val cx = xs[i]
                            val cy = ys[i]
                            val isHot = i == activeBand
                            if (isHot && glowA > 0.01f) {
                                withTransform({
                                    translate(left = cx, top = cy)
                                    scale(scaleX = activeGlowR, scaleY = activeGlowR, pivot = Offset.Zero)
                                }) {
                                    drawCircle(
                                        brush = nodeGlowBrush,
                                        radius = 1f,
                                        center = Offset.Zero,
                                        alpha = glowA,
                                    )
                                }
                                drawCircle(
                                    color = lineColor.copy(alpha = 0.45f * glowA),
                                    radius = activeOuterR + 4.dp.toPx() * glowA,
                                    center = Offset(cx, cy),
                                    style = activeNodeRingStroke,
                                )
                            }
                            val outerR = if (isHot) normalOuterR + (activeOuterR - normalOuterR) * glowA else normalOuterR
                            val innerR = if (isHot) normalInnerR + (activeInnerR - normalInnerR) * glowA else normalInnerR
                            drawCircle(
                                color = lineColor,
                                radius = outerR,
                                center = Offset(cx, cy),
                            )
                            drawCircle(
                                color = nodeSurface,
                                radius = innerR,
                                center = Offset(cx, cy),
                            )
                        }
                    }
                }
            },
    )
}

fun formatBandFrequency(hz: Int): String = when {
    hz >= 1000 && hz % 1000 == 0 -> "${hz / 1000}k"
    hz >= 1000 -> String.format("%.1fk", hz / 1000f)
    else -> hz.toString()
}

fun formatDbValue(db: Float): String {
    val rounded = (db * 10f).roundToInt() / 10f
    val text = if (rounded % 1f == 0f) {
        rounded.toInt().toString()
    } else {
        String.format("%.1f", rounded)
    }
    return when {
        rounded > 0f -> "+$text"
        else -> text
    }
}
