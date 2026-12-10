package com.seku.qcy.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.util.Log
import com.seku.qcy.protocol.QcyAdvert
import com.seku.qcy.protocol.QcyGatt

/** Taramada görülen QCY cihazı (ham). */
data class ScanHit(
    val address: String,
    val name: String?,
    val advert: QcyAdvert,
    val rssi: Int,
    val seenAt: Long,
)

/** QCY manufacturer verisi taşıyan LE reklamlarını yakalar. JieLi (farklı protokol) cihazları atlanır. */
@SuppressLint("MissingPermission")
class QcyScanner(private val adapter: BluetoothAdapter, private val onHit: (ScanHit) -> Unit) {

    private var running = false

    private val cb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) = handle(result)
        override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach(::handle)
        override fun onScanFailed(errorCode: Int) {
            Log.w(TAG, "tarama hatası $errorCode")
            running = false
        }
    }

    private fun handle(r: ScanResult) {
        val rec = r.scanRecord ?: return
        val data = rec.getManufacturerSpecificData(QcyGatt.COMPANY_ID)
            ?: rec.getManufacturerSpecificData(QcyGatt.COMPANY_ID_ALT)
            ?: return
        val adv = QcyAdvert.parse(data) ?: return
        onHit(ScanHit(r.device.address, rec.deviceName ?: r.device.name, adv, r.rssi, System.currentTimeMillis()))
    }

    fun start(): Boolean {
        if (running) return true
        val s = adapter.bluetoothLeScanner ?: return false
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0)
            .build()
        return try {
            s.startScan(null, settings, cb); running = true; true
        } catch (e: SecurityException) {
            Log.w(TAG, "tarama izni yok", e); false
        }
    }

    fun stop() {
        if (!running) return
        running = false
        try { adapter.bluetoothLeScanner?.stopScan(cb) } catch (_: Exception) { }
    }

    companion object { private const val TAG = "QcyScan" }
}
