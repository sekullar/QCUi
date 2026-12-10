package com.seku.qcy.panel

import com.seku.qcy.core.ActionItem
import com.seku.qcy.core.AncItem
import com.seku.qcy.core.AncKind
import com.seku.qcy.core.AncMode
import com.seku.qcy.core.AncScene
import com.seku.qcy.core.BalanceItem
import com.seku.qcy.core.ChoiceItem
import com.seku.qcy.core.EqItem
import com.seku.qcy.core.EqPreset
import com.seku.qcy.core.FindItem
import com.seku.qcy.core.FirmwareItem
import com.seku.qcy.core.FixedGesture
import com.seku.qcy.core.Gesture
import com.seku.qcy.core.GestureSlot
import com.seku.qcy.core.GesturesItem
import com.seku.qcy.core.Option
import com.seku.qcy.core.PanelAction
import com.seku.qcy.core.PanelItem
import com.seku.qcy.core.RenameItem
import com.seku.qcy.core.ToggleItem
import com.seku.qcy.core.UnsupportedItem
import com.seku.qcy.protocol.Cmd
import com.seku.qcy.protocol.QcyCommands
import com.seku.qcy.protocol.QcyFrame
import com.seku.qcy.protocol.QcyGatt
import com.seku.qcy.protocol.hexToBytes
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Bir eylemin sonucu: cihaza gidecek yazmalar + iyimser yeni ham durum + yerel yan etki. */
data class Effect(
    val writes: List<GattWrite> = emptyList(),
    val raw: RawState? = null,
    val local: LocalEffect? = null,
)

sealed interface LocalEffect {
    data class Ring(val left: Boolean, val right: Boolean) : LocalEffect
    data class Renamed(val name: String) : LocalEffect
}

/** Bağlanınca durum okumak için yapılacak istekler. */
data class Reads(val requestCmds: Set<Int>, val readChars: Set<UUID>)

/**
 * Sunucu panel JSON'u (controlPanel) → PanelItem listesi + komutlar.
 * Resmi uygulamanın ControlpanelJSONManager + ilgili ekranlarının davranışı izlenmiştir.
 */
