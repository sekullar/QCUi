package com.seku.qcy.widget

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.seku.qcy.protocol.QcyAdvert
import com.seku.qcy.protocol.QcyGatt

/**
 * Uygulama kapalıyken pil takibi: sistem, QCY reklamlarını düşük güçte tarar ve
 * eşleşmeleri [AdvertReceiver]'a iletir (PendingIntent taraması; süreç ölse de sürer).
 * Bağlantı kurulmaz; kulaklık reklamında zaten sol/sağ/kutu pili var.
 * Yalnızca en az bir widget varken çalışır.
 */
@SuppressLint("MissingPermission")
object BackgroundScan {
    private const val TAG = "QcyBgScan"

    private fun scanner(ctx: Context): BluetoothLeScanner? {
        if (Build.VERSION.SDK_INT >= 31 &&
            ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) return null
        val ad = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return null
        if (!ad.isEnabled) return null
        return ad.bluetoothLeScanner
    }

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, AdvertReceiver::class.java),
        // Sistem sonuçları intent'e eklediği için MUTABLE olmalı
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

    /** Widget varsa taramayı (yeniden) kurar, yoksa durdurur. Tekrar çağırmak güvenli. */
    fun ensure(ctx: Context) {
        val app = ctx.applicationContext
        if (!Widgets.anyPlaced(app)) { stop(app); return }
        val s = scanner(app) ?: return
        val filters = listOf(QcyGatt.COMPANY_ID, QcyGatt.COMPANY_ID_ALT).map {
            ScanFilter.Builder().setManufacturerData(it, ByteArray(0)).build()
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
            .setReportDelay(0)
            .build()
        try {
            val r = s.startScan(filters, settings, pending(app))
            Log.d(TAG, "arka plan taraması kuruldu ($r)")
        } catch (e: Exception) {
            Log.w(TAG, "arka plan taraması kurulamadı", e)
        }
    }

    fun stop(ctx: Context) {
        try { scanner(ctx)?.stopScan(pending(ctx)) } catch (_: Exception) { }
    }
}

/** Arka plan tarama sonuçları: kayıtlı kulaklığın reklamındaki pili widget'a yazar. */
class AdvertReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val results: List<ScanResult> = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableArrayListExtra(BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT, ScanResult::class.java).orEmpty()
        else @Suppress("DEPRECATION") intent.getParcelableArrayListExtra<ScanResult>(BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT).orEmpty()
        if (results.isEmpty()) return

        val saved = ctx.getSharedPreferences("qcy", Context.MODE_PRIVATE).getString("last_device", null) ?: return
        val r = results.lastOrNull { it.device.address == saved } ?: return
        val rec = r.scanRecord ?: return
        val data = rec.getManufacturerSpecificData(QcyGatt.COMPANY_ID)
            ?: rec.getManufacturerSpecificData(QcyGatt.COMPANY_ID_ALT) ?: return
        val adv = QcyAdvert.parse(data) ?: return
        val b = adv.battery
        if (b.left == null && b.right == null && b.case == null) return

        val now = System.currentTimeMillis()
        val changed = WidgetStore.update(ctx) { w ->
            // Değer aynıysa saati de her reklamda yazma (gereksiz widget çizimi olmasın); 5 dk'da bir tazele
            if (w.battery == b && now - w.batteryAt < 5 * 60_000) w
            else w.copy(battery = b, batteryAt = now)
        }
        if (changed) Widgets.updateAll(ctx)
    }
}

/** Açılışta / güncellemede / kulaklık telefona bağlanınca arka plan taramasını yeniden kurar. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                BackgroundScan.ensure(ctx)
                Widgets.updateAll(ctx)
            }
        }
    }
}
