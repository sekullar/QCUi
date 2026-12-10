package com.seku.qcy.protocol

import com.seku.qcy.core.Battery
import com.seku.qcy.core.BudBattery

/** BLE reklamındaki QCY manufacturer verisi (Devicebind.refreshInfoFromAVData). */
data class QcyAdvert(
    val vendorId: Int,
    val colorIndex: Int,
    val battery: Battery,
    val classicMac: String,
    val otherMac: String,
) {
    companion object {
        fun parse(raw: ByteArray): QcyAdvert? {
            if (raw.size < 8) return null
            val b = if (raw.size >= 24) raw else raw.copyOf(24)
            fun u(i: Int) = b[i].toInt() and 0xFF
            fun mac(vararg idx: Int) = idx.joinToString(":") { "%02X".format(u(it)) }

            var vendor = (u(0) shl 8) or u(1)
            if (vendor and 0xFF00 == 0) vendor += 0x4D00
            val classic = mac(12, 11, 13, 16, 15, 14)
            val other = mac(19, 18, 20, 23, 22, 21).let { if (it == "00:00:00:00:00:00") classic else it }
            return QcyAdvert(
                vendorId = vendor,
                colorIndex = (u(3) and 0x0E) shr 1,
                battery = Battery(bud(u(5)), bud(u(6)), bud(u(7))),
                classicMac = classic,
                otherMac = other,
            )
        }

        /** bit7 = şarj, bit0..6 = yüzde; 0 veya >100 = bilinmiyor/yok. */
        fun bud(v: Int): BudBattery? {
            val pct = v and 0x7F
            if (pct == 0 || pct > 100) return null
            return BudBattery(pct, (v and 0x80) != 0)
        }
    }
}
