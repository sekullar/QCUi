package com.seku.qcy.core

/*
 * UI <-> arka uç sözleşmesi.
 *
 * Arayüz (ui/ paketi) YALNIZCA bu dosyadaki tipleri ve EarbudsController'ı kullanır.
 * BLE/protokol/sunucu ayrıntıları arka uçta kalır. Bu dosyadaki tipler değişirse
 * iki taraf birlikte güncellenir.
 */

/** Taramada görünen (henüz bağlanılmamış) bir QCY cihazı. */
data class FoundDevice(
    val id: String,              // bağlanırken kullanılacak kimlik (BLE adresi)
    val name: String,            // yayın adı, ör. "QCY MeloBuds Pro"
    val model: ModelInfo?,       // katalogda bulunduysa model bilgisi
    val battery: Battery?,       // reklam paketinden gelen pil (varsa)
    val rssi: Int,
)

/** Katalogdan gelen model bilgisi ve görseller (URL'ler internetten yüklenir). */
data class ModelInfo(
    val vendorId: Int,
    val title: String,           // ör. "QCY MeloBuds Pro"
    val leftImg: String?,
    val rightImg: String?,
    val boxImg: String?,
    val iconImg: String?,
)

data class BudBattery(val percent: Int, val charging: Boolean)

/** null alan = o parça yok / bilinmiyor (ör. kulaklık kutudayken kutu bilgisi gelir). */
data class Battery(
    val left: BudBattery?,
    val right: BudBattery?,
    val case: BudBattery?,
)

enum class ConnectionStatus { Idle, Scanning, Connecting, Connected, Disconnected, Failed }

/** Bağlı cihazın tüm durumu. */
data class DeviceState(
    val id: String,
    val name: String,                // kullanıcının verdiği/yayınlanan ad
    val model: ModelInfo?,
    val battery: Battery?,
    val firmwareLeft: String?,
    val firmwareRight: String?,
    val panel: List<PanelItem>,      // modele göre sunucudan gelen özellikler, sıralı
)

data class AppState(
    val status: ConnectionStatus = ConnectionStatus.Idle,
    val found: List<FoundDevice> = emptyList(),
    val device: DeviceState? = null,
    val error: String? = null,       // kullanıcıya gösterilecek kısa hata (varsa)
    val busy: Boolean = false,       // bir komut gönderiliyor
    /** En son bağlanılan cihaz (uygulama yeniden açılsa da kalır). Bağlanıyor/koptu ekranlarında ad+görsel için;
     *  "Yeniden bağlan" → controller.connect(lastDevice.id). battery/rssi burada anlamsız (null/0). */
    val lastDevice: FoundDevice? = null,
)

/* ---------------- Panel bileşenleri ----------------
 * Her model farklı bir alt küme gösterir. Arayüz bilinmeyen tipi (Unsupported) gizleyebilir.
 * Her öğenin `id`'si o cihaz için kararlıdır; eylemlerde bu id geri gönderilir.
 */
sealed interface PanelItem {
    val id: String
    val title: String
    val info: String?   // açıklama metni (düz metin, HTML temizlenmiş)
}

/** Seçenek listesinden biri seçilir (uyarı sesi dili, bip seviyesi, otomatik kapanma, takma algılama…). */
data class ChoiceItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val options: List<Option>,
    val selected: String?,          // seçili Option.value, bilinmiyorsa null
) : PanelItem

data class Option(val value: String, val label: String, val description: String? = null)

/** Aç/kapa anahtarı (oyun modu, LDAC, çift cihaz, uyku modu, kulak algılama…). */
data class ToggleItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val on: Boolean?,               // null = durum bilinmiyor
    val warning: String?,           // değiştirmeden önce gösterilecek uyarı (ör. "yeniden başlatır")
) : PanelItem

/** Tek seferlik komut (varsayılanlara dön, eşleştirmeleri temizle, sıfırla). */
data class ActionItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val confirm: String?,           // onay metni; null değilse önce onay iste
    val destructive: Boolean,
) : PanelItem

/** Gürültü kontrolü: modlar (ANC / Şeffaf / Normal …) ve moda ait alt sahneler. */
data class AncItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val modes: List<AncMode>,
    val currentMode: Int?,          // modes indeksi
    val currentScene: Int?,         // seçili modun scenes indeksi
) : PanelItem

data class AncMode(
    val label: String,
    val kind: AncKind,
    val scenes: List<AncScene>,     // boş olabilir
)

enum class AncKind { NoiseCancelling, Transparency, Off, Other }

data class AncScene(val label: String, val description: String?)

/** Ekolayzır: hazır ayarlar + özel bant kazançları. */
data class EqItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val presets: List<EqPreset>,
    val currentPreset: Int?,        // EqPreset.id; CUSTOM_PRESET = özel ayar
    val bandsHz: List<Int>,         // ör. 31,62,…,16000
    val gains: List<Float>,         // bandsHz ile aynı uzunluk, dB
    val minDb: Float,
    val maxDb: Float,
) : PanelItem {
    companion object { const val CUSTOM_PRESET = -1 }
}

data class EqPreset(val id: Int, val label: String, val warning: String? = null)

/** Kanal dengesi: -range..+range (negatif = sol). */
data class BalanceItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val value: Int?,
    val range: Int,
) : PanelItem

/** Dokunmatik kontroller: hareket × taraf → işlev. */
data class GesturesItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val gestures: List<Gesture>,
    val callGestures: List<FixedGesture>,   // çağrı sırasında (değiştirilemez, bilgi amaçlı)
) : PanelItem

data class Gesture(
    val label: String,                      // "Tek dokunuş", "Çift dokunuş", "Uzun bas"…
    val left: GestureSlot?,
    val right: GestureSlot?,
)

data class GestureSlot(
    val slotId: Int,                        // eylemde geri gönderilir
    val options: List<Option>,
    val selected: String?,
)

data class FixedGesture(val label: String, val left: String?, val right: String?)

/** Cihaz adını değiştirme. */
data class RenameItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val currentName: String?,
    val maxBytes: Int = 30,
) : PanelItem

/** Kulaklığımı bul: seçilen kulaklık ses çalar. */
data class FindItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val ringingLeft: Boolean,
    val ringingRight: Boolean,
) : PanelItem

/** Firmware bilgisi / güncelleme (şimdilik yalnızca bilgi). */
data class FirmwareItem(
    override val id: String,
    override val title: String,
    override val info: String?,
) : PanelItem

/** Arka ucun henüz desteklemediği bileşen. Arayüz gizleyebilir veya soluk gösterebilir. */
data class UnsupportedItem(
    override val id: String,
    override val title: String,
    override val info: String?,
    val rawType: String,
) : PanelItem

/* ---------------- Eylemler ---------------- */
sealed interface PanelAction {
    data class SetToggle(val itemId: String, val on: Boolean) : PanelAction
    data class SelectChoice(val itemId: String, val value: String) : PanelAction
    data class RunAction(val itemId: String) : PanelAction
    data class SetAnc(val itemId: String, val mode: Int, val scene: Int?) : PanelAction
    data class SelectEqPreset(val itemId: String, val presetId: Int) : PanelAction
    /** Kaydırma bitince gönder (sürüklerken değil). */
    data class SetEqGains(val itemId: String, val gains: List<Float>) : PanelAction
    data class SetBalance(val itemId: String, val value: Int) : PanelAction
    data class SetGesture(val itemId: String, val slotId: Int, val value: String) : PanelAction
    data class Rename(val itemId: String, val name: String) : PanelAction
    data class Ring(val itemId: String, val left: Boolean, val right: Boolean) : PanelAction
}
