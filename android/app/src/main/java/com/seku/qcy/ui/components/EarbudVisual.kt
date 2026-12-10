package com.seku.qcy.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.seku.qcy.core.AncKind
import com.seku.qcy.core.ModelInfo
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Kulaklık veya şarj kutusunun hangi tarafının vurgulanacağını belirtir. */
enum class EarbudSide { Left, Right, Case }

/** ANC mod değişiminde kulaklık sahnesine 3B paralaks ve akustik alan bilgisi taşır. */
@Immutable
data class AncVisualState(
    val kind: AncKind?,
    val modeIndex: Int,
    val modeCount: Int,
)

/** SharedTransition anahtarları (Bağlanıyor -> Bağlı Ana Ekran geçişi). */
object HeroSharedKeys {
    const val STAGE_CONTAINER = "qcy_hero_stage"
    const val LEFT_BUD = "qcy_hero_bud_left"
    const val RIGHT_BUD = "qcy_hero_bud_right"
    const val DEVICE_TITLE = "qcy_hero_title"
}

private const val TWO_PI = (2.0 * PI).toFloat()

/**
 * Bağlı ana ekran kulaklık sahnesi:
 * - Sol ve sağ kulaklık iki yandan 3B perspektifle (rotationY/X/Z, scale, translation) uçar,
 *   yayla yerleşir ve ardından hafifçe süzülür (bob + ince eğim).
 * - Şarj kutusu (boxImg varsa ve showCase=true ise) alttan yaylanarak yükselir.
 * - ANC mod değişiminde çok katmanlı 3B paralaks ve ince akustik alan tepkisi verir.
 * - Pil kartına veya kulaklığın kendisine basıldığında ilgili taraf 3B eğilir.
 * - Kulaklığımı bul çalarken ilgili kulaklık titreşir/atar.
 * - Tüm kare başı dönüşümler GPU `graphicsLayer` ve `Canvas` çizim fazında çalışır (0 recomposition).
 * - `ANIMATOR_DURATION_SCALE == 0` ise uçuş ve süzülme atlanır, doğrudan nihai durum gösterilir.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun EarbudsHeroVisual(
    model: ModelInfo?,
    modifier: Modifier = Modifier,
    budSize: Dp = 84.dp,
    showCase: Boolean = false,
    flyInKey: Any? = null,
    playFlyIn: Boolean = true,
    cameFromConnecting: Boolean = false,
    ancState: AncVisualState? = null,
    pressedSide: EarbudSide? = null,
    ringingLeft: Boolean = false,
    ringingRight: Boolean = false,
    onBudTap: ((EarbudSide) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val hasCase = showCase && !model?.boxImg.isNullOrBlank()
    val shouldAnimateEntry = animationsEnabled && playFlyIn

    // 3B uçuş ilerleme değerleri (0 = başlangıç, 1 = yerleşik)
    val leftProgress = remember(flyInKey) { Animatable(if (shouldAnimateEntry) 0f else 1f) }
    val rightProgress = remember(flyInKey) { Animatable(if (shouldAnimateEntry) 0f else 1f) }
    val caseProgress = remember(flyInKey) { Animatable(if (shouldAnimateEntry) 0f else 1f) }

    val initialAlpha = if (shouldAnimateEntry && !cameFromConnecting) 0f else 1f
    val leftAlpha = remember(flyInKey) { Animatable(initialAlpha) }
    val rightAlpha = remember(flyInKey) { Animatable(initialAlpha) }
    val caseAlpha = remember(flyInKey) { Animatable(if (shouldAnimateEntry) 0f else 1f) }

    LaunchedEffect(flyInKey, playFlyIn, animationsEnabled) {
        if (!animationsEnabled || !playFlyIn) {
            leftProgress.snapTo(1f)
            rightProgress.snapTo(1f)
            caseProgress.snapTo(1f)
            leftAlpha.snapTo(1f)
            rightAlpha.snapTo(1f)
            caseAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        launch {
            leftProgress.animateTo(1f, QcyMotion.floatFlyIn)
        }
        launch {
            leftAlpha.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        }
        launch {
            delay(58L)
            rightProgress.animateTo(1f, QcyMotion.floatFlyIn)
        }
        launch {
            delay(58L)
            rightAlpha.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        }
        launch {
            delay(110L)
            caseProgress.animateTo(1f, QcyMotion.floatCaseRise)
        }
        launch {
            delay(110L)
            caseAlpha.animateTo(1f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
        }
    }

    // Yerleştikten sonraki hafif süzülme fazı (0..2π), yalnızca graphicsLayer/Canvas içinde okunur
    val floatPhaseState: State<Float> = if (animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "earbudIdleFloat")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "earbudIdleFloatPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Kulaklığımı bul çalarken ana ekranda da ince titreşim
    val anyRinging = (ringingLeft || ringingRight) && animationsEnabled
    val ringPhaseState: State<Float> = if (anyRinging) {
        val infinite = rememberInfiniteTransition(label = "heroRingShake")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 360, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "heroRingPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // ANC mod değişiminde 3B paralaks ve açılma/odaklanma değerleri
    val targetModeShift = remember(ancState) {
        if (ancState == null || ancState.modeCount <= 1) {
            0f
        } else {
            val center = (ancState.modeCount - 1) / 2f
            ((ancState.modeIndex - center) / center.coerceAtLeast(1f)).coerceIn(-1f, 1f)
        }
    }
    val targetAncSpread = remember(ancState?.kind) {
        when (ancState?.kind) {
            AncKind.NoiseCancelling -> -1f // içe akustik odak
            AncKind.Transparency -> 1f     // dışa açık ortam açısı
            else -> 0f
        }
    }
    val targetFieldIntensity = remember(ancState?.kind) {
        when (ancState?.kind) {
            AncKind.NoiseCancelling -> 1f
            AncKind.Transparency -> 0.6f
            else -> 0f
        }
    }

    val parallaxSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatParallax)
    val ancShiftState = animateFloatAsState(
        targetValue = targetModeShift,
        animationSpec = parallaxSpec,
        label = "ancParallaxShift",
    )
    val ancSpreadState = animateFloatAsState(
        targetValue = targetAncSpread,
        animationSpec = parallaxSpec,
        label = "ancSpread",
    )
    val ancFieldState = animateFloatAsState(
        targetValue = targetFieldIntensity,
        animationSpec = parallaxSpec,
        label = "ancFieldIntensity",
    )

    // Doğrudan kulaklık görsellerine basma etkileşimleri
    val leftInteraction = remember { MutableInteractionSource() }
    val rightInteraction = remember { MutableInteractionSource() }
    val caseInteraction = remember { MutableInteractionSource() }
    val leftDirectPressed by leftInteraction.collectIsPressedAsState()
    val rightDirectPressed by rightInteraction.collectIsPressedAsState()
    val caseDirectPressed by caseInteraction.collectIsPressedAsState()

    val tiltSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatTilt3d)
    val leftTiltState = animateFloatAsState(
        targetValue = if ((pressedSide == EarbudSide.Left || leftDirectPressed) && animationsEnabled) 1f else 0f,
        animationSpec = tiltSpec,
        label = "leftBudTilt",
    )
    val rightTiltState = animateFloatAsState(
        targetValue = if ((pressedSide == EarbudSide.Right || rightDirectPressed) && animationsEnabled) 1f else 0f,
        animationSpec = tiltSpec,
        label = "rightBudTilt",
    )
    val caseTiltState = animateFloatAsState(
        targetValue = if ((pressedSide == EarbudSide.Case || caseDirectPressed) && animationsEnabled) 1f else 0f,
        animationSpec = tiltSpec,
        label = "caseTilt",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val shadowBaseColor = MaterialTheme.colorScheme.onSurface
    val stageHeight = budSize + 24.dp

    val boundsTransform = remember(animationsEnabled) {
        { _: androidx.compose.ui.geometry.Rect, _: androidx.compose.ui.geometry.Rect ->
            if (animationsEnabled) QcyMotion.boundsSpring else snap()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .semantics {
                contentDescription = model?.title ?: "Kulaklık görseli"
            },
        contentAlignment = Alignment.Center,
    ) {
        // Arka plan katmanı: ANC 3B paralaks akustik alan halkası + zemin temas gölgeleri
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val floorY = h * 0.87f

            val shiftPx = ancShiftState.value * 14.dp.toPx()
            val fieldAlpha = ancFieldState.value
            val spread = ancSpreadState.value
            val phase = floatPhaseState.value

            // ANC moduna göre hafif, keskin akustik alan halkası (ters yönlü derinlik paralaksı)
            if (fieldAlpha > 0.01f) {
                val breathe = if (animationsEnabled) sin(phase) * 0.03f else 0f
                val rx = (w * (0.31f + spread * 0.05f + breathe)).coerceAtLeast(36.dp.toPx())
                val ry = 13.dp.toPx()
                val fieldCx = cx + shiftPx

                drawOval(
                    color = primaryColor.copy(alpha = 0.08f * fieldAlpha),
                    topLeft = Offset(fieldCx - rx, floorY - ry),
                    size = Size(rx * 2f, ry * 2f),
                )
                drawOval(
                    color = primaryColor.copy(alpha = 0.24f * fieldAlpha),
                    topLeft = Offset(fieldCx - rx, floorY - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }

            // Sol, Kutu, Sağ zemin gölgeleri (uçuşa ve süzülme yüksekliğine tepki verir)
            val budSpacingPx = if (hasCase) budSize.toPx() * 0.96f else budSize.toPx() * 0.60f
            val parallaxBudPx = -ancShiftState.value * 4.5.dp.toPx()

            fun drawGroundShadow(centerX: Float, progress: Float, bobNorm: Float, widthFactor: Float) {
                val p = progress.coerceIn(0f, 1f)
                if (p <= 0.05f) return
                // Yukarı süzüldükçe gölge biraz genişler ve hafifler
                val heightRatio = 1f - bobNorm * 0.14f
                val radiusX = (budSize.toPx() * 0.34f * widthFactor) * (0.55f + 0.45f * p) * heightRatio
                val radiusY = 5.5.dp.toPx() * (0.6f + 0.4f * p)
                val alpha = (0.14f * p) * (0.86f + 0.14f * bobNorm)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            shadowBaseColor.copy(alpha = alpha),
                            Color.Transparent,
                        ),
                        center = Offset(centerX, floorY),
                        radius = radiusX.coerceAtLeast(1f),
                    ),
                    topLeft = Offset(centerX - radiusX, floorY - radiusY),
                    size = Size(radiusX * 2f, radiusY * 2f),
                )
            }

            val leftBobNorm = if (animationsEnabled) sin(phase) else 0f
            val rightBobNorm = if (animationsEnabled) sin(phase + 1.15f) else 0f
            drawGroundShadow(
                centerX = cx - budSpacingPx + parallaxBudPx - spread * 4.dp.toPx(),
                progress = leftProgress.value,
                bobNorm = leftBobNorm,
                widthFactor = 1f,
            )
            if (hasCase) {
                val caseBobNorm = if (animationsEnabled) cos(phase + 0.5f) else 0f
                drawGroundShadow(
                    centerX = cx + parallaxBudPx * 0.6f,
                    progress = caseProgress.value,
                    bobNorm = caseBobNorm,
                    widthFactor = 1.15f,
                )
            }
            drawGroundShadow(
                centerX = cx + budSpacingPx + parallaxBudPx + spread * 4.dp.toPx(),
                progress = rightProgress.value,
                bobNorm = rightBobNorm,
                widthFactor = 1f,
            )
        }

        // Ön plan katmanı: Sol kulaklık, opsiyonel Kutu, Sağ kulaklık
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (hasCase) 8.dp else 16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // SOL KULAKLIK
            val leftSharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                with(sharedTransitionScope) {
                    Modifier.sharedElement(
                        state = rememberSharedContentState(key = HeroSharedKeys.LEFT_BUD),
                        animatedVisibilityScope = animatedVisibilityScope,
                        boundsTransform = boundsTransform,
                    )
                }
            } else {
                Modifier
            }

            Box(
                modifier = leftSharedModifier
                    .clickable(
                        interactionSource = leftInteraction,
                        indication = null,
                        onClick = { onBudTap?.invoke(EarbudSide.Left) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                SingleBudVisual(
                    url = model?.leftImg,
                    isLeft = true,
                    size = budSize,
                    modifier = Modifier.graphicsLayer {
                        cameraDistance = QcyMotion.CameraDistanceFactor * density
                        val p = leftProgress.value
                        val inv = 1f - p
                        val settledWeight = p.coerceIn(0f, 1f)
                        val phase = floatPhaseState.value

                        // İki yandan 3B uçuş (Bağlanıyor'dan geldiyse daha akıcı kanat kavisli)
                        val startTx = if (cameFromConnecting) -76.dp.toPx() else -154.dp.toPx()
                        val startTy = if (cameFromConnecting) -16.dp.toPx() else -28.dp.toPx()
                        val startRotY = if (cameFromConnecting) -50f else -64f
                        val startRotX = if (cameFromConnecting) 20f else 26f
                        val startRotZ = if (cameFromConnecting) -14f else -20f
                        val startScale = if (cameFromConnecting) 0.80f else 0.54f

                        // Yerleşik hafif süzülme (bob + ince 3B eğim)
                        val bobY = if (animationsEnabled) sin(phase) * 4.5.dp.toPx() * settledWeight else 0f
                        val idleRotY = if (animationsEnabled) sin(phase) * 6.5f * settledWeight else 0f
                        val idleRotX = if (animationsEnabled) cos(phase) * 3.2f * settledWeight else 0f
                        val idleRotZ = if (animationsEnabled) sin(phase) * 2.0f * settledWeight else 0f

                        // ANC paralaks & akustik açı
                        val ancShift = ancShiftState.value
                        val ancSpread = ancSpreadState.value
                        val ancTx = -ancShift * 4.5.dp.toPx() - ancSpread * 4.dp.toPx()
                        val ancRotY = -ancSpread * 10.5f - ancShift * 4.5f
                        val ancScale = if (ancSpread < 0f) -ancSpread * 0.032f else 0f

                        // Kart/taraf basma 3B eğilme
                        val tilt = leftTiltState.value
                        val tiltRotY = tilt * 19f
                        val tiltRotX = -tilt * 11f
                        val tiltTy = -tilt * 5.dp.toPx()
                        val tiltScale = tilt * 0.08f

                        // Çalma titreşimi (Find my earbuds)
                        val ringPhase = ringPhaseState.value
                        val ringRotZ = if (ringingLeft && animationsEnabled) sin(ringPhase * 2f) * 9f else 0f
                        val ringRotY = if (ringingLeft && animationsEnabled) cos(ringPhase * 2f) * 12f else 0f
                        val ringScale = if (ringingLeft && animationsEnabled) (sin(ringPhase) + 1f) * 0.04f else 0f

                        translationX = startTx * inv + ancTx * settledWeight
                        translationY = startTy * inv + bobY + tiltTy - 4.dp.toPx()
                        rotationY = startRotY * inv + idleRotY + ancRotY + tiltRotY + ringRotY
                        rotationX = startRotX * inv + idleRotX + tiltRotX
                        rotationZ = startRotZ * inv + idleRotZ + ringRotZ
                        val totalScale = (startScale + (1f - startScale) * p) + ancScale + tiltScale + ringScale
                        scaleX = totalScale
                        scaleY = totalScale
                        alpha = leftAlpha.value.coerceIn(0f, 1f)
                    },
                )
            }

            // ŞARJ KUTUSU (alttan yaylanarak yükselir)
            if (hasCase) {
                Box(
                    modifier = Modifier.clickable(
                        interactionSource = caseInteraction,
                        indication = null,
                        onClick = { onBudTap?.invoke(EarbudSide.Case) },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    CaseVisual(
                        url = model?.boxImg,
                        size = budSize * 0.86f,
                        modifier = Modifier.graphicsLayer {
                            cameraDistance = QcyMotion.CameraDistanceFactor * density
                            val p = caseProgress.value
                            val inv = 1f - p
                            val settledWeight = p.coerceIn(0f, 1f)
                            val phase = floatPhaseState.value

                            val bobY = if (animationsEnabled) cos(phase + 0.5f) * 2.2.dp.toPx() * settledWeight else 0f
                            val idleRotX = if (animationsEnabled) sin(phase + 0.5f) * 2.2f * settledWeight else 0f

                            val ancShift = ancShiftState.value
                            val tilt = caseTiltState.value

                            translationX = -ancShift * 2.5.dp.toPx() * settledWeight
                            translationY = 92.dp.toPx() * inv + bobY - tilt * 4.dp.toPx() - 2.dp.toPx()
                            rotationX = -40f * inv + idleRotX + tilt * 15f
                            rotationY = -ancShift * 4f
                            val s = (0.68f + 0.32f * p) + tilt * 0.07f
                            scaleX = s
                            scaleY = s
                            alpha = caseAlpha.value.coerceIn(0f, 1f)
                        },
                    )
                }
            }

            // SAĞ KULAKLIK
            val rightSharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                with(sharedTransitionScope) {
                    Modifier.sharedElement(
                        state = rememberSharedContentState(key = HeroSharedKeys.RIGHT_BUD),
                        animatedVisibilityScope = animatedVisibilityScope,
                        boundsTransform = boundsTransform,
                    )
                }
            } else {
                Modifier
            }

            Box(
                modifier = rightSharedModifier
                    .clickable(
                        interactionSource = rightInteraction,
                        indication = null,
                        onClick = { onBudTap?.invoke(EarbudSide.Right) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                SingleBudVisual(
                    url = model?.rightImg,
                    isLeft = false,
                    size = budSize,
                    modifier = Modifier.graphicsLayer {
                        cameraDistance = QcyMotion.CameraDistanceFactor * density
                        val p = rightProgress.value
                        val inv = 1f - p
                        val settledWeight = p.coerceIn(0f, 1f)
                        val phase = floatPhaseState.value + 1.15f

                        val startTx = if (cameFromConnecting) 76.dp.toPx() else 154.dp.toPx()
                        val startTy = if (cameFromConnecting) -16.dp.toPx() else -28.dp.toPx()
                        val startRotY = if (cameFromConnecting) 50f else 64f
                        val startRotX = if (cameFromConnecting) 20f else 26f
                        val startRotZ = if (cameFromConnecting) 14f else 20f
                        val startScale = if (cameFromConnecting) 0.80f else 0.54f

                        val bobY = if (animationsEnabled) sin(phase) * 4.5.dp.toPx() * settledWeight else 0f
                        val idleRotY = if (animationsEnabled) -sin(phase) * 6.5f * settledWeight else 0f
                        val idleRotX = if (animationsEnabled) cos(phase) * 3.2f * settledWeight else 0f
                        val idleRotZ = if (animationsEnabled) -sin(phase) * 2.0f * settledWeight else 0f

                        val ancShift = ancShiftState.value
                        val ancSpread = ancSpreadState.value
                        val ancTx = -ancShift * 4.5.dp.toPx() + ancSpread * 4.dp.toPx()
                        val ancRotY = ancSpread * 10.5f - ancShift * 4.5f
                        val ancScale = if (ancSpread < 0f) -ancSpread * 0.032f else 0f

                        val tilt = rightTiltState.value
                        val tiltRotY = -tilt * 19f
                        val tiltRotX = -tilt * 11f
                        val tiltTy = -tilt * 5.dp.toPx()
                        val tiltScale = tilt * 0.08f

                        val ringPhase = ringPhaseState.value
                        val ringRotZ = if (ringingRight && animationsEnabled) sin(ringPhase * 2f) * 9f else 0f
                        val ringRotY = if (ringingRight && animationsEnabled) cos(ringPhase * 2f) * 12f else 0f
                        val ringScale = if (ringingRight && animationsEnabled) (sin(ringPhase) + 1f) * 0.04f else 0f

                        translationX = startTx * inv + ancTx * settledWeight
                        translationY = startTy * inv + bobY + tiltTy - 4.dp.toPx()
                        rotationY = startRotY * inv + idleRotY + ancRotY + tiltRotY + ringRotY
                        rotationX = startRotX * inv + idleRotX + tiltRotX
                        rotationZ = startRotZ * inv + idleRotZ + ringRotZ
                        val totalScale = (startScale + (1f - startScale) * p) + ancScale + tiltScale + ringScale
                        scaleX = totalScale
                        scaleY = totalScale
                        alpha = rightAlpha.value.coerceIn(0f, 1f)
                    },
                )
            }
        }
    }
}

/**
 * Bağlanıyor ekranı için 3B yörüngede dönen kulaklık sahnesi ve eğimli 3B akustik dalgalar.
 * Bağlantı tamamlandığında SharedTransition ile ana ekrana akıcı geçiş yapar.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ConnectingEarbudsOrbit(
    model: ModelInfo?,
    modifier: Modifier = Modifier,
    budSize: Dp = 68.dp,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val primaryColor = MaterialTheme.colorScheme.primary

    val orbitAngleState: State<Float> = if (animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "connectingOrbit")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "connectingOrbitAngle",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val ringProgressState: State<Float> = if (animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "connectingRings")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "connectingRingsPhase",
        )
    } else {
        remember { mutableFloatStateOf(0.35f) }
    }

    // Yörünge derinliği ön/arka geçişi (3.4 sn'de yalnızca 2 kez değişir)
    val leftInFront by remember {
        derivedStateOf { !animationsEnabled || cos(orbitAngleState.value) >= 0f }
    }

    val boundsTransform = remember(animationsEnabled) {
        { _: androidx.compose.ui.geometry.Rect, _: androidx.compose.ui.geometry.Rect ->
            if (animationsEnabled) QcyMotion.boundsSpring else snap()
        }
    }

    Box(
        modifier = modifier
            .size(196.dp)
            .semantics { contentDescription = model?.title ?: "Kulaklık bağlanıyor" },
        contentAlignment = Alignment.Center,
    ) {
        // 3B perspektifli eğik akustik dalga düzlemi
        Canvas(
            modifier = Modifier
                .size(188.dp)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    rotationX = 56f
                    translationY = 26.dp.toPx()
                },
        ) {
            val maxR = size.minDimension / 2f
            val baseR = maxR * 0.40f
            val p = ringProgressState.value

            drawCircle(
                color = primaryColor.copy(alpha = 0.10f),
                radius = baseR,
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.25f),
                radius = baseR,
                style = Stroke(width = 1.4.dp.toPx()),
            )
            if (animationsEnabled) {
                for (i in 0..2) {
                    val phase = (p + i / 3f) % 1f
                    val r = baseR + (maxR - baseR) * phase
                    val a = (1f - phase) * 0.48f
                    drawCircle(
                        color = primaryColor.copy(alpha = a),
                        radius = r,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            } else {
                drawCircle(
                    color = primaryColor.copy(alpha = 0.28f),
                    radius = maxR * 0.72f,
                    style = Stroke(width = 1.8.dp.toPx()),
                )
            }
        }

        // Sol kulaklık (3B yörünge)
        val leftSharedMod = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElement(
                    state = rememberSharedContentState(key = HeroSharedKeys.LEFT_BUD),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = boundsTransform,
                )
            }
        } else {
            Modifier
        }

        SingleBudVisual(
            url = model?.leftImg,
            isLeft = true,
            size = budSize,
            modifier = Modifier
                .zIndex(if (leftInFront) 2f else 1f)
                .then(leftSharedMod)
                .graphicsLayer {
                    cameraDistance = QcyMotion.CameraDistanceFactor * density
                    if (!animationsEnabled) {
                        translationX = -32.dp.toPx()
                        return@graphicsLayer
                    }
                    val a = orbitAngleState.value
                    val sinA = sin(a)
                    val cosA = cos(a)
                    val depth01 = (cosA + 1f) * 0.5f // 0 = arka, 1 = ön
                    val orbitRx = 38.dp.toPx()
                    val orbitRy = 10.dp.toPx()

                    translationX = -cosA * orbitRx * 0.32f - 28.dp.toPx() * (0.4f + 0.6f * depth01) + sinA * orbitRx * 0.68f
                    translationY = -sinA * orbitRy - 8.dp.toPx()
                    rotationY = sinA * 34f - 10f
                    rotationX = -cosA * 12f
                    rotationZ = sinA * 6f
                    val s = 0.85f + 0.20f * depth01
                    scaleX = s
                    scaleY = s
                    alpha = 0.72f + 0.28f * depth01
                },
        )

        // Sağ kulaklık (180° karşı faz 3B yörünge)
        val rightSharedMod = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElement(
                    state = rememberSharedContentState(key = HeroSharedKeys.RIGHT_BUD),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = boundsTransform,
                )
            }
        } else {
            Modifier
        }

        SingleBudVisual(
            url = model?.rightImg,
            isLeft = false,
            size = budSize,
            modifier = Modifier
                .zIndex(if (leftInFront) 1f else 2f)
                .then(rightSharedMod)
                .graphicsLayer {
                    cameraDistance = QcyMotion.CameraDistanceFactor * density
                    if (!animationsEnabled) {
                        translationX = 32.dp.toPx()
                        return@graphicsLayer
                    }
                    val a = orbitAngleState.value + PI.toFloat()
                    val sinA = sin(a)
                    val cosA = cos(a)
                    val depth01 = (cosA + 1f) * 0.5f
                    val orbitRx = 38.dp.toPx()
                    val orbitRy = 10.dp.toPx()

                    translationX = cosA * orbitRx * 0.32f + 28.dp.toPx() * (0.4f + 0.6f * depth01) + sinA * orbitRx * 0.68f
                    translationY = -sinA * orbitRy - 8.dp.toPx()
                    rotationY = sinA * 34f + 10f
                    rotationX = -cosA * 12f
                    rotationZ = sinA * 6f
                    val s = 0.85f + 0.20f * depth01
                    scaleX = s
                    scaleY = s
                    alpha = 0.72f + 0.28f * depth01
                },
        )
    }
}

/**
 * Cihaz bulma (Discovery) ekranında arama sürerken kulaklıkları canlı gösteren 3B sahne.
 */
