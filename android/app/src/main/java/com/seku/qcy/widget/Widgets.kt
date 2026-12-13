package com.seku.qcy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.seku.qcy.MainActivity
import com.seku.qcy.R
import com.seku.qcy.core.AncKind
import com.seku.qcy.core.BudBattery
import java.text.DateFormat
import java.util.Date

/** Pil widget'ı: sol / sağ / kutu yüzdesi, çubuk ve şarj simgesi. Dokununca uygulama açılır. */
class BatteryWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        BackgroundScan.ensure(ctx)
        Widgets.renderBattery(ctx, mgr, ids)
    }
    override fun onEnabled(ctx: Context) = BackgroundScan.ensure(ctx)
    override fun onDisabled(ctx: Context) = BackgroundScan.ensure(ctx)   // başka widget kalmadıysa durur
}

/** ANC widget'ı: modelin gürültü modları arasında tek dokunuşla geçiş. */
class AncWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        BackgroundScan.ensure(ctx)
        Widgets.renderAnc(ctx, mgr, ids)
    }
    override fun onEnabled(ctx: Context) = BackgroundScan.ensure(ctx)
    override fun onDisabled(ctx: Context) = BackgroundScan.ensure(ctx)
}

object Widgets {
    private const val MAX_MODES = 4

    fun anyPlaced(ctx: Context): Boolean {
        val m = AppWidgetManager.getInstance(ctx) ?: return false
        return m.getAppWidgetIds(ComponentName(ctx, BatteryWidget::class.java)).isNotEmpty() ||
            m.getAppWidgetIds(ComponentName(ctx, AncWidget::class.java)).isNotEmpty()
    }

    fun updateAll(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx) ?: return
        val b = m.getAppWidgetIds(ComponentName(ctx, BatteryWidget::class.java))
        val a = m.getAppWidgetIds(ComponentName(ctx, AncWidget::class.java))
        if (b.isNotEmpty()) renderBattery(ctx, m, b)
        if (a.isNotEmpty()) renderAnc(ctx, m, a)
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun color(ctx: Context, id: Int) = ctx.getColor(id)

    // ------------------------------------------------------------------ pil

    fun renderBattery(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val s = WidgetStore.load(ctx)
        val v = RemoteViews(ctx.packageName, R.layout.widget_battery)
        v.setOnClickPendingIntent(android.R.id.background, openApp(ctx))
        v.setTextViewText(R.id.bat_name, s.deviceName ?: "QCUi")
        v.setTextViewText(
            R.id.bat_time,
            if (s.batteryAt > 0) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(s.batteryAt)) else "",
        )
        val bat = s.battery
        bud(ctx, v, "l", R.id.bat_col_l, R.id.bat_icon_l, R.id.bat_pct_l, R.id.bat_bolt_l, R.id.bat_bar_l, bat?.left, show = true)
        bud(ctx, v, "r", R.id.bat_col_r, R.id.bat_icon_r, R.id.bat_pct_r, R.id.bat_bolt_r, R.id.bat_bar_r, bat?.right, show = true)
        // Kutu yalnızca biliniyorsa (kulaklıklar kutudayken / kapak açıkken gelir)
        bud(ctx, v, "c", R.id.bat_col_c, R.id.bat_icon_c, R.id.bat_pct_c, R.id.bat_bolt_c, R.id.bat_bar_c, bat?.case, show = bat?.case != null)
        mgr.updateAppWidget(ids, v)
    }

    @Suppress("UNUSED_PARAMETER")
    private fun bud(
        ctx: Context, v: RemoteViews, key: String,
        col: Int, icon: Int, pct: Int, bolt: Int, bar: Int,
        b: BudBattery?, show: Boolean,
    ) {
        v.setViewVisibility(col, if (show) View.VISIBLE else View.GONE)
        if (!show) return
        val muted = color(ctx, R.color.w_muted)
        val tint = when {
            b == null -> muted
            b.charging -> color(ctx, R.color.w_charge)
            b.percent <= 15 -> color(ctx, R.color.w_low)
            else -> color(ctx, R.color.w_primary)
        }
        v.setInt(icon, "setColorFilter", if (b == null) muted else color(ctx, R.color.w_on))
        v.setTextViewText(pct, b?.let { "%${it.percent}" } ?: "–")
        v.setViewVisibility(bolt, if (b?.charging == true) View.VISIBLE else View.GONE)
        v.setInt(bolt, "setColorFilter", color(ctx, R.color.w_charge))
        v.setProgressBar(bar, 100, b?.percent ?: 0, false)
        if (Build.VERSION.SDK_INT >= 31) v.setColorStateList(bar, "setProgressTintList", ColorStateList.valueOf(tint))
    }

    // ------------------------------------------------------------------ ANC

    private val btnIds = intArrayOf(R.id.anc_btn_0, R.id.anc_btn_1, R.id.anc_btn_2, R.id.anc_btn_3)
    private val iconIds = intArrayOf(R.id.anc_icon_0, R.id.anc_icon_1, R.id.anc_icon_2, R.id.anc_icon_3)
    private val labelIds = intArrayOf(R.id.anc_label_0, R.id.anc_label_1, R.id.anc_label_2, R.id.anc_label_3)

    fun renderAnc(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val s = WidgetStore.load(ctx)
        val v = RemoteViews(ctx.packageName, R.layout.widget_anc)
        v.setOnClickPendingIntent(R.id.anc_header, openApp(ctx))
        v.setTextViewText(R.id.anc_name, s.deviceName ?: "QCUi")

        val modes = s.ancModes.take(MAX_MODES)
        val hasModes = modes.isNotEmpty()
        v.setViewVisibility(R.id.anc_empty, if (hasModes) View.GONE else View.VISIBLE)
        v.setViewVisibility(R.id.anc_row, if (hasModes) View.VISIBLE else View.GONE)
        if (!hasModes) v.setOnClickPendingIntent(R.id.anc_empty, openApp(ctx))

        val selected = s.ancPending ?: s.ancCurrent
        v.setTextViewText(
            R.id.anc_status,
            when {
                s.error != null -> s.error
                s.ancPending != null -> "Gönderiliyor…"
                else -> ""
            },
        )
        val onPrimary = color(ctx, R.color.w_on_primary)
        val on = color(ctx, R.color.w_on)
        for (i in 0 until MAX_MODES) {
            val m = modes.getOrNull(i)
            v.setViewVisibility(btnIds[i], if (m == null) View.GONE else View.VISIBLE)
            if (m == null) continue
            val active = i == selected
            v.setInt(btnIds[i], "setBackgroundResource", if (active) R.drawable.widget_chip_on else R.drawable.widget_chip_off)
            v.setImageViewResource(iconIds[i], iconFor(m.kind))
            v.setInt(iconIds[i], "setColorFilter", if (active) onPrimary else on)
            v.setTextViewText(labelIds[i], m.label)
            v.setTextColor(labelIds[i], if (active) onPrimary else on)
            v.setContentDescription(btnIds[i], m.label + if (active) ", seçili" else "")
            v.setOnClickPendingIntent(btnIds[i], PendingIntent.getForegroundService(
                ctx, 100 + i, WidgetActionService.ancIntent(ctx, i),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ))
        }
        mgr.updateAppWidget(ids, v)
    }

    private fun iconFor(k: AncKind) = when (k) {
        AncKind.NoiseCancelling -> R.drawable.ic_w_anc
        AncKind.Transparency -> R.drawable.ic_w_transparency
        AncKind.Off -> R.drawable.ic_w_off
        AncKind.Other -> R.drawable.ic_w_other
    }
}
