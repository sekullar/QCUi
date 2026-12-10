package com.seku.qcy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Sol, Sağ ve Kutu pil durumlarını yalnızca null olmayan parçalar için gösterir.
 * - İlk açılışta 0'dan hedef yüzdeye kademeli yaylanan dolum animasyonu yapar.
 * - Şarj olurken dolum çubuğu üzerinde hafif bir akış parıltısı taşır.
 * - Kartlara basıldığında 3B eğilme verir ve [onSidePressed] ile ilgili kulaklığı sahnede eğer.
 */
@Composable
fun BatteryStrip(
    battery: Battery?,
    modifier: Modifier = Modifier,
    animateInitialSweep: Boolean = true,
    onSidePressed: ((EarbudSide?) -> Unit)? = null,
) {
    if (battery == null) return
    val entries = buildList {
        battery.left?.let { add(BatteryEntry("Sol", it, QcyIcons.EarbudLeft, EarbudSide.Left)) }
        battery.right?.let { add(BatteryEntry("Sağ", it, QcyIcons.EarbudRight, EarbudSide.Right)) }
        battery.case?.let { add(BatteryEntry("Kutu", it, QcyIcons.ChargingCase, EarbudSide.Case)) }
    }
    if (entries.isEmpty()) return

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        entries.forEachIndexed { index, entry ->
            BatteryTile(
                entry = entry,
                staggerMs = index * 70L,
                animateInitialSweep = animateInitialSweep,
                onPressedChange = { pressed ->
                    onSidePressed?.invoke(if (pressed) entry.side else null)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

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
    animateInitialSweep: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = QcyTheme.extendedColors
    val animationsEnabled = LocalAnimationsEnabled.current
    val clamped = entry.bud.percent.coerceIn(0, 100)
    val targetFill = clamped / 100f

    val fillAnim = remember(entry.side) {
        Animatable(if (animationsEnabled && animateInitialSweep) 0f else targetFill)
    }

    LaunchedEffect(targetFill, animationsEnabled) {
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

    val displayPercent by remember(animationsEnabled, clamped) {
        derivedStateOf {
            if (!animationsEnabled) clamped
            else (fillAnim.value * 100f).roundToInt().coerceIn(0, 100)
        }
    }

    val chargingShimmerState: State<Float> = if (entry.bud.charging && animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "batteryCharge_${entry.label}")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "batteryChargeProgress_${entry.label}",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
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
                            if (animationsEnabled) {
                                val pulse = 1f + sin(chargingShimmerState.value * (2.0 * PI).toFloat()) * 0.08f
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

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "%$displayPercent",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // GPU çizim fazında yaylanan dolum çubuğu (relayout tetiklemez)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
        ) {
            val h = size.height
            val w = size.width
            val corner = CornerRadius(h / 2f, h / 2f)

            drawRoundRect(
                color = trackColor,
                size = Size(w, h),
                cornerRadius = corner,
            )

            val fillFraction = fillAnim.value.coerceIn(0.04f, 1f)
            val fillWidth = (w * fillFraction).coerceAtLeast(h)
            drawRoundRect(
                color = barColor,
                size = Size(fillWidth, h),
                cornerRadius = corner,
            )

            if (entry.bud.charging && animationsEnabled && fillWidth > h * 1.5f) {
                val p = chargingShimmerState.value
                val sweepWidth = fillWidth * 0.42f
                val startX = -sweepWidth + (fillWidth + sweepWidth * 1.4f) * p
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                        startX = startX,
                        endX = startX + sweepWidth,
                    ),
                    size = Size(fillWidth, h),
                    cornerRadius = corner,
                )
            }
        }
    }
}

/**
 * Cihaz bulma listesindeki kompakt pil rozetleri (Sol / Sağ / Kutu).
 */
@Composable
fun CompactBatteryRow(
    battery: Battery,
    modifier: Modifier = Modifier,
) {
    val parts = buildList {
        battery.left?.let { add(Triple("L", it.percent, it.charging)) }
        battery.right?.let { add(Triple("R", it.percent, it.charging)) }
        battery.case?.let { add(Triple("Kutu", it.percent, it.charging)) }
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