@Composable
fun ScanningEarbudsStage(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val animate = active && animationsEnabled
    val primaryColor = MaterialTheme.colorScheme.primary

    val phaseState: State<Float> = if (animate) {
        val infinite = rememberInfiniteTransition(label = "scanStage")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scanStagePhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val pulseState: State<Float> = if (animate) {
        val infinite = rememberInfiniteTransition(label = "scanStagePulse")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scanStagePulseProgress",
        )
    } else {
        remember { mutableFloatStateOf(0.4f) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(160.dp)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    rotationX = 60f
                    translationY = 22.dp.toPx()
                },
        ) {
            val maxR = size.minDimension / 2f
            val minR = maxR * 0.34f
            drawCircle(
                color = primaryColor.copy(alpha = 0.08f),
                radius = minR,
            )
            if (animate) {
                val p = pulseState.value
                for (i in 0..1) {
                    val phase = (p + i * 0.5f) % 1f
                    val r = minR + (maxR - minR) * phase
                    drawCircle(
                        color = primaryColor.copy(alpha = (1f - phase) * 0.42f),
                        radius = r,
                        style = Stroke(width = 1.8.dp.toPx()),
                    )
                }
            } else {
                drawCircle(
                    color = primaryColor.copy(alpha = 0.22f),
                    radius = maxR * 0.65f,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VectorSingleEarbud(
                isLeft = true,
                modifier = Modifier
                    .size(58.dp)
                    .graphicsLayer {
                        cameraDistance = QcyMotion.CameraDistanceFactor * density
                        if (!animate) return@graphicsLayer
                        val p = phaseState.value
                        translationY = sin(p) * 4.5.dp.toPx() - 4.dp.toPx()
                        rotationY = sin(p) * 26f
                        rotationX = cos(p) * 10f
                        rotationZ = sin(p) * 5f
                    },
            )
            VectorSingleEarbud(
                isLeft = false,
                modifier = Modifier
                    .size(58.dp)
                    .graphicsLayer {
                        cameraDistance = QcyMotion.CameraDistanceFactor * density
                        if (!animate) return@graphicsLayer
                        val p = phaseState.value + 1.4f
                        translationY = sin(p) * 4.5.dp.toPx() - 4.dp.toPx()
                        rotationY = -sin(p) * 26f
                        rotationX = cos(p) * 10f
                        rotationZ = -sin(p) * 5f
                    },
            )
        }
    }
}

/**
 * Cihaz bulma listesindeki küçük ürün resmi (thumbnail).
 * `alive = true` iken (tarama sırasında) çok hafif 3B süzülme gösterir.
 */
@Composable
fun DeviceThumbnail(
    model: ModelInfo?,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    alive: Boolean = false,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val animate = alive && animationsEnabled
    val phaseState: State<Float> = if (animate) {
        val infinite = rememberInfiniteTransition(label = "thumbAlive")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "thumbAlivePhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val primaryUrl = model?.iconImg ?: model?.boxImg ?: model?.leftImg
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (!animate) return@graphicsLayer
                cameraDistance = QcyMotion.CameraDistanceFactor * density
                val p = phaseState.value
                rotationY = sin(p) * 11f
                rotationX = cos(p) * 4.5f
                translationY = sin(p) * 1.6.dp.toPx()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (primaryUrl != null) {
            var loaded = remember(primaryUrl) { androidx.compose.runtime.mutableStateOf(false) }
            if (!loaded.value) {
                VectorEarbudPairSilhouette(modifier = Modifier.fillMaxSize())
            }
            val context = LocalContext.current
            val request = remember(primaryUrl) {
                ImageRequest.Builder(context)
                    .data(primaryUrl)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded.value = true },
                onError = { loaded.value = false },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            VectorEarbudPairSilhouette(modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * Tek kulaklık görseli (Coil PNG yükler; null veya hata durumunda VectorSingleEarbud yedeğini gösterir).
 */
@Composable
fun SingleBudVisual(
    url: String?,
    isLeft: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = remember(url) { androidx.compose.runtime.mutableStateOf(false) }
        if (!loaded.value) {
            VectorSingleEarbud(
                isLeft = isLeft,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (url != null) {
            val context = LocalContext.current
            val request = remember(url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded.value = true },
                onError = { loaded.value = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun CaseVisual(
    url: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = remember(url) { androidx.compose.runtime.mutableStateOf(false) }
        if (!loaded.value) {
            VectorCaseSilhouette(modifier = Modifier.fillMaxSize())
        }
        if (url != null) {
            val context = LocalContext.current
            val request = remember(url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded.value = true },
                onError = { loaded.value = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun VectorSingleEarbud(
    isLeft: Boolean,
    modifier: Modifier = Modifier,
    bodyColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    outlineColor: Color = MaterialTheme.colorScheme.outline,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val mirror = if (isLeft) 1f else -1f
        val cx = w * 0.5f

        // Kulaklık gövdesi (üst kapsül)
        val headCenterX = cx - mirror * w * 0.04f
        val headCenterY = h * 0.31f
        val headRadiusX = w * 0.23f
        val headRadiusY = h * 0.19f

        // Sap (stem)
        val stemWidth = w * 0.135f
        val stemX = cx - stemWidth / 2f + mirror * w * 0.05f
        val stemTop = h * 0.36f
        val stemHeight = h * 0.49f

        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(stemX, stemTop),
            size = Size(stemWidth, stemHeight),
            cornerRadius = CornerRadius(stemWidth / 2f, stemWidth / 2f),
        )
        drawRoundRect(
            color = outlineColor.copy(alpha = 0.7f),
            topLeft = Offset(stemX, stemTop),
            size = Size(stemWidth, stemHeight),
            cornerRadius = CornerRadius(stemWidth / 2f, stemWidth / 2f),
            style = Stroke(width = 1.4.dp.toPx()),
        )

        // Üst başlık
        drawOval(
            color = bodyColor,
            topLeft = Offset(headCenterX - headRadiusX, headCenterY - headRadiusY),
            size = Size(headRadiusX * 2f, headRadiusY * 2f),
        )
        drawOval(
            color = outlineColor.copy(alpha = 0.75f),
            topLeft = Offset(headCenterX - headRadiusX, headCenterY - headRadiusY),
            size = Size(headRadiusX * 2f, headRadiusY * 2f),
            style = Stroke(width = 1.4.dp.toPx()),
        )

        // Silikon uç (nozzle)
        val tipCenterX = headCenterX - mirror * headRadiusX * 0.85f
        val tipCenterY = headCenterY + h * 0.02f
        drawOval(
            color = accentColor.copy(alpha = 0.25f),
            topLeft = Offset(tipCenterX - w * 0.08f, tipCenterY - h * 0.10f),
            size = Size(w * 0.16f, h * 0.20f),
        )
        drawOval(
            color = accentColor.copy(alpha = 0.8f),
            topLeft = Offset(tipCenterX - w * 0.08f, tipCenterY - h * 0.10f),
            size = Size(w * 0.16f, h * 0.20f),
            style = Stroke(width = 1.3.dp.toPx()),
        )

        // Akustik havalandırma çizgisi (sap üzerinde)
        val accentLineX = stemX + stemWidth * 0.5f
        drawLine(
            color = accentColor,
            start = Offset(accentLineX, stemTop + stemHeight * 0.22f),
            end = Offset(accentLineX, stemTop + stemHeight * 0.48f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun VectorCaseSilhouette(
    modifier: Modifier = Modifier,
    bodyColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    outlineColor: Color = MaterialTheme.colorScheme.outline,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val left = w * 0.14f
        val top = h * 0.20f
        val rectW = w * 0.72f
        val rectH = h * 0.60f
        val radius = CornerRadius(w * 0.18f, w * 0.18f)

        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = outlineColor.copy(alpha = 0.75f),
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            cornerRadius = radius,
            style = Stroke(width = 1.4.dp.toPx()),
        )
        // Kapak çizgisi
        val lidY = top + rectH * 0.36f
        drawLine(
            color = outlineColor.copy(alpha = 0.65f),
            start = Offset(left + 2.dp.toPx(), lidY),
            end = Offset(left + rectW - 2.dp.toPx(), lidY),
            strokeWidth = 1.2.dp.toPx(),
        )
        // LED göstergesi
        drawCircle(
            color = accentColor,
            radius = 2.5.dp.toPx(),
            center = Offset(w * 0.5f, lidY + rectH * 0.16f),
        )
    }
}

@Composable
private fun VectorEarbudPairSilhouette(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VectorSingleEarbud(isLeft = true, modifier = Modifier.weight(1f).fillMaxSize())
        VectorSingleEarbud(isLeft = false, modifier = Modifier.weight(1f).fillMaxSize())
    }
}
