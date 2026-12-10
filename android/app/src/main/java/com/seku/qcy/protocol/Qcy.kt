package com.seku.qcy.protocol

import java.util.UUID

/** QCY GATT sabitleri (bkz. qcy-app/PROTOCOL.md). */
object QcyGatt {
    private fun u(short: String) = UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")

    val SERVICE: UUID = u("a001")
    val SETTING_WRITE: UUID = u("1001")   // QCY çerçevesi yaz
    val SETTING_NOTIFY: UUID = u("1002")  // QCY çerçevesi bildirim/okuma
    val VERSION: UUID = u("0007")
    val BATTERY: UUID = u("0008")
    val EQ: UUID = u("000b")
    val BUTTONS: UUID = u("000d")
    val CCCD: UUID = u("2902")

    /** Reklam paketindeki manufacturer şirket ID'leri. */
    const val COMPANY_ID = 21020        // 0x521C
    const val COMPANY_ID_ALT = 21036    // 0x522C
    const val COMPANY_ID_JIELI = 1494   // JieLi çipli modeller (farklı protokol)
}

/** Komut kimlikleri (DataBean.CMDID_*). */
object Cmd {
    const val RESET_DEFAULT = 1
    const val CLEAR_PAIR = 2
    const val FACTORY_RESET = 3
    const val MUSIC_ACTION = 4
    const val LIGHT = 5
    const val IN_EAR = 6          // RUER: 1=açık 2=kapalı
    const val NOISE = 7
    const val VOLUME = 8
    const val LOW_LATENCY = 9     // DIYANSHI / oyun modu
    const val LISTEN = 10         // JIANTING
    const val NOISE_MODE = 12
    const val TEST_MODE = 13
    const val SLEEP = 16
    const val FIT_TEST = 17
    const val LED_MODE = 18
    const val POWER_OFF = 20
    const val BALANCE = 22
    const val ANC = 23
    const val PAIR_NAME = 24
    const val VOICE_LANG = 25
    const val TONE_VOLUME = 29
    const val STANDBY = 31
    const val MULTI_EQ = 32
    const val MULTI_EQ2 = 34
    const val LDAC = 35
    const val MULTI_DEVICE = 36
    const val KEY_FUNC = 43
    const val WEAR_DETECT = 44    // PEIDAI
    const val SPATIAL = 45
    const val BATTERY = 47
    const val VERSION = 48
    const val SYNC_TIME = 62
    const val ALARM = 63
    const val REQUEST = 0xFE
}

/** TLV: (cmdId, data). */
data class Tlv(val cmd: Int, val data: ByteArray) {
    override fun equals(other: Any?) = other is Tlv && cmd == other.cmd && data.contentEquals(other.data)
    override fun hashCode() = 31 * cmd + data.contentHashCode()
    override fun toString() = "[$cmd:${data.toHex()}]"
}

/** `FF len (cmd dlen data)*` çerçevesi. */
object QcyFrame {
    private const val SOF = 0xFF.toByte()

    fun encode(vararg tlvs: Tlv): ByteArray {
        val body = tlvs.fold(ByteArray(0)) { acc, t ->
            acc + byteArrayOf(t.cmd.toByte(), t.data.size.toByte()) + t.data
        }
        require(body.size <= 255) { "çerçeve çok uzun: ${body.size}" }
        return byteArrayOf(SOF, body.size.toByte()) + body
    }

    /** Ham TLV baytlarını (id, len, data… zaten hazır) çerçeveler; panel JSON'undaki "FF03090101" gibi hazır komutlar için gerekmez. */
    fun wrapRaw(tlvBytes: ByteArray): ByteArray = byteArrayOf(SOF, tlvBytes.size.toByte()) + tlvBytes

    fun decode(frame: ByteArray): List<Tlv> {
        if (frame.size < 4 || frame[0] != SOF || (frame[1].toInt() and 0xFF) + 2 != frame.size) return emptyList()
        val out = ArrayList<Tlv>()
        var i = 2
        while (i + 1 < frame.size) {
            val cmd = frame[i].toInt() and 0xFF
            val len = frame[i + 1].toInt() and 0xFF
            val end = i + 2 + len
            if (end > frame.size) break
            out += Tlv(cmd, frame.copyOfRange(i + 2, end))
            i = end
        }
        return out
    }

