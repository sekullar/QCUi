package com.seku.qcy.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.AncItem
import com.seku.qcy.core.DeviceState
import com.seku.qcy.core.EqItem
import com.seku.qcy.core.EqPreset
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.core.FindItem
import com.seku.qcy.core.GesturesItem
import com.seku.qcy.core.PanelAction
import com.seku.qcy.core.ToggleItem
import com.seku.qcy.ui.components.AncAtmosphereBackground
import com.seku.qcy.ui.components.AncControlCard
import com.seku.qcy.ui.components.AncVisualState
import com.seku.qcy.ui.components.AnimatedColorBox
import com.seku.qcy.ui.components.AnimatedColorText
import com.seku.qcy.ui.components.BatteryStrip
import com.seku.qcy.ui.components.EarbudSide
import com.seku.qcy.ui.components.EarbudsHeroVisual
import com.seku.qcy.ui.components.EqCurveCanvas
import com.seku.qcy.ui.components.FindBudsControls
import com.seku.qcy.ui.components.HeroSharedKeys
import com.seku.qcy.ui.components.QcyCard
import com.seku.qcy.ui.components.QcyConfirmDialog
import com.seku.qcy.ui.components.QcySectionHeader
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.GyroTiltState
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.press3dTilt
import com.seku.qcy.ui.theme.rememberGyroTiltState
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.shouldRunAmbientAnimations
import com.seku.qcy.ui.theme.springPressScale
import com.seku.qcy.ui.theme.staggeredCardEntry
import kotlinx.coroutines.delay
import kotlin.math.PI

