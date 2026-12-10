package com.seku.qcy.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.core.FixedGesture
import com.seku.qcy.core.Gesture
import com.seku.qcy.core.GestureSlot
import com.seku.qcy.core.GesturesItem
import com.seku.qcy.core.PanelAction
import com.seku.qcy.ui.components.AnimatedColorText
import com.seku.qcy.ui.components.AnimatedTintIcon
import com.seku.qcy.ui.components.OptionPickerSheet
import com.seku.qcy.ui.components.QcyCard
import com.seku.qcy.ui.components.QcyRowDivider
import com.seku.qcy.ui.components.QcySectionHeader
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.springPressScale
import com.seku.qcy.ui.theme.staggeredCardEntry

private data class ActiveGestureEdit(
    val itemId: String,
    val gestureLabel: String,
    val sideLabel: String,
    val slot: GestureSlot,
)

@Composable
fun GesturesTab(
    gesturesItems: List<GesturesItem>,
    onAction: (PanelAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (gesturesItems.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Bu modelde yapılandırılabilir dokunmatik kontrol yok.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val animationsEnabled = LocalAnimationsEnabled.current
    val haptics = rememberQcyHaptics()

    // 0 = Sol kulaklık, 1 = Sağ kulaklık
    var selectedSide by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<ActiveGestureEdit?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sol / Sağ yaylanan geçiş çubuğu
            item(key = "side_switcher", contentType = "side_switcher") {
                SideSegmentedBar(
                    selectedSide = selectedSide,
                    onSelectSide = { nextSide ->
                        if (nextSide != selectedSide) haptics.click()
                        selectedSide = nextSide
                    },
                    modifier = Modifier.staggeredCardEntry(index = 0),
                )
            }

            items(
                items = gesturesItems,
                key = { it.id },
                contentType = { "gestures_group" },
            ) { item ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!item.info.isNullOrBlank()) {
                        Text(
                            text = item.info,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .staggeredCardEntry(index = 1),
                        )
                    }

                    // Düzenlenebilir dokunuş hareketleri
                    if (item.gestures.isNotEmpty()) {
                        AnimatedContent(
                            targetState = selectedSide,
                            transitionSpec = {
                                if (!animationsEnabled) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val dir = if (targetState > initialState) 1 else -1
                                    ((fadeIn(QcyMotion.floatSnappy) + slideInHorizontally(QcyMotion.intOffsetGentle) { it / 6 * dir })
                                        .togetherWith(
                                            fadeOut(QcyMotion.floatSnappy) + slideOutHorizontally(QcyMotion.intOffsetGentle) { -it / 6 * dir },
                                        ))
                                        .using(SizeTransform(clip = false))
                                }
                            },
                            modifier = Modifier.staggeredCardEntry(index = 1),
                            label = "gestureSideTransition_${item.id}",
                        ) { side ->
                            val isLeft = side == 0
                            val sideLabel = if (isLeft) "Sol kulaklık" else "Sağ kulaklık"
                            QcyCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                                item.gestures.forEachIndexed { index, gesture ->
                                    val slot = if (isLeft) gesture.left else gesture.right
                                    GestureAssignmentRow(
                                        gesture = gesture,
                                        slot = slot,
                                        onClick = {
                                            if (slot != null && slot.options.isNotEmpty()) {
                                                haptics.tick()
                                                editing = ActiveGestureEdit(
                                                    itemId = item.id,
                                                    gestureLabel = gesture.label,
                                                    sideLabel = sideLabel,
                                                    slot = slot,
                                                )
                                            }
                                        },
                                    )
                                    if (index < item.gestures.lastIndex) {
                                        QcyRowDivider()
                                    }
                                }
                            }
                        }
                    }

                    // Çağrı sırasındaki sabit hareketler
                    if (item.callGestures.isNotEmpty()) {
                        QcySectionHeader(
                            title = "Çağrı sırasında",
                            modifier = Modifier.staggeredCardEntry(index = 2),
                        )
                        QcyCard(
                            modifier = Modifier.staggeredCardEntry(index = 2),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentPadding = PaddingValues(vertical = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = QcyIcons.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Çağrı hareketleri kulaklıkta sabittir.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            QcyRowDivider(modifier = Modifier.padding(vertical = 4.dp))
                            item.callGestures.forEachIndexed { index, fixed ->
                                FixedCallGestureRow(fixed = fixed)
                                if (index < item.callGestures.lastIndex) {
                                    QcyRowDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val currentEdit = editing
    if (currentEdit != null) {
        OptionPickerSheet(
            title = currentEdit.gestureLabel,
            subtitle = currentEdit.sideLabel,
            options = currentEdit.slot.options,
            selectedValue = currentEdit.slot.selected,
            onSelect = { option ->
                editing = null
                onAction(
                    PanelAction.SetGesture(
                        itemId = currentEdit.itemId,
                        slotId = currentEdit.slot.slotId,
                        value = option.value,
                    ),
                )
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun SideSegmentedBar(
    selectedSide: Int,
    onSelectSide: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val colorSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.snappySpring<Color>())

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(QcyTheme.extendedColors.trackBackground)
            .padding(4.dp),
    ) {
        val halfW = maxWidth / 2
        val halfWPx = with(LocalDensity.current) { halfW.toPx() }
        val thumbFractionState = animateFloatAsState(
            targetValue = selectedSide.toFloat(),
            animationSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatSnappy),
            label = "sideThumbFraction",
        )
        Surface(
            modifier = Modifier
                .graphicsLayer {
                    translationX = thumbFractionState.value * halfWPx
                }
                .width(halfW)
                .fillMaxHeight(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary,
        ) {}

        Row(modifier = Modifier.fillMaxSize()) {
            val sides = remember {
                listOf(
                    Triple(0, "Sol kulaklık", QcyIcons.EarbudLeft),
                    Triple(1, "Sağ kulaklık", QcyIcons.EarbudRight),
                )
            }
            sides.forEach { (idx, label, icon) ->
                val isSelected = selectedSide == idx
                val colorState = animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = colorSpec,
                    label = "sideTextColor_$idx",
                )
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .springPressScale(interaction, pressedScale = 0.97f)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectSide(idx) },
                        )
                        .semantics { selected = isSelected },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedTintIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tintState = colorState,
                        size = 18.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    AnimatedColorText(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        colorState = colorState,
                    )
                }
            }
        }
    }
}

@Composable
private fun GestureAssignmentRow(
    gesture: Gesture,
    slot: GestureSlot?,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val selectedLabel = remember(slot) {
        when {
            slot == null -> "Kullanılamıyor"
            slot.selected == null -> "Seçilmedi"
            else -> slot.options.find { it.value == slot.selected }?.label ?: "Seçilmedi"
        }
    }
    val enabled = slot != null && slot.options.isNotEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .springPressScale(interaction, pressedScale = 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = gesture.label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = selectedLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled && slot?.selected != "0") {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (enabled) {
                Icon(
                    imageVector = QcyIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun FixedCallGestureRow(fixed: FixedGesture) {
    val actionSummary = when {
        fixed.left != null && fixed.left == fixed.right -> fixed.left
        fixed.left != null && fixed.right != null -> "Sol: ${fixed.left}  ·  Sağ: ${fixed.right}"
        fixed.left != null -> "Sol: ${fixed.left}"
        fixed.right != null -> "Sağ: ${fixed.right}"
        else -> "—"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = fixed.label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = actionSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun GesturesTabPreview() {
    val items = FakeEarbudsController.demoDevice().panel.filterIsInstance<GesturesItem>()
    QcyTheme {
        GesturesTab(
            gesturesItems = items,
            onAction = {},
        )
    }
}
