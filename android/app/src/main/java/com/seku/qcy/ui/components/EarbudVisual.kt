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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.seku.qcy.core.AncKind
import com.seku.qcy.core.ModelInfo
import com.seku.qcy.ui.theme.GyroTiltState
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.shouldRunAmbientAnimations
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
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
 * - İki yandan 3B uçuş, yayla yerleşim ve hafif süzülme.
 * - Jiroskop tabanlı ±8° gerçek 3B paralaks ve katman derinliği.
 * - Dönüşe ve jiroskop eğimine bağlı `BlendMode.SrcAtop` speküler/parıltı (sheen) yansıması
 *   (hem Coil PNG'lerde hem vektör yedeklerde çalışır).
 * - Bağlantı yerleşme anında kısa "yerine oturdu" halka parıltısı + dokunsal onay.
 * - Tüm kare başı dönüşümler GPU `graphicsLayer` ve `drawWithCache` içinde çalışır (0 recomposition, 0 alloc/frame).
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
    gyroTilt: GyroTiltState? = null,
    externalFloatPhase: State<Float>? = null,
    onBudTap: ((EarbudSide) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val ambientActive = shouldRunAmbientAnimations()
    val haptics = rememberQcyHaptics()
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

    // Bağlantı başarı anı: yerine oturma halka parıltısı (0 -> 1, 1 = bitti/gizli)
    val lockInFlash = remember(flyInKey) { Animatable(if (shouldAnimateEntry) 0f else 1f) }

    LaunchedEffect(flyInKey, playFlyIn, animationsEnabled) {
        if (!animationsEnabled || !playFlyIn) {
            leftProgress.snapTo(1f)
            rightProgress.snapTo(1f)
            caseProgress.snapTo(1f)
            leftAlpha.snapTo(1f)
            rightAlpha.snapTo(1f)
            caseAlpha.snapTo(1f)
            lockInFlash.snapTo(1f)
            return@LaunchedEffect
        }
        launch { leftProgress.animateTo(1f, QcyMotion.floatFlyIn) }
        launch { leftAlpha.animateTo(1f, tween(durationMillis = 230, easing = FastOutSlowInEasing)) }
        launch {
            delay(56L)
            rightProgress.animateTo(1f, QcyMotion.floatFlyIn)
        }
        launch {
            delay(56L)
            rightAlpha.animateTo(1f, tween(durationMillis = 230, easing = FastOutSlowInEasing))
        }
        launch {
            delay(108L)
            caseProgress.animateTo(1f, QcyMotion.floatCaseRise)
        }
        launch {
            delay(108L)
            caseAlpha.animateTo(1f, tween(durationMillis = 250, easing = FastOutSlowInEasing))
        }
        // Yerine oturma anı: kulaklıklar merkeze ulaştığında halka parıltısı + dokunsal onay
        launch {
            delay(235L)
            haptics.confirm()
            lockInFlash.snapTo(0.001f)
            lockInFlash.animateTo(1f, tween(durationMillis = 440, easing = FastOutSlowInEasing))
        }
    }

    // Paylaşılan süzülme fazı (dışarıdan verildiyse yeni InfiniteTransition açılmaz)
    val floatPhaseState: State<Float> = externalFloatPhase ?: if (ambientActive) {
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

    // Kulaklığımı bul çalarken ana ekranda da ince titreşim (yalnızca çalarken ve görünürken aktif)
    val anyRinging = shouldRunAmbientAnimations(extraCondition = ringingLeft || ringingRight)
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
            AncKind.NoiseCancelling -> -1f
            AncKind.Transparency -> 1f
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
        // Arka plan katmanı: ANC 3B paralaks zemin halkası + bağlantı parıltısı + sıfır-tahsis temas gölgeleri
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val cy = h * 0.48f
                    val floorY = h * 0.87f
                    val budSizePx = budSize.toPx()
                    val budSpacingPx = if (hasCase) budSizePx * 0.96f else budSizePx * 0.60f

                    // Önceden tahsis edilmiş birim radyal gölge fırçası (0 Brush/List allocation per frame)
                    val unitShadowBrush = Brush.radialGradient(
                        0f to shadowBaseColor.copy(alpha = 0.22f),
                        0.65f to shadowBaseColor.copy(alpha = 0.08f),
                        1f to Color.Transparent,
                        center = Offset.Zero,
                        radius = 1f,
                    )
                    // Bağlantı "yerine oturdu" parıltısı için önbellekli radyal parlama
                    val lockInGlowBrush = Brush.radialGradient(
                        0f to primaryColor.copy(alpha = 0.28f),
                        0.6f to primaryColor.copy(alpha = 0.08f),
                        1f to Color.Transparent,
                        center = Offset.Zero,
                        radius = 1f,
                    )
                    val fieldStroke = Stroke(width = 1.2.dp.toPx())
                    val lockInStroke = Stroke(width = 2.2.dp.toPx())
                    val lockInOuterStroke = Stroke(width = 1.2.dp.toPx())
                    val shiftScalePx = 14.dp.toPx()
                    val parallaxBudScalePx = 4.5.dp.toPx()
                    val spreadOffsetPx = 4.dp.toPx()
                    val fieldRy = 13.dp.toPx()
                    val minFieldRx = 36.dp.toPx()
                    val baseShadowRy = 5.5.dp.toPx()
                    val gyroShadowPx = 1.6.dp.toPx()

                    onDrawBehind {
                        val gyroY = gyroTilt?.tiltY ?: 0f
                        val shiftPx = ancShiftState.value * shiftScalePx + gyroY * gyroShadowPx
                        val fieldAlpha = ancFieldState.value
                        val spread = ancSpreadState.value
                        val phase = floatPhaseState.value

                        // 1. Bağlantı başarı anı: yerine oturma halka parıltısı
                        val flash = lockInFlash.value
                        if (flash in 0.001f..0.995f) {
                            val invFlash = 1f - flash
                            val easeOut = 1f - invFlash * invFlash
                            val glowR = (w * (0.16f + easeOut * 0.34f)).coerceAtLeast(1f)
                            withTransform({
                                translate(left = cx, top = cy)
                                scale(scaleX = glowR, scaleY = glowR * 0.72f, pivot = Offset.Zero)
                            }) {
                                drawCircle(
                                    brush = lockInGlowBrush,
                                    radius = 1f,
                                    center = Offset.Zero,
                                    alpha = invFlash * 0.9f,
                                )
                            }
                            val ringRx = w * (0.12f + easeOut * 0.38f)
                            val ringRy = h * (0.18f + easeOut * 0.44f)
                            drawOval(
                                color = primaryColor.copy(alpha = invFlash * 0.62f),
                                topLeft = Offset(cx - ringRx, cy - ringRy),
                                size = Size(ringRx * 2f, ringRy * 2f),
                                style = lockInStroke,
                            )
                            val outerRx = ringRx * 1.18f
                            val outerRy = ringRy * 1.18f
                            drawOval(
                                color = primaryColor.copy(alpha = invFlash * invFlash * 0.32f),
                                topLeft = Offset(cx - outerRx, cy - outerRy),
                                size = Size(outerRx * 2f, outerRy * 2f),
                                style = lockInOuterStroke,
                            )
                        }

                        // 2. ANC zemin akustik halkası
                        if (fieldAlpha > 0.01f) {
                            val breathe = if (animationsEnabled) sin(phase) * 0.03f else 0f
                            val rx = (w * (0.31f + spread * 0.05f + breathe)).coerceAtLeast(minFieldRx)
                            val fieldCx = cx + shiftPx

                            drawOval(
                                color = primaryColor.copy(alpha = 0.07f * fieldAlpha),
                                topLeft = Offset(fieldCx - rx, floorY - fieldRy),
                                size = Size(rx * 2f, fieldRy * 2f),
                            )
                            drawOval(
                                color = primaryColor.copy(alpha = 0.24f * fieldAlpha),
                                topLeft = Offset(fieldCx - rx, floorY - fieldRy),
                                size = Size(rx * 2f, fieldRy * 2f),
                                style = fieldStroke,
                            )
                        }

                        // 3. Sol, Kutu, Sağ zemin temas gölgeleri (0 allocation)
                        val parallaxBudPx = -ancShiftState.value * parallaxBudScalePx + gyroY * 1.1.dp.toPx()

                        // Sol gölge
                        val lp = leftProgress.value.coerceIn(0f, 1f)
                        if (lp > 0.05f) {
                            val leftBob = if (animationsEnabled) sin(phase) else 0f
                            val rx = (budSizePx * 0.34f) * (0.55f + 0.45f * lp) * (1f - leftBob * 0.14f)
                            val ry = baseShadowRy * (0.6f + 0.4f * lp)
                            val alpha = (0.72f * lp) * (0.86f + 0.14f * leftBob)
                            val shadowCx = cx - budSpacingPx + parallaxBudPx - spread * spreadOffsetPx
                            withTransform({
                                translate(left = shadowCx, top = floorY)
                                scale(scaleX = rx.coerceAtLeast(1f), scaleY = ry.coerceAtLeast(1f), pivot = Offset.Zero)
                            }) {
                                drawCircle(brush = unitShadowBrush, radius = 1f, center = Offset.Zero, alpha = alpha)
                            }
                        }

                        // Kutu gölgesi
                        if (hasCase) {
                            val cp = caseProgress.value.coerceIn(0f, 1f)
                            if (cp > 0.05f) {
                                val caseBob = if (animationsEnabled) cos(phase + 0.5f) else 0f
                                val rx = (budSizePx * 0.39f) * (0.55f + 0.45f * cp) * (1f - caseBob * 0.12f)
                                val ry = baseShadowRy * (0.6f + 0.4f * cp)
                                val alpha = (0.72f * cp) * (0.88f + 0.12f * caseBob)
                                val shadowCx = cx + parallaxBudPx * 0.6f
                                withTransform({
                                    translate(left = shadowCx, top = floorY)
                                    scale(scaleX = rx.coerceAtLeast(1f), scaleY = ry.coerceAtLeast(1f), pivot = Offset.Zero)
                                }) {
                                    drawCircle(brush = unitShadowBrush, radius = 1f, center = Offset.Zero, alpha = alpha)
                                }
                            }
                        }

                        // Sağ gölge
                        val rp = rightProgress.value.coerceIn(0f, 1f)
                        if (rp > 0.05f) {
                            val rightBob = if (animationsEnabled) sin(phase + 1.15f) else 0f
                            val rx = (budSizePx * 0.34f) * (0.55f + 0.45f * rp) * (1f - rightBob * 0.14f)
                            val ry = baseShadowRy * (0.6f + 0.4f * rp)
                            val alpha = (0.72f * rp) * (0.86f + 0.14f * rightBob)
                            val shadowCx = cx + budSpacingPx + parallaxBudPx + spread * spreadOffsetPx
                            withTransform({
                                translate(left = shadowCx, top = floorY)
                                scale(scaleX = rx.coerceAtLeast(1f), scaleY = ry.coerceAtLeast(1f), pivot = Offset.Zero)
                            }) {
                                drawCircle(brush = unitShadowBrush, radius = 1f, center = Offset.Zero, alpha = alpha)
                            }
                        }
                    }
                },
        )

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
                    sheenEnabled = animationsEnabled,
                    sheenAngleProvider = {
                        val p = leftProgress.value
                        val inv = 1f - p
                        val startRotY = if (cameFromConnecting) -50f else -64f
                        val phase = floatPhaseState.value
                        val idleRotY = sin(phase) * 6.5f * p.coerceIn(0f, 1f)
                        val gyroY = gyroTilt?.tiltY ?: 0f
                        val ancRot = -ancSpreadState.value * 10.5f - ancShiftState.value * 4.5f
                        startRotY * inv + idleRotY + ancRot + leftTiltState.value * 19f + gyroY * 1.4f
                    },
                    modifier = Modifier.graphicsLayer {
                        cameraDistance = QcyMotion.CameraDistanceFactor * density
                        val p = leftProgress.value
                        val inv = 1f - p
                        val settledWeight = p.coerceIn(0f, 1f)
                        val phase = floatPhaseState.value

                        val startTx = if (cameFromConnecting) -76.dp.toPx() else -154.dp.toPx()
                        val startTy = if (cameFromConnecting) -16.dp.toPx() else -28.dp.toPx()
                        val startRotY = if (cameFromConnecting) -50f else -64f
                        val startRotX = if (cameFromConnecting) 20f else 26f
                        val startRotZ = if (cameFromConnecting) -14f else -20f
                        val startScale = if (cameFromConnecting) 0.80f else 0.54f

                        val bobY = if (animationsEnabled) sin(phase) * 4.5.dp.toPx() * settledWeight else 0f
                        val idleRotY = if (animationsEnabled) sin(phase) * 6.5f * settledWeight else 0f
                        val idleRotX = if (animationsEnabled) cos(phase) * 3.2f * settledWeight else 0f
                        val idleRotZ = if (animationsEnabled) sin(phase) * 2.0f * settledWeight else 0f

                        // Jiroskop paralaksı (±8° sınır, settledWeight ile yumuşak devreye girer)
                        val gyroX = (gyroTilt?.tiltX ?: 0f) * settledWeight
                        val gyroY = (gyroTilt?.tiltY ?: 0f) * settledWeight

                        val ancShift = ancShiftState.value
                        val ancSpread = ancSpreadState.value
                        val ancTx = -ancShift * 4.5.dp.toPx() - ancSpread * 4.dp.toPx()
                        val ancRotY = -ancSpread * 10.5f - ancShift * 4.5f
                        val ancScale = if (ancSpread < 0f) -ancSpread * 0.032f else 0f

                        val tilt = leftTiltState.value
                        val tiltRotY = tilt * 19f
                        val tiltRotX = -tilt * 11f
                        val tiltTy = -tilt * 5.dp.toPx()
                        val tiltScale = tilt * 0.08f

                        val ringPhase = ringPhaseState.value
                        val ringRotZ = if (ringingLeft && anyRinging) sin(ringPhase * 2f) * 9f else 0f
                        val ringRotY = if (ringingLeft && anyRinging) cos(ringPhase * 2f) * 12f else 0f
                        val ringScale = if (ringingLeft && anyRinging) (sin(ringPhase) + 1f) * 0.04f else 0f

                        translationX = startTx * inv + ancTx * settledWeight - gyroY * 0.85.dp.toPx()
                        translationY = startTy * inv + bobY + tiltTy - gyroX * 0.55.dp.toPx() - 4.dp.toPx()
                        rotationY = startRotY * inv + idleRotY + ancRotY + tiltRotY + ringRotY + gyroY
                        rotationX = startRotX * inv + idleRotX + tiltRotX - gyroX * 0.75f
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
                        sheenEnabled = animationsEnabled,
                        sheenAngleProvider = {
                            val gyroY = gyroTilt?.tiltY ?: 0f
                            -ancShiftState.value * 4f + gyroY * 1.1f + sin(floatPhaseState.value + 0.5f) * 4f
                        },
                        modifier = Modifier.graphicsLayer {
                            cameraDistance = QcyMotion.CameraDistanceFactor * density
                            val p = caseProgress.value
                            val inv = 1f - p
                            val settledWeight = p.coerceIn(0f, 1f)
                            val phase = floatPhaseState.value

                            val bobY = if (animationsEnabled) cos(phase + 0.5f) * 2.2.dp.toPx() * settledWeight else 0f
                            val idleRotX = if (animationsEnabled) sin(phase + 0.5f) * 2.2f * settledWeight else 0f

                            val gyroX = (gyroTilt?.tiltX ?: 0f) * settledWeight * 0.55f
                            val gyroY = (gyroTilt?.tiltY ?: 0f) * settledWeight * 0.55f

                            val ancShift = ancShiftState.value
                            val tilt = caseTiltState.value

                            translationX = -ancShift * 2.5.dp.toPx() * settledWeight - gyroY * 0.5.dp.toPx()
                            translationY = 92.dp.toPx() * inv + bobY - tilt * 4.dp.toPx() - gyroX * 0.35.dp.toPx() - 2.dp.toPx()
                            rotationX = -40f * inv + idleRotX + tilt * 15f - gyroX * 0.75f
                            rotationY = -ancShift * 4f + gyroY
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
                    sheenEnabled = animationsEnabled,
                    sheenAngleProvider = {
                        val p = rightProgress.value
                        val inv = 1f - p
                        val startRotY = if (cameFromConnecting) 50f else 64f
                        val phase = floatPhaseState.value + 1.15f
                        val idleRotY = -sin(phase) * 6.5f * p.coerceIn(0f, 1f)
                        val gyroY = gyroTilt?.tiltY ?: 0f
                        val ancRot = ancSpreadState.value * 10.5f - ancShiftState.value * 4.5f
                        startRotY * inv + idleRotY + ancRot - rightTiltState.value * 19f + gyroY * 1.4f
                    },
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

                        val gyroX = (gyroTilt?.tiltX ?: 0f) * settledWeight
                        val gyroY = (gyroTilt?.tiltY ?: 0f) * settledWeight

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
                        val ringRotZ = if (ringingRight && anyRinging) sin(ringPhase * 2f) * 9f else 0f
                        val ringRotY = if (ringingRight && anyRinging) cos(ringPhase * 2f) * 12f else 0f
                        val ringScale = if (ringingRight && anyRinging) (sin(ringPhase) + 1f) * 0.04f else 0f

                        translationX = startTx * inv + ancTx * settledWeight - gyroY * 0.85.dp.toPx()
                        translationY = startTy * inv + bobY + tiltTy - gyroX * 0.55.dp.toPx() - 4.dp.toPx()
                        rotationY = startRotY * inv + idleRotY + ancRotY + tiltRotY + ringRotY + gyroY
                        rotationX = startRotX * inv + idleRotX + tiltRotX - gyroX * 0.75f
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
 * Tek paylaşılan `InfiniteTransition` kullanır ve uygulama arka plandayken durur.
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
    val ambientActive = shouldRunAmbientAnimations()
    val primaryColor = MaterialTheme.colorScheme.primary

    // Tek InfiniteTransition hem yörünge hem halkaları sürer (kural #3)
    val orbitAngleState: State<Float>
    val ringProgressState: State<Float>
    if (ambientActive) {
        val infinite = rememberInfiniteTransition(label = "connectingOrbit")
        orbitAngleState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "connectingOrbitAngle",
        )
        ringProgressState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "connectingRingsPhase",
        )
    } else {
        orbitAngleState = remember { mutableFloatStateOf(0f) }
        ringProgressState = remember { mutableFloatStateOf(0.35f) }
    }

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
        // 3B perspektifli eğik akustik dalga düzlemi (drawWithCache ile 0 Stroke tahsisi)
        Spacer(
            modifier = Modifier
                .size(188.dp)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    rotationX = 56f
                    translationY = 26.dp.toPx()
                }
                .drawWithCache {
                    val maxR = size.minDimension / 2f
                    val baseR = maxR * 0.40f
                    val baseStroke = Stroke(width = 1.4.dp.toPx())
                    val ringStroke = Stroke(width = 2.dp.toPx())
                    val staticStroke = Stroke(width = 1.8.dp.toPx())

                    onDrawBehind {
                        val p = ringProgressState.value
                        drawCircle(color = primaryColor.copy(alpha = 0.10f), radius = baseR)
                        drawCircle(color = primaryColor.copy(alpha = 0.25f), radius = baseR, style = baseStroke)
                        if (animationsEnabled) {
                            for (i in 0..2) {
                                val phase = (p + i / 3f) % 1f
                                val r = baseR + (maxR - baseR) * phase
                                val a = (1f - phase) * 0.48f
                                drawCircle(color = primaryColor.copy(alpha = a), radius = r, style = ringStroke)
                            }
                        } else {
                            drawCircle(color = primaryColor.copy(alpha = 0.28f), radius = maxR * 0.72f, style = staticStroke)
                        }
                    }
                },
        )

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
            sheenEnabled = animationsEnabled,
            sheenAngleProvider = { sin(orbitAngleState.value) * 34f - 10f },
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
                    val depth01 = (cosA + 1f) * 0.5f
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
            sheenEnabled = animationsEnabled,
            sheenAngleProvider = { sin(orbitAngleState.value + PI.toFloat()) * 34f + 10f },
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
 * Tek `InfiniteTransition` ile hem kulaklık süzülmesini hem radar halkalarını sürer.
 */
