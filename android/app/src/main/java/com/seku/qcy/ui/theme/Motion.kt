package com.seku.qcy.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Sistemin animasyon ölçeğinin sıfır olup olmadığını okur (`ANIMATOR_DURATION_SCALE == 0`).
 * Erişilebilirlik ayarlarından animasyonlar kapatıldığında `false` döner.
 */
fun isSystemAnimationEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) > 0f
}.getOrDefault(true)

/**
 * Uygulama genelinde sistem animasyon erişilebilirlik tercihini taşır.
 * `false` olduğunda uçuş/yörünge/süzülme animasyonları atlanır ve son durum doğrudan gösterilir.
 */
val LocalAnimationsEnabled = compositionLocalOf { true }

/**
 * Sistem animasyon ayarını yaşam döngüsüne (ON_RESUME) bağlı olarak canlı izler.
 */
@Composable
fun rememberSystemAnimationsEnabled(): Boolean {
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember(context) { mutableStateOf(isSystemAnimationEnabled(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = isSystemAnimationEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return enabled
}

/**
 * Uygulama genelindeki yaylanan (spring) hareket dili ve 3B perspektif sabitleri.
 * Düz ease yerine fiziksel yay tepkisi kullanır.
 */
object QcyMotion {
    /** 3B dönüşlerde doğal derinlik sağlayan kamera mesafe katsayısı (cameraDistance = factor * density). */
    const val CameraDistanceFactor: Float = 14f

    /** Hızlı ve net seçici/sekme hareketleri (ANC başparmağı, çip seçimi). */
    fun <T> snappySpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.74f,
        stiffness = 520f,
        visibilityThreshold = visibilityThreshold,
    )

    /** Canlı ve dokunsal geçişler (EQ eğrisi, pil barı, genişleyen paneller). */
    fun <T> bouncySpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.64f,
        stiffness = 380f,
        visibilityThreshold = visibilityThreshold,
    )

    /** Ekran ve katman geçişleri (AnimatedContent, bağlantı durumu). */
    fun <T> gentleSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.84f,
        stiffness = 300f,
        visibilityThreshold = visibilityThreshold,
    )

    /** Bağlı ana ekrana iki yandan 3B kulaklık uçuşu yerleşim yayı. */
    fun <T> flyInSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.68f,
        stiffness = 210f,
        visibilityThreshold = visibilityThreshold,
    )

    /** Şarj kutusunun alttan yükselme yayı. */
    fun <T> caseRiseSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 240f,
        visibilityThreshold = visibilityThreshold,
    )

    /** Kart basma ve taraf eğilme (3B tilt) tepki yayı. */
    fun <T> tilt3dSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.62f,
        stiffness = 420f,
        visibilityThreshold = visibilityThreshold,
    )

    /** ANC mod değişimi 3B paralaks geçiş yayı. */
    fun <T> parallaxSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 280f,
        visibilityThreshold = visibilityThreshold,
    )

    /** Paylaşılan öğe (SharedTransition) sınır geçiş yayı. */
    val boundsSpring: SpringSpec<Rect> = spring(
        dampingRatio = 0.78f,
        stiffness = 260f,
    )

    /** Basma/bırakma dokunsal yaylanması. */
    val pressSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.65f,
        stiffness = 650f,
    )

    val dpSnappy: SpringSpec<Dp> = snappySpring()
    val floatBouncy: SpringSpec<Float> = bouncySpring()
    val floatSnappy: SpringSpec<Float> = snappySpring()
    val floatGentle: SpringSpec<Float> = gentleSpring()
    val floatFlyIn: SpringSpec<Float> = flyInSpring()
    val floatCaseRise: SpringSpec<Float> = caseRiseSpring()
    val floatTilt3d: SpringSpec<Float> = tilt3dSpring()
    val floatParallax: SpringSpec<Float> = parallaxSpring()
    val intSizeBouncy: SpringSpec<IntSize> = bouncySpring()
    val intOffsetGentle: SpringSpec<IntOffset> = gentleSpring()

    /** Erişilebilirlik ayarı kapalıysa anlık `snap()`, açıksa verilen yayı döner. */
    fun <T> respectAccessibility(
        animationsEnabled: Boolean,
        spec: FiniteAnimationSpec<T>,
    ): FiniteAnimationSpec<T> = if (animationsEnabled) spec else snap()
}

/**
 * Etkileşimli kart ve butonlara hafif yaylanan basma geri bildirimi ekler.
 * Değer yalnızca graphicsLayer içinde okunduğu için yeniden oluşturma (recomposition) tetiklemez.
 */
@Composable
fun Modifier.springPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val animationsEnabled = LocalAnimationsEnabled.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) pressedScale else 1f,
        animationSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.pressSpring),
        label = "springPressScale",
    )
    return this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Kart basıldığında ince bir 3B perspektif eğilmesi ve ölçek tepkisi verir.
 * Tüm dönüşümler GPU graphicsLayer katmanında yapılır (60 fps, sıfır relayout).
 */
@Composable
fun Modifier.press3dTilt(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
    tiltX: Float = 3f,
    tiltY: Float = 0f,
): Modifier {
    val animationsEnabled = LocalAnimationsEnabled.current
    val pressed by interactionSource.collectIsPressedAsState()
    val progressState = animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) 1f else 0f,
        animationSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.pressSpring),
        label = "press3dTilt",
    )
    return this.graphicsLayer {
        val p = progressState.value
        if (p != 0f) {
            cameraDistance = QcyMotion.CameraDistanceFactor * density
            val s = 1f - (1f - pressedScale) * p
            scaleX = s
            scaleY = s
            rotationX = tiltX * p
            rotationY = tiltY * p
        }
    }
}
