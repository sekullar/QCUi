package com.seku.qcy.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Tasarım ve önizleme için sahte kulaklık. İçerik, QCY MeloBuds Pro'nun (vendorID 19786)
 * gerçek sunucu panelinden alınmıştır; gerçek cihazda göreceğiniz başlık/seçeneklerle aynıdır.
 */
class FakeEarbudsController(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : EarbudsController {

    private val _state = MutableStateFlow(AppState())
    override val state: StateFlow<AppState> = _state

    override fun startScan() {
        _state.update { it.copy(status = ConnectionStatus.Scanning, found = emptyList()) }
        scope.launch {
            delay(900)
            _state.update { it.copy(found = listOf(FOUND_MELOBUDS)) }
            delay(700)
            _state.update { it.copy(found = it.found + FOUND_OTHER) }
        }
    }

    override fun stopScan() {
        _state.update { if (it.status == ConnectionStatus.Scanning) it.copy(status = ConnectionStatus.Idle) else it }
    }

    override fun connect(deviceId: String) {
        _state.update { it.copy(status = ConnectionStatus.Connecting) }
        scope.launch {
            delay(1200)
            _state.update { it.copy(status = ConnectionStatus.Connected, device = demoDevice()) }
        }
    }

    override fun disconnect() {
        _state.update { it.copy(status = ConnectionStatus.Disconnected, device = null) }
    }

    override fun refresh() {
        scope.launch {
            _state.update { it.copy(busy = true) }
            delay(500)
            _state.update { it.copy(busy = false) }
        }
    }

    override fun clearError() = _state.update { it.copy(error = null) }

    override fun perform(action: PanelAction) {
        updateItems { item ->
            when {
                action is PanelAction.SetToggle && item is ToggleItem && item.id == action.itemId ->
                    item.copy(on = action.on)
                action is PanelAction.SelectChoice && item is ChoiceItem && item.id == action.itemId ->
                    item.copy(selected = action.value)
                action is PanelAction.SetAnc && item is AncItem && item.id == action.itemId ->
                    item.copy(currentMode = action.mode, currentScene = action.scene)
                action is PanelAction.SelectEqPreset && item is EqItem && item.id == action.itemId ->
                    item.copy(currentPreset = action.presetId, gains = presetGains(action.presetId, item.bandsHz.size))
                action is PanelAction.SetEqGains && item is EqItem && item.id == action.itemId ->
                    item.copy(currentPreset = EqItem.CUSTOM_PRESET, gains = action.gains)
                action is PanelAction.SetBalance && item is BalanceItem && item.id == action.itemId ->
                    item.copy(value = action.value)
                action is PanelAction.SetGesture && item is GesturesItem && item.id == action.itemId ->
                    item.copy(gestures = item.gestures.map { g ->
                        g.copy(
                            left = g.left?.let { if (it.slotId == action.slotId) it.copy(selected = action.value) else it },
                            right = g.right?.let { if (it.slotId == action.slotId) it.copy(selected = action.value) else it },
                        )
                    })
                action is PanelAction.Rename && item is RenameItem && item.id == action.itemId ->
                    item.copy(currentName = action.name)
                action is PanelAction.Ring && item is FindItem && item.id == action.itemId ->
                    item.copy(ringingLeft = action.left, ringingRight = action.right)
                else -> item
            }
        }
        if (action is PanelAction.Rename) {
            _state.update { s -> s.copy(device = s.device?.copy(name = action.name)) }
        }
        if (action is PanelAction.RunAction) {
            scope.launch {
                _state.update { it.copy(busy = true) }
                delay(800)
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun updateItems(f: (PanelItem) -> PanelItem) {
        _state.update { s -> s.copy(device = s.device?.let { d -> d.copy(panel = d.panel.map(f)) }) }
    }

    private fun presetGains(id: Int, n: Int): List<Float> = when (id) {
        3 -> listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 1f, 1f, 0f)   // Bas
        4 -> listOf(4f, 3f, 1f, -1f, -2f, 0f, 2f, 3f, 4f, 3f) // Rock
        5 -> listOf(1f, 1f, 0f, 0f, 0f, -1f, -2f, -2f, -1f, 0f)
        else -> List(n) { 0f }
    }.take(n)

    companion object {
        private const val IMG = "http://img.qcymall.com"

        val MELOBUDS_MODEL = ModelInfo(
            vendorId = 19786,
            title = "QCY MeloBuds Pro",
            leftImg = "$IMG/app_qcy_ht07_left.png",
            rightImg = "$IMG/app_qcy_ht07_right.png",
            boxImg = null,
            iconImg = null,
        )

        val FOUND_MELOBUDS = FoundDevice(
            id = "AA:BB:CC:DD:19:45",
            name = "QCY MeloBuds Pro",
            model = MELOBUDS_MODEL,
            battery = Battery(BudBattery(80, false), BudBattery(70, false), BudBattery(55, true)),
            rssi = -52,
        )

        val FOUND_OTHER = FoundDevice(
            id = "AA:BB:CC:DD:EE:01",
            name = "QCY T13 ANC2",
            model = null,
            battery = null,
            rssi = -78,
        )

        private val KEY_OPTIONS = listOf(
            Option("0", "Etkisi yok"), Option("1", "Oynat/durdur"), Option("2", "Önceki"),
            Option("3", "Sonraki"), Option("4", "Sesli asistan"), Option("5", "Ses+"),
            Option("6", "Ses-"), Option("7", "Oyun modu"), Option("11", "ANC modu"),
        )

        fun demoDevice() = DeviceState(
            id = FOUND_MELOBUDS.id,
            name = "QCY MeloBuds Pro",
            model = MELOBUDS_MODEL,
            battery = Battery(BudBattery(80, false), BudBattery(70, false), BudBattery(55, true)),
            firmwareLeft = "1.0.5",
            firmwareRight = "1.0.5",
            panel = listOf(
                AncItem(
                    id = "anc", title = "Gürültü kontrolü",
                    info = "Kulaklığın ANC modunu buradan ayarlayabilirsiniz.",
                    modes = listOf(
                        AncMode(
                            "Gürültü engelleme", AncKind.NoiseCancelling, listOf(
                                AncScene("Uyarlanabilir", "Ortama göre otomatik"),
                                AncScene("Kapalı alan", "Çalışma gibi sessiz ortam"),
                                AncScene("Yolculuk", "İşe gidip gelme gibi çok gürültülü ortamlar"),
                                AncScene("Gürültülü", "Gürültülü ortam"),
                                AncScene("Rüzgar önleyici", "Rüzgar gürültüsünü azaltır"),
                            )
                        ),
                        AncMode("Şeffaf", AncKind.Transparency, emptyList()),
                        AncMode("Normal", AncKind.Off, emptyList()),
                    ),
                    currentMode = 0, currentScene = 0,
                ),
                EqItem(
                    id = "eq", title = "Ses efektleri", info = "Size uygun ses efektini seçin veya bantları ayarlayın.",
                    presets = listOf(
                        EqPreset(1, "Varsayılan"), EqPreset(2, "Popüler"), EqPreset(3, "Bas"),
                        EqPreset(4, "Rock"), EqPreset(5, "Yumuşak"), EqPreset(6, "Klasik"),
                        EqPreset(10, "Uzamsal ses", "Uzamsal ses ve LDAC uyumsuz; kulaklık LDAC'ı kapatmak için yeniden başlayacak."),
                    ),
                    currentPreset = 1,
                    bandsHz = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000),
                    gains = List(10) { 0f }, minDb = -8f, maxDb = 8f,
                ),
                GesturesItem(
                    id = "keys", title = "Dokunmatik kontroller",
                    info = "Kulaklık dokunuşlarına işlev atayın.",
                    gestures = listOf(
                        Gesture("Tek dokunuş", GestureSlot(1, KEY_OPTIONS, "0"), GestureSlot(2, KEY_OPTIONS, "0")),
                        Gesture("Çift dokunuş", GestureSlot(3, KEY_OPTIONS, "1"), GestureSlot(4, KEY_OPTIONS, "1")),
                        Gesture("Üç dokunuş", GestureSlot(5, KEY_OPTIONS, "4"), GestureSlot(6, KEY_OPTIONS, "3")),
                    ),
                    callGestures = listOf(
                        FixedGesture("Çift dokunuş", "Cevapla/kapat", "Cevapla/kapat"),
                        FixedGesture("Uzun bas (1,5 sn)", "Reddet", "Reddet"),
                    ),
                ),
                BalanceItem("balance", "Kanal dengesi", null, value = 0, range = 10),
                ToggleItem("game", "Oyun modu", "Düşük gecikme", on = false, warning = null),
                ToggleItem("ldac", "LDAC", "Yüksek çözünürlüklü ses", on = false,
                    warning = "LDAC açılınca kulaklık yeniden başlar; çift cihaz bağlantısı ve uzamsal ses kapanır."),
                ToggleItem("dual", "Çift cihaz bağlantısı", null, on = true,
                    warning = "Açılınca kulaklık yeniden başlar ve LDAC kapanır."),
                ToggleItem("sleep", "Uyku modu", "Tüm dokunmatik işlevler kapanır; kutuya koyunca çıkar.", on = false, warning = null),
                ChoiceItem(
                    "wear", "Takma algılama", "Kulaklığı çıkarıp taktığınızda geçerli olur.",
                    options = listOf(
                        Option("0", "Kapalı"),
                        Option("1", "Tek kulaklık çıkınca durdur, takınca devam et"),
                        Option("2", "Tek kulaklık çıkınca durdur, takınca devam etme"),
                        Option("3", "İkisi de çıkınca durdur, takınca devam et"),
                    ),
                    selected = "1",
                ),
                ChoiceItem(
                    "tone_lang", "Uyarı sesi dili", null,
                    options = listOf(Option("57513030", "İngilizce"), Option("57513031", "Çince")),
                    selected = "57513030",
                ),
                ChoiceItem(
                    "tone_vol", "Bip sesi düzeyi", null,
                    options = listOf(Option("4", "Düşük"), Option("6", "Orta"), Option("8", "Yüksek"), Option("10", "En yüksek")),
                    selected = "6",
                ),
                ChoiceItem(
                    "standby", "Bağlantı kesilince kapan", null,
                    options = listOf(
                        Option("0500", "5 dakika"), Option("0A00", "10 dakika"), Option("1E00", "30 dakika"),
                        Option("3C00", "60 dakika"), Option("FFFF", "Kapatma"),
                    ),
                    selected = "0A00",
                ),
                RenameItem("rename", "Cihazı adlandır", null, currentName = "QCY MeloBuds Pro"),
                FindItem("find", "Kulaklığımı bul", "Seçtiğiniz kulaklık yüksek sesle çalar.", false, false),
                FirmwareItem("fw", "Yazılım sürümü", "Sol 1.0.5 · Sağ 1.0.5"),
                ActionItem("defaults", "Varsayılan ayarları geri yükle",
                    null, confirm = "Lütfen her iki kulaklığı çıkarın ve birbirine yaklaştırın.", destructive = false),
                ActionItem("reset", "Sıfırla", null,
                    confirm = "Tüm eşleştirmeler silinir ve kulaklık fabrika ayarlarına döner.", destructive = true),
            ),
        )
    }
}
