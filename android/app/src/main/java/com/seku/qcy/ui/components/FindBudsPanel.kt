package com.seku.qcy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.FindItem
import com.seku.qcy.core.ModelInfo
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.press3dTilt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val RING_TWO_PI = (2.0 * PI).toFloat()

/**
 * Kulaklığımı bul kontrol paneli.
 * Sol ve sağ kulaklık bağımsız çalınabilir/durdurulabilir; çalan kulaklık görseli
 * 3B titreşir/atar ve çevresinde akustik dalga halkaları yayar.
 */
@Composable
fun FindBudsControls(
    item: FindItem,
    onRing: (left: Boolean, right: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    model: ModelInfo? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!item.info.isNullOrBlank()) {
            Text(
                text = item.info,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FindBudPad(
                label = "Sol kulaklık",
                isLeft = true,
                imageUrl = model?.leftImg,
                ringing = item.ringingLeft,
                onClick = { onRing(!item.ringingLeft, item.ringingRight) },
                modifier = Modifier.weight(1f),
            )
            FindBudPad(
                label = "Sağ kulaklık",
                isLeft = false,
                imageUrl = model?.rightImg,
                ringing = item.ringingRight,
                onClick = { onRing(item.ringingLeft, !item.ringingRight) },
                modifier = Modifier.weight(1f),
            )
        }

        // Kulak güvenliği hatırlatması
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = QcyIcons.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Yüksek ses çalar; kulaklık kulağınızdayken başlatmayın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}

@Composable
private fun FindBudPad(
    label: String,
    isLeft: Boolean,
    imageUrl: String?,
    ringing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val colorSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.snappySpring<Color>())
    val bgColor by animateColorAsState(
        targetValue = if (ringing) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = colorSpec,
        label = "findBg_$label",
    )
    val borderColor by animateColorAsState(
        targetValue = if (ringing) {
            MaterialTheme.colorScheme.primary
        } else {
            QcyTheme.extendedColors.cardBorder
        },
        animationSpec = colorSpec,
        label = "findBorder_$label",
    )
    val contentColor by animateColorAsState(
        targetValue = if (ringing) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "findContent_$label",
    )

    val budTiltState = animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) 1f else 0f,
        animationSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatTilt3d),
        label = "findBudTilt_$label",
    )

    // Çalarken yüksek frekanslı 3B akustik titreşim + nabız fazı (yalnızca graphicsLayer'da okunur)
    val shakePhaseState: State<Float> = if (ringing && animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "findBudShake_$label")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = RING_TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 340, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "findBudShakePhase_$label",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val statusText = if (ringing) "Çalıyor · Durdur" else "Ses çal"
    val sideDir = if (isLeft) -1f else 1f

    Surface(
        modifier = modifier
            .heightIn(min = 132.dp)
            .press3dTilt(
                interactionSource = interaction,
                pressedScale = 0.96f,
                tiltX = 4f,
                tiltY = sideDir * 6f,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, $statusText"
            },
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (ringing) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (ringing) {
                    RingingPulseOverlay(animated = animationsEnabled)
                }
                SingleBudVisual(
                    url = imageUrl,
                    isLeft = isLeft,
                    size = 50.dp,
                    modifier = Modifier.graphicsLayer {
                        cameraDistance = QcyMotion.CameraDistanceFactor * density
                        val tilt = budTiltState.value
                        val p = shakePhaseState.value
                        val shakeActive = ringing && animationsEnabled

                        val shakeRotZ = if (shakeActive) sin(p * 2f) * 11f else 0f
                        val shakeRotY = if (shakeActive) cos(p * 2f) * 16f else 0f
                        val shakeTx = if (shakeActive) sin(p * 2f) * 2.5.dp.toPx() else 0f
                        val pulseScale = if (shakeActive) 1.04f + 0.08f * ((sin(p) + 1f) * 0.5f) else 1f

                        translationX = shakeTx
                        rotationZ = shakeRotZ
                        rotationY = shakeRotY - sideDir * tilt * 16f
                        rotationX = -tilt * 10f
                        val totalScale = pulseScale + tilt * 0.06f
                        scaleX = totalScale
                        scaleY = totalScale
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = if (ringing) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun RingingPulseOverlay(animated: Boolean) {
    val progressState: State<Float> = if (animated) {
        val transition = rememberInfiniteTransition(label = "ringPulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1150, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ringPulseProgress",
        )
    } else {
        remember { mutableFloatStateOf(0.45f) }
    }

    val ringColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.size(72.dp)) {
        val maxR = size.minDimension / 2f
        if (!animated) {
            drawCircle(
                color = ringColor.copy(alpha = 0.25f),
                radius = maxR * 0.80f,
                style = Stroke(width = 2.dp.toPx()),
            )
            return@Canvas
        }
        val progress = progressState.value
        for (i in 0..1) {
            val p = (progress + i * 0.5f) % 1f
            val r = maxR * (0.42f + 0.58f * p)
            val a = (1f - p) * 0.65f
            drawCircle(
                color = ringColor.copy(alpha = a),
                radius = r,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}