class PanelEngine(
    panel: JSONObject,
    private val vendorId: Int,
    private val languageCode: String = "tr",
) {
    private val defs: List<Def>

    init {
        val out = ArrayList<Def>()
        val layouts = panel.optJSONArray("layouts") ?: JSONArray()
        var n = 0
        for (i in 0 until layouts.length()) {
            val L = layouts.optJSONObject(i) ?: continue
            val type = L.optString("type").toIntOrNull() ?: continue
            n++
            parse(type, L, "L$n")?.let { out += it }
        }
        // Ana ekran önceliği: gürültü → EQ → dokunmatik → geri kalanı sunucu sırasında
        defs = out.sortedBy { d ->
            when (d) {
                is AncScenesDef, is AncSimpleDef -> 0
                is EqDef -> 1
                is KeysDef, is OldKeysDef -> 2
                else -> 3
            }
        }
    }

    val reads: Reads
        get() = Reads(
            requestCmds = defs.flatMap { it.requestCmds }.toSet(),
            readChars = defs.flatMap { it.readChars }.toSet(),
        )

    /** Gönderim sırasında gereken bağlantı bilgisi. */
    data class SendContext(val payloadSize: Int, val firmware: String?, val maxEqCount: Int?)

    // ------------------------------------------------------------------ ayrıştırma

    private fun parse(type: Int, L: JSONObject, id: String): Def? = when (type) {
        9 -> AncScenesDef(id, L)
        6 -> AncSimpleDef(id, L, "cmdid")
        11 -> AncSimpleDef(id, L, "ancindex")
        2 -> EqDef(id, L)
        10, 14 -> KeysDef(id, L, type)
        1 -> OldKeysDef(id, L)
        8 -> BalanceDef(id, L)
        3 -> FindDef(id, L)
        101 -> RenameDef(id, L)
        102 -> PowerOffDef(id, L)
        103 -> SingleMapChoiceDef(id, L, Cmd.TONE_VOLUME)
        104 -> WearDef(id, L)
        1000 -> HexMapChoiceDef(id, L)
        1001 -> if (languageVisible(L)) KeyListChoiceDef(id, L) else null
        111, 116 -> SubItemChoiceDef(id, L)
        112 -> BytesToggleDef(id, L)
        113 -> SingleToggleDef(id, L)
        4 -> ListDef(id, L)
        13, 20 -> null   // yalnızca okuma talimatı / ses seviyesi (sistemde zaten var)
        else -> GenericDef(id, L, type)
    }

    /** Resmi uygulama `languages` alanı doluysa ve cihaz dilini içermiyorsa öğeyi gizler. */
    private fun languageVisible(L: JSONObject): Boolean {
        val langs = L.optString("languages")
        return langs.isEmpty() || langs.contains(languageCode)
    }

    // ------------------------------------------------------------------ tanımlar

    private sealed class Def(val id: String, val L: JSONObject) {
        open val requestCmds: List<Int> get() = listOfNotNull(cmdId())
        open val readChars: List<UUID> get() = emptyList()
        abstract fun render(raw: RawState): PanelItem
        abstract fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect?

        val title: String get() = L.optString("name").ifBlank { L.optString("title") }.trim()
        val info: String? get() = cleanHtml(L.optString("info").ifBlank { L.optString("desc").ifBlank { L.optString("msg") } })
        fun cmdId(): Int? = L.optString("cmdid").toIntOrNull()?.takeIf { it > 0 }
        fun write(bytes: ByteArray, char: UUID = QcyGatt.SETTING_WRITE) = GattWrite(char, bytes)
        fun withValue(raw: RawState, cmd: Int, v: ByteArray) = raw.copy(values = raw.values + (cmd to v))
    }

    /** type 9: modlar + alt sahneler, cmdid = mode<<16 | sub<<8 | value. */
    private inner class AncScenesDef(id: String, L: JSONObject) : Def(id, L) {
        inner class M(val label: String, val kind: AncKind, val start: Int, val end: Int, val def: Int, val scenes: List<S>)
        inner class S(val label: String, val desc: String?, val start: Int, val end: Int, val def: Int)

        private val modes: List<M> = L.optJSONArray("modes").objects().map { m ->
            val start = m.optInt("startcmdid")
            val end = m.optInt("endcmdid", start)
            val scenes = m.optJSONArray("items").objects().map { s ->
                val ss = s.optInt("startcmdid")
                val se = s.optInt("endcmdid", ss)
                S(s.optString("name").trim(), s.optString("describe").ifBlank { null }, ss, se, s.optInt("defaultcmd", se))
            }
            M(m.optString("name").trim(), kindOf(m.optInt("viewtype"), (start shr 16) and 0xFF, m.optString("name")),
                start, end, m.optInt("defaultcmd", start), scenes)
        }

        override val requestCmds get() = listOf(Cmd.ANC)

        private fun current(raw: RawState): Int? {
            val v = raw.values[Cmd.ANC]
            if (v != null && v.size >= 3) return ((v[0].toInt() and 0xFF) shl 16) or ((v[1].toInt() and 0xFF) shl 8) or (v[2].toInt() and 0xFF)
            return raw.byte0(Cmd.NOISE_MODE)
        }

        override fun render(raw: RawState): PanelItem {
            val cur = current(raw)
            // Önce sahne aralığına tam uyan modu ara (Uyarlanabilir sahnesi mod aralığının dışında kalabiliyor)
            var mi = modes.indexOfFirst { m -> cur != null && m.scenes.any { cur in it.start..it.end } }
            if (mi < 0) mi = modes.indexOfFirst { cur != null && cur in it.start..it.end }
            val si = if (mi >= 0 && cur != null) modes[mi].scenes.indexOfFirst { cur in it.start..it.end } else -1
            return AncItem(
                id, title.ifBlank { "Gürültü kontrolü" }, info,
                modes.map { m -> AncMode(m.label, m.kind, m.scenes.map { AncScene(it.label, it.desc) }) },
                currentMode = mi.takeIf { it >= 0 }, currentScene = si.takeIf { it >= 0 },
            )
        }

        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetAnc) return null
            val m = modes.getOrNull(action.mode) ?: return null
            val packed = action.scene?.let { m.scenes.getOrNull(it)?.def } ?: m.def
            val bytes = QcyCommands.anc(packed)
            val newRaw = withValue(raw, Cmd.ANC, byteArrayOf((packed shr 16).toByte(), (packed shr 8).toByte(), packed.toByte()))
            return Effect(listOf(write(bytes)), newRaw)
        }
    }

    /** type 6 / 11: basit ANC modları (NOISE_MODE tek byte). */
    private inner class AncSimpleDef(id: String, L: JSONObject, key: String) : Def(id, L) {
        private val modes = L.optJSONArray("modes").objects().map { it.optString("name").trim() to it.optInt(key) }
        override val requestCmds get() = listOf(Cmd.NOISE_MODE)

        override fun render(raw: RawState): PanelItem {
            val cur = raw.byte0(Cmd.NOISE_MODE)
            return AncItem(
                id, title.ifBlank { "Gürültü kontrolü" }, info,
                modes.map { (n, c) -> AncMode(n, kindOf(0, c, n), emptyList()) },
                currentMode = modes.indexOfFirst { it.second == cur }.takeIf { it >= 0 }, currentScene = null,
            )
        }

        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetAnc) return null
            val c = modes.getOrNull(action.mode)?.second ?: return null
            return Effect(listOf(write(QcyCommands.anc(c))), withValue(raw, Cmd.NOISE_MODE, byteArrayOf(c.toByte())))
        }
    }

    /** type 2: ekolayzır. */
    private inner class EqDef(id: String, L: JSONObject) : Def(id, L) {
        private val freqs = parseFreqs(L.optString("freq"))
        private val qs = L.optString("q").floats()
        private val types = L.optString("iitType").ints()
        private val multi = qs.isNotEmpty() && freqs.isNotEmpty()
        private val minDb = -L.optDouble("mindb", 8.0).toFloat().let { kotlin.math.abs(it) }
        private val maxDb = L.optDouble("maxdb", 8.0).toFloat()
        private val char = L.optString("character").toUuidOr(QcyGatt.EQ)

        inner class P(val id: Int, val label: String, val warning: String?, val master: Float,
                      val freqs: List<Int>, val qs: List<Float>, val gains: List<Float>, val types: List<Int>)

        private val presets: List<P> = L.optJSONArray("sys_eq").objects().map { p ->
            val pf = parseFreqs(p.optString("freq")).ifEmpty { freqs }
            P(
                p.optInt("id"), p.optString("name").trim(),
                cleanHtml(p.optString("alarmMsg")),
                p.optDouble("mastergain", 0.0).toFloat(),
                pf, p.optString("q").floats().ifEmpty { qs },
                p.optString("eqs").floats(), p.optString("iitType").ints().ifEmpty { types },
            )
        }

        override val requestCmds get() = if (multi) listOf(Cmd.MULTI_EQ2) else emptyList()
        override val readChars get() = listOf(char)

        override fun render(raw: RawState): PanelItem {
            val eqType = raw.eqRaw?.firstOrNull()?.toInt()?.and(0xFF)
            val cmdType = raw.byte0(Cmd.MULTI_EQ2) ?: raw.byte0(Cmd.MULTI_EQ)
            val known = raw.eqPreset ?: (cmdType ?: eqType)?.let { t -> presets.firstOrNull { it.id == t }?.id }
            val preset = presets.firstOrNull { it.id == known }
            val gains = when {
                known == EqItem.CUSTOM_PRESET || preset == null -> raw.eqCustomGains ?: legacyGains(raw)
                // hazır ayar 10 bantlı değilse eğrisini 10 banda yaklaşık örnekle (görselleştirme için)
                else -> sampleCurve(preset)
            }
            return EqItem(
                id, title.ifBlank { "Ekolayzır" }, info,
                presets.map { EqPreset(it.id, it.label, it.warning) },
                currentPreset = when {
                    raw.eqPreset == EqItem.CUSTOM_PRESET -> EqItem.CUSTOM_PRESET
                    preset != null -> preset.id
                    else -> null
                },
                bandsHz = freqs.ifEmpty { DEFAULT_BANDS },
                gains = gains.padTo(freqs.ifEmpty { DEFAULT_BANDS }.size),
                minDb = -kotlin.math.abs(minDb), maxDb = maxDb,
            )
        }

        private fun legacyGains(raw: RawState): List<Float> =
            raw.eqRaw?.drop(1)?.take(freqs.size.coerceAtLeast(10))?.map { it.toFloat() } ?: emptyList()

        private fun sampleCurve(p: P): List<Float> {
            val bands = freqs.ifEmpty { DEFAULT_BANDS }
            if (p.freqs == bands) return p.gains
            return bands.map { f -> EqMath.responseDb(p.freqs, p.gains, p.qs, p.types, f).toFloat() }
        }

        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? = when (action) {
            is PanelAction.SelectEqPreset -> {
                val p = presets.firstOrNull { it.id == action.presetId }
                if (p == null) null else {
                    val w = if (multi) buildMulti(p.id, p.master, p.freqs, p.gains, p.qs, p.types, ctx)
                    else write(byteArrayOf(p.id.toByte()) + p.gains.map { it.toInt().toByte() }, char)
                    Effect(listOf(w), raw.copy(eqPreset = p.id))
                }
            }
            is PanelAction.SetEqGains -> {
                val g = action.gains.map { it.coerceIn(-kotlin.math.abs(minDb), maxDb) }
                val w = if (multi) {
                    val master = EqMath.headroom(freqs, g, qs, types)
                    buildMulti(CUSTOM_EQ_TYPE, master, freqs, g, qs, types, ctx)
                } else {
                    write(byteArrayOf(CUSTOM_EQ_TYPE.toByte()) + g.map { Math.round(it).toByte() }, char)
                }
                Effect(listOf(w), raw.copy(eqPreset = EqItem.CUSTOM_PRESET, eqCustomGains = g))
            }
            else -> null
        }

        private fun buildMulti(eqType: Int, master: Float, f: List<Int>, g: List<Float>, q: List<Float>, t: List<Int>, ctx: SendContext): GattWrite {
            val n = minOf(f.size, g.size, q.size)
            val bands = (0 until n).map { i -> QcyCommands.EqBand(f[i], g[i], q[i], t.getOrElse(i) { 255 }) }.toMutableList()
            // Önceki ayardan kalan bantları ezmek için boş bantlarla doldur (resmi uygulama gibi)
            val limit = minOf((ctx.payloadSize - 7) / 7, ctx.maxEqCount?.takeIf { it > 0 } ?: 20)
            while (bands.size < limit) bands += QcyCommands.EqBand(0, 0f, 0f, 255)
            val cmd = if (types.isNotEmpty()) Cmd.MULTI_EQ2 else Cmd.MULTI_EQ
            return write(QcyCommands.parametricEq(cmd, eqType, master, bands))
        }
    }

    /** type 10 (TWS sol/sağ) ve 14 (tek cihaz düğmeleri): 0x0D'ye [eventId, func]. */
    private inner class KeysDef(id: String, L: JSONObject, private val type: Int) : Def(id, L) {
        private val char = QcyGatt.BUTTONS
        override val requestCmds get() = emptyList<Int>()
        override val readChars get() = listOf(char)

        private val rows: List<Triple<String, JSONObject?, JSONObject?>> = if (type == 14) {
            L.optJSONArray("buttons").objects().flatMap { b ->
                val key = b.optString("keyName").trim()
                b.optJSONArray("events").objects().map { e -> Triple("$key · ${e.optString("name").trim()}", e, null) }
            }
        } else {
            L.optJSONObject("music")?.optJSONArray("event").objects().map { e ->
                Triple(e.optString("name").trim(), e.optJSONObject("left"), e.optJSONObject("right"))
            }
        }

        private fun slot(o: JSONObject?, raw: RawState): GestureSlot? {
            o ?: return null
            val ev = o.optInt("eventID")
            val opts = o.optJSONArray("list").objects().map { Option(it.optString("cmd"), it.optString("name").trim()) }
            val cur = raw.keyFuncs[ev]?.let { v -> if (v == 0xFF) "0" else v.toString() }
            return GestureSlot(ev, opts, cur ?: o.optString("defaultFun").ifBlank { null })
        }

        override fun render(raw: RawState): PanelItem {
            val calls = L.optJSONObject("voice")?.optJSONArray("event").objects().map {
                FixedGesture(it.optString("name").trim(), it.optString("left").ifBlank { null }, it.optString("right").ifBlank { null })
            }
            return GesturesItem(
                id, title.ifBlank { "Dokunmatik kontroller" }, info,
                rows.map { (label, l, r) -> Gesture(label, slot(l, raw), slot(r, raw)) },
                calls,
            )
        }

        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetGesture) return null
            val func = action.value.toIntOrNull() ?: return null
            var second = func.toByte()
            // Resmi uygulamadaki istisna: bazı ailelerde "etkisi yok" = 0xFF (fw >= 1.1.0)
            val fam = vendorId and 0xF0
            if (func == 0 && (fam == 0x20 || fam == 0x30 || fam == 0x80) && versionAtLeast(ctx.firmware, "1.1.0")) second = 0xFF.toByte()
            val newRaw = raw.copy(keyFuncs = raw.keyFuncs + (action.slotId to func))
            return Effect(listOf(write(byteArrayOf(action.slotId.toByte(), second), char)), newRaw)
        }
    }

    /** type 1: eski tuş düzeni, her hareket ayrı karakteristik, tek byte fonksiyon. */
    private inner class OldKeysDef(id: String, L: JSONObject) : Def(id, L) {
        private val kinds = listOf("single_click", "double_click", "three_click", "long_press")
        // slotId = karakteristiğin kısa UUID değeri
        private fun side(s: String) = L.optJSONObject(s)
        override val requestCmds get() = emptyList<Int>()
        override val readChars get() = kinds.flatMap { k -> listOfNotNull(side("left")?.optJSONObject(k), side("right")?.optJSONObject(k)) }
            .mapNotNull { it.optString("character").toUuidOrNull() }

        private fun slot(o: JSONObject?, raw: RawState): GestureSlot? {
            o ?: return null
            val uuid = o.optString("character").toUuidOrNull() ?: return null
            val opts = o.optJSONArray("list").objects().map { Option(it.optString("cmd").uppercase(), it.optString("name").trim()) }
            val cur = raw.charValues[uuid]?.firstOrNull()?.let { "%02X".format(it) }
            val def = opts.firstOrNull { it.label == o.optString("music").trim() }?.value
            return GestureSlot(shortId(uuid), opts, cur ?: def)
        }

        override fun render(raw: RawState): PanelItem = GesturesItem(
            id, title.ifBlank { "Dokunmatik kontroller" }, info,
            kinds.mapNotNull { k ->
                val l = side("left")?.optJSONObject(k)
                val r = side("right")?.optJSONObject(k)
                if (l == null && r == null) null else Gesture((l ?: r)!!.optString("name").trim(), slot(l, raw), slot(r, raw))
            },
            emptyList(),
        )

        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetGesture) return null
            val uuid = shortUuid(action.slotId)
            val bytes = runCatching { action.value.hexToBytes() }.getOrNull() ?: return null
            return Effect(listOf(write(bytes, uuid)), raw.copy(charValues = raw.charValues + (uuid to bytes)))
        }
    }

    /** type 8: kanal dengesi, cihazda 0..100 (50 = orta). */
    private inner class BalanceDef(id: String, L: JSONObject) : Def(id, L) {
        override val requestCmds get() = listOf(Cmd.BALANCE)
        override fun render(raw: RawState) = BalanceItem(id, title.ifBlank { "Kanal dengesi" }, null, raw.byte0(Cmd.BALANCE)?.minus(50), 50)
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetBalance) return null
            val v = (action.value + 50).coerceIn(0, 100)
            return Effect(listOf(write(QcyCommands.balance(v))), withValue(raw, Cmd.BALANCE, byteArrayOf(v.toByte())))
        }
    }

    /** type 3: kulaklığımı bul — resmi uygulama da telefondan ses çalarak yapıyor (BLE komutu yok). */
    private inner class FindDef(id: String, L: JSONObject) : Def(id, L) {
        override val requestCmds get() = emptyList<Int>()
        override fun render(raw: RawState) = FindItem(id, title.ifBlank { "Kulaklığımı bul" }, info, raw.ringing.first, raw.ringing.second)
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.Ring) return null
            return Effect(raw = raw.copy(ringing = action.left to action.right), local = LocalEffect.Ring(action.left, action.right))
        }
    }

    private inner class RenameDef(id: String, L: JSONObject) : Def(id, L) {
        override val requestCmds get() = listOf(Cmd.PAIR_NAME)
        override fun render(raw: RawState): PanelItem {
            val name = raw.values[Cmd.PAIR_NAME]?.let { b -> String(b.takeWhile { it != 0.toByte() }.toByteArray(), Charsets.UTF_8) }
            return RenameItem(id, title.ifBlank { "Cihazı adlandır" }, null, name?.ifBlank { null })
        }
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.Rename) return null
            val name = action.name.trim().take(30)
            if (name.isEmpty()) return null
            val bytes = name.toByteArray(Charsets.UTF_8)
            return Effect(listOf(write(QcyCommands.pairName(name))), withValue(raw, Cmd.PAIR_NAME, bytes), LocalEffect.Renamed(name))
        }
    }

    /** type 102: planlı kapanma (dakika, 0xFFFF kapalı). */
    private inner class PowerOffDef(id: String, L: JSONObject) : Def(id, L) {
        override val requestCmds get() = listOf(Cmd.POWER_OFF)
        private val opts = listOf(Option("65535", "Kapalı"), Option("15", "15 dakika"), Option("30", "30 dakika"),
            Option("60", "60 dakika"), Option("90", "90 dakika"))
        override fun render(raw: RawState): PanelItem {
            val v = raw.values[Cmd.POWER_OFF]?.takeIf { it.size >= 2 }?.let { (it[0].toInt() and 0xFF) or ((it[1].toInt() and 0xFF) shl 8) }
            val sel = when (v) { null -> null; 0, 0xFFFF -> "65535"; else -> v.toString() }
            return ChoiceItem(id, title.ifBlank { "Planlanmış kapatma" }, info, opts, sel)
        }
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SelectChoice) return null
            val m = action.value.toIntOrNull() ?: return null
            return Effect(listOf(write(QcyCommands.powerOff(m))),
                withValue(raw, Cmd.POWER_OFF, byteArrayOf(m.toByte(), (m shr 8).toByte(), 0, 0)))
        }
    }

    /** itemName {"4": "...", "6": "..."} → setSingleValue(cmd, v). (103 bip seviyesi) */
    private inner class SingleMapChoiceDef(id: String, L: JSONObject, private val fallbackCmd: Int) : Def(id, L) {
        private val cmd get() = cmdId() ?: fallbackCmd
        override val requestCmds get() = listOf(cmd)
        private val opts = L.optJSONObject("itemName").entries().sortedBy { it.first.toIntOrNull() ?: 0 }.map { Option(it.first, it.second) }
        override fun render(raw: RawState) = ChoiceItem(id, title, info, opts, raw.byte0(cmd)?.toString())
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SelectChoice) return null
            val v = action.value.toIntOrNull() ?: return null
            return Effect(listOf(write(QcyFrame.single(cmd, v))), withValue(raw, cmd, byteArrayOf(v.toByte())))
        }
    }

    /** type 1000: itemName anahtarları hex bayt dizisi ("0A00"). */
    private inner class HexMapChoiceDef(id: String, L: JSONObject) : Def(id, L) {
        private val opts = L.optJSONObject("itemName").entries().map { Option(it.first.uppercase(), it.second) }
            .ifEmpty { L.optJSONArray("subItem").objects().map { Option(it.optString("key").uppercase(), it.optString("name")) } }
        override fun render(raw: RawState): PanelItem {
            val cmd = cmdId()
            val hex = cmd?.let { raw.hex(it) }
            val sel = hex?.let { h -> opts.firstOrNull { it.value == h || it.value == h.take(2) }?.value }
            return ChoiceItem(id, title, info, opts, sel)
        }
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SelectChoice) return null
            val cmd = cmdId() ?: return null
            val b = runCatching { action.value.hexToBytes() }.getOrNull() ?: return null
            return Effect(listOf(write(QcyFrame.bytes(cmd, b))), withValue(raw, cmd, b))
        }
    }

    /** type 1001: itemKey[] (hex) + itemName[] — uyarı sesi dili. */
    private inner class KeyListChoiceDef(id: String, L: JSONObject) : Def(id, L) {
        private val keys = L.optJSONArray("itemKey").strings()
        private val names = L.optJSONArray("itemName").strings()
        private val opts = keys.zip(names).map { Option(it.first.uppercase(), it.second) }
        override fun render(raw: RawState): PanelItem {
            val hex = cmdId()?.let { raw.hex(it) }
            return ChoiceItem(id, title, info, opts, opts.firstOrNull { it.value == hex }?.value)
        }
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SelectChoice) return null
            val cmd = cmdId() ?: return null
            val b = runCatching { action.value.hexToBytes() }.getOrNull() ?: return null
            return Effect(listOf(write(QcyFrame.bytes(cmd, b))), withValue(raw, cmd, b))
        }
    }

    /** type 111 / 116: subItem[{name, index}] → setSingleValue(cmd, index). */
    private inner class SubItemChoiceDef(id: String, L: JSONObject) : Def(id, L) {
        private val opts = L.optJSONArray("subItem").objects().map {
            Option(it.optString("index"), it.optString("name").trim(), it.optString("describe").trim().ifBlank { null })
        }
        override fun render(raw: RawState) = ChoiceItem(id, title, info, opts, cmdId()?.let { raw.byte0(it)?.toString() })
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SelectChoice) return null
            val cmd = cmdId() ?: return null
            val v = action.value.toIntOrNull() ?: return null
            return Effect(listOf(write(QcyFrame.single(cmd, v))), withValue(raw, cmd, byteArrayOf(v.toByte())))
        }
    }

    /** type 104: takma algılama (cmd 44: [açık, müzikIndex, anc]). */
    private inner class WearDef(id: String, L: JSONObject) : Def(id, L) {
        private val cmd get() = cmdId() ?: Cmd.WEAR_DETECT
        override val requestCmds get() = listOf(cmd)
        private val opts = L.optJSONArray("subItem").objects().map { Option(it.optString("cid"), it.optString("name").trim()) }
        override fun render(raw: RawState): PanelItem {
            val v = raw.values[cmd]
            val sel = v?.takeIf { it.size >= 2 }?.let { if (it[0].toInt() == 1) (it[1].toInt() and 0xFF).toString() else "0" }
            return ChoiceItem(id, title, cleanHtml(L.optString("msg")), opts, sel)
        }
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SelectChoice) return null
            val c = action.value.toIntOrNull() ?: return null
            val old = raw.values[cmd]
            val anc = old?.getOrNull(2)?.toInt()?.and(0xFF) ?: 0
            val music = if (c == 0) (old?.getOrNull(1)?.toInt()?.and(0xFF) ?: 1) else c
            val data = byteArrayOf(if (c == 0) 0 else 1, music.toByte(), anc.toByte())
            return Effect(listOf(write(QcyFrame.bytes(cmd, data))), withValue(raw, cmd, data))
        }
    }

    /** type 112: [açık, ipucu] bayt çifti. */
    private inner class BytesToggleDef(id: String, L: JSONObject) : Def(id, L) {
        override fun render(raw: RawState) = ToggleItem(id, title, cleanHtml(L.optString("confTip")),
            cmdId()?.let { raw.byte0(it)?.let { v -> v == 1 } }, cleanHtml(L.optString("desc")))
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetToggle) return null
            val cmd = cmdId() ?: return null
            val tip = raw.values[cmd]?.getOrNull(1) ?: 0
            val data = byteArrayOf(if (action.on) 1 else 0, tip)
            return Effect(listOf(write(QcyFrame.bytes(cmd, data))), withValue(raw, cmd, data))
        }
    }

    /** type 113: setSingleValue(cmd, 0/1). */
    private inner class SingleToggleDef(id: String, L: JSONObject) : Def(id, L) {
        override fun render(raw: RawState) = ToggleItem(id, title, cleanHtml(L.optString("desc")),
            cmdId()?.let { raw.byte0(it)?.let { v -> v == 1 } }, null)
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetToggle) return null
            val cmd = cmdId() ?: return null
            val v = if (action.on) 1 else 0
            return Effect(listOf(write(QcyFrame.single(cmd, v))), withValue(raw, cmd, byteArrayOf(v.toByte())))
        }
    }

    /**
     * type 4: alt öğe listesi. Her alt öğe kendi PanelItem'ına dönüşür; bu Def onları taşır.
     * Not: PanelEngine.render düz liste döndürdüğü için ListDef birden çok öğe üretir (bkz. flatten).
     */
    private inner class ListDef(id: String, L: JSONObject) : Def(id, L) {
        val children: List<Def> = L.optJSONArray("items").objects().mapIndexedNotNull { i, it ->
            val t = it.optString("type").toIntOrNull() ?: return@mapIndexedNotNull null
            val cid = "$id.$i"
            when (t) {
                200, 201, 203, 204, 206 -> HexToggleDef(cid, it)
                3, 4, 100 -> CmdActionDef(cid, it, destructive = t == 100 || it.optString("cmd").uppercase() == "FF020300")
                2 -> HexChoiceDef(cid, it)
                1 -> FirmwareDef(cid, it)
                else -> GenericDef(cid, it, t)
            }
        }
        override val requestCmds get() = children.flatMap { it.requestCmds }
        override val readChars get() = children.flatMap { it.readChars }
        override fun render(raw: RawState): PanelItem = error("ListDef düzleştirilir")
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? = null
    }

    /** Hazır hex komutlu anahtar: sub_items[{cmd, boolVal}], durum = cmdid değeri 1 mi. */
    private inner class HexToggleDef(id: String, L: JSONObject) : Def(id, L) {
        private val char = L.optString("character").toUuidOr(QcyGatt.SETTING_WRITE)
        private val on = L.optJSONArray("sub_items").objects().firstOrNull { it.optBoolean("boolVal") }?.optString("cmd")
        private val off = L.optJSONArray("sub_items").objects().firstOrNull { !it.optBoolean("boolVal") }?.optString("cmd")
        override val readChars get() = if (cmdId() == null && char != QcyGatt.SETTING_WRITE) listOf(char) else emptyList()
        override fun render(raw: RawState): PanelItem {
            val c = cmdId()
            val state = if (c != null) raw.byte0(c)?.let { it == 1 } else raw.charValues[char]?.firstOrNull()?.let { it.toInt() == 1 }
            return ToggleItem(id, title, null, state, cleanHtml(L.optString("msg_android").ifBlank { L.optString("msg") }))
        }
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SetToggle) return null
            val hex = (if (action.on) on else off) ?: return null
            val bytes = runCatching { hex.hexToBytes() }.getOrNull() ?: return null
            val v = byteArrayOf(if (action.on) 1 else 0)
            val c = cmdId()
            val newRaw = if (c != null) withValue(raw, c, v) else raw.copy(charValues = raw.charValues + (char to bytes))
            return Effect(listOf(write(bytes, char)), newRaw)
        }
    }

    /** Hazır hex komut (varsayılanlara dön, eşleştirme temizle, sıfırla). */
    private inner class CmdActionDef(id: String, L: JSONObject, private val destructive: Boolean) : Def(id, L) {
        private val char = L.optString("character").toUuidOr(QcyGatt.SETTING_WRITE)
        override val requestCmds get() = emptyList<Int>()
        override fun render(raw: RawState) = ActionItem(id, title, null, cleanHtml(L.optString("msg")) ?: "Emin misiniz?", destructive)
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.RunAction) return null
            val bytes = runCatching { L.optString("cmd").hexToBytes() }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
            return Effect(listOf(write(bytes, char)))
        }
    }

    /** sub_items[{name, cmd}] seçim; kendi karakteristiğine ham bayt yazar (ör. eski ses dili). */
    private inner class HexChoiceDef(id: String, L: JSONObject) : Def(id, L) {
        private val char = L.optString("character").toUuidOr(QcyGatt.SETTING_WRITE)
        private val opts = L.optJSONArray("sub_items").objects().map { Option(it.optString("cmd").uppercase(), it.optString("name").trim()) }
        override val requestCmds get() = emptyList<Int>()
        override val readChars get() = if (char != QcyGatt.SETTING_WRITE) listOf(char) else emptyList()
        override fun render(raw: RawState) = ChoiceItem(id, title, null, opts,
            raw.charValues[char]?.joinToString("") { "%02X".format(it) }?.let { h -> opts.firstOrNull { it.value == h }?.value })
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? {
            if (action !is PanelAction.SelectChoice) return null
            val b = runCatching { action.value.hexToBytes() }.getOrNull() ?: return null
            return Effect(listOf(write(b, char)), raw.copy(charValues = raw.charValues + (char to b)))
        }
    }

    private inner class FirmwareDef(id: String, L: JSONObject) : Def(id, L) {
        override val requestCmds get() = emptyList<Int>()
        override fun render(raw: RawState) = FirmwareItem(id, title.ifBlank { "Yazılım sürümü" }, null)
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? = null
    }

    private inner class GenericDef(id: String, L: JSONObject, private val type: Int) : Def(id, L) {
        override fun render(raw: RawState) = UnsupportedItem(id, title.ifBlank { "Özellik $type" }, info, type.toString())
        override fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? = null
    }

    // ListDef'leri düzleştir: render/perform için her çocuk ayrı öğe gibi davranır.
    private val flat: List<Def> by lazy { defs.flatMap { if (it is ListDef) it.children else listOf(it) } }

    fun items(raw: RawState): List<PanelItem> = flat.map { it.render(raw) }

    fun handle(action: PanelAction, raw: RawState, ctx: SendContext): Effect? =
        flat.firstOrNull { it.id == actionItemId(action) }?.handle(action, raw, ctx)

    companion object {
        const val CUSTOM_EQ_TYPE = 255
        val DEFAULT_BANDS = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

        fun actionItemId(a: PanelAction): String = when (a) {
            is PanelAction.SetToggle -> a.itemId
            is PanelAction.SelectChoice -> a.itemId
            is PanelAction.RunAction -> a.itemId
            is PanelAction.SetAnc -> a.itemId
            is PanelAction.SelectEqPreset -> a.itemId
            is PanelAction.SetEqGains -> a.itemId
            is PanelAction.SetBalance -> a.itemId
            is PanelAction.SetGesture -> a.itemId
            is PanelAction.Rename -> a.itemId
            is PanelAction.Ring -> a.itemId
        }

        private fun kindOf(viewType: Int, mode: Int, name: String): AncKind {
            val n = name.lowercase()
            return when {
                viewType == 2 || n.contains("şeffaf") || n.contains("transp") || n.contains("ortam") -> AncKind.Transparency
                n.contains("normal") || n.contains("kapalı") || n.contains("off") -> AncKind.Off
                viewType == 1 || n.contains("gürültü") || n.contains("anc") -> AncKind.NoiseCancelling
                mode == 1 -> AncKind.NoiseCancelling
                mode == 3 -> AncKind.Transparency
                mode == 2 -> AncKind.Off
                else -> AncKind.Other
            }
        }

        fun cleanHtml(s: String?): String? {
            if (s.isNullOrBlank()) return null
            return s.replace(Regex("(?i)<br\\s*/?>"), "\n").replace(Regex("<[^>]+>"), "")
                .replace("：", ": ").replace("。", ".").replace("&nbsp;", " ").trim().ifBlank { null }
        }

        private fun parseFreqs(s: String): List<Int> = s.split(',').mapNotNull { t ->
            val x = t.trim().lowercase()
            when {
                x.isEmpty() -> null
                x.endsWith("k") -> x.dropLast(1).toFloatOrNull()?.times(1000)?.toInt()
                else -> x.toFloatOrNull()?.toInt()
            }
        }

        private fun String.floats() = split(',').mapNotNull { it.trim().toFloatOrNull() }
        private fun String.ints() = split(',').mapNotNull { it.trim().toIntOrNull() }
        private fun List<Float>.padTo(n: Int) = if (size >= n) take(n) else this + List(n - size) { 0f }

        private fun String.toUuidOrNull(): UUID? = runCatching { UUID.fromString(trim()) }.getOrNull()
        private fun String.toUuidOr(d: UUID) = toUuidOrNull() ?: d

        fun shortId(u: UUID): Int = ((u.mostSignificantBits ushr 32) and 0xFFFF).toInt()
        fun shortUuid(id: Int): UUID = UUID.fromString("%08x-0000-1000-8000-00805f9b34fb".format(id))

        private fun JSONArray?.objects(): List<JSONObject> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).map { optString(it) }

        private fun JSONObject?.entries(): List<Pair<String, String>> =
            if (this == null) emptyList() else keys().asSequence().map { it to optString(it) }.toList()

        fun versionAtLeast(v: String?, min: String): Boolean {
            if (v.isNullOrBlank()) return false
            val a = v.split('.').map { it.toIntOrNull() ?: 0 }
            val b = min.split('.').map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return true
        }
    }
}
