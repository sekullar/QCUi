package com.seku.qcy.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.seku.qcy.core.ActionItem
import com.seku.qcy.core.BalanceItem
import com.seku.qcy.core.ChoiceItem
import com.seku.qcy.core.DeviceState
import com.seku.qcy.core.FakeEarbudsController
import com.seku.qcy.core.FindItem
import com.seku.qcy.core.FirmwareItem
import com.seku.qcy.core.PanelAction
import com.seku.qcy.core.RenameItem
import com.seku.qcy.core.ToggleItem
import com.seku.qcy.ui.components.FindBudsControls
import com.seku.qcy.ui.components.OptionPickerSheet
import com.seku.qcy.ui.components.QcyCard
import com.seku.qcy.ui.components.QcyConfirmDialog
import com.seku.qcy.ui.components.QcyRowDivider
import com.seku.qcy.ui.components.QcySectionHeader
import com.seku.qcy.ui.components.RenameDeviceDialog
import com.seku.qcy.ui.icons.QcyIcons
import com.seku.qcy.ui.theme.QcyTheme
import com.seku.qcy.ui.theme.rememberQcyHaptics
import com.seku.qcy.ui.theme.springPressScale
import com.seku.qcy.ui.theme.staggeredCardEntry
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsTab(
    device: DeviceState,
    onAction: (PanelAction) -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberQcyHaptics()
    val balanceItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<BalanceItem>() }
    }
    val toggleItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<ToggleItem>() }
    }
    val choiceItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<ChoiceItem>() }
    }
    val findItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<FindItem>() }
    }
    val renameItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<RenameItem>() }
    }
    val firmwareItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<FirmwareItem>() }
    }
    val actionItems by remember(device.panel) {
        derivedStateOf { device.panel.filterIsInstance<ActionItem>() }
    }

    var pendingToggle by remember { mutableStateOf<Pair<ToggleItem, Boolean>?>(null) }
    var activeChoice by remember { mutableStateOf<ChoiceItem?>(null) }
    var activeRename by remember { mutableStateOf<RenameItem?>(null) }
    var pendingAction by remember { mutableStateOf<ActionItem?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            var staggerSlot = 0

            // 1. Kanal dengesi (BalanceItem)
            if (balanceItems.isNotEmpty()) {
                val slot = staggerSlot++
                item(key = "hdr_balance", contentType = "section_header") {
                    QcySectionHeader(
                        title = "Ses ve denge",
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
                items(
                    items = balanceItems,
                    key = { "bal_${it.id}" },
                    contentType = { "balance_card" },
                ) { balance ->
                    BalanceControlCard(
                        item = balance,
                        onCommit = { nextValue ->
                            onAction(PanelAction.SetBalance(balance.id, nextValue))
                        },
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
            }

            // 2. Özellik anahtarları (ToggleItem)
            if (toggleItems.isNotEmpty()) {
                val slot = staggerSlot++
                item(key = "hdr_toggles", contentType = "section_header") {
                    QcySectionHeader(
                        title = "Özellikler",
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
                item(key = "card_toggles", contentType = "toggles_card") {
                    QcyCard(
                        modifier = Modifier.staggeredCardEntry(index = slot),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        toggleItems.forEachIndexed { index, toggle ->
                            ToggleSettingRow(
                                item = toggle,
                                onRequestToggle = { nextOn ->
                                    haptics.click()
                                    if (!toggle.warning.isNullOrBlank()) {
                                        pendingToggle = toggle to nextOn
                                    } else {
                                        onAction(PanelAction.SetToggle(toggle.id, nextOn))
                                    }
                                },
                            )
                            if (index < toggleItems.lastIndex) {
                                QcyRowDivider()
                            }
                        }
                    }
                }
            }

            // 3. Tercihler (ChoiceItem)
            if (choiceItems.isNotEmpty()) {
                val slot = staggerSlot++
                item(key = "hdr_choices", contentType = "section_header") {
                    QcySectionHeader(
                        title = "Tercihler",
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
                item(key = "card_choices", contentType = "choices_card") {
                    QcyCard(
                        modifier = Modifier.staggeredCardEntry(index = slot),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        choiceItems.forEachIndexed { index, choice ->
                            ChoiceSettingRow(
                                item = choice,
                                onClick = {
                                    haptics.tick()
                                    activeChoice = choice
                                },
                            )
                            if (index < choiceItems.lastIndex) {
                                QcyRowDivider()
                            }
                        }
                    }
                }
            }

            // 4. Kulaklığımı bul (FindItem)
            if (findItems.isNotEmpty()) {
                val slot = staggerSlot++
                item(key = "hdr_find", contentType = "section_header") {
                    QcySectionHeader(
                        title = "Kulaklığımı bul",
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
                items(
                    items = findItems,
                    key = { "find_${it.id}" },
                    contentType = { "find_card" },
                ) { find ->
                    QcyCard(modifier = Modifier.staggeredCardEntry(index = slot)) {
                        FindBudsControls(
                            item = find,
                            model = device.model,
                            onRing = { left, right ->
                                onAction(PanelAction.Ring(find.id, left, right))
                            },
                        )
                    }
                }
            }

            // 5. Cihaz bilgileri (RenameItem + FirmwareItem)
            val hasFallbackFirmware = firmwareItems.isEmpty() &&
                (device.firmwareLeft != null || device.firmwareRight != null)
            if (renameItems.isNotEmpty() || firmwareItems.isNotEmpty() || hasFallbackFirmware) {
                val slot = staggerSlot++
                item(key = "hdr_device_info", contentType = "section_header") {
                    QcySectionHeader(
                        title = "Cihaz",
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
                item(key = "card_device_info", contentType = "device_info_card") {
                    QcyCard(
                        modifier = Modifier.staggeredCardEntry(index = slot),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        val totalCount = renameItems.size + firmwareItems.size + (if (hasFallbackFirmware) 1 else 0)
                        var rendered = 0

                        renameItems.forEach { rename ->
                            RenameSettingRow(
                                item = rename,
                                fallbackName = device.name,
                                onClick = {
                                    haptics.tick()
                                    activeRename = rename
                                },
                            )
                            rendered++
                            if (rendered < totalCount) QcyRowDivider()
                        }

                        firmwareItems.forEach { fw ->
                            FirmwareInfoRow(
                                title = fw.title,
                                detail = fw.info ?: formatFirmwarePair(device.firmwareLeft, device.firmwareRight),
                            )
                            rendered++
                            if (rendered < totalCount) QcyRowDivider()
                        }

                        if (hasFallbackFirmware) {
                            FirmwareInfoRow(
                                title = "Yazılım sürümü",
                                detail = formatFirmwarePair(device.firmwareLeft, device.firmwareRight),
                            )
                        }
                    }
                }
            }

            // 6. Cihaz yönetimi (ActionItem)
            if (actionItems.isNotEmpty()) {
                val slot = staggerSlot++
                item(key = "hdr_actions", contentType = "section_header") {
                    QcySectionHeader(
                        title = "Cihaz yönetimi",
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
                items(
                    items = actionItems,
                    key = { "act_${it.id}" },
                    contentType = { "action_card" },
                ) { actionItem ->
                    ActionItemCard(
                        item = actionItem,
                        onClick = {
                            if (actionItem.destructive) haptics.emphasis() else haptics.click()
                            if (!actionItem.confirm.isNullOrBlank()) {
                                pendingAction = actionItem
                            } else {
                                onAction(PanelAction.RunAction(actionItem.id))
                            }
                        },
                        modifier = Modifier.staggeredCardEntry(index = slot),
                    )
                }
            }

            // 7. Bağlantıyı kes
            item(key = "disconnect_section", contentType = "disconnect_button") {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        haptics.click()
                        onDisconnect()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = QcyIcons.Disconnect,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Bağlantıyı kes",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    // Uyarılı Toggle onay diyaloğu
    val toggleConfirm = pendingToggle
    if (toggleConfirm != null) {
        val (item, nextOn) = toggleConfirm
        QcyConfirmDialog(
            title = item.title,
            message = item.warning.orEmpty(),
            confirmLabel = if (nextOn) "Aç" else "Kapat",
            onConfirm = {
                pendingToggle = null
                onAction(PanelAction.SetToggle(item.id, nextOn))
            },
            onDismiss = { pendingToggle = null },
        )
    }

    // ChoiceItem alt sayfa seçicisi
    val choiceSheet = activeChoice
    if (choiceSheet != null) {
        OptionPickerSheet(
            title = choiceSheet.title,
            subtitle = choiceSheet.info,
            options = choiceSheet.options,
            selectedValue = choiceSheet.selected,
            onSelect = { option ->
                activeChoice = null
                onAction(PanelAction.SelectChoice(choiceSheet.id, option.value))
            },
            onDismiss = { activeChoice = null },
        )
    }

    // RenameItem diyaloğu
    val renameDialog = activeRename
    if (renameDialog != null) {
        RenameDeviceDialog(
            title = renameDialog.title,
            currentName = renameDialog.currentName ?: device.name,
            maxBytes = renameDialog.maxBytes,
            onConfirm = { newName ->
                activeRename = null
                onAction(PanelAction.Rename(renameDialog.id, newName))
            },
            onDismiss = { activeRename = null },
        )
    }

    // ActionItem onay diyaloğu
    val actionConfirm = pendingAction
    if (actionConfirm != null) {
        QcyConfirmDialog(
            title = actionConfirm.title,
            message = actionConfirm.confirm.orEmpty(),
            confirmLabel = if (actionConfirm.destructive) actionConfirm.title else "Onayla",
            destructive = actionConfirm.destructive,
            onConfirm = {
                pendingAction = null
                onAction(PanelAction.RunAction(actionConfirm.id))
            },
            onDismiss = { pendingAction = null },
        )
    }
}

@Composable
private fun BalanceControlCard(
    item: BalanceItem,
    onCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberQcyHaptics()
    val safeRange = item.range.coerceAtLeast(1)
    var sliderPos by remember(item.id) { mutableFloatStateOf((item.value ?: 0).toFloat()) }
    var lastHapticStep by remember(item.id) { mutableIntStateOf(item.value ?: 0) }
    var dragging by remember(item.id) { mutableStateOf(false) }

    LaunchedEffect(item.value, dragging) {
        if (!dragging) {
            val v = item.value ?: 0
            sliderPos = v.toFloat()
            lastHapticStep = v
        }
    }

    val currentInt = sliderPos.roundToInt().coerceIn(-safeRange, safeRange)
    val readout = when {
        item.value == null && !dragging -> "Bilinmiyor"
        currentInt == 0 -> "Dengeli"
        currentInt < 0 -> "Sol +${abs(currentInt)}"
        else -> "Sağ +$currentInt"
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
                if (!item.info.isNullOrBlank()) {
                    Text(
                        text = item.info,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (currentInt != 0) {
                TextButton(
                    onClick = {
                        haptics.confirm()
                        sliderPos = 0f
                        lastHapticStep = 0
                        onCommit(0)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Ortala")
                }
            } else {
                Text(
                    text = readout,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (currentInt != 0) {
            Text(
                text = readout,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(6.dp))

        Slider(
            value = sliderPos,
            onValueChange = {
                dragging = true
                sliderPos = it
                val step = it.roundToInt().coerceIn(-safeRange, safeRange)
                if (step != lastHapticStep) {
                    if (step == 0) haptics.confirm() else haptics.tick()
                    lastHapticStep = step
                }
            },
            onValueChangeFinished = {
                dragging = false
                val committed = sliderPos.roundToInt().coerceIn(-safeRange, safeRange)
                sliderPos = committed.toFloat()
                lastHapticStep = committed
                onCommit(committed)
            },
            valueRange = -safeRange.toFloat()..safeRange.toFloat(),
            steps = (safeRange * 2 - 1).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Sol",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Merkez",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Sağ",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ToggleSettingRow(
    item: ToggleItem,
    onRequestToggle: (Boolean) -> Unit,
) {
    val checked = item.on == true
    val nextValue = !checked

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(
                role = Role.Switch,
                onClick = { onRequestToggle(nextValue) },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!item.info.isNullOrBlank()) {
                Text(
                    text = item.info,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.on == null) {
                Text(
                    text = "Durum bilinmiyor",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = { onRequestToggle(it) },
        )
    }
}

@Composable
private fun ChoiceSettingRow(
    item: ChoiceItem,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val selectedLabel = remember(item.selected, item.options) {
        item.options.find { it.value == item.selected }?.label ?: "Seçilmedi"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .springPressScale(interaction, pressedScale = 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = selectedLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.info.isNullOrBlank()) {
                Text(
                    text = item.info,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Icon(
            imageVector = QcyIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun RenameSettingRow(
    item: RenameItem,
    fallbackName: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .springPressScale(interaction, pressedScale = 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = QcyIcons.Rename,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = item.currentName ?: fallbackName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = QcyIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun FirmwareInfoRow(
    title: String,
    detail: String?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = QcyIcons.ShieldCheck,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = detail ?: "Sürüm bilgisi okunamadı",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActionItemCard(
    item: ActionItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val containerColor = if (item.destructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (item.destructive) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
    } else {
        QcyTheme.extendedColors.cardBorder
    }
    val titleColor = if (item.destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .springPressScale(interaction, pressedScale = 0.98f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 62.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = if (item.destructive) QcyIcons.Trash else QcyIcons.Reset,
                    contentDescription = null,
                    tint = titleColor,
                    modifier = Modifier.size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = titleColor,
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

            Icon(
                imageVector = QcyIcons.ChevronRight,
                contentDescription = null,
                tint = titleColor.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun formatFirmwarePair(left: String?, right: String?): String? = when {
    left != null && right != null -> "Sol $left · Sağ $right"
    left != null -> "Sol $left"
    right != null -> "Sağ $right"
    else -> null
}

@Preview(showBackground = true)
@Composable
private fun SettingsTabPreview() {
    QcyTheme {
        SettingsTab(
            device = FakeEarbudsController.demoDevice(),
            onAction = {},
            onDisconnect = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsTabDarkPreview() {
    QcyTheme(darkTheme = true) {
        SettingsTab(
            device = FakeEarbudsController.demoDevice(),
            onAction = {},
            onDisconnect = {},
        )
    }
}
