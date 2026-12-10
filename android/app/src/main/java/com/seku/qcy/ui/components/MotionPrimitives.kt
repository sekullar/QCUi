package com.seku.qcy.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Animasyonlu arka plan ve kenarlık renklerini yalnızca `drawBehind` çizim fazında okuyan
 * sıfır-recomposition yüzey bileşeni (`animateColorAsState` kompozisyon okumasını ortadan kaldırır).
 */
@Composable
fun AnimatedColorBox(
    backgroundColor: State<Color>,
    modifier: Modifier = Modifier,
    borderColor: State<Color>? = null,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 14.dp,
    shape: Shape? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val clippedMod = if (shape != null) modifier.clip(shape) else modifier
    Box(
        modifier = clippedMod.drawWithCache {
            val radiusPx = cornerRadius.toPx()
            val cr = CornerRadius(radiusPx, radiusPx)
            val strokePx = borderWidth.toPx()
            val halfStroke = strokePx * 0.5f
            val borderStroke = if (borderColor != null && strokePx > 0f) Stroke(width = strokePx) else null
            val insetTopLeft = Offset(halfStroke, halfStroke)
            val insetSize = Size(
                (size.width - strokePx).coerceAtLeast(0f),
                (size.height - strokePx).coerceAtLeast(0f),
            )
            val innerCr = CornerRadius(
                (radiusPx - halfStroke).coerceAtLeast(0f),
                (radiusPx - halfStroke).coerceAtLeast(0f),
            )

            onDrawBehind {
                drawRoundRect(
                    color = backgroundColor.value,
                    cornerRadius = cr,
                )
                if (borderColor != null && borderStroke != null) {
                    val bc = borderColor.value
                    if (bc.alpha > 0.001f) {
                        drawRoundRect(
                            color = bc,
                            topLeft = insetTopLeft,
                            size = insetSize,
                            cornerRadius = innerCr,
                            style = borderStroke,
                        )
                    }
                }
            }
        },
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Animasyonlu metin rengini `ColorProducer` üzerinden yalnızca çizim fazında okur (0 recomposition).
 */
@Composable
fun AnimatedColorText(
    text: String,
    style: TextStyle,
    colorState: State<Color>,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        color = ColorProducer { colorState.value },
        maxLines = maxLines,
        overflow = overflow,
    )
}

/**
 * Animasyonlu ikon rengini yalnızca çizim fazında okuyarak çizer (0 recomposition, yerleşik ColorFilter önbellekli).
 */
@Composable
fun AnimatedTintIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tintState: State<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val painter = rememberVectorPainter(imageVector)
    val semanticsMod = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Spacer(
        modifier = semanticsMod
            .size(size)
            .drawWithCache {
                var cachedColor = Color.Unspecified
                var cachedFilter: ColorFilter? = null
                onDrawBehind {
                    val color = tintState.value
                    if (color != cachedColor) {
                        cachedColor = color
                        cachedFilter = ColorFilter.tint(color)
                    }
                    with(painter) {
                        draw(size = this@onDrawBehind.size, colorFilter = cachedFilter)
                    }
                }
            },
    )
}
