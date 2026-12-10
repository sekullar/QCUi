package com.seku.qcy.panel

import android.content.Context
import android.util.Log
import com.seku.qcy.core.ModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

/**
 * Model kataloğu ve kontrol panelleri.
 * Önce APK'ya gömülü kopya (anında, internetsiz), sonra sunucudan güncel panel (cihazın firmware'ine göre) önbelleğe.
 */
class Catalog(private val context: Context) {

    private val models: Map<Int, ModelInfo> by lazy {
        val arr = JSONArray(asset("catalog.json.gz"))
        buildMap {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val vid = o.getInt("vendorId")
                if (!containsKey(vid)) put(vid, ModelInfo(
                    vid, o.optString("title").trim(),
                    o.optString("leftImg").urlOrNull(), o.optString("rightImg").urlOrNull(),
                    o.optString("boxImg").urlOrNull(), o.optString("icon").urlOrNull(),
                ))
            }
        }
    }

    private val bundledPanels: JSONObject by lazy { JSONObject(asset("panels.json.gz")) }

    fun model(vendorId: Int): ModelInfo? =
        runCatching { models[vendorId] }.onFailure { Log.e(TAG, "katalog okunamadı", it) }.getOrNull()

    /** Önbellekte / gömülü olarak hemen elde edilebilen panel. */
    fun panelNow(vendorId: Int): JSONObject? =
        cacheFile(vendorId).takeIf { it.exists() }?.let { runCatching { JSONObject(it.readText()) }.getOrNull() }
            ?: runCatching { bundledPanels.optJSONObject(vendorId.toString()) }
                .onFailure { Log.e(TAG, "gömülü paneller okunamadı", it) }.getOrNull()

    /** Sunucudan güncel paneli çeker; değiştiyse önbelleğe yazar ve döndürür (aynıysa null). */
    suspend fun refreshPanel(vendorId: Int, firmware: String?): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val body = "modelId=$vendorId&firmwareVersion=" + URLEncoder.encode(firmware ?: "", "UTF-8")
            val c = (URL(PANEL_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true
                connectTimeout = 8000; readTimeout = 15000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("lang", "tr"); setRequestProperty("country", "TR"); setRequestProperty("sys_", "android")
            }
            c.outputStream.use { it.write(body.toByteArray()) }
            val text = c.inputStream.bufferedReader().use { it.readText() }
            val panel = JSONObject(text).optJSONObject("data")?.optJSONObject("controlPanel") ?: return@withContext null
            val s = panel.toString()
            val f = cacheFile(vendorId)
            if (f.exists() && f.readText() == s) return@withContext null
            f.parentFile?.mkdirs(); f.writeText(s)
            panel
        } catch (e: Exception) {
            Log.i(TAG, "panel güncellenemedi ($vendorId): ${e.message}")
            null
        }
    }

    private fun cacheFile(vid: Int) = File(context.filesDir, "panels/$vid.json")

    /** AAPT, .gz asset'leri derlemede açıp uzantıyı siler; ikisini de dene. */
    private fun asset(name: String): String =
        runCatching { GZIPInputStream(context.assets.open(name)).use { it.readBytes() } }
            .getOrElse { context.assets.open(name.removeSuffix(".gz")).use { it.readBytes() } }
            .toString(Charsets.UTF_8)

    private fun String.urlOrNull() = trim().takeIf { it.startsWith("http") }

    companion object {
        private const val TAG = "QcyCatalog"
        private const val PANEL_API = "https://api.watch.qcy.com/product/findControlPanels"
    }
}
