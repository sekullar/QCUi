package com.seku.qcy.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.util.Log
import com.seku.qcy.core.AppState
import com.seku.qcy.core.Battery
import com.seku.qcy.core.ConnectionStatus
import com.seku.qcy.core.DeviceState
import com.seku.qcy.core.EarbudsController
import com.seku.qcy.core.FoundDevice
import com.seku.qcy.core.PanelAction
import com.seku.qcy.panel.Catalog
import com.seku.qcy.panel.LocalEffect
import com.seku.qcy.panel.PanelEngine
import com.seku.qcy.panel.RawState
import com.seku.qcy.protocol.QcyAdvert
import com.seku.qcy.protocol.QcyFrame
import com.seku.qcy.protocol.QcyGatt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

/** Gerçek BLE uygulaması. Tüm durum tek StateFlow'da; UI yalnızca okur. */
@SuppressLint("MissingPermission")
class RealEarbudsController(context: Context) : EarbudsController {

    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
    private val catalog = Catalog(app)
    private val prefs = app.getSharedPreferences("qcy", Context.MODE_PRIVATE)
    private val ring = RingPlayer()
    private val lang = Locale.getDefault().language.ifBlank { "tr" }

    private val _state = MutableStateFlow(AppState(lastDevice = savedDevice()))
    override val state: StateFlow<AppState> = _state

    private fun savedDevice(): FoundDevice? {
        val id = prefs.getString(KEY_LAST, null) ?: return null
        val vid = prefs.getInt(KEY_VENDOR, 0)
        val m = catalog.model(vid)
        return FoundDevice(id, prefs.getString(KEY_NAME, null) ?: m?.title ?: "QCY", m, null, 0)
    }

    private val hits = LinkedHashMap<String, ScanHit>()
    private val scanner = QcyScanner(adapter) { hit -> scope.launch { onHit(hit) } }

    // Bağlı cihaz oturumu
    private var session: GattSession? = null
    private var sessionJobs = mutableListOf<Job>()
    private var engine: PanelEngine? = null
    private var raw = RawState()
    private var vendorId = 0
    private var fwLeft: String? = null
    private var fwRight: String? = null
    private var battery: Battery? = null
    private var deviceName: String = ""
    private var deviceId: String = ""
    private val sendLock = Mutex()

    // ------------------------------------------------------------------ tarama

    override fun startScan() {
        if (adapter == null || !adapter.isEnabled) {
            _state.update { it.copy(status = ConnectionStatus.Failed, error = "Bluetooth kapalı") }
            return
        }
        hits.clear()
        val ok = scanner.start()
        _state.update {
            if (ok) it.copy(status = if (it.status == ConnectionStatus.Connected) it.status else ConnectionStatus.Scanning, found = emptyList())
            else it.copy(status = ConnectionStatus.Failed, error = "Tarama başlatılamadı (izinleri kontrol edin)")
        }
        // Pil tasarrufu: 30 sn sonra kendiliğinden dur
        scope.launch {
            delay(30_000)
            if (_state.value.status == ConnectionStatus.Scanning) stopScan()
        }
    }

    override fun stopScan() {
        scanner.stop()
        _state.update { if (it.status == ConnectionStatus.Scanning) it.copy(status = ConnectionStatus.Idle) else it }
    }

    private fun onHit(hit: ScanHit) {
        hits[hit.address] = hit
        // Bağlıyken reklamdaki pil, karakteristikten gelen yoksa kullanılır
        if (hit.address == deviceId && battery == null) { battery = hit.advert.battery; publishDevice() }
        _state.update { s -> s.copy(found = hits.values.sortedByDescending { it.rssi }.map(::toFound)) }
        // Daha önce bağlanılan cihaz görüldüyse otomatik bağlan
        val saved = prefs.getString(KEY_LAST, null)
        val st = _state.value.status
        if (hit.address == saved && st == ConnectionStatus.Scanning) connect(hit.address)
    }

    private fun toFound(h: ScanHit): FoundDevice {
        val m = catalog.model(h.advert.vendorId)
        return FoundDevice(h.address, h.name?.removeSuffix("-APP")?.trim() ?: m?.title ?: "QCY", m, h.advert.battery, h.rssi)
    }

    // ------------------------------------------------------------------ bağlantı

