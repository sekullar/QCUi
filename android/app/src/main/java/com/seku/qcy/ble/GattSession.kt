package com.seku.qcy.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import android.util.Log
import com.seku.qcy.protocol.QcyGatt
import com.seku.qcy.protocol.toHex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * QCY servisine tek bir LE GATT bağlantısı.
 * Android GATT aynı anda tek işlem kabul eder → tüm işlemler [mutex] ile sıralanır,
 * her biri callback gelene kadar (zaman aşımlı) bekler.
 */
@SuppressLint("MissingPermission")
class GattSession(private val context: Context, private val device: BluetoothDevice) {

    enum class State { Connecting, Ready, Closed }

    data class Notification(val characteristic: UUID, val value: ByteArray)

    private val _state = MutableStateFlow(State.Connecting)
    val state: StateFlow<State> = _state

    private val _notifications = MutableSharedFlow<Notification>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val notifications: SharedFlow<Notification> = _notifications

    /** Tek yazmadaki azami veri (MTU - 3). */
    @Volatile var payloadSize: Int = 20
        private set

    /** Serviste bulunan karakteristikler. */
    @Volatile var characteristics: Set<UUID> = emptySet()
        private set

    private val mutex = Mutex()
    private var gatt: BluetoothGatt? = null
    @Volatile private var pending: CompletableDeferred<Pair<Int, ByteArray?>>? = null
    private val connected = CompletableDeferred<Boolean>()
    private val servicesFound = CompletableDeferred<Boolean>()

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            Log.d(TAG, "bağlantı durumu status=$status yeni=$newState")
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                connected.complete(true)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connected.complete(false); servicesFound.complete(false)
                pending?.complete(-1 to null)
                _state.value = State.Closed
                g.close()
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            servicesFound.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) payloadSize = (mtu - 3).coerceAtLeast(20)
            pending?.complete(status to null)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            pending?.complete(status to null)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            pending?.complete(status to null)
        }

        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            pending?.complete(status to value)
        }

        @Deprecated("API < 33")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT < 33) pending?.complete(status to c.value)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            Log.d(TAG, "← ${short(c.uuid)} ${value.toHex()}")
            _notifications.tryEmit(Notification(c.uuid, value))
        }

        @Deprecated("API < 33")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) {
                val v = c.value ?: return
                Log.d(TAG, "← ${short(c.uuid)} ${v.toHex()}")
                _notifications.tryEmit(Notification(c.uuid, v))
            }
        }
    }

    /** Bağlan, servisleri bul, MTU büyüt, bildirimleri aç. Başarısızsa false. */
    suspend fun open(timeoutMs: Long = 15_000): Boolean {
        val g = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            ?: return fail("connectGatt null")
        gatt = g
        if (withTimeoutOrNull(timeoutMs) { connected.await() } != true) return fail("bağlanamadı")
        // Hızlı yanıt için yüksek öncelik (ilk kurulum boyunca)
        g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
        if (!g.discoverServices() || withTimeoutOrNull(20_000) { servicesFound.await() } != true) return fail("servis bulunamadı")
        val service = g.getService(QcyGatt.SERVICE) ?: return fail("QCY servisi yok")
        characteristics = service.characteristics.map { it.uuid }.toSet()
        Log.d(TAG, "karakteristikler: ${characteristics.joinToString { short(it) }}")

        op("mtu") { g.requestMtu(247) }
        for (c in service.characteristics) {
            if (c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) enableNotify(g, c)
        }
        _state.value = State.Ready
        return true
    }

    fun has(uuid: UUID) = uuid in characteristics

    suspend fun write(uuid: UUID, bytes: ByteArray): Boolean {
        val g = gatt ?: return false
        val c = g.getService(QcyGatt.SERVICE)?.getCharacteristic(uuid) ?: return false.also { Log.w(TAG, "yazma: ${short(uuid)} yok") }
        val noRsp = c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE == 0 &&
            c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
        val type = if (noRsp) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        Log.d(TAG, "→ ${short(uuid)} ${bytes.toHex()}")
        return op("write ${short(uuid)}") {
            if (Build.VERSION.SDK_INT >= 33) {
                g.writeCharacteristic(c, bytes, type) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                c.writeType = type
                @Suppress("DEPRECATION")
                c.value = bytes
                @Suppress("DEPRECATION")
                g.writeCharacteristic(c)
            }
        } != null
    }

    suspend fun read(uuid: UUID): ByteArray? {
        val g = gatt ?: return null
        val c = g.getService(QcyGatt.SERVICE)?.getCharacteristic(uuid) ?: return null
        if (c.properties and BluetoothGattCharacteristic.PROPERTY_READ == 0) return null
        return op("read ${short(uuid)}") { g.readCharacteristic(c) }?.second
    }

    private suspend fun enableNotify(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
        g.setCharacteristicNotification(c, true)
        val d = c.getDescriptor(QcyGatt.CCCD) ?: return
        val v = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        op("notify ${short(c.uuid)}") {
            if (Build.VERSION.SDK_INT >= 33) {
                g.writeDescriptor(d, v) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                d.value = v
                @Suppress("DEPRECATION")
                g.writeDescriptor(d)
            }
        }
    }

    /** Tek GATT işlemi: başlat, callback'i bekle. Başarısız/zaman aşımı → null. */
    private suspend fun op(name: String, start: () -> Boolean): Pair<Int, ByteArray?>? = mutex.withLock {
        if (_state.value == State.Closed) return null
        val d = CompletableDeferred<Pair<Int, ByteArray?>>()
        pending = d
        val started = try { start() } catch (e: SecurityException) { Log.w(TAG, "$name izin", e); false }
        if (!started) { pending = null; Log.w(TAG, "$name başlatılamadı"); return null }
        val r = withTimeoutOrNull(OP_TIMEOUT_MS) { d.await() }
        pending = null
        if (r == null) Log.w(TAG, "$name zaman aşımı")
        r?.takeIf { it.first == BluetoothGatt.GATT_SUCCESS }
    }

    fun close() {
        _state.value = State.Closed
        pending?.complete(-1 to null)
        gatt?.let { runCatching { it.disconnect() }; runCatching { it.close() } }
        gatt = null
    }

    private fun fail(why: String): Boolean {
        Log.w(TAG, "açılamadı: $why")
        close()
        return false
    }

    companion object {
        private const val TAG = "QcyGatt"
        private const val OP_TIMEOUT_MS = 3_000L
        fun short(u: UUID) = "%04x".format((u.mostSignificantBits ushr 32) and 0xFFFF)
    }
}
