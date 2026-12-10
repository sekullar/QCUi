package com.seku.qcy.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.ConnectionStatus
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.core.FoundDevice
import com.seku.qcy.core.ModelInfo
import com.seku.qcy.ui.components.CompactBatteryRow
import com.seku.qcy.ui.components.ConnectingEarbudsOrbit
import com.seku.qcy.ui.components.DeviceThumbnail
import com.seku.qcy.ui.components.HeroSharedKeys
import com.seku.qcy.ui.components.QcyCard
import com.seku.qcy.ui.components.ScanningEarbudsStage
import com.seku.qcy.ui.components.SignalStrengthBars
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.LocalAnimationsEnabled
import com.seku.qcy.ui.theme.QcyMotion
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.press3dTilt
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.shouldRunAmbientAnimations
import kotlin.math.PI

private const val DISCOVERY_TWO_PI = (2.0 * PI).toFloat()

/**
 * Cihaz bulma ekranı (Idle ve Scanning durumları).
 * Radar rozeti ve bulunan tüm cihaz satırları TEK paylaşılan `InfiniteTransition` ile sürülür;
 * uygulama arka planda veya ekran aktif değilken otomatik duraklatılır.
 */
@Composable
fun DiscoveryScreen(
    status: ConnectionStatus,
    found: List<FoundDevice>,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onSelectDevice: (FoundDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isScanning = status == ConnectionStatus.Scanning
    val haptics = rememberQcyHaptics()
    val scanAmbientActive = shouldRunAmbientAnimations(extraCondition = isScanning)

    // Tek InfiniteTransition: radar halkası + tüm satır thumbnail'leri paylaşır (N yerine 1)
    val radarProgressState: State<Float>
    val thumbAlivePhaseState: State<Float>
    if (scanAmbientActive) {
        val infinite = rememberInfiniteTransition(label = "discoveryShared")
        radarProgressState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "discoveryRadarProgress",
        )
        thumbAlivePhaseState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = DISCOVERY_TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "discoveryThumbPhase",
        )
    } else {
        radarProgressState = remember { mutableFloatStateOf(0.4f) }
        thumbAlivePhaseState = remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
        ) {
            // Üst başlık + tarama aksiyonu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "QCUi",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isScanning) {
                            "Yakındaki cihazlar taranıyor…"
                        } else {
                            "Bağlanmak için kulaklığınızı seçin"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptics.click()
                        if (isScanning) onStopScan() else onStartScan()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = if (isScanning) "Durdur" else "Tara",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "scan_banner", contentType = "scan_banner") {
                    ScanStatusBanner(
                        isScanning = isScanning,
                        foundCount = found.size,
                        radarProgressState = radarProgressState,
                        animated = scanAmbientActive,
                    )
                }

                if (found.isEmpty()) {
                    item(key = "empty_hint", contentType = "empty_hint") {
                        QcyCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ScanningEarbudsStage(active = isScanning)
                                Text(
                                    text = if (isScanning) {
                                        "Kulaklık kapağını açın"
                                    } else {
                                        "Cihaz görünmüyor"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isScanning) {
                                        "Kulaklıkların şarj kutusu açık veya kulaklıklar takılıyken birkaç saniye içinde burada görünür."
                                    } else {
                                        "Taramayı başlatarak yakındaki QCY kulaklıklarını arayabilirsiniz."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!isScanning) {
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            haptics.click()
                                            onStartScan()
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = MaterialTheme.shapes.medium,
                                    ) {
                                        Text("Cihazları tara")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = found,
                        key = { _, d -> d.id },
                        contentType = { _, _ -> "found_device_row" },
                    ) { index, device ->
                        FoundDeviceRow(
                            device = device,
                            isScanning = isScanning,
                            sharedAlivePhase = thumbAlivePhaseState,
                            phaseOffset = index * 0.9f,
                            onClick = {
                                haptics.click()
                                onSelectDevice(device)
                            },
                            modifier = Modifier.animateItem(
                                fadeInSpec = QcyMotion.floatGentle,
                                placementSpec = QcyMotion.intOffsetGentle,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanStatusBanner(
    isScanning: Boolean,
    foundCount: Int,
    radarProgressState: State<Float>,
    animated: Boolean,
) {
    QcyCard(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AcousticRadarBadge(
                active = isScanning,
                progressState = radarProgressState,
                animated = animated,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isScanning && foundCount == 0 -> "Cihaz aranıyor"
                        isScanning -> "$foundCount cihaz bulundu"
                        foundCount > 0 -> "$foundCount cihaz hazır"
                        else -> "Tarama duraklatıldı"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isScanning) {
                        "Bağlanmak istediğiniz kulaklığa dokunun."
                    } else {
                        "Yeni cihaz aramak için Tara düğmesine dokunun."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FoundDeviceRow(
    device: FoundDevice,
    isScanning: Boolean,
    sharedAlivePhase: State<Float>,
    phaseOffset: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val subtitle = device.model?.title?.takeIf { !it.equals(device.name, ignoreCase = true) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .press3dTilt(
                interactionSource = interaction,
                pressedScale = 0.98f,
                tiltX = 2.5f,
                tiltY = -2f,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${device.name} cihazına bağlan"
            },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, QcyTheme.extendedColors.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center,
            ) {
                DeviceThumbnail(
                    model = device.model,
                    size = 46.dp,
                    alive = isScanning,
                    externalAlivePhase = sharedAlivePhase,
                    phaseOffset = phaseOffset,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (device.battery != null) {
                    CompactBatteryRow(battery = device.battery)
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SignalStrengthBars(rssi = device.rssi)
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

/**
 * Bağlanıyor ekranı (hem kullanıcı seçimi hem önceki cihaza otomatik yeniden bağlanma akışı için).
 * Kulaklıklar 3B yörüngede döner ve bağlantı tamamlandığında ana ekrana paylaşılan öğe geçişi yapar.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ConnectingScreen(
    targetName: String?,
    targetModel: ModelInfo?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val haptics = rememberQcyHaptics()
    val boundsTransform = remember(animationsEnabled) {
        { _: Rect, _: Rect ->
            if (animationsEnabled) QcyMotion.boundsSpring else snap()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ConnectingEarbudsOrbit(
                model = targetModel,
                budSize = 68.dp,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val titleSharedModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                    with(sharedTransitionScope) {
                        Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(key = HeroSharedKeys.DEVICE_TITLE),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = boundsTransform,
                            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.Center,
                            ),
                        )
                    }
                } else {
                    Modifier
                }

                Text(
                    text = targetName ?: "Kulaklığa bağlanılıyor",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = titleSharedModifier,
                )
                Text(
                    text = if (targetName != null) {
                        "Bağlantı kuruluyor ve ayarlar okunuyor…"
                    } else {
                        "Önceki cihazınıza otomatik bağlanılıyor…"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    haptics.click()
                    onCancel()
                },
                modifier = Modifier
                    .widthIn(min = 160.dp)
                    .heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = "İptal",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/**
 * Bağlantı koptu / başarısız kurtarma ekranı.
 */
@Composable
fun DisconnectedScreen(
    isFailed: Boolean,
    lastDeviceName: String?,
    lastDeviceModel: ModelInfo?,
    canReconnect: Boolean,
    onReconnect: () -> Unit,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberQcyHaptics()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        if (isFailed) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (lastDeviceModel != null && !isFailed) {
                    DeviceThumbnail(model = lastDeviceModel, size = 56.dp)
                } else {
                    Icon(
                        imageVector = if (isFailed) QcyIcons.Warning else QcyIcons.Disconnect,
                        contentDescription = null,
                        tint = if (isFailed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Text(
                text = if (isFailed) "Bağlantı kurulamadı" else "Bağlantı kesildi",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Text(
                text = when {
                    isFailed && lastDeviceName != null ->
                        "$lastDeviceName ile iletişim kurulamadı. Kulaklığın açık ve yakın olduğundan emin olun."
                    isFailed ->
                        "Kulaklık yanıt vermedi. Şarj kutusunu açıp tekrar deneyin."
                    lastDeviceName != null ->
                        "$lastDeviceName bağlantısı sonlandı. Tek dokunuşla yeniden bağlanabilirsiniz."
                    else ->
                        "Kulaklık bağlantısı sonlandı."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            if (canReconnect) {
                Button(
                    onClick = {
                        haptics.click()
                        onReconnect()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = if (isFailed) "Tekrar dene" else "Yeniden bağlan",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                OutlinedButton(
                    onClick = {
                        haptics.click()
                        onStartScan()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = "Başka cihaz ara",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Button(
                    onClick = {
                        haptics.click()
                        onStartScan()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = "Cihazları tara",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun AcousticRadarBadge(
    active: Boolean,
    progressState: State<Float>,
    animated: Boolean,
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer

    Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (active) {
            Spacer(
                modifier = Modifier
                    .size(48.dp)
                    .drawWithCache {
                        val maxR = size.minDimension / 2f
                        val ringStroke = Stroke(width = 2.dp.toPx())
                        onDrawBehind {
                            val progress = progressState.value
                            val r = if (animated) maxR * (0.4f + 0.6f * progress) else maxR * 0.88f
                            val alpha = if (animated) (1f - progress) * 0.55f else 0.30f
                            drawCircle(
                                color = primary.copy(alpha = alpha),
                                radius = r,
                                style = ringStroke,
                            )
                        }
                    },
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = QcyIcons.Bluetooth,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DiscoveryScreenPreview() {
    QcyTheme {
        DiscoveryScreen(
            status = ConnectionStatus.Scanning,
            found = listOf(FakeEarbudsController.FOUND_MELOBUDS, FakeEarbudsController.FOUND_OTHER),
            onStartScan = {},
            onStopScan = {},
            onSelectDevice = {},
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun ConnectingScreenPreview() {
    QcyTheme(darkTheme = true) {
        ConnectingScreen(
            targetName = "QCY MeloBuds Pro",
            targetModel = FakeEarbudsController.MELOBUDS_MODEL,
            onCancel = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DisconnectedScreenPreview() {
    QcyTheme {
        DisconnectedScreen(
            isFailed = false,
            lastDeviceName = "QCY MeloBuds Pro",
            lastDeviceModel = FakeEarbudsController.MELOBUDS_MODEL,
            canReconnect = true,
            onReconnect = {},
            onStartScan = {},
        )
    }
}