    override fun connect(deviceId: String) {
        val st = _state.value.status
        if (st == ConnectionStatus.Connecting || (st == ConnectionStatus.Connected && this.deviceId == deviceId)) return
        scanner.stop()
        teardown()
        val hit = hits[deviceId]
        this.deviceId = deviceId
        vendorId = hit?.advert?.vendorId ?: prefs.getInt(KEY_VENDOR, 0)
        deviceName = hit?.name?.removeSuffix("-APP")?.trim() ?: prefs.getString(KEY_NAME, null) ?: catalog.model(vendorId)?.title ?: "QCY"
        battery = hit?.advert?.battery
        raw = RawState(); fwLeft = null; fwRight = null
        _state.update { it.copy(status = ConnectionStatus.Connecting, error = null) }

        val dev = runCatching { adapter.getRemoteDevice(deviceId) }.getOrNull()
        if (dev == null) { failConnect("Geçersiz cihaz adresi"); return }
        val s = GattSession(app, dev)
        session = s
        scope.launch {
            val ok = s.open()
            if (session !== s) return@launch
            if (!ok) { failConnect("Kulaklığa bağlanılamadı. Kulaklık kutudan çıkmış ve yakında mı?"); return@launch }
            prefs.edit().putString(KEY_LAST, deviceId).putInt(KEY_VENDOR, vendorId).putString(KEY_NAME, deviceName).apply()
            _state.update { it.copy(lastDevice = savedDevice()) }
            engine = catalog.panelNow(vendorId)?.let { PanelEngine(it, vendorId, lang) }
            sessionJobs += scope.launch { s.notifications.collect(::onNotify) }
            sessionJobs += scope.launch {
                s.state.collect { if (it == GattSession.State.Closed && session === s) onDisconnected() }
            }
            _state.update { it.copy(status = ConnectionStatus.Connected) }
            publishDevice()
            initialReads(s)
            // Firmware öğrenildikten sonra sunucudan güncel paneli dene
            launchPanelRefresh()
        }
    }

    override fun disconnect() {
        prefs.edit().remove(KEY_LAST).apply()   // kullanıcı ayırdı → otomatik bağlanma yok
        teardown()
        _state.update { it.copy(status = ConnectionStatus.Disconnected, device = null, lastDevice = null) }
    }

    /**
     * Arka planda kimse kullanmıyorken GATT'ı bırakır; kayıtlı cihaz unutulmaz
     * (uygulama açılınca Idle → tarama → otomatik bağlanma).
     */
    fun releaseQuietly() {
        if (session == null && _state.value.status != ConnectionStatus.Connecting) return
        Log.i(TAG, "boşta, bağlantı bırakılıyor")
        scanner.stop()
        teardown()
        _state.update { it.copy(status = ConnectionStatus.Idle, device = null, busy = false) }
    }

    /** Kayıtlı (son bağlanılan) cihazın adresi. */
    fun savedDeviceId(): String? = prefs.getString(KEY_LAST, null)

    private fun teardown() {
        ring.stop()
        sessionJobs.forEach { it.cancel() }; sessionJobs.clear()
        session?.close(); session = null
        engine = null
    }

    private fun failConnect(msg: String) {
        teardown()
        _state.update { it.copy(status = ConnectionStatus.Failed, error = msg, device = null) }
    }

    private fun onDisconnected() {
        Log.i(TAG, "bağlantı koptu")
        teardown()
        _state.update { it.copy(status = ConnectionStatus.Disconnected, device = null) }
    }

    // ------------------------------------------------------------------ okuma

    private suspend fun initialReads(s: GattSession) {
        s.read(QcyGatt.VERSION)?.let(::onVersion)
        s.read(QcyGatt.BATTERY)?.let(::onBattery)
        readPanelState(s)
    }

    private suspend fun readPanelState(s: GattSession) {
        val e = engine ?: return
        val r = e.reads
        for (c in r.readChars) {
            if (!s.has(c)) continue
            s.read(c)?.let { onCharValue(c, it) }
        }
        for (cmd in r.requestCmds + MAX_EQ_COUNT) {
            s.write(QcyGatt.SETTING_WRITE, QcyFrame.request(cmd))
        }
    }

    override fun refresh() {
        val s = session ?: return
        scope.launch {
            _state.update { it.copy(busy = true) }
            s.read(QcyGatt.BATTERY)?.let(::onBattery)
            readPanelState(s)
            _state.update { it.copy(busy = false) }
        }
    }

    private fun launchPanelRefresh() {
        val v = vendorId
        scope.launch {
            val fresh = catalog.refreshPanel(v, fwLeft) ?: return@launch
            if (vendorId != v || session == null) return@launch
            engine = PanelEngine(fresh, v, lang)
            publishDevice()
            session?.let { readPanelState(it) }
        }
    }

