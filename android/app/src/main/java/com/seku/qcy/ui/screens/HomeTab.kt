package com.seku.qcy.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.seku.qcy.ui.components.AncControlCard
import com.seku.qcy.ui.components.AncVisualState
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
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.press3dTilt
import com.seku.qcy.ui.theme.springPressScale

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
    // Bu HomeTab örneği boyunca uçuş niyetini sabitle; sekme dönüşlerinde tekrar tetiklenmesin
    val shouldAnimateHero = remember(device.id) { playHeroFlyIn }
    val fromConnecting = remember(device.id) { cameFromConnecting }
    LaunchedEffect(device.id) {
        if (shouldAnimateHero) {
            onHeroFlyInStarted()
        }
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
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Kulaklık sahnesi + pil kartı
                item(key = "hero_stage") {
                    HeroBatteryCard(
                        device = device,
                        ancVisualState = ancVisualState,
                        ringingLeft = findItem?.ringingLeft == true,
                        ringingRight = findItem?.ringingRight == true,
                        playFlyIn = shouldAnimateHero,
                        cameFromConnecting = fromConnecting,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }

                // 2. Gürültü kontrolü (ANC)
                items(
                    items = ancItems,
                    key = { "anc_${it.id}" },
                ) { anc ->
                    AncControlCard(
                        item = anc,
                        onSelect = { mode, scene ->
                            onAction(PanelAction.SetAnc(anc.id, mode, scene))
                        },
                    )
                }

                // 3. Hızlı EQ şeridi
                items(
                    items = eqItems,
                    key = { "eq_quick_${it.id}" },
                ) { eq ->
                    QuickEqCard(
                        item = eq,
                        onSelectPreset = { preset ->
                            if (!preset.warning.isNullOrBlank()) {
                                pendingEqPreset = eq.id to preset
                            } else {
                                onAction(PanelAction.SelectEqPreset(eq.id, preset.id))
                            }
                        },
                        onOpenFullEq = onOpenEq,
                    )
                }

                // 4. Hızlı anahtarlar (uyarısız günlük modlar: ör. Oyun modu, Uyku modu)
                if (quickToggles.isNotEmpty()) {
                    item(key = "quick_toggles") {
                        QuickTogglesCard(
                            toggles = quickToggles,
                            onToggle = { item, next ->
                                onAction(PanelAction.SetToggle(item.id, next))
                            },
                        )
                    }
                }

                // 5. Kısayollar (Dokunmatik, Kulaklığımı bul, Tüm ayarlar)
                item(key = "shortcuts_header") {
                    QcySectionHeader(title = "Diğer özellikler")
                }

                item(key = "shortcuts_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                onClick = onOpenGestures,
                            )
                        }

                        if (findItem != null) {
                            val ringing = findItem!!.ringingLeft || findItem!!.ringingRight
                            ShortcutRowCard(
                                icon = QcyIcons.FindSound,
                                title = findItem!!.title,
                                subtitle = if (ringing) "Ses çalıyor · Durdurmak için dokunun" else "Sol veya sağ kulaklığı sesle bulun",
                                highlighted = ringing,
                                onClick = { showFindSheet = true },
                            )
                        }

                        ShortcutRowCard(
                            icon = QcyIcons.Settings,
                            title = "Tüm cihaz ayarları",
                            subtitle = "Ses dengesi, LDAC, çift cihaz, takma algılama ve sıfırlama",
                            onClick = onOpenSettings,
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
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val ext = QcyTheme.extendedColors
    val animationsEnabled = LocalAnimationsEnabled.current
    val modelSubtitle = device.model?.title?.takeIf { !it.equals(device.name, ignoreCase = true) }
    var pressedSide by remember { mutableStateOf<EarbudSide?>(null) }

    val boundsTransform = remember(animationsEnabled) {
        { _: Rect, _: Rect ->
            if (animationsEnabled) QcyMotion.boundsSpring else snap()
        }
    }

    QcyCard(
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

            // Bağlı durum rozeti
            Row(
                modifier = Modifier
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

        // Mat akustik sahne zemini arkada, kulaklıklar iki yandan kesilmeden 3B uçarak yerleşir
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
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
) {
    val activeLabel = remember(item.currentPreset, item.presets) {
        when (item.currentPreset) {
            EqItem.CUSTOM_PRESET -> "Özel ayar"
            null -> null
            else -> item.presets.find { it.id == item.currentPreset }?.label
        }
    }

    QcyCard {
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
                ) { preset ->
                    val isSelected = item.currentPreset == preset.id
                    QuickEqPresetChip(
                        label = preset.label,
                        selected = isSelected,
                        onClick = { onSelectPreset(preset) },
                    )
                }
                if (item.currentPreset == EqItem.CUSTOM_PRESET) {
                    item(key = "custom_pill") {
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
    val interaction = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = QcyMotion.snappySpring(),
        label = "eqChipBg_$label",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = QcyMotion.snappySpring(),
        label = "eqChipText_$label",
    )

    Surface(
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
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
            )
        }
    }
}

@Composable
private fun QuickTogglesCard(
    toggles: List<ToggleItem>,
    onToggle: (ToggleItem, Boolean) -> Unit,
) {
    QcyCard(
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
                val bgColor by animateColorAsState(
                    targetValue = if (isOn) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    animationSpec = QcyMotion.snappySpring(),
                    label = "quickToggleBg_${toggle.id}",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isOn) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = QcyMotion.snappySpring(),
                    label = "quickToggleBorder_${toggle.id}",
                )

                Surface(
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
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    border = BorderStroke(if (isOn) 1.5.dp else 1.dp, borderColor),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = toggle.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isOn) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when (toggle.on) {
                                true -> "Açık"
                                false -> "Kapalı"
                                null -> "Bilinmiyor"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isOn) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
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