private const val HOME_TWO_PI = (2.0 * PI).toFloat()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HomeTab(
    device: DeviceState,
    busy: Boolean,
    onRefresh: () -> Unit,
    onAction: (PanelAction) -> Unit,
    onOpenEq: () -> Unit,
    onOpenGestures: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    playHeroFlyIn: Boolean = true,
    cameFromConnecting: Boolean = false,
    onHeroFlyInStarted: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val haptics = rememberQcyHaptics()

    // Bu HomeTab örneği boyunca uçuş niyetini sabitle; sekme dönüşlerinde tekrar tetiklenmesin
    val shouldAnimateHero = remember(device.id) { playHeroFlyIn }
    val fromConnecting = remember(device.id) { cameFromConnecting }
    LaunchedEffect(device.id) {
        if (shouldAnimateHero) {
            onHeroFlyInStarted()
        }
    }

    val listState = rememberLazyListState()
    // Hero kartı ekran dışına kaydırıldığında sonsuz animasyonlar ve jiroskop sensörü duraklatılır
    val heroVisible by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 }
    }
    val gyroTilt = rememberGyroTiltState(active = heroVisible)

    // HomeTab geneli için TEK paylaşılan InfiniteTransition (Hero süzülme + ANC atmosferi + Pil sıvı dalgası)
    val heroAmbientActive = shouldRunAmbientAnimations(extraCondition = heroVisible)
    val sharedAmbientPhase: State<Float> = if (heroAmbientActive) {
        val infinite = rememberInfiniteTransition(label = "homeSharedAmbient")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = HOME_TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "homeSharedPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val ancItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<AncItem>() }
    }
    val eqItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<EqItem>() }
    }
    val gesturesItem by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<GesturesItem>().firstOrNull() }
    }
    val findItem by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<FindItem>().firstOrNull() }
    }
    val quickToggles by remember(device.panel) {
        derivedStateOf {
            device.panel
                .filterIsInstance<ToggleItem>()
                .filter { it.warning == null }
        }
    }

    val ancVisualState = remember(ancItems) {
        val primaryAnc = ancItems.firstOrNull()
        val idx = primaryAnc?.currentMode?.takeIf { it in primaryAnc.modes.indices }
        if (primaryAnc != null && idx != null) {
            AncVisualState(
                kind = primaryAnc.modes[idx].kind,
                modeIndex = idx,
                modeCount = primaryAnc.modes.size,
            )
        } else {
            null
        }
    }

    var pendingEqPreset by remember { mutableStateOf<Pair<String, EqPreset>?>(null) }
    var showFindSheet by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = busy,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Kulaklık sahnesi + ANC atmosferi + sıvı pil kartı
                item(key = "hero_stage", contentType = "hero_stage") {
                    HeroBatteryCard(
                        device = device,
                        ancVisualState = ancVisualState,
                        ringingLeft = findItem?.ringingLeft == true,
                        ringingRight = findItem?.ringingRight == true,
                        playFlyIn = shouldAnimateHero,
                        cameFromConnecting = fromConnecting,
                        gyroTilt = gyroTilt,
                        sharedPhaseState = sharedAmbientPhase,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        modifier = Modifier.staggeredCardEntry(
                            index = 0,
                            enabled = !shouldAnimateHero,
                        ),
                    )
                }

                // 2. Gürültü kontrolü (ANC)
                items(
                    items = ancItems,
                    key = { "anc_${it.id}" },
                    contentType = { "anc_card" },
                ) { anc ->
                    AncControlCard(
                        item = anc,
                        onSelect = { mode, scene ->
                            onAction(PanelAction.SetAnc(anc.id, mode, scene))
                        },
                        modifier = Modifier.staggeredCardEntry(index = 1),
                    )
                }

                // 3. Hızlı EQ şeridi
                items(
                    items = eqItems,
                    key = { "eq_quick_${it.id}" },
                    contentType = { "quick_eq_card" },
                ) { eq ->
                    QuickEqCard(
                        item = eq,
                        onSelectPreset = { preset ->
                            haptics.click()
                            if (!preset.warning.isNullOrBlank()) {
                                pendingEqPreset = eq.id to preset
                            } else {
                                onAction(PanelAction.SelectEqPreset(eq.id, preset.id))
                            }
                        },
                        onOpenFullEq = {
                            haptics.tick()
                            onOpenEq()
                        },
                        modifier = Modifier.staggeredCardEntry(index = 2),
                    )
                }

                // 4. Hızlı anahtarlar
                if (quickToggles.isNotEmpty()) {
                    item(key = "quick_toggles", contentType = "quick_toggles") {
                        QuickTogglesCard(
                            toggles = quickToggles,
                            onToggle = { item, next ->
                                haptics.click()
                                onAction(PanelAction.SetToggle(item.id, next))
                            },
                            modifier = Modifier.staggeredCardEntry(index = 3),
                        )
                    }
                }

                // 5. Kısayollar
                item(key = "shortcuts_header", contentType = "section_header") {
                    QcySectionHeader(
                        title = "Diğer özellikler",
                        modifier = Modifier.staggeredCardEntry(index = 4),
                    )
                }

                item(key = "shortcuts_grid", contentType = "shortcuts_grid") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.staggeredCardEntry(index = 4),
                    ) {
                        if (gesturesItem != null) {
                            val activeSummary = remember(gesturesItem) {
                                gesturesItem!!.gestures.firstOrNull { g ->
                                    g.left?.selected != null && g.left.selected != "0"
                                }?.let { g ->
                                    val opt = g.left?.options?.find { it.value == g.left.selected }?.label
                                    if (opt != null) "${g.label}: $opt" else "${gesturesItem!!.gestures.size} hareket"
                                } ?: "${gesturesItem!!.gestures.size} hareket yapılandırılabilir"
                            }
                            ShortcutRowCard(
                                icon = QcyIcons.TouchGesture,
                                title = gesturesItem!!.title,
                                subtitle = activeSummary,
                                onClick = {
                                    haptics.tick()
                                    onOpenGestures()
                                },
                            )
                        }

                        if (findItem != null) {
                            val ringing = findItem!!.ringingLeft || findItem!!.ringingRight
                            ShortcutRowCard(
                                icon = QcyIcons.FindSound,
                                title = findItem!!.title,
                                subtitle = if (ringing) "Ses çalıyor · Durdurmak için dokunun" else "Sol veya sağ kulaklığı sesle bulun",
                                highlighted = ringing,
                                onClick = {
                                    haptics.tick()
                                    showFindSheet = true
                                },
                            )
                        }

                        ShortcutRowCard(
                            icon = QcyIcons.Settings,
                            title = "Tüm cihaz ayarları",
                            subtitle = "Ses dengesi, LDAC, çift cihaz, takma algılama ve sıfırlama",
                            onClick = {
                                haptics.tick()
                                onOpenSettings()
                            },
                        )
                    }
                }
            }
        }
    }

    // Uyarılı EQ hazır ayarı onayı
    val eqConfirm = pendingEqPreset
    if (eqConfirm != null) {
        val (eqId, preset) = eqConfirm
        QcyConfirmDialog(
            title = preset.label,
            message = preset.warning.orEmpty(),
            confirmLabel = "Uygula",
            onConfirm = {
                pendingEqPreset = null
                onAction(PanelAction.SelectEqPreset(eqId, preset.id))
            },
            onDismiss = { pendingEqPreset = null },
        )
    }

    // Kulaklığımı bul hızlı alt sayfası
    if (showFindSheet && findItem != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFindSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = findItem!!.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FindBudsControls(
                    item = findItem!!,
                    model = device.model,
                    onRing = { left, right ->
                        onAction(PanelAction.Ring(findItem!!.id, left, right))
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun HeroBatteryCard(
    device: DeviceState,
    ancVisualState: AncVisualState?,
    ringingLeft: Boolean,
    ringingRight: Boolean,
    playFlyIn: Boolean,
    cameFromConnecting: Boolean,
    gyroTilt: GyroTiltState,
    sharedPhaseState: State<Float>,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    modifier: Modifier = Modifier,
) {
    val ext = QcyTheme.extendedColors
    val animationsEnabled = LocalAnimationsEnabled.current
    val modelSubtitle = device.model?.title?.takeIf { !it.equals(device.name, ignoreCase = true) }
    var pressedSide by remember { mutableStateOf<EarbudSide?>(null) }

    // Bağlantı başarı anında "Bağlı" rozetinde mikro yerine oturma darbesi
    val badgeSnapScale = remember(device.id) { Animatable(1f) }
    LaunchedEffect(device.id, playFlyIn, animationsEnabled) {
        if (playFlyIn && animationsEnabled) {
            delay(235L)
            badgeSnapScale.animateTo(1.10f, tween(durationMillis = 100))
            badgeSnapScale.animateTo(1f, QcyMotion.floatBouncy)
        } else {
            badgeSnapScale.snapTo(1f)
        }
    }

    val boundsTransform = remember(animationsEnabled) {
        { _: Rect, _: Rect ->
            if (animationsEnabled) QcyMotion.boundsSpring else snap()
        }
    }

    QcyCard(
        modifier = modifier,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val titleSharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                    with(sharedTransitionScope) {
                        Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(key = HeroSharedKeys.DEVICE_TITLE),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = boundsTransform,
                            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.CenterStart,
                            ),
                        )
                    }
                } else {
                    Modifier
                }

                Text(
                    text = device.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = titleSharedModifier,
                )
                if (modelSubtitle != null) {
                    Text(
                        text = modelSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            // Bağlı durum rozeti (yerine oturma darbesi graphicsLayer içinde)
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        val s = badgeSnapScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(ext.statusConnectedContainer)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ext.statusConnected),
                )
                Text(
                    text = "Bağlı",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.statusConnected,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Canlı ANC atmosfer zemini arkada (API 33+ AGSL RuntimeShader / API 29-32 gradyan yedek),
        // kulaklıklar iki yandan kesilmeden 3B uçarak ve jiroskop paralaksıyla yerleşir.
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            AncAtmosphereBackground(
                ancKind = ancVisualState?.kind,
                phaseState = sharedPhaseState,
                gyroTilt = gyroTilt,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            EarbudsHeroVisual(
                model = device.model,
                budSize = 86.dp,
                showCase = device.battery?.case != null,
                flyInKey = device.id,
                playFlyIn = playFlyIn,
                cameFromConnecting = cameFromConnecting,
                ancState = ancVisualState,
                pressedSide = pressedSide,
                ringingLeft = ringingLeft,
                ringingRight = ringingRight,
                gyroTilt = gyroTilt,
                externalFloatPhase = sharedPhaseState,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        if (device.battery != null) {
            Spacer(Modifier.height(14.dp))
            BatteryStrip(
                battery = device.battery,
                animateInitialSweep = playFlyIn,
                externalWavePhase = sharedPhaseState,
                onSidePressed = { side -> pressedSide = side },
            )
        }
    }
}

@Composable
private fun QuickEqCard(
    item: EqItem,
    onSelectPreset: (EqPreset) -> Unit,
    onOpenFullEq: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLabel = remember(item.currentPreset, item.presets) {
        when (item.currentPreset) {
            EqItem.CUSTOM_PRESET -> "Özel ayar"
            null -> null
            else -> item.presets.find { it.id == item.currentPreset }?.label
        }
    }

    QcyCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (activeLabel != null) {
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            TextButton(
                onClick = onOpenFullEq,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = "10 bant EQ",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        if (item.gains.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            EqCurveCanvas(
                gains = item.gains,
                minDb = item.minDb,
                maxDb = item.maxDb,
                height = 54.dp,
                interactive = false,
                showNodes = false,
                showGrid = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable(
                        role = Role.Button,
                        onClick = onOpenFullEq,
                    )
                    .semantics {
                        contentDescription = "Ekolayzır ekranını aç"
                    },
            )
        }

        if (item.presets.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = item.presets,
                    key = { it.id },
                    contentType = { "eq_preset_chip" },
                ) { preset ->
                    val isSelected = item.currentPreset == preset.id
                    QuickEqPresetChip(
                        label = preset.label,
                        selected = isSelected,
                        onClick = { onSelectPreset(preset) },
                    )
                }
                if (item.currentPreset == EqItem.CUSTOM_PRESET) {
                    item(key = "custom_pill", contentType = "eq_preset_chip") {
                        QuickEqPresetChip(
                            label = "Özel",
                            selected = true,
                            onClick = onOpenFullEq,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickEqPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val colorSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.snappySpring<Color>())
    val bgColorState = animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = colorSpec,
        label = "eqChipBg_$label",
    )
    val borderColorState = animateColorAsState(
        targetValue = if (selected) {
            Color.Transparent
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = colorSpec,
        label = "eqChipBorder_$label",
    )
    val textColorState = animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "eqChipText_$label",
    )

    AnimatedColorBox(
        backgroundColor = bgColorState,
        borderColor = borderColorState,
        borderWidth = 1.dp,
        cornerRadius = 14.dp,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .springPressScale(interaction, pressedScale = 0.96f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { this.selected = selected },
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedColorText(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                colorState = textColorState,
            )
        }
    }
}

@Composable
private fun QuickTogglesCard(
    toggles: List<ToggleItem>,
    onToggle: (ToggleItem, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val colorSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.snappySpring<Color>())

    QcyCard(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(
            text = "Hızlı modlar",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            toggles.take(2).forEachIndexed { idx, toggle ->
                val isOn = toggle.on == true
                val interaction = remember { MutableInteractionSource() }
                val bgColorState = animateColorAsState(
                    targetValue = if (isOn) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    animationSpec = colorSpec,
                    label = "quickToggleBg_${toggle.id}",
                )
                val borderColorState = animateColorAsState(
                    targetValue = if (isOn) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = colorSpec,
                    label = "quickToggleBorder_${toggle.id}",
                )
                val titleColorState = animateColorAsState(
                    targetValue = if (isOn) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    animationSpec = colorSpec,
                    label = "quickToggleTitle_${toggle.id}",
                )
                val statusColorState = animateColorAsState(
                    targetValue = if (isOn) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = colorSpec,
                    label = "quickToggleStatus_${toggle.id}",
                )

                AnimatedColorBox(
                    backgroundColor = bgColorState,
                    borderColor = borderColorState,
                    borderWidth = if (isOn) 1.5.dp else 1.dp,
                    cornerRadius = 16.dp,
                    shape = RoundedCornerShape(16.dp),
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 66.dp)
                        .press3dTilt(
                            interactionSource = interaction,
                            pressedScale = 0.97f,
                            tiltX = 3f,
                            tiltY = if (idx == 0) -3.5f else 3.5f,
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Switch,
                            onClick = { onToggle(toggle, !isOn) },
                        )
                        .semantics {
                            contentDescription = "${toggle.title}, ${if (isOn) "açık" else "kapalı"}"
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        AnimatedColorText(
                            text = toggle.title,
                            style = MaterialTheme.typography.titleSmall,
                            colorState = titleColorState,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AnimatedColorText(
                            text = when (toggle.on) {
                                true -> "Açık"
                                false -> "Kapalı"
                                null -> "Bilinmiyor"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            colorState = statusColorState,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .springPressScale(interaction, pressedScale = 0.98f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = MaterialTheme.shapes.large,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            if (highlighted) 1.5.dp else 1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary else QcyTheme.extendedColors.cardBorder,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (highlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = QcyIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun HomeTabPreview() {
    QcyTheme {
        HomeTab(
            device = FakeEarbudsController.demoDevice(),
            busy = false,
            onRefresh = {},
            onAction = {},
            onOpenEq = {},
            onOpenGestures = {},
            onOpenSettings = {},
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun HomeTabDarkPreview() {
    QcyTheme(darkTheme = true) {
        HomeTab(
            device = FakeEarbudsController.demoDevice(),
            busy = false,
            onRefresh = {},
            onAction = {},
            onOpenEq = {},
            onOpenGestures = {},
            onOpenSettings = {},
        )
    }
}
