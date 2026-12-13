package com.seku.qcy

import android.content.Context
import android.util.Log
import com.seku.qcy.ble.RealEarbudsController
import com.seku.qcy.core.AncItem
import com.seku.qcy.core.AppState
import com.seku.qcy.widget.BackgroundScan
import com.seku.qcy.widget.WidgetAncMode
import com.seku.qcy.widget.WidgetStore
import com.seku.qcy.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Uygulama genelinde TEK kulaklık bağlantısı. Arayüz ve widget'lar aynı controller'ı paylaşır;
 * böylece uygulama açıkken widget'a basmak anında çalışır, widget bağlantıyı açtıysa uygulama da onu kullanır.
 *
 * Kimse kullanmıyorsa (arayüz görünmüyor, widget işi yok) bağlantı bir süre sonra sessizce bırakılır.
 */
object QcyHub {
    private const val TAG = "QcyHub"
    private const val UI_IDLE_RELEASE_MS = 60_000L

    @Volatile private var ctl: RealEarbudsController? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var visibleUi = 0
    private var busyHolders = 0
    private var releaseJob: Job? = null

    fun controller(context: Context): RealEarbudsController =
        ctl ?: synchronized(this) {
            ctl ?: RealEarbudsController(context.applicationContext).also { c ->
                ctl = c
                val app = context.applicationContext
                scope.launch { c.state.collect { mirrorToWidgets(app, it) } }
                BackgroundScan.ensure(app)
            }
        }

    val uiVisible: Boolean get() = visibleUi > 0

    fun uiStarted() { visibleUi++; releaseJob?.cancel() }
    fun uiStopped() { visibleUi = (visibleUi - 1).coerceAtLeast(0); scheduleRelease(UI_IDLE_RELEASE_MS) }

    /** Widget servisi bağlantıyı kullanırken tutar. */
    fun hold() { busyHolders++; releaseJob?.cancel() }
    fun unhold(idleMs: Long) { busyHolders = (busyHolders - 1).coerceAtLeast(0); scheduleRelease(idleMs) }

    private fun scheduleRelease(ms: Long) {
        releaseJob?.cancel()
        releaseJob = scope.launch {
            delay(ms)
            if (visibleUi == 0 && busyHolders == 0) ctl?.releaseQuietly()
        }
    }

    /** Bağlıyken öğrenilen pil / ANC bilgisini widget deposuna yansıtır. */
    private fun mirrorToWidgets(app: Context, s: AppState) {
        val dev = s.device ?: return
        val anc = dev.panel.firstNotNullOfOrNull { it as? AncItem }
        val changed = WidgetStore.update(app) { w ->
            w.copy(
                deviceName = dev.name,
                battery = dev.battery ?: w.battery,
                batteryAt = if (dev.battery != null && dev.battery != w.battery) System.currentTimeMillis() else w.batteryAt,
                ancItemId = anc?.id ?: w.ancItemId,
                ancModes = anc?.modes?.map { WidgetAncMode(it.label, it.kind) } ?: w.ancModes,
                ancCurrent = anc?.currentMode ?: w.ancCurrent,
                ancScene = anc?.currentScene,
                // gönderim sürerken widget seçimi korunur; cihaz onaylayınca temizlenir
                ancPending = w.ancPending?.takeIf { it != anc?.currentMode && s.busy },
                error = null,
            )
        }
        if (changed) {
            Log.d(TAG, "widget güncellendi")
            Widgets.updateAll(app)
        }
    }
}