    fun single(cmd: Int, value: Int) = encode(Tlv(cmd, byteArrayOf(value.toByte())))
    fun bytes(cmd: Int, data: ByteArray) = encode(Tlv(cmd, data))
    fun request(cmd: Int) = encode(Tlv(Cmd.REQUEST, byteArrayOf(cmd.toByte())))
}

/** Hazır komut üreticileri (QCYHeadsetClient ile birebir). */
object QcyCommands {
    /** Panel cmdid int'i: mode<<16 | sub<<8 | value. (3,1,0) özel olarak (3,2,0) gönderilir. */
    fun anc(packed: Int): ByteArray {
        if (packed <= 255) return QcyFrame.single(Cmd.NOISE_MODE, packed)
        var mode = (packed shr 16) and 0xFF
        var sub = (packed shr 8) and 0xFF
        val v = packed and 0xFF
        if (mode == 3 && sub == 1 && v == 0) sub = 2
        return QcyFrame.bytes(Cmd.ANC, byteArrayOf(mode.toByte(), sub.toByte(), v.toByte()))
    }

    fun inEar(on: Boolean) = QcyFrame.single(Cmd.IN_EAR, if (on) 1 else 2)
    fun balance(v: Int) = QcyFrame.single(Cmd.BALANCE, v)
    fun light(on: Boolean) = QcyFrame.single(Cmd.LIGHT, if (on) 1 else 0)
    fun powerOff(minutes: Int) = QcyFrame.bytes(
        Cmd.POWER_OFF, byteArrayOf((minutes and 0xFF).toByte(), ((minutes shr 8) and 0xFF).toByte(), 0, 0)
    )
    fun pairName(name: String) = QcyFrame.bytes(Cmd.PAIR_NAME, name.toByteArray(Charsets.UTF_8))
    fun voiceLang(code: String) = QcyFrame.bytes(Cmd.VOICE_LANG, code.toByteArray(Charsets.US_ASCII))
    fun resetDefaults() = QcyFrame.encode(Tlv(Cmd.RESET_DEFAULT, ByteArray(0)))
    fun clearPair() = QcyFrame.encode(Tlv(Cmd.CLEAR_PAIR, ByteArray(0)))
    fun factoryReset() = QcyFrame.encode(Tlv(Cmd.FACTORY_RESET, ByteArray(0)))
    fun wearDetect(enabled: Boolean, music: Int, anc: Int) =
        QcyFrame.bytes(Cmd.WEAR_DETECT, byteArrayOf(if (enabled) 1 else 0, music.toByte(), anc.toByte()))

    /** 0x0D karakteristiğine (çerçevesiz) yazılır: [eventId, func]* */
    fun keyFunctions(map: Map<Int, Int>): ByteArray =
        map.flatMap { (k, v) -> listOf(k.toByte(), v.toByte()) }.toByteArray()

    data class EqBand(val freqHz: Int, val gainDb: Float, val q: Float, val filterType: Int = 0)

    /**
     * Parametrik EQ. cmd=MULTI_EQ (6 byte/bant) veya MULTI_EQ2 / LEFT / RIGHT (7 byte/bant, filtre tipi dahil).
     * gain ve q ×100 LE16; gain ±12.70 dB ile sınırlı.
     */
    fun parametricEq(cmd: Int, eqType: Int, masterGainDb: Float, bands: List<EqBand>): ByteArray {
        val withType = cmd != Cmd.MULTI_EQ
        val out = ArrayList<Byte>()
        out += eqType.toByte()
        out.le16((masterGainDb * 100).toInt())
        for (b in bands) {
            out.le16(b.freqHz)
            out.le16(Math.round(b.gainDb * 100).coerceIn(-1270, 1270))
            out.le16(Math.round(b.q * 100))
            if (withType) out += b.filterType.toByte()
        }
        return QcyFrame.bytes(cmd, out.toByteArray())
    }

    private fun ArrayList<Byte>.le16(v: Int) {
        add((v and 0xFF).toByte()); add(((v shr 8) and 0xFF).toByte())
    }
}

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

fun String.hexToBytes(): ByteArray {
    val s = filter { !it.isWhitespace() }
    require(s.length % 2 == 0) { "tek sayıda hex karakter: $this" }
    return ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