@Composable
fun ScanningEarbudsStage(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val animate = shouldRunAmbientAnimations(extraCondition = active)
    val primaryColor = MaterialTheme.colorScheme.primary

    val phaseState: State<Float>
    val pulseState: State<Float>
    if (animate) {
        val infinite = rememberInfiniteTransition(label = "scanStage")
        phaseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scanStagePhase",
        )
        pulseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scanStagePulseProgress",
        )
    } else {
        phaseState = remember { mutableFloatStateOf(0f) }
        pulseState = remember { mutableFloatStateOf(0.4f) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .size(160.dp)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    rotationX = 60f
                    translationY = 22.dp.toPx()
                }
                .drawWithCache {
                    val maxR = size.minDimension / 2f
                    val minR = maxR * 0.34f
                    val pulseStroke = Stroke(width = 1.8.dp.toPx())
                    val staticStroke = Stroke(width = 1.5.dp.toPx())

                    onDrawBehind {
                        drawCircle(color = primaryColor.copy(alpha = 0.08f), radius = minR)
                        if (animate) {
                            val p = pulseState.value
                            for (i in 0..1) {
                                val phase = (p + i * 0.5f) % 1f
                                val r = minR + (maxR - minR) * phase
                                drawCircle(
                                    color = primaryColor.copy(alpha = (1f - phase) * 0.42f),
                                    radius = r,
                                    style = pulseStroke,
                                )
                            }
                        } else {
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.22f),
                                radius = maxR * 0.65f,
                                style = staticStroke,
                            )
                        }
                    }
                },
        )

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
                    }
                    .specularSheen(
                        enabled = animate,
                        angleDegProvider = { sin(phaseState.value) * 26f },
                    ),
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
                    }
                    .specularSheen(
                        enabled = animate,
                        angleDegProvider = { -sin(phaseState.value + 1.4f) * 26f },
                    ),
            )
        }
    }
}

