package com.seku.qcy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.Battery
import com.seku.qcy.core.BudBattery
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.press3dTilt
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.shouldRunAmbientAnimations
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val BATTERY_TWO_PI = (2.0 * PI).toFloat()

/**
 * Sol, Sağ ve Kutu pil durumlarını yalnızca null olmayan parçalar için gösterir.
 * - İlk açılışta 0'dan hedef yüzdeye kademeli yaylanan sıvı dolum animasyonu + izole count-up sayaç.
 * - Sıvı yüzey dalgası + menisküs; şarj olurken ince elektrik akış parıltısı ve enerji parçacıkları.
 * - Tüm karolar tek paylaşılan faz (`externalWavePhase` veya tek `InfiniteTransition`) ile sürülür;
 *   uygulama arka planda veya ekran dışında duraklatılır.
 * - `drawWithCache` ile kare başına 0 `Path` / `Brush` tahsisi yapılır.
 */
@Composable
fun BatteryStrip(
    battery: Battery?,
    modifier: Modifier = Modifier,
    animateInitialSweep: Boolean = true,
    externalWavePhase: State<Float>? = null,
    onSidePressed: ((EarbudSide?) -> Unit)? = null,
) {
    if (battery == null) return
    val entries = remember(battery) {
        buildList {
            battery.left?.let { add(BatteryEntry("Sol", it, QcyIcons.EarbudLeft, EarbudSide.Left)) }
            battery.right?.let { add(BatteryEntry("Sağ", it, QcyIcons.EarbudRight, EarbudSide.Right)) }
            battery.case?.let { add(BatteryEntry("Kutu", it, QcyIcons.ChargingCase, EarbudSide.Case)) }
        }
    }
    if (entries.isEmpty()) return

    val ambientActive = shouldRunAmbientAnimations()
    val sharedPhaseState: State<Float> = externalWavePhase ?: if (ambientActive) {
        val infinite = rememberInfiniteTransition(label = "batterySharedWave")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = BATTERY_TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "batterySharedWavePhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        entries.forEachIndexed { index, entry ->
            key(entry.side) {
                BatteryTile(
                    entry = entry,
                    staggerMs = index * 70L,
                    phaseOffset = index * 1.35f,
                    animateInitialSweep = animateInitialSweep,
                    wavePhaseState = sharedPhaseState,
                    ambientActive = ambientActive,
                    onPressedChange = { pressed ->
                        onSidePressed?.invoke(if (pressed) entry.side else null)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Immutable
private data class BatteryEntry(
    val label: String,
    val bud: BudBattery,
    val icon: ImageVector,
    val side: EarbudSide,
)

@Composable
private fun BatteryTile(
    entry: BatteryEntry,
    staggerMs: Long,
    phaseOffset: Float,
    animateInitialSweep: Boolean,
    wavePhaseState: State<Float>,
    ambientActive: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = QcyTheme.extendedColors
    val animationsEnabled = LocalAnimationsEnabled.current
    val haptics = rememberQcyHaptics()
    val clamped = entry.bud.percent.coerceIn(0, 100)
    val targetFill = clamped / 100f

    val fillAnim = remember(entry.side) {
        Animatable(if (animationsEnabled && animateInitialSweep) 0f else targetFill)
    }

    LaunchedEffect(fillAnim, targetFill, animationsEnabled) {
        if (!animationsEnabled) {
            fillAnim.snapTo(targetFill)
            return@LaunchedEffect
        }
        if (fillAnim.value == 0f && staggerMs > 0L) {
            delay(staggerMs)
        }
        fillAnim.animateTo(
            targetValue = targetFill,
            animationSpec = QcyMotion.floatBouncy,
        )
    }

    val barColor: Color = when {
        entry.bud.charging -> ext.charging
        clamped <= 15 -> ext.batteryLow
        clamped <= 30 -> ext.batteryMedium
        else -> ext.batteryGood
    }
    val trackColor = ext.trackBackground

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    LaunchedEffect(pressed) {
        if (pressed) haptics.tick()
        onPressedChange(pressed)
    }
    DisposableEffect(Unit) {
        onDispose { onPressedChange(false) }
    }

    val tiltY = when (entry.side) {
        EarbudSide.Left -> -5.5f
        EarbudSide.Right -> 5.5f
        EarbudSide.Case -> 0f
    }

    val accessibilityText = buildString {
        append("${entry.label} pil yüzde $clamped")
        if (entry.bud.charging) append(", şarj oluyor")
    }

    Column(
        modifier = modifier
            .press3dTilt(
                interactionSource = interaction,
                pressedScale = 0.965f,
                tiltX = 3.5f,
                tiltY = tiltY,
            )
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {},
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityText
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry.bud.charging) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            if (ambientActive) {
                                val pulse = 1f + sin(wavePhaseState.value * 2f + phaseOffset) * 0.08f
                                scaleX = pulse
                                scaleY = pulse
                            }
                        }
                        .clip(CircleShape)
                        .background(ext.chargingContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = QcyIcons.Bolt,
                        contentDescription = null,
                        tint = ext.charging,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        // İzole count-up yaprak composable: sayı sayarken tüm BatteryTile recomposition yapmaz
        BatteryPercentCountText(
            fillAnim = fillAnim,
            targetPercent = clamped,
            animationsEnabled = animationsEnabled,
        )

        // Sıvı dolum kapsülü: yüzey dalgası + menisküs + şarjda elektrik akışı (0 allocation/frame)
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .drawWithCache {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    val corner = CornerRadius(h / 2f, h / 2f)

                    // Önceden tahsis edilmiş Path ve Brush nesneleri (kare başına 0 tahsis)
                    val liquidPath = Path()
                    val crestPath = Path()
                    val sweepWidth = (w * 0.44f).coerceAtLeast(20.dp.toPx())
                    val electricBrush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.35f to Color.White.copy(alpha = 0.22f),
                        0.55f to Color.White.copy(alpha = 0.58f),
                        0.75f to Color.White.copy(alpha = 0.20f),
                        1f to Color.Transparent,
                        startX = 0f,
                        endX = sweepWidth,
                    )
                    val liquidHighlight = Color.White.copy(alpha = 0.22f)
                    val sparkColor = Color.White.copy(alpha = 0.72f)
                    val sparkRadius = (h * 0.16f).coerceAtLeast(1.2.dp.toPx())
                    val waveSteps = 10

                    onDrawBehind {
                        // 1. Zemin kanalı
                        drawRoundRect(
                            color = trackColor,
                            size = Size(w, h),
                            cornerRadius = corner,
                        )

                        val fillFraction = fillAnim.value.coerceIn(0.05f, 1f)
                        val fillWidth = (w * fillFraction).coerceAtLeast(h)
                        val phase = if (ambientActive) wavePhaseState.value + phaseOffset else 0f

                        if (!animationsEnabled) {
                            drawRoundRect(
                                color = barColor,
                                size = Size(fillWidth, h),
                                cornerRadius = corner,
                            )
                            return@onDrawBehind
                        }

                        // 2. Sıvı gövde + hafif dalgalanan ön menisküs
                        val waveAmpX = if (fillFraction < 0.98f) h * 0.16f else 0f
                        liquidPath.reset()
                        liquidPath.moveTo(0f, 0f)
                        liquidPath.lineTo((fillWidth - waveAmpX).coerceAtLeast(0f), 0f)
                        if (waveAmpX > 0.1f) {
                            val midOffset = sin(phase * 1.5f) * waveAmpX
                            val topOffset = cos(phase * 1.5f) * waveAmpX * 0.6f
                            liquidPath.cubicTo(
                                fillWidth + topOffset,
                                h * 0.28f,
                                fillWidth - midOffset,
                                h * 0.72f,
                                (fillWidth - waveAmpX * 0.6f).coerceAtLeast(0f),
                                h,
                            )
                        } else {
                            liquidPath.lineTo(fillWidth, h)
                        }
                        liquidPath.lineTo(0f, h)
                        liquidPath.close()

                        drawPath(path = liquidPath, color = barColor)

                        // 3. Üst yüzeyde sakin sıvı dalga ışıltısı (clip edilmiş)
                        clipRect(left = 0f, top = 0f, right = fillWidth, bottom = h) {
                            crestPath.reset()
                            val baseY = h * 0.44f
                            val ampY = h * 0.14f
                            crestPath.moveTo(0f, 0f)
                            crestPath.lineTo(fillWidth, 0f)
                            for (step in waveSteps downTo 0) {
                                val t = step / waveSteps.toFloat()
                                val x = fillWidth * t
                                val y = baseY + sin(t * BATTERY_TWO_PI * 1.15f - phase * 1.35f) * ampY
                                crestPath.lineTo(x, y)
                            }
                            crestPath.close()
                            drawPath(path = crestPath, color = liquidHighlight)

                            // 4. Şarj olurken elektrik akış dalgası + akan enerji kıvılcımları
                            if (entry.bud.charging && ambientActive && fillWidth > h * 1.3f) {
                                val norm = ((phase % BATTERY_TWO_PI) / BATTERY_TWO_PI).let { if (it < 0f) it + 1f else it }
                                val startX = -sweepWidth + (fillWidth + sweepWidth * 1.3f) * norm
                                withTransform({
                                    translate(left = startX, top = 0f)
                                }) {
                                    drawRect(
                                        brush = electricBrush,
                                        topLeft = Offset.Zero,
                                        size = Size(sweepWidth, h),
                                    )
                                }

                                // 3 küçük akan elektrik noktası
                                for (i in 0..2) {
                                    val p = (norm * 1.35f + i * 0.33f) % 1f
                                    val px = p * fillWidth
                                    val py = h * 0.5f + sin(p * BATTERY_TWO_PI * 1.5f + phase) * (h * 0.22f)
                                    val edgeFade = (sin(p * PI.toFloat())).coerceIn(0f, 1f)
                                    drawCircle(
                                        color = sparkColor.copy(alpha = 0.65f * edgeFade),
                                        radius = sparkRadius,
                                        center = Offset(px, py),
                                    )
                                }
                            }
                        }
                    }
                },
        )
    }
}

/**
 * Pil yüzdesi count-up metnini izole eden yaprak bileşen.
 * Yalnızca tam sayı değeri değiştiğinde bu tek `Text` yeniden çizilir.
 */
@Composable
private fun BatteryPercentCountText(
    fillAnim: Animatable<Float, AnimationVector1D>,
    targetPercent: Int,
    animationsEnabled: Boolean,
) {
    val displayPercent by remember(fillAnim, animationsEnabled, targetPercent) {
        derivedStateOf {
            if (!animationsEnabled) targetPercent
            else (fillAnim.value * 100f).roundToInt().coerceIn(0, 100)
        }
    }
    Text(
        text = "%$displayPercent",
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        ),
        color = MaterialTheme.colorScheme.onSurface,
    )
}

/**
 * Cihaz bulma listesindeki kompakt pil rozetleri (Sol / Sağ / Kutu).
 */
@Composable
fun CompactBatteryRow(
    battery: Battery,
    modifier: Modifier = Modifier,
) {
    val parts = remember(battery) {
        buildList {
            battery.left?.let { add(Triple("L", it.percent, it.charging)) }
            battery.right?.let { add(Triple("R", it.percent, it.charging)) }
            battery.case?.let { add(Triple("Kutu", it.percent, it.charging)) }
        }
    }
    if (parts.isEmpty()) return

    val ext = QcyTheme.extendedColors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        parts.forEach { (shortLabel, pct, charging) ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$shortLabel %${pct.coerceIn(0, 100)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (charging) {
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        imageVector = QcyIcons.Bolt,
                        contentDescription = "Şarj oluyor",
                        tint = ext.charging,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
    }
}
