package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

/** aspects = width / height of the gallery tile for each style. */
class WidgetKind(
    val title: String,
    val provider: Class<*>,
    val styles: List<String>,
    val aspects: List<Float>
)

object WidgetCatalog {

    val kinds = listOf(
        WidgetKind("Clock", ClockWidget::class.java,
            listOf("Light", "Stack", "Tall", "Script", "Analog", "iOS Analog"),
            listOf(2.1f, 1f, 2.1f, 2.1f, 1f, 1f)),
        WidgetKind("Date", DateWidget::class.java,
            listOf("Big day", "Month", "Line", "iOS Calendar"),
            listOf(1f, 1f, 2.1f, 1f)),
        WidgetKind("Battery", BatteryWidget::class.java,
            listOf("Bar", "Ring", "Segments", "iOS Ring"),
            listOf(2.1f, 1f, 2.1f, 1f)),
        WidgetKind("Weather", WeatherWidget::class.java,
            listOf("Pill", "Card", "iOS Blue"),
            listOf(2.1f, 1.5f, 1.5f)),
        WidgetKind("Note", NoteWidget::class.java,
            listOf("Note", "Quote", "iOS Notes"),
            listOf(1.4f, 1.4f, 1.4f))
    )

    fun indexOf(providerClassName: String): Int =
        kinds.indexOfFirst { it.provider.name == providerClassName }.coerceAtLeast(0)

    /** Cheap glass tile (no wallpaper crop) with the widget's art drawn on it. */
    fun preview(ctx: Context, kind: Int, style: Int, wPx: Int, hPx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val d = ctx.resources.displayMetrics.density
        val r = 22f * d
        val rect = RectF(1f, 1f, wPx - 1f, hPx - 1f)
        if (IosWidgetArt.isIos(kind, style)) {
            IosWidgetArt.background(c, kind, wPx.toFloat(), hPx.toFloat(), r)
            WidgetArt.draw(ctx, c, kind, style, wPx.toFloat(), hPx.toFloat(), -1)
            return bmp
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255) }
        c.drawRoundRect(rect, r, r, fill)
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wPx.toFloat(), hPx.toFloat(),
                intArrayOf(Color.argb(80, 255, 255, 255), Color.argb(0, 255, 255, 255), Color.argb(24, 255, 255, 255)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(rect, r, r, sheen)
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 1.2f * d
            color = Color.argb(140, 255, 255, 255)
        }
        c.drawRoundRect(rect, r, r, rim)
        WidgetArt.draw(ctx, c, if (kind == 0) 0 else kind, style, wPx.toFloat(), hPx.toFloat(), -1)
        return bmp
    }
}
