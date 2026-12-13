package com.seku.qcy.widget

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.seku.qcy.QcyHub
import com.seku.qcy.R
import com.seku.qcy.core.AncItem
import com.seku.qcy.core.ConnectionStatus
import com.seku.qcy.core.PanelAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Widget düğmelerinin işini yapan kısa ömürlü ön plan servisi.
 * Gerekirse kayıtlı kulaklığa bağlanır, komutu gönderir, bir süre boşta bekler (art arda basışlar
 * anında olsun diye) ve kapanır. Bağlantı [QcyHub] ile uygulamayla paylaşılır.
 */
class WidgetActionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var work: Job? = null
    private var stopJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        when (intent?.action) {
            ACTION_ANC -> {
                val mode = intent.getIntExtra(EXTRA_MODE, -1)
                if (mode >= 0) setAnc(mode)
            }
            else -> scheduleStop(0)
        }
        return START_NOT_STICKY
    }

    private fun setAnc(mode: Int) {
        stopJob?.cancel()
        // İyimser: widget seçimi hemen göstersin
        if (WidgetStore.update(this) { it.copy(ancPending = mode, error = null) }) Widgets.updateAll(this)

        work?.cancel()
        QcyHub.hold()
        work = scope.launch {
            val ok = try {
                withTimeoutOrNull(12_000) { sendAnc(mode) } ?: false
            } catch (e: Exception) {
                Log.w(TAG, "ANC gönderilemedi", e); false
            }
            if (!ok) {
                WidgetStore.update(this@WidgetActionService) { it.copy(ancPending = null, error = "Kulaklığa ulaşılamadı") }
                Widgets.updateAll(this@WidgetActionService)
            }
            QcyHub.unhold(IDLE_MS)
            scheduleStop(IDLE_MS)
        }
    }

    /** Bağlantıyı sağlar ve ANC modunu gönderir. */
    private suspend fun sendAnc(mode: Int): Boolean {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return false
        val c = QcyHub.controller(this)
        val st = c.state.value
        if (st.status != ConnectionStatus.Connected || st.device == null) {
            val id = c.savedDeviceId() ?: return false
            if (st.status != ConnectionStatus.Connecting) c.connect(id)
            val s = c.state.first { it.status == ConnectionStatus.Connected || it.status == ConnectionStatus.Failed }
            if (s.status == ConnectionStatus.Failed) return false
        }
        // Panel ve mevcut ANC durumu gelsin
        val anc = c.state.first { s -> s.device?.panel?.any { it is AncItem } == true || s.status != ConnectionStatus.Connected }
            .device?.panel?.firstNotNullOfOrNull { it as? AncItem } ?: return false
        if (mode !in anc.modes.indices) return false
        val scene = if (anc.currentMode == mode) anc.currentScene else null
        c.clearError()
        c.perform(PanelAction.SetAnc(anc.id, mode, scene))
        // Yazma bitsin (busy önce true olur, sonra false)
        delay(150)
        c.state.first { !it.busy }
        return c.state.value.error == null
    }

    private fun scheduleStop(ms: Long) {
        stopJob?.cancel()
        stopJob = scope.launch {
            delay(ms)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Kulaklık bağlantısı", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Widget'tan ayar değiştirilirken kısa süre görünür"
                setShowBadge(false)
            })
        }
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_qcui)
            .setContentTitle("Kulaklığa ayar gönderiliyor")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        else startForeground(NOTIF_ID, n)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "QcyWidgetSvc"
        private const val CHANNEL = "qcy_widget_action"
        private const val NOTIF_ID = 42
        private const val IDLE_MS = 20_000L
        const val ACTION_ANC = "com.seku.qcy.widget.ANC"
        const val EXTRA_MODE = "mode"

        fun ancIntent(ctx: Context, mode: Int) =
            Intent(ctx, WidgetActionService::class.java).setAction(ACTION_ANC).putExtra(EXTRA_MODE, mode)
    }
}
