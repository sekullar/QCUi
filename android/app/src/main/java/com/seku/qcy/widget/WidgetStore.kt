package com.seku.qcy.widget

import android.content.Context
import com.seku.qcy.core.AncKind
import com.seku.qcy.core.Battery
import com.seku.qcy.core.BudBattery
import org.json.JSONArray
import org.json.JSONObject

/**
 * Widget'ların gösterdiği son bilinen durum. Uygulama kapalıyken de okunabilsin diye
 * SharedPreferences'ta JSON olarak tutulur (widget'lar RemoteViews; canlı state'e erişemez).
 */
data class WidgetState(
    val deviceName: String? = null,
    val battery: Battery? = null,
    val batteryAt: Long = 0L,            // pilin en son ne zaman öğrenildiği (epoch ms)
    val ancItemId: String? = null,
    val ancModes: List<WidgetAncMode> = emptyList(),
    val ancCurrent: Int? = null,
    val ancScene: Int? = null,
    val ancPending: Int? = null,         // widget'tan seçildi, kulaklığa gönderiliyor
    val error: String? = null,
)

data class WidgetAncMode(val label: String, val kind: AncKind)

object WidgetStore {
    private const val PREFS = "qcy_widget"
    private const val KEY = "state"

    @Synchronized
    fun load(ctx: Context): WidgetState {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return WidgetState()
        return runCatching { fromJson(JSONObject(s)) }.getOrDefault(WidgetState())
    }

    /** Durumu günceller; değiştiyse true döner (widget'ı yeniden çizmek gerekir). */
    @Synchronized
    fun update(ctx: Context, f: (WidgetState) -> WidgetState): Boolean {
        val old = load(ctx)
        val new = f(old)
        if (new == old) return false
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, toJson(new).toString()).apply()
        return true
    }

    private fun toJson(s: WidgetState) = JSONObject().apply {
        put("name", s.deviceName)
        s.battery?.let { b -> put("bat", JSONObject().apply { put("l", bud(b.left)); put("r", bud(b.right)); put("c", bud(b.case)) }) }
        put("batAt", s.batteryAt)
        put("ancId", s.ancItemId)
        put("modes", JSONArray().apply { s.ancModes.forEach { put(JSONObject().put("l", it.label).put("k", it.kind.name)) } })
        s.ancCurrent?.let { put("cur", it) }
        s.ancScene?.let { put("scene", it) }
        s.ancPending?.let { put("pend", it) }
        put("err", s.error)
    }

    private fun bud(b: BudBattery?): Int = b?.let { it.percent or (if (it.charging) 0x80 else 0) } ?: -1

    private fun fromJson(o: JSONObject): WidgetState {
        fun budOf(v: Int) = if (v < 0) null else BudBattery(v and 0x7F, v and 0x80 != 0)
        val bat = o.optJSONObject("bat")?.let { Battery(budOf(it.optInt("l", -1)), budOf(it.optInt("r", -1)), budOf(it.optInt("c", -1))) }
        val modes = o.optJSONArray("modes")?.let { a ->
            (0 until a.length()).map { i ->
                val m = a.getJSONObject(i)
                WidgetAncMode(m.optString("l"), runCatching { AncKind.valueOf(m.optString("k")) }.getOrDefault(AncKind.Other))
            }
        } ?: emptyList()
        return WidgetState(
            deviceName = o.optString("name").takeIf { o.has("name") && !o.isNull("name") && it.isNotBlank() },
            battery = bat,
            batteryAt = o.optLong("batAt"),
            ancItemId = o.optString("ancId").takeIf { o.has("ancId") && !o.isNull("ancId") && it.isNotBlank() },
            ancModes = modes,
            ancCurrent = if (o.has("cur")) o.optInt("cur") else null,
            ancScene = if (o.has("scene")) o.optInt("scene") else null,
            ancPending = if (o.has("pend")) o.optInt("pend") else null,
            error = o.optString("err").takeIf { o.has("err") && !o.isNull("err") && it.isNotBlank() },
        )
    }
}
