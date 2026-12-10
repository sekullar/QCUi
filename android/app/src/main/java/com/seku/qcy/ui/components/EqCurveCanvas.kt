package com.seku.qcy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Ekolayzır frekans yanıt eğrisi.
 * - Hazır ayar değişimlerinde her bant noktası yaylanan (spring) fizikle yeni yüksekliğe geçer.
 * - interactive = true iken kullanıcı eğri üzerinde doğrudan sürükleyerek bantları şekillendirebilir;
 *   yalnızca sürükleme bitince onCommit çağrılır.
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
    onDragGain: ((bandIndex: Int, newDb: Float) -> Unit)? = null,
    onCommit: (() -> Unit)? = null,
) {
    val count = gains.size
    if (count == 0) return

    val safeRange = (maxDb - minDb).takeIf { it > 0f } ?: 16f
    val animatables = remember(count) { List(count) { idx -> Animatable(gains.getOrElse(idx) { 0f }) } }

    var draggingBand by remember { mutableIntStateOf(-1) }

    LaunchedEffect(gains, draggingBand) {
        gains.forEachIndexed { index, target ->
            if (index < animatables.size) {
                val anim = animatables[index]
                if (draggingBand == index) {
                    anim.snapTo(target)
                } else {
                    launch {
                        anim.animateTo(target, animationSpec = QcyMotion.floatBouncy)
                    }
                }
            }
        }
    }

    val latestOnDrag by rememberUpdatedState(onDragGain)
    val latestOnCommit by rememberUpdatedState(onCommit)

    val lineColor = MaterialTheme.colorScheme.primary
    val nodeSurface = MaterialTheme.colorScheme.surface
    val ext = QcyTheme.extendedColors

    val gestureModifier = if (interactive && onDragGain != null) {
        Modifier.pointerInput(count, minDb, maxDb) {
            detectDragGestures(
                onDragStart = { offset ->
                    val padH = 14.dp.toPx()
                    val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                    val step = if (count > 1) usableW / (count - 1) else usableW
                    val nearest = ((offset.x - padH) / step).roundToInt().coerceIn(0, count - 1)
                    draggingBand = nearest
                    val padV = 14.dp.toPx()
                    val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                    val norm = 1f - ((offset.y - padV) / usableH).coerceIn(0f, 1f)
                    val db = (minDb + norm * safeRange).coerceIn(minDb, maxDb)
                    val snapped = (db * 2f).roundToInt() / 2f
                    latestOnDrag?.invoke(nearest, snapped)
                },
                onDrag = { change, _ ->
                    change.consume()
                    val offset = change.position
                    val padH = 14.dp.toPx()
                    val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                    val step = if (count > 1) usableW / (count - 1) else usableW
                    val nearest = ((offset.x - padH) / step).roundToInt().coerceIn(0, count - 1)
                    draggingBand = nearest
                    val padV = 14.dp.toPx()
                    val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                    val norm = 1f - ((offset.y - padV) / usableH).coerceIn(0f, 1f)
                    val db = (minDb + norm * safeRange).coerceIn(minDb, maxDb)
                    val snapped = (db * 2f).roundToInt() / 2f
                    latestOnDrag?.invoke(nearest, snapped)
                },
                onDragEnd = {
                    draggingBand = -1
                    latestOnCommit?.invoke()
                },
                onDragCancel = {
                    draggingBand = -1
                    latestOnCommit?.invoke()
                },
            )
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(gestureModifier)
            .semantics {
                contentDescription = "Ekolayzır frekans yanıt eğrisi"
            },
    ) {
        val padH = if (showNodes) 14.dp.toPx() else 6.dp.toPx()
        val padV = if (showNodes) 14.dp.toPx() else 6.dp.toPx()
        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
        val usableH = (size.height - padV * 2f).coerceAtLeast(1f)

        fun dbToY(db: Float): Float {
            val norm = ((db - minDb) / safeRange).coerceIn(0f, 1f)
            return padV + (1f - norm) * usableH
        }

        val zeroY = dbToY(0f)

        // Arka plan akustik ızgarası
        if (showGrid) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            // Üst (+maxDb) ve alt (-minDb) çizgileri
            drawLine(
                color = ext.eqGridLine,
                start = Offset(padH, padV),
                end = Offset(size.width - padH, padV),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = ext.eqGridLine,
                start = Offset(padH, size.height - padV),
                end = Offset(size.width - padH, size.height - padV),
                strokeWidth = 1.dp.toPx(),
            )
            // 0 dB referans çizgisi
            drawLine(
                color = ext.eqZeroLine,
                start = Offset(padH, zeroY),
                end = Offset(size.width - padH, zeroY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect,
            )
        }

        // Bant noktalarını hesapla
        val points = List(count) { i ->
            val x = if (count == 1) size.width / 2f else padH + (usableW * i / (count - 1))
            val y = dbToY(animatables[i].value)
            Offset(x, y)
        }

        if (showGrid) {
            points.forEach { pt ->
                drawLine(
                    color = ext.eqGridLine.copy(alpha = 0.55f),
                    start = Offset(pt.x, padV),
                    end = Offset(pt.x, size.height - padV),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }

        // Kübik Bezier eğrisi
        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        // Eğri altı yumuşak alan dolgusu (0 dB çizgisine doğru)
        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, size.height - padV)
            lineTo(points.first().x, size.height - padV)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(ext.eqFillTop, ext.eqFillBottom),
                startY = padV,
                endY = size.height - padV,
            ),
        )

        // Ana eğri çizgisi
        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(
                width = if (showNodes) 2.8.dp.toPx() else 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Bant noktaları
        if (showNodes) {
            points.forEachIndexed { idx, pt ->
                val isDragging = idx == draggingBand
                val outerR = if (isDragging) 6.5.dp.toPx() else 4.2.dp.toPx()
                val innerR = if (isDragging) 3.2.dp.toPx() else 2.1.dp.toPx()
                drawCircle(
                    color = lineColor,
                    radius = outerR,
                    center = pt,
                )
                drawCircle(
                    color = nodeSurface,
                    radius = innerR,
                    center = pt,
                )
            }
        }
    }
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
