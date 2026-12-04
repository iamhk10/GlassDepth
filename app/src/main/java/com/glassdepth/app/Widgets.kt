package com.glassdepth.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.provider.AlarmClock
import android.util.TypedValue
import android.widget.RemoteViews

/**
 * Base for all glass widgets. It draws the frosted glass bitmap for the widget's exact size,
 * then the subclass adds its own content. Each widget remembers its design (style) by id.
 */
abstract class GlassWidgetProvider : AppWidgetProvider() {

    abstract val kind: Int // index in WidgetCatalog.kinds, also the WidgetArt kind

    abstract fun buildViews(ctx: Context, id: Int, size: WidgetSize, card: Bitmap, style: Int): RemoteViews

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) update(context, appWidgetManager, id)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        update(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) Prefs.clearWidget(context, id)
    }

    protected fun update(context: Context, mgr: AppWidgetManager, id: Int) {
        val size = GlassRenderer.sizeFor(context, id)
        val style = Prefs.widgetKind(context, id)
        val card = if (IosWidgetArt.isIos(kind, style)) {
            IosWidgetArt.card(context, size, kind, 22)
        } else {
            GlassRenderer.glassCard(context, size, Prefs.widgetStyle(context, id))
        }
        mgr.updateAppWidget(id, buildViews(context, id, size, card, style))
    }

    /** For widgets drawn entirely with a Canvas: glass + art in one bitmap. */
    protected fun artViews(ctx: Context, id: Int, card: Bitmap, style: Int): RemoteViews {
        WidgetArt.draw(ctx, Canvas(card), kind, style, card.width.toFloat(), card.height.toFloat(), id)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_image)
        rv.setImageViewBitmap(R.id.glass_bg, card)
        return rv
    }

    protected fun open(ctx: Context, id: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            ctx, id,
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    protected fun openSettings(ctx: Context, id: Int): PendingIntent =
        open(ctx, id, Intent(ctx, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
}

/** Time is drawn by TextClock, so the system ticks it. The widget itself never wakes the phone. */
class ClockWidget : GlassWidgetProvider() {
    override val kind = 0

    private val layouts = intArrayOf(
        R.layout.widget_clock_0, R.layout.widget_clock_1, R.layout.widget_clock_2,
        R.layout.widget_clock_3, R.layout.widget_clock_4, R.layout.widget_clock_5
    )

    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, card: Bitmap, style: Int): RemoteViews {
        val s = style.coerceIn(0, layouts.size - 1)
        val rv = RemoteViews(ctx.packageName, layouts[s])
        rv.setImageViewBitmap(R.id.glass_bg, card)
        val w = size.wDp.toFloat()
        val h = size.hDp.toFloat()
        when (s) {
            0 -> {
                val t = minOf(h * 0.46f, w * 0.20f).coerceAtLeast(14f)
                rv.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_SP, t)
                rv.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_SP, (t * 0.28f).coerceAtLeast(10f))
            }
            1 -> rv.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_SP,
                minOf(h * 0.36f, w * 0.34f).coerceAtLeast(16f))
            2 -> rv.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_SP,
                minOf(h * 0.60f, w * 0.34f).coerceAtLeast(16f))
            3 -> {
                rv.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_SP,
                    minOf(h * 0.34f, w * 0.17f).coerceAtLeast(14f))
                rv.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_SP,
                    minOf(h * 0.20f, w * 0.10f).coerceAtLeast(11f))
            }
        }
        rv.setOnClickPendingIntent(R.id.root, open(ctx, id, Intent(AlarmClock.ACTION_SHOW_ALARMS)))
        return rv
    }
}

class DateWidget : GlassWidgetProvider() {
    override val kind = 1

    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, card: Bitmap, style: Int): RemoteViews {
        val rv = artViews(ctx, id, card, style)
        rv.setOnClickPendingIntent(
            R.id.root,
            open(ctx, id, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
        )
        return rv
    }
}

class BatteryWidget : GlassWidgetProvider() {
    override val kind = 2

    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, card: Bitmap, style: Int): RemoteViews {
        val rv = artViews(ctx, id, card, style)
        rv.setOnClickPendingIntent(R.id.root, open(ctx, id, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)))
        return rv
    }

    // These broadcasts are allowed in the manifest, so battery changes cost almost nothing.
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW, Intent.ACTION_BATTERY_OKAY -> {
                val mgr = AppWidgetManager.getInstance(context)
                for (id in mgr.getAppWidgetIds(ComponentName(context, BatteryWidget::class.java))) {
                    update(context, mgr, id)
                }
            }
        }
    }
}

class WeatherWidget : GlassWidgetProvider() {
    override val kind = 3

    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, card: Bitmap, style: Int): RemoteViews {
        val rv = artViews(ctx, id, card, style)
        rv.setOnClickPendingIntent(R.id.root, open(ctx, id, Intent(ctx, MainActivity::class.java)))
        return rv
    }

    // Draw from the saved weather right away, then refresh from the internet in the background.
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != AppWidgetManager.ACTION_APPWIDGET_UPDATE) return
        if (!Prefs.hasCity(context)) return
        if (Prefs.hasWeather(context) && Prefs.wxAgeMs(context) < 20 * 60_000L) return
        val pending = goAsync()
        Thread {
            try {
                if (WeatherRepo.refresh(context)) {
                    val mgr = AppWidgetManager.getInstance(context)
                    for (id in mgr.getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))) {
                        update(context, mgr, id)
                    }
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class NoteWidget : GlassWidgetProvider() {
    override val kind = 4

    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, card: Bitmap, style: Int): RemoteViews {
        val rv = artViews(ctx, id, card, style)
        rv.setOnClickPendingIntent(R.id.root, openSettings(ctx, id))
        return rv
    }
}

/** Re-draws every glass widget, e.g. after a new wallpaper photo is saved. */
object WidgetUpdater {
    private val providers = listOf(
        ClockWidget::class.java, DateWidget::class.java, BatteryWidget::class.java,
        WeatherWidget::class.java, NoteWidget::class.java
    )

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        for (cls in providers) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isEmpty()) continue
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setClass(ctx, cls)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            ctx.sendBroadcast(intent)
        }
    }
}