/**
 * Cihaz bulma listesindeki küçük ürün resmi (thumbnail).
 * `externalAlivePhase` verildiğinde listedeki tüm satırlar tek `InfiniteTransition` paylaşır.
 * Coil görseline kesin ekran boyutu (`size()`) verilir ve yükleme sonrası recomposition tetiklenmez.
 */
@Composable
fun DeviceThumbnail(
    model: ModelInfo?,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    alive: Boolean = false,
    externalAlivePhase: State<Float>? = null,
    phaseOffset: Float = 0f,
) {
    val animate = shouldRunAmbientAnimations(extraCondition = alive)
    val phaseState: State<Float> = externalAlivePhase ?: if (animate) {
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
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (!animate) return@graphicsLayer
                cameraDistance = QcyMotion.CameraDistanceFactor * density
                val p = phaseState.value + phaseOffset
                rotationY = sin(p) * 11f
                rotationX = cos(p) * 4.5f
                translationY = sin(p) * 1.6.dp.toPx()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (primaryUrl != null) {
            val showFallback = remember(primaryUrl) { mutableStateOf(true) }
            // Çizim fazında gizlenir -> görsel yüklendiğinde sıfır recomposition
            VectorEarbudPairSilhouette(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        if (showFallback.value) drawContent()
                    },
            )
            val context = LocalContext.current
            val request = remember(primaryUrl, sizePx) {
                ImageRequest.Builder(context)
                    .data(primaryUrl)
                    .size(sizePx, sizePx)
                    .precision(Precision.INEXACT)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { showFallback.value = false },
                onError = { showFallback.value = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            VectorEarbudPairSilhouette(modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * Tek kulaklık görseli (Coil PNG + ekran boyutu sınırlı yükleme; null/hata durumunda VectorSingleEarbud).
 * `sheenEnabled = true` iken dönüş açısına bağlı `BlendMode.SrcAtop` speküler yansıma uygular.
 */
@Composable
fun SingleBudVisual(
    url: String?,
    isLeft: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    sheenEnabled: Boolean = false,
    sheenAngleProvider: (() -> Float)? = null,
) {
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val sheenMod = if (sheenEnabled && sheenAngleProvider != null) {
        Modifier.specularSheen(enabled = true, angleDegProvider = sheenAngleProvider)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(sheenMod),
        contentAlignment = Alignment.Center,
    ) {
        val showFallback = remember(url) { mutableStateOf(true) }
        // Görsel yüklendiğinde yalnızca draw fazı gizler (0 recomposition / bitmap upload stall önlenir)
        VectorSingleEarbud(
            isLeft = isLeft,
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (showFallback.value) drawContent()
                },
        )
        if (url != null) {
            val context = LocalContext.current
            val request = remember(url, sizePx) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(sizePx, sizePx)
                    .precision(Precision.INEXACT)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { showFallback.value = false },
                onError = { showFallback.value = true },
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
    sheenEnabled: Boolean = false,
    sheenAngleProvider: (() -> Float)? = null,
) {
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val sheenMod = if (sheenEnabled && sheenAngleProvider != null) {
        Modifier.specularSheen(enabled = true, angleDegProvider = sheenAngleProvider)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(sheenMod),
        contentAlignment = Alignment.Center,
    ) {
        val showFallback = remember(url) { mutableStateOf(true) }
        VectorCaseSilhouette(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (showFallback.value) drawContent()
                },
        )
        if (url != null) {
            val context = LocalContext.current
            val request = remember(url, sizePx) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(sizePx, sizePx)
                    .precision(Precision.INEXACT)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { showFallback.value = false },
                onError = { showFallback.value = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Dönüş ve eğim açısına bağlı olarak kulaklık gövdesi üzerinde gezinen speküler ışık yansıması.
 * `CompositingStrategy.Offscreen` + `BlendMode.SrcAtop` sayesinde yalnızca kulaklık siluetinin
 * opak pikselleri üzerinde parlar (hem Coil PNG hem vektör yedeklerle kusursuz çalışır).
 * Fırça `drawWithCache` içinde tek kez tahsis edilir (0 allocation/frame).
 */
private fun Modifier.specularSheen(
    enabled: Boolean,
    angleDegProvider: () -> Float,
): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithCache {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val bandW = w * 0.68f
            // Diyagonal seramik/metalik ışık şeridi (tek kez oluşturulur)
            val sheenBrush = Brush.linearGradient(
                0f to Color.Transparent,
                0.28f to Color.White.copy(alpha = 0.05f),
                0.50f to Color.White.copy(alpha = 0.36f),
                0.72f to Color.White.copy(alpha = 0.05f),
                1f to Color.Transparent,
                start = Offset(0f, 0f),
                end = Offset(bandW, h * 0.35f),
            )
            val rectSize = Size(bandW, h * 1.4f)
            val rectTopLeft = Offset(0f, -h * 0.2f)

            onDrawWithContent {
                drawContent()
                val angle = angleDegProvider()
                // ±32° aralığını [-1..+1] normalleştirip ışık şeridini gövde üzerinde gezdir
                val norm = (angle / 28f).coerceIn(-1.25f, 1.25f)
                val sheenX = (w * 0.5f - bandW * 0.5f) + norm * w * 0.52f
                // Açı değiştikçe yansıma parlaklığı hafifçe canlanır (düz dururken yumuşak mat parıltı)
                val sheenAlpha = (0.34f + (abs(norm) * 0.52f).coerceAtMost(0.56f))

                withTransform({
                    translate(left = sheenX, top = 0f)
                }) {
                    drawRect(
                        brush = sheenBrush,
                        topLeft = rectTopLeft,
                        size = rectSize,
                        alpha = sheenAlpha,
                        blendMode = BlendMode.SrcAtop,
                    )
                }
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
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val mirror = if (isLeft) 1f else -1f
            val cx = w * 0.5f

            val headCenterX = cx - mirror * w * 0.04f
            val headCenterY = h * 0.31f
            val headRadiusX = w * 0.23f
            val headRadiusY = h * 0.19f

            val stemWidth = w * 0.135f
            val stemX = cx - stemWidth / 2f + mirror * w * 0.05f
            val stemTop = h * 0.36f
            val stemHeight = h * 0.49f

            val stemCorner = CornerRadius(stemWidth / 2f, stemWidth / 2f)
            val bodyStroke = Stroke(width = 1.4.dp.toPx())
            val tipStroke = Stroke(width = 1.3.dp.toPx())
            val accentStrokeW = 2.dp.toPx()

            val tipCenterX = headCenterX - mirror * headRadiusX * 0.85f
            val tipCenterY = headCenterY + h * 0.02f
            val accentLineX = stemX + stemWidth * 0.5f

            onDrawBehind {
                drawRoundRect(
                    color = bodyColor,
                    topLeft = Offset(stemX, stemTop),
                    size = Size(stemWidth, stemHeight),
                    cornerRadius = stemCorner,
                )
                drawRoundRect(
                    color = outlineColor.copy(alpha = 0.7f),
                    topLeft = Offset(stemX, stemTop),
                    size = Size(stemWidth, stemHeight),
                    cornerRadius = stemCorner,
                    style = bodyStroke,
                )
                drawOval(
                    color = bodyColor,
                    topLeft = Offset(headCenterX - headRadiusX, headCenterY - headRadiusY),
                    size = Size(headRadiusX * 2f, headRadiusY * 2f),
                )
                drawOval(
                    color = outlineColor.copy(alpha = 0.75f),
                    topLeft = Offset(headCenterX - headRadiusX, headCenterY - headRadiusY),
                    size = Size(headRadiusX * 2f, headRadiusY * 2f),
                    style = bodyStroke,
                )
                drawOval(
                    color = accentColor.copy(alpha = 0.25f),
                    topLeft = Offset(tipCenterX - w * 0.08f, tipCenterY - h * 0.10f),
                    size = Size(w * 0.16f, h * 0.20f),
                )
                drawOval(
                    color = accentColor.copy(alpha = 0.8f),
                    topLeft = Offset(tipCenterX - w * 0.08f, tipCenterY - h * 0.10f),
                    size = Size(w * 0.16f, h * 0.20f),
                    style = tipStroke,
                )
                drawLine(
                    color = accentColor,
                    start = Offset(accentLineX, stemTop + stemHeight * 0.22f),
                    end = Offset(accentLineX, stemTop + stemHeight * 0.48f),
                    strokeWidth = accentStrokeW,
                    cap = StrokeCap.Round,
                )
            }
        },
    )
}

@Composable
private fun VectorCaseSilhouette(
    modifier: Modifier = Modifier,
    bodyColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    outlineColor: Color = MaterialTheme.colorScheme.outline,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val left = w * 0.14f
            val top = h * 0.20f
            val rectW = w * 0.72f
            val rectH = h * 0.60f
            val radius = CornerRadius(w * 0.18f, w * 0.18f)
            val outlineStroke = Stroke(width = 1.4.dp.toPx())
            val lidY = top + rectH * 0.36f
            val lidInset = 2.dp.toPx()
            val lidStrokeW = 1.2.dp.toPx()
            val ledR = 2.5.dp.toPx()
            val ledCenter = Offset(w * 0.5f, lidY + rectH * 0.16f)

            onDrawBehind {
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
                    style = outlineStroke,
                )
                drawLine(
                    color = outlineColor.copy(alpha = 0.65f),
                    start = Offset(left + lidInset, lidY),
                    end = Offset(left + rectW - lidInset, lidY),
                    strokeWidth = lidStrokeW,
                )
                drawCircle(
                    color = accentColor,
                    radius = ledR,
                    center = ledCenter,
                )
            }
        },
    )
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
