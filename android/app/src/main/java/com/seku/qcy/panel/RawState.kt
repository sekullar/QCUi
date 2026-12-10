package com.seku.qcy.panel

import java.util.UUID

/**
 * Cihazdan gelen ham durum. Panel öğeleri kendi görünür durumlarını buradan türetir.
 * Değişmez (immutable); her güncelleme yeni kopya üretir → StateFlow ile güvenli.
 */
data class RawState(
    /** cmdId → son gelen veri (1002 bildirimleri / REQUEST yanıtları). */
    val values: Map<Int, ByteArray> = emptyMap(),
    /** 0x0D tuş tablosu: eventId → fonksiyon. */
    val keyFuncs: Map<Int, Int> = emptyMap(),
    /** Eski tip (type 1) tuş karakteristiklerinden okunan değer: karakteristik → fonksiyon byte'ı. */
    val charValues: Map<UUID, ByteArray> = emptyMap(),
    /** 0x0B EQ karakteristiği: [eqType, g0..g9, ...] */
    val eqRaw: ByteArray? = null,
    /** Uygulamanın son seçtiği EQ hazır ayarı (cihaz her zaman geri bildirmiyor). */
    val eqPreset: Int? = null,
    val eqCustomGains: List<Float>? = null,
    val ringing: Pair<Boolean, Boolean> = false to false,
) {
    fun int(cmd: Int): Int? {
        val v = values[cmd] ?: return null
        if (v.isEmpty()) return null
        return if (v.size > 1) ((v[1].toInt() and 0xFF) shl 8) or (v[0].toInt() and 0xFF) else v[0].toInt() and 0xFF
    }

    fun byte0(cmd: Int): Int? = values[cmd]?.firstOrNull()?.toInt()?.and(0xFF)

    fun hex(cmd: Int): String? = values[cmd]?.joinToString("") { "%02X".format(it) }

    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}

/** Cihaza gidecek tek yazma işlemi. */
data class GattWrite(val characteristic: UUID, val bytes: ByteArray) {
    override fun equals(other: Any?) = other is GattWrite && characteristic == other.characteristic && bytes.contentEquals(other.bytes)
    override fun hashCode() = characteristic.hashCode() * 31 + bytes.contentHashCode()
}
