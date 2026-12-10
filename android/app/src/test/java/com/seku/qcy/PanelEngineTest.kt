package com.seku.qcy

import com.seku.qcy.core.AncItem
import com.seku.qcy.core.BalanceItem
import com.seku.qcy.core.ChoiceItem
import com.seku.qcy.core.EqItem
import com.seku.qcy.core.GesturesItem
import com.seku.qcy.core.PanelAction
import com.seku.qcy.core.ToggleItem
import com.seku.qcy.core.UnsupportedItem
import com.seku.qcy.panel.PanelEngine
import com.seku.qcy.panel.RawState
import com.seku.qcy.protocol.QcyFrame
import com.seku.qcy.protocol.toHex
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class PanelEngineTest {
    private val ctx = PanelEngine.SendContext(payloadSize = 244, firmware = "1.0.5", maxEqCount = null)

    private fun panels(): JSONObject {
        val f = listOf("src/main/assets/panels.json.gz", "app/src/main/assets/panels.json.gz").map(::File).first { it.exists() }
        return JSONObject(GZIPInputStream(f.inputStream()).readBytes().toString(Charsets.UTF_8))
    }

    @Test
    fun meloBudsPro_bilinenKomutlar() {
        val e = PanelEngine(panels().getJSONObject("19786"), 19786)
        val items = e.items(RawState())

        val anc = items.filterIsInstance<AncItem>().single()
        assertEquals(listOf("Gürültü azaltma", "Şeffaf", "Normal"), anc.modes.map { it.label })
        // Uyarlanabilir sahne: 66816 = 0x010500
        val w = e.handle(PanelAction.SetAnc(anc.id, 0, 0), RawState(), ctx)!!.writes.single()
        assertEquals("ff0517030105" + "00", w.bytes.toHex())
        // Normal mod = 131072 = 0x020000
        assertEquals("ff051703020000", e.handle(PanelAction.SetAnc(anc.id, 2, null), RawState(), ctx)!!.writes.single().bytes.toHex())

        // Oyun modu anahtarı: JSON'daki hazır komut
        val game = items.filterIsInstance<ToggleItem>().first { it.title == "Oyun modu" }
        assertEquals("ff03090101", e.handle(PanelAction.SetToggle(game.id, true), RawState(), ctx)!!.writes.single().bytes.toHex())

        // Durum geri okuma: ANC bildirimi 01 05 00 → Gürültü azaltma / Uyarlanabilir
        val raw = RawState(values = mapOf(23 to byteArrayOf(1, 5, 0)))
        val anc2 = e.items(raw).filterIsInstance<AncItem>().single()
        assertEquals(0, anc2.currentMode); assertEquals(0, anc2.currentScene)

        // Bağlantı kesilince kapan: 10 dk = "0A00" → 1F 02 0A 00
        val standby = items.filterIsInstance<ChoiceItem>().first { it.options.any { o -> o.value == "0A00" } }
        assertEquals("ff041f020a00", e.handle(PanelAction.SelectChoice(standby.id, "0A00"), RawState(), ctx)!!.writes.single().bytes.toHex())

        // Tuş: sol tek dokunuş (event 1) → Oynat/durdur (1) → 0x0D'ye [01 01]
        val keys = items.filterIsInstance<GesturesItem>().single()
        val slot = keys.gestures.first().left!!
        assertEquals("0101", e.handle(PanelAction.SetGesture(keys.id, slot.slotId, "1"), RawState(), ctx)!!.writes.single().bytes.toHex())

        // EQ hazır ayar → MULTI_EQ2 (34)
        val eq = items.filterIsInstance<EqItem>().single()
        val eqw = e.handle(PanelAction.SelectEqPreset(eq.id, 3), RawState(), ctx)!!.writes.single().bytes
        assertEquals(0xFF.toByte(), eqw[0]); assertEquals(34.toByte(), eqw[2]); assertEquals(3.toByte(), eqw[4])

        // Denge orta = 50
        val bal = items.filterIsInstance<BalanceItem>().single()
        assertEquals("ff03160132", e.handle(PanelAction.SetBalance(bal.id, 0), RawState(), ctx)!!.writes.single().bytes.toHex())
    }

    @Test
    fun tumPaneller_cokmeden_cizilir_ve_komut_uretir() {
        val all = panels()
        val unsupported = sortedMapOf<String, Int>()
        var models = 0; var items = 0; var actions = 0
        for (vid in all.keys()) {
            val e = PanelEngine(all.getJSONObject(vid), vid.toInt())
            val list = e.items(RawState())
            models++; items += list.size
            assertTrue("$vid boş id", list.all { it.id.isNotBlank() })
            assertEquals("$vid tekrar eden id", list.size, list.map { it.id }.toSet().size)
            for (it in list) {
                val a: PanelAction? = when (it) {
                    is AncItem -> if (it.modes.isNotEmpty()) PanelAction.SetAnc(it.id, 0, null) else null
                    is EqItem -> PanelAction.SetEqGains(it.id, it.bandsHz.map { 3f })
                    is ToggleItem -> PanelAction.SetToggle(it.id, true)
                    is ChoiceItem -> it.options.firstOrNull()?.let { o -> PanelAction.SelectChoice(it.id, o.value) }
                    is BalanceItem -> PanelAction.SetBalance(it.id, 5)
                    is GesturesItem -> it.gestures.firstOrNull()?.let { g -> (g.left ?: g.right)?.let { s -> PanelAction.SetGesture(it.id, s.slotId, s.options.first().value) } }
                    is UnsupportedItem -> { unsupported.merge(it.rawType, 1, Int::plus); null }
                    else -> null
                }
                if (a != null) {
                    val eff = e.handle(a, RawState(), ctx)
                    assertNotNull("$vid ${it::class.simpleName} '${it.title}' eylem üretmedi", eff)
                    assertTrue("$vid '${it.title}' yazma yok", eff!!.writes.isNotEmpty())
                    eff.writes.forEach { w -> assertTrue(w.bytes.isNotEmpty()) }
                    actions++
                }
            }
            e.reads // okuma listesi hatasız oluşmalı
        }
        println("model=$models öğe=$items eylem=$actions desteklenmeyen=$unsupported")
    }

    @Test
    fun cerceve_kodla_coz() {
        val f = QcyFrame.encode(com.seku.qcy.protocol.Tlv(23, byteArrayOf(1, 5, 0)), com.seku.qcy.protocol.Tlv(22, byteArrayOf(50)))
        assertEquals("ff08170301050016" + "0132", f.toHex())
        assertEquals(2, QcyFrame.decode(f).size)
    }
}