    private fun onNotify(n: GattSession.Notification) = onCharValue(n.characteristic, n.value)

    private fun onCharValue(c: java.util.UUID, v: ByteArray) {
        when (c) {
            QcyGatt.SETTING_NOTIFY -> {
                val tlvs = QcyFrame.decode(v)
                if (tlvs.isEmpty()) return
                raw = raw.copy(values = raw.values + tlvs.associate { it.cmd to it.data })
            }
            QcyGatt.BATTERY -> { onBattery(v); return }
            QcyGatt.VERSION -> { onVersion(v); return }
            QcyGatt.EQ -> raw = raw.copy(eqRaw = v)
            QcyGatt.BUTTONS -> {
                val m = HashMap(raw.keyFuncs)
                var i = 0
                while (i + 1 < v.size) { m[v[i].toInt()] = v[i + 1].toInt() and 0xFF; i += 2 }
                raw = raw.copy(keyFuncs = m)
            }
            else -> raw = raw.copy(charValues = raw.charValues + (c to v))
        }
        publishDevice()
    }

    private fun onBattery(v: ByteArray) {
        if (v.size < 3) return
        battery = Battery(QcyAdvert.bud(v[0].toInt() and 0xFF), QcyAdvert.bud(v[1].toInt() and 0xFF), QcyAdvert.bud(v[2].toInt() and 0xFF))
        publishDevice()
    }

    private fun onVersion(v: ByteArray) {
        fun ver(o: Int) = if (v.size >= o + 3) "${v[o].toInt() and 0xFF}.${v[o + 1].toInt() and 0xFF}.${v[o + 2].toInt() and 0xFF}" else null
        fwLeft = ver(0); fwRight = ver(3)
        publishDevice()
    }

    // ------------------------------------------------------------------ yazma

    override fun perform(action: PanelAction) {
        val e = engine ?: return
        val s = session ?: return
        val ctx = PanelEngine.SendContext(s.payloadSize, fwLeft, raw.int(MAX_EQ_COUNT))
        val before = raw
        val eff = e.handle(action, raw, ctx) ?: return
        eff.raw?.let { raw = it }
        when (val l = eff.local) {
            is LocalEffect.Ring -> ring.play(l.left, l.right)
            is LocalEffect.Renamed -> { deviceName = l.name; prefs.edit().putString(KEY_NAME, l.name).apply() }
            null -> {}
        }
        publishDevice()
        if (eff.writes.isEmpty()) return
        scope.launch {
            sendLock.withLock {
                _state.update { it.copy(busy = true) }
                var ok = true
                for (w in eff.writes) {
                    if (!s.has(w.characteristic)) { Log.w(TAG, "karakteristik yok: ${w.characteristic}"); ok = false; break }
                    // Büyük paketler (EQ) MTU'yu aşarsa gönderilemez
                    if (w.bytes.size > s.payloadSize) { Log.w(TAG, "paket MTU'dan büyük ${w.bytes.size}>${s.payloadSize}"); ok = false; break }
                    if (!s.write(w.characteristic, w.bytes)) { ok = false; break }
                }
                _state.update { it.copy(busy = false) }
                if (!ok) {
                    raw = before
                    publishDevice()
                    _state.update { it.copy(error = "Ayar kulaklığa gönderilemedi") }
                }
            }
        }
    }

    override fun clearError() = _state.update { it.copy(error = null) }

    // ------------------------------------------------------------------ yayın

    private fun publishDevice() {
        if (session == null) return
        val e = engine
        val dev = DeviceState(
            id = deviceId,
            name = deviceName,
            model = catalog.model(vendorId),
            battery = battery,
            firmwareLeft = fwLeft,
            firmwareRight = fwRight,
            panel = e?.items(raw)?.map { item ->
                if (item is com.seku.qcy.core.FirmwareItem)
                    item.copy(info = listOfNotNull(fwLeft?.let { "Sol $it" }, fwRight?.let { "Sağ $it" }).joinToString(" · ").ifBlank { null })
                else item
            } ?: emptyList(),
        )
        _state.update { it.copy(device = dev) }
    }

    companion object {
        private const val TAG = "QcyCtl"
        private const val KEY_LAST = "last_device"
        private const val KEY_VENDOR = "last_vendor"
        private const val KEY_NAME = "last_name"
        private const val MAX_EQ_COUNT = 68
    }
}
