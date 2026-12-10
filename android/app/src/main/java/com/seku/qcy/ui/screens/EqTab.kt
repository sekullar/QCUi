package com.seku.qcy.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.EqItem
import com.seku.qcy.core.EqPreset
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.core.PanelAction
import com.seku.qcy.ui.components.AnimatedColorBox
import com.seku.qcy.ui.components.AnimatedColorText
import com.seku.qcy.ui.components.EqCurveCanvas
import com.seku.qcy.ui.components.QcyCard
import com.seku.qcy.ui.components.QcyConfirmDialog
import com.seku.qcy.ui.components.formatBandFrequency
import com.seku.qcy.ui.components.formatDbValue
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.springPressScale
import com.seku.qcy.ui.theme.staggeredCardEntry
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqTab(
    eqItems: List<EqItem>,
    onAction: (PanelAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (eqItems.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Bu model ekolayzır desteklemiyor.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val haptics = rememberQcyHaptics()
    var pendingPreset by remember { mutableStateOf<Pair<String, EqPreset>?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(
                items = eqItems,
                key = { it.id },
                contentType = { "eq_studio_section" },
            ) { eq ->
                EqStudioSection(
                    item = eq,
                    onSelectPreset = { preset ->
                        haptics.click()
                        if (!preset.warning.isNullOrBlank()) {
                            pendingPreset = eq.id to preset
                        } else {
                            onAction(PanelAction.SelectEqPreset(eq.id, preset.id))
                        }
                    },
                    onCommitGains = { gains ->
                        onAction(PanelAction.SetEqGains(eq.id, gains))
                    },
                )
            }
        }
    }

    val confirmTarget = pendingPreset
    if (confirmTarget != null) {
        val (itemId, preset) = confirmTarget
        QcyConfirmDialog(
            title = preset.label,
            message = preset.warning.orEmpty(),
            confirmLabel = "Uygula",
            onConfirm = {
                pendingPreset = null
                onAction(PanelAction.SelectEqPreset(itemId, preset.id))
            },
            onDismiss = { pendingPreset = null },
        )
    }
}

@Composable
private fun EqStudioSection(
    item: EqItem,
    onSelectPreset: (EqPreset) -> Unit,
    onCommitGains: (List<Float>) -> Unit,
) {
    val haptics = rememberQcyHaptics()

    // Sürükleme sırasında akıcı yerel taslak; bırakınca SetEqGains gönderilir.
    var draftGains by remember(item.id, item.bandsHz.size) {
        mutableStateOf(normalizeGains(item.gains, item.bandsHz.size))
    }
    var isDragging by remember(item.id) { mutableStateOf(false) }
    // Eğri ve dikey sürgüler arasında eşzamanlı parlayan aktif bant indeksi
    var activeBandIndex by remember(item.id) { mutableIntStateOf(-1) }

    LaunchedEffect(item.gains, item.currentPreset, isDragging) {
        if (!isDragging) {
            draftGains = normalizeGains(item.gains, item.bandsHz.size)
        }
    }

    val activePresetName = remember(item.currentPreset, item.presets, isDragging) {
        when {
            isDragging -> "Özel ayar"
            item.currentPreset == EqItem.CUSTOM_PRESET -> "Özel ayar"
            item.currentPreset == null -> "Seçilmedi"
            else -> item.presets.find { it.id == item.currentPreset }?.label ?: "Hazır ayar"
        }
    }
    val hasNonZero = remember(draftGains) { draftGains.any { abs(it) >= 0.1f } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Hazır ayarlar kartı
        if (item.presets.isNotEmpty()) {
            QcyCard(modifier = Modifier.staggeredCardEntry(index = 0)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hazır ayarlar",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!item.info.isNullOrBlank()) {
                            Text(
                                text = item.info,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = item.presets,
                        key = { it.id },
                        contentType = { "eq_studio_preset_pill" },
                    ) { preset ->
                        val selected = !isDragging && item.currentPreset == preset.id
                        EqPresetPill(
                            label = preset.label,
                            hasWarning = !preset.warning.isNullOrBlank(),
                            selected = selected,
                            onClick = { onSelectPreset(preset) },
                        )
                    }
                    item(key = "custom_badge", contentType = "eq_studio_preset_pill") {
                        val isCustom = isDragging || item.currentPreset == EqItem.CUSTOM_PRESET
                        EqPresetPill(
                            label = "Özel",
                            hasWarning = false,
                            selected = isCustom,
                            onClick = { /* Bant kaydırıcıları özel ayara geçirir */ },
                        )
                    }
                }
            }
        }

        // 2. Canlı etkileşimli frekans yanıt eğrisi
        if (item.bandsHz.isNotEmpty()) {
            QcyCard(modifier = Modifier.staggeredCardEntry(index = 1)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Frekans eğrisi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = activePresetName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(
                        onClick = {
                            haptics.confirm()
                            val flat = List(item.bandsHz.size) { 0f }
                            draftGains = flat
                            onCommitGains(flat)
                        },
                        enabled = hasNonZero,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Düzle (0 dB)")
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Sol dB ekseni
                    Column(
                        modifier = Modifier.height(156.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = formatDbValue(item.maxDb),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatDbValue(item.minDb),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    EqCurveCanvas(
                        gains = draftGains,
                        minDb = item.minDb,
                        maxDb = item.maxDb,
                        height = 172.dp,
                        interactive = true,
                        showNodes = true,
                        showGrid = true,
                        highlightedBand = activeBandIndex,
                        onActiveBandChange = { activeBandIndex = it },
                        onDragGain = { bandIndex, newDb ->
                            isDragging = true
                            draftGains = draftGains.toMutableList().also { list ->
                                if (bandIndex in list.indices) list[bandIndex] = newDb
                            }
                        },
                        onCommit = {
                            isDragging = false
                            activeBandIndex = -1
                            onCommitGains(draftGains)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Eğriyi veya aşağıdaki bant sürgülerini sürükleyin; bıraktığınızda kulaklığa iletilir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 3. 10 bant hassas dikey sürgüler
            QcyCard(
                modifier = Modifier.staggeredCardEntry(index = 2),
                contentPadding = PaddingValues(top = 16.dp, bottom = 14.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${item.bandsHz.size} bant ince ayar",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${formatDbValue(item.minDb)} / ${formatDbValue(item.maxDb)} dB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(12.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(
                        items = item.bandsHz,
                        key = { idx, hz -> "${item.id}_${idx}_$hz" },
                        contentType = { _, _ -> "eq_band_fader" },
                    ) { index, hz ->
                        val gain = draftGains.getOrElse(index) { 0f }
                        VerticalBandFader(
                            frequencyHz = hz,
                            gainDb = gain,
                            minDb = item.minDb,
                            maxDb = item.maxDb,
                            isActive = activeBandIndex == index,
                            onActiveChange = { active ->
                                activeBandIndex = if (active) index else -1
                            },
                            onDragChange = { nextDb ->
                                isDragging = true
                                draftGains = draftGains.toMutableList().also { list ->
                                    if (index in list.indices) list[index] = nextDb
                                }
                            },
                            onDragFinish = {
                                isDragging = false
                                activeBandIndex = -1
                                onCommitGains(draftGains)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EqPresetPill(
    label: String,
    hasWarning: Boolean,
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
        label = "eqStudioChipBg_$label",
    )
    val borderColorState = animateColorAsState(
        targetValue = if (selected) {
            Color.Transparent
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = colorSpec,
        label = "eqStudioChipBorder_$label",
    )
    val contentColorState = animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "eqStudioChipText_$label",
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
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            AnimatedColorText(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                colorState = contentColorState,
            )
            if (hasWarning && !selected) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

/**
 * Tek bant dikey sürgüsü (54dp dokunma hedefi).
 * - Dokunulduğunda sürgü başı yaylanarak parlar ve üstteki eğride kendi bandını aydınlatır.
 * - 1 dB adımlarında hafif çentik, 0 dB merkezinde ve çift dokunuş sıfırlamada onay haptic verir.
 * - Tüm çizimler `drawWithCache` içinde önbelleklidir (0 allocation/frame).
 */
@Composable
private fun VerticalBandFader(
    frequencyHz: Int,
    gainDb: Float,
    minDb: Float,
    maxDb: Float,
    isActive: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onDragChange: (Float) -> Unit,
    onDragFinish: () -> Unit,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val haptics = rememberQcyHaptics()
    val safeRange = (maxDb - minDb).takeIf { it > 0f } ?: 16f
    val latestOnChange by rememberUpdatedState(onDragChange)
    val latestOnFinish by rememberUpdatedState(onDragFinish)
    val latestOnActive by rememberUpdatedState(onActiveChange)

    val activeHaloState = animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = QcyMotion.respectAccessibility(animationsEnabled, QcyMotion.floatSnappy),
        label = "faderActiveHalo_$frequencyHz",
    )

    val primary = MaterialTheme.colorScheme.primary
    val trackBg = QcyTheme.extendedColors.trackBackground
    val zeroLine = QcyTheme.extendedColors.eqZeroLine
    val thumbInner = MaterialTheme.colorScheme.surface
    val freqLabel = remember(frequencyHz) { formatBandFrequency(frequencyHz) }
    val dbLabel = formatDbValue(gainDb)

    Column(
        modifier = Modifier
            .width(54.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$freqLabel hertz bandı, $dbLabel desibel"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = dbLabel,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isActive || abs(gainDb) >= 0.1f) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isActive || abs(gainDb) >= 0.1f) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
        )

        Box(
            modifier = Modifier
                .width(54.dp)
                .height(168.dp)
                .pointerInput(minDb, maxDb) {
                    var lastSnapped = Float.NaN
                    fun yToDb(y: Float): Float {
                        val pad = 14.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val norm = 1f - ((y - pad) / usable).coerceIn(0f, 1f)
                        val raw = minDb + norm * safeRange
                        return ((raw * 2f).roundToInt() / 2f).coerceIn(minDb, maxDb)
                    }
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            latestOnActive(true)
                            val next = yToDb(offset.y)
                            lastSnapped = next
                            haptics.tick()
                            latestOnChange(next)
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val next = yToDb(change.position.y)
                            if (next != lastSnapped) {
                                if (next == 0f && lastSnapped != 0f) {
                                    haptics.confirm()
                                } else if (abs(next - lastSnapped) >= 1f) {
                                    haptics.tick()
                                }
                                lastSnapped = next
                            }
                            latestOnChange(next)
                        },
                        onDragEnd = {
                            latestOnActive(false)
                            latestOnFinish()
                        },
                        onDragCancel = {
                            latestOnActive(false)
                            latestOnFinish()
                        },
                    )
                }
                .pointerInput(minDb, maxDb) {
                    detectTapGestures(
                        onTap = { offset ->
                            val pad = 14.dp.toPx()
                            val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                            val norm = 1f - ((offset.y - pad) / usable).coerceIn(0f, 1f)
                            val raw = minDb + norm * safeRange
                            val snapped = ((raw * 2f).roundToInt() / 2f).coerceIn(minDb, maxDb)
                            haptics.tick()
                            latestOnChange(snapped)
                            latestOnFinish()
                        },
                        onDoubleTap = {
                            haptics.confirm()
                            latestOnChange(0f)
                            latestOnFinish()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(38.dp)
                    .drawWithCache {
                        val pad = 14.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val cx = size.width / 2f
                        val trackW = 6.dp.toPx()
                        val trackCorner = CornerRadius(trackW / 2f, trackW / 2f)
                        val zeroHalfW = 10.dp.toPx()
                        val zeroStrokeW = 1.2.dp.toPx()
                        val thumbBaseR = 9.2.dp.toPx()
                        val thumbInnerR = 4.2.dp.toPx()
                        val haloMaxR = 18.dp.toPx()

                        val haloBrush = Brush.radialGradient(
                            0f to primary.copy(alpha = 0.36f),
                            0.6f to primary.copy(alpha = 0.12f),
                            1f to Color.Transparent,
                            center = Offset.Zero,
                            radius = 1f,
                        )
                        val zeroNorm = ((0f - minDb) / safeRange).coerceIn(0f, 1f)
                        val zeroY = pad + (1f - zeroNorm) * usable

                        onDrawBehind {
                            val norm = ((gainDb - minDb) / safeRange).coerceIn(0f, 1f)
                            val valueY = pad + (1f - norm) * usable
                            val activeA = activeHaloState.value

                            // Arka plan kanalı
                            drawRoundRect(
                                color = trackBg,
                                topLeft = Offset(cx - trackW / 2f, pad),
                                size = Size(trackW, usable),
                                cornerRadius = trackCorner,
                            )

                            // 0 dB merkez çentiği
                            drawLine(
                                color = zeroLine,
                                start = Offset(cx - zeroHalfW, zeroY),
                                end = Offset(cx + zeroHalfW, zeroY),
                                strokeWidth = zeroStrokeW,
                            )

                            // Aktif kazanç dolgusu (0 dB'den değere doğru)
                            val topY = minOf(zeroY, valueY)
                            val fillH = abs(valueY - zeroY)
                            if (fillH > 1f) {
                                drawRoundRect(
                                    color = primary,
                                    topLeft = Offset(cx - trackW / 2f, topY),
                                    size = Size(trackW, fillH),
                                    cornerRadius = trackCorner,
                                )
                            }

                            // Dokunulunca sürgü başı parıltı halesi (blur yok, önbellekli radyal gradyan)
                            if (activeA > 0.01f) {
                                val r = haloMaxR * (0.75f + 0.25f * activeA)
                                withTransform({
                                    translate(left = cx, top = valueY)
                                    scale(scaleX = r, scaleY = r, pivot = Offset.Zero)
                                }) {
                                    drawCircle(
                                        brush = haloBrush,
                                        radius = 1f,
                                        center = Offset.Zero,
                                        alpha = activeA,
                                    )
                                }
                            }

                            val thumbR = thumbBaseR + 1.8.dp.toPx() * activeA
                            drawCircle(
                                color = primary,
                                radius = thumbR,
                                center = Offset(cx, valueY),
                            )
                            drawCircle(
                                color = thumbInner,
                                radius = thumbInnerR,
                                center = Offset(cx, valueY),
                            )
                        }
                    },
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = freqLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = "Hz",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun normalizeGains(gains: List<Float>, targetSize: Int): List<Float> =
    List(targetSize) { idx -> gains.getOrElse(idx) { 0f } }

@Preview(showBackground = true)
@Composable
private fun EqTabPreview() {
    val demoEq = FakeEarbudsController.demoDevice().panel.filterIsInstance<EqItem>()
    QcyTheme {
        EqTab(
            eqItems = demoEq,
            onAction = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EqTabDarkPreview() {
    val demoEq = FakeEarbudsController.demoDevice().panel.filterIsInstance<EqItem>()
    QcyTheme(darkTheme = true) {
        EqTab(
            eqItems = demoEq,
            onAction = {},
        )
    }
}
