package com.seku.qcy.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.AncItem
import com.seku.qcy.core.AncKind
import com.seku.qcy.core.AncMode
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.press3dTilt
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.springPressScale
import kotlin.math.abs

/**
 * Gürültü kontrolü kartı:
 * - Yaylanan kayan mod başparmağı yalnızca `graphicsLayer` içinde hareket eder (0 relayout/frame).
 * - Tüm animasyonlu renkler `drawBehind` / `ColorProducer` fazında okunur (0 recomposition/frame).
 * - Mod ve sahne seçimlerinde kısa dokunsal geri bildirim (haptic) verir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AncControlCard(
    item: AncItem,
    onSelect: (modeIndex: Int, sceneIndex: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (item.modes.isEmpty()) return

    val animationsEnabled = LocalAnimationsEnabled.current
    val haptics = rememberQcyHaptics()
    val activeModeIndex = item.currentMode?.takeIf { it in item.modes.indices }
    val activeMode: AncMode? = activeModeIndex?.let { item.modes[it] }
    val activeSceneIndex = item.currentScene?.takeIf { idx ->
        activeMode != null && idx in activeMode.scenes.indices
    }

    val colorSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.snappySpring<Color>())

    QcyCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (activeMode != null) {
                Text(
                    text = activeMode.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Yaylanan kayan segmentli ANC mod seçici (graphicsLayer translationX -> 0 relayout)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(QcyTheme.extendedColors.trackBackground)
                .padding(4.dp),
        ) {
            val count = item.modes.size
            val slotWidth = maxWidth / count
            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }

            if (activeModeIndex != null) {
                val thumbIndexState = animateFloatAsState(
                    targetValue = activeModeIndex.toFloat(),
                    animationSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatSnappy),
                    label = "ancThumbIndex",
                )
                val thumbColorState = animateColorAsState(
                    targetValue = when (activeMode?.kind) {
                        AncKind.Transparency -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    },
                    animationSpec = colorSpec,
                    label = "ancThumbColor",
                )
                AnimatedColorBox(
                    backgroundColor = thumbColorState,
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = thumbIndexState.value * slotWidthPx
                        }
                        .width(slotWidth)
                        .fillMaxHeight(),
                ) {}
            }

            Row(modifier = Modifier.fillMaxSize()) {
                val centerIndex = (count - 1) / 2f
                item.modes.forEachIndexed { index, mode ->
                    val isSelected = index == activeModeIndex
                    val selectedContentColor = when (mode.kind) {
                        AncKind.Transparency -> MaterialTheme.colorScheme.onSecondary
                        else -> MaterialTheme.colorScheme.onPrimary
                    }
                    val contentColorState = animateColorAsState(
                        targetValue = if (isSelected) {
                            selectedContentColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = colorSpec,
                        label = "ancLabelColor_$index",
                    )

                    // Seçili moda geçildiğinde ikonda ince 3B dönüş impulsu
                    val iconSpin = remember(index) { Animatable(0f) }
                    LaunchedEffect(isSelected, animationsEnabled) {
                        if (isSelected && animationsEnabled) {
                            iconSpin.snapTo(-22f)
                            iconSpin.animateTo(0f, QcyMotion.floatTilt3d)
                        } else {
                            iconSpin.snapTo(0f)
                        }
                    }

                    val sideTiltY = if (count <= 1) 0f else ((index - centerIndex) / centerIndex.coerceAtLeast(1f)) * 4.5f
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .press3dTilt(
                                interactionSource = interaction,
                                pressedScale = 0.96f,
                                tiltX = 3f,
                                tiltY = sideTiltY,
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    haptics.click()
                                    val nextScene = when {
                                        mode.scenes.isEmpty() -> null
                                        index == activeModeIndex -> activeSceneIndex ?: 0
                                        else -> 0
                                    }
                                    onSelect(index, nextScene)
                                },
                            )
                            .semantics { selected = isSelected }
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AnimatedTintIcon(
                            imageVector = ancKindIcon(mode.kind),
                            contentDescription = null,
                            tintState = contentColorState,
                            size = 19.dp,
                            modifier = Modifier.graphicsLayer {
                                val rot = iconSpin.value
                                if (rot != 0f) {
                                    cameraDistance = QcyMotion.CameraDistanceFactor * density
                                    rotationY = rot
                                    val s = 1f + abs(rot) * 0.004f
                                    scaleX = s
                                    scaleY = s
                                }
                            },
                        )
                        Spacer(Modifier.height(2.dp))
                        AnimatedColorText(
                            text = compactAncLabel(mode.label, mode.kind, count),
                            style = MaterialTheme.typography.labelMedium,
                            colorState = contentColorState,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Seçili modun alt sahneleri (yaylanan açılış/kapanış)
        AnimatedVisibility(
            visible = activeMode != null && activeMode.scenes.isNotEmpty(),
            enter = fadeIn(QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatSnappy)) +
                expandVertically(QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.intSizeBouncy)),
            exit = fadeOut(QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatSnappy)) +
                shrinkVertically(QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.intSizeBouncy)),
        ) {
            val scenes = activeMode?.scenes.orEmpty()
            Column(modifier = Modifier.padding(top = 14.dp)) {
                Text(
                    text = "Ortam sahnesi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    scenes.forEachIndexed { sceneIndex, scene ->
                        val isSceneSelected = sceneIndex == activeSceneIndex
                        val interaction = remember { MutableInteractionSource() }
                        val bgColorState = animateColorAsState(
                            targetValue = if (isSceneSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            animationSpec = colorSpec,
                            label = "sceneBg_$sceneIndex",
                        )
                        val borderColorState = animateColorAsState(
                            targetValue = if (isSceneSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            animationSpec = colorSpec,
                            label = "sceneBorder_$sceneIndex",
                        )
                        val textColorState = animateColorAsState(
                            targetValue = if (isSceneSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            animationSpec = colorSpec,
                            label = "sceneText_$sceneIndex",
                        )

                        AnimatedColorBox(
                            backgroundColor = bgColorState,
                            borderColor = borderColorState,
                            borderWidth = if (isSceneSelected) 1.5.dp else 1.dp,
                            cornerRadius = 14.dp,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .springPressScale(interaction, pressedScale = 0.96f)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.RadioButton,
                                    onClick = {
                                        haptics.tick()
                                        if (activeModeIndex != null) {
                                            onSelect(activeModeIndex, sceneIndex)
                                        }
                                    },
                                )
                                .semantics { selected = isSceneSelected },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedColorText(
                                    text = scene.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    colorState = textColorState,
                                )
                            }
                        }
                    }
                }

                val currentSceneDesc = activeSceneIndex?.let { scenes.getOrNull(it)?.description }
                if (!currentSceneDesc.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = currentSceneDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun ancKindIcon(kind: AncKind): ImageVector = when (kind) {
    AncKind.NoiseCancelling -> QcyIcons.AncNoiseCancelling
    AncKind.Transparency -> QcyIcons.AncTransparency
    AncKind.Off -> QcyIcons.AncOff
    AncKind.Other -> QcyIcons.AncOther
}

/**
 * 3+ segmentli dar rayda "Gürültü engelleme" gibi uzun başlıklar kesilmesin diye
 * okunaklı kısa biçim sunar; tam ad kart üst köşesinde her zaman görünür.
 */
private fun compactAncLabel(label: String, kind: AncKind, count: Int): String {
    if (count >= 3 && kind == AncKind.NoiseCancelling && label.length > 12) {
        return "ANC"
    }
    return label
}
