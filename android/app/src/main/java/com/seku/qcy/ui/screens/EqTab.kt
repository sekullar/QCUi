package com.seku.qcy.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.seku.qcy.ui.components.EqCurveCanvas
import com.seku.qcy.ui.components.QcyCard
import com.seku.qcy.ui.components.QcyConfirmDialog
import com.seku.qcy.ui.components.formatBandFrequency
import com.seku.qcy.ui.components.formatDbValue
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.springPressScale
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
            ) { eq ->
                EqStudioSection(
                    item = eq,
                    onSelectPreset = { preset ->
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
    // Sürükleme sırasında akıcı yerel taslak; bırakınca SetEqGains gönderilir.
    var draftGains by remember(item.id, item.bandsHz.size) {
        mutableStateOf(normalizeGains(item.gains, item.bandsHz.size))
    }
    var isDragging by remember(item.id) { mutableStateOf(false) }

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
            QcyCard {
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
                    ) { preset ->
                        val selected = !isDragging && item.currentPreset == preset.id
                        EqPresetPill(
                            label = preset.label,
                            hasWarning = !preset.warning.isNullOrBlank(),
                            selected = selected,
                            onClick = { onSelectPreset(preset) },
                        )
                    }
                    item(key = "custom_badge") {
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
            QcyCard {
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
                        onDragGain = { bandIndex, newDb ->
                            isDragging = true
                            draftGains = draftGains.toMutableList().also { list ->
                                if (bandIndex in list.indices) list[bandIndex] = newDb
                            }
                        },
                        onCommit = {
                            isDragging = false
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

            // 3. 10 bant hassas dikey sürgüler (her sütun ≥54dp dokunma hedefi)
            QcyCard(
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
                    ) { index, hz ->
                        val gain = draftGains.getOrElse(index) { 0f }
                        VerticalBandFader(
                            frequencyHz = hz,
                            gainDb = gain,
                            minDb = item.minDb,
                            maxDb = item.maxDb,
                            onDragChange = { nextDb ->
                                isDragging = true
                                draftGains = draftGains.toMutableList().also { list ->
                                    if (index in list.indices) list[index] = nextDb
                                }
                            },
                            onDragFinish = {
                                isDragging = false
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
    val interaction = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = QcyMotion.snappySpring(),
        label = "eqStudioChipBg_$label",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = QcyMotion.snappySpring(),
        label = "eqStudioChipText_$label",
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
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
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
 * Tek bant dikey sürgüsü. 54dp genişlik ile ≥48dp erişilebilirlik hedefini rahatça karşılar.
 * Merkez 0 dB çizgisinden yukarı veya aşağı doğru dolum çizer.
 */
@Composable
private fun VerticalBandFader(
    frequencyHz: Int,
    gainDb: Float,
    minDb: Float,
    maxDb: Float,
    onDragChange: (Float) -> Unit,
    onDragFinish: () -> Unit,
) {
    val safeRange = (maxDb - minDb).takeIf { it > 0f } ?: 16f
    val latestOnChange by rememberUpdatedState(onDragChange)
    val latestOnFinish by rememberUpdatedState(onDragFinish)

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
                fontWeight = if (abs(gainDb) >= 0.1f) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (abs(gainDb) >= 0.1f) {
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
                    fun yToDb(y: Float): Float {
                        val pad = 14.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val norm = 1f - ((y - pad) / usable).coerceIn(0f, 1f)
                        val raw = minDb + norm * safeRange
                        return ((raw * 2f).roundToInt() / 2f).coerceIn(minDb, maxDb)
                    }
                    detectVerticalDragGestures(
                        onDragStart = { offset -> latestOnChange(yToDb(offset.y)) },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            latestOnChange(yToDb(change.position.y))
                        },
                        onDragEnd = { latestOnFinish() },
                        onDragCancel = { latestOnFinish() },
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
                            latestOnChange(snapped)
                            latestOnFinish()
                        },
                        onDoubleTap = {
                            latestOnChange(0f)
                            latestOnFinish()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxHeight().width(36.dp)) {
                val pad = 14.dp.toPx()
                val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                val cx = size.width / 2f
                val trackW = 6.dp.toPx()

                fun dbToY(db: Float): Float {
                    val norm = ((db - minDb) / safeRange).coerceIn(0f, 1f)
                    return pad + (1f - norm) * usable
                }

                val zeroY = dbToY(0f)
                val valueY = dbToY(gainDb)

                // Arka plan kanalı
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(cx - trackW / 2f, pad),
                    size = Size(trackW, usable),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
                )

                // 0 dB merkez çentiği
                drawLine(
                    color = zeroLine,
                    start = Offset(cx - 10.dp.toPx(), zeroY),
                    end = Offset(cx + 10.dp.toPx(), zeroY),
                    strokeWidth = 1.2.dp.toPx(),
                )

                // Aktif kazanç dolgusu (0 dB'den değere doğru)
                val topY = minOf(zeroY, valueY)
                val fillH = abs(valueY - zeroY)
                if (fillH > 1f) {
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(cx - trackW / 2f, topY),
                        size = Size(trackW, fillH),
                        cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
                    )
                }

                // Sürgü başı (thumb)
                drawCircle(
                    color = primary,
                    radius = 9.5.dp.toPx(),
                    center = Offset(cx, valueY),
                )
                drawCircle(
                    color = thumbInner,
                    radius = 4.2.dp.toPx(),
                    center = Offset(cx, valueY),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = freqLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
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
