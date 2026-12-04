package com.glassdepth.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * iPhone-style widgets: solid rounded cards (not glass) with bold type.
 * They are extra styles of the normal widgets: clock 5, date 3, battery 3, weather 2, note 2.
 */
object IosWidgetArt {

    private val RED = Color.rgb(255, 59, 48)
    private val GREEN = Color.rgb(48, 209, 88)
    private val ORANGE = Color.rgb(255, 149, 0)
    private val GRAY = Color.rgb(142, 142, 147)

    fun isIos(kind: Int, style: Int): Boolean = when (kind) {
        0 -> style == 5
        1 -> style == 3
        2 -> style == 3
        3 -> style == 2
        4 -> style == 2
        else -> false
    }

    fun background(c: Canvas, kind: Int, w: Float, h: Float, radius: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (kind) {
            0 -> p.color = Color.BLACK
            1 -> p.color = Color.WHITE
            2 -> p.color = Color.rgb(28, 28, 30)
            3 -> p.shader = LinearGradient(
                0f, 0f, 0f, h, Color.rgb(74, 144, 226), Color.rgb(46, 107, 214), Shader.TileMode.CLAMP
            )
            else -> p.shader = LinearGradient(
                0f, 0f, 0f, h, Color.rgb(255, 224, 102), Color.rgb(255, 210, 63), Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(RectF(0f, 0f, w, h), radius, radius, p)
    }

    /** Solid card bitmap for a real widget. */
    fun card(ctx: Context, size: WidgetSize, kind: Int, cornerDp: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size.outW, size.outH, Bitmap.Config.ARGB_8888)
        val k = size.outW.toFloat() / size.spanW.toFloat()
        val r = cornerDp * ctx.resources.displayMetrics.density * k
        background(Canvas(bmp), kind, size.outW.toFloat(), size.outH.toFloat(), r)
        return bmp
    }

    /** Draws the content. Returns false if this style is not an iOS one. */
    fun draw(ctx: Context, c: Canvas, kind: Int, style: Int, w: Float, h: Float, id: Int): Boolean {
        if (!isIos(kind, style)) return false
        when (kind) {
            0 -> analog(c, w, h)
            1 -> calendar(c, w, h)
            2 -> battery(ctx, c, w, h, id)
            3 -> weather(ctx, c, w, h, id)
            else -> note(ctx, c, w, h, id)
        }
        return true
    }

    private fun t(color: Int, size: Float, face: String = "sans-serif", st: Int = Typeface.NORMAL,
                  align: Paint.Align = Paint.Align.LEFT) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(face, st)
        textAlign = align
    }

    private fun fit(p: Paint, text: String, maxW: Float, maxSize: Float): Paint {
        p.textSize = 100f
        val w = p.measureText(text).coerceAtLeast(1f)
        p.textSize = minOf(maxSize, 100f * maxW / w)
        return p
    }

    // ---------------- date: white card, red weekday ----------------

    private fun calendar(c: Canvas, w: Float, h: Float) {
        val now = Date()
        val loc = Locale.getDefault()
        val wk = SimpleDateFormat("EEE", loc).format(now).uppercase()
        val day = SimpleDateFormat("d", loc).format(now)
        val mo = SimpleDateFormat("MMMM", loc).format(now)
        val pad = w * 0.10f
        c.drawText(wk, pad, h * 0.27f, t(RED, h * 0.13f, "sans-serif-medium", Typeface.BOLD))
        c.drawText(day, pad, h * 0.68f, fit(t(Color.BLACK, 10f, "sans-serif-light"), day, w * 0.6f, h * 0.44f))
        c.drawText(mo, pad, h * 0.88f, t(GRAY, h * 0.09f))
    }

    // ---------------- battery: dark card, green ring ----------------

    private fun battery(ctx: Context, c: Canvas, w: Float, h: Float, id: Int) {
        var pct = 78
        if (id >= 0) {
            val s = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = s?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = s?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) pct = level * 100 / scale
        }
        val r = minOf(w, h) * 0.30f
        val cx = w / 2f
        val cy = h * 0.46f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = r * 0.30f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(70, 48, 209, 88)
        }
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(box, 0f, 360f, false, ring)
        ring.color = GREEN
        c.drawArc(box, -90f, 360f * pct / 100f, false, ring)
        c.drawText("$pct%", cx, cy + r * 0.26f, t(Color.WHITE, r * 0.72f, "sans-serif-medium", Typeface.BOLD, Paint.Align.CENTER))
        c.drawText("Battery", cx, h * 0.92f, t(GRAY, h * 0.09f, "sans-serif", Typeface.NORMAL, Paint.Align.CENTER))
    }

    // ---------------- weather: blue card ----------------

    private fun weather(ctx: Context, c: Canvas, w: Float, h: Float, id: Int) {
        val real = id >= 0
        val pad = w * 0.09f
        val white = Color.WHITE
        if (real && !Prefs.hasCity(ctx)) {
            c.drawText("Set your city", pad, h * 0.45f, t(white, h * 0.13f, "sans-serif-medium", Typeface.BOLD))
            c.drawText("GlassDepth > Settings", pad, h * 0.62f, t(Color.argb(210, 255, 255, 255), h * 0.09f))
            return
        }
        val has = real && Prefs.hasWeather(ctx)
        val temp = if (has) Prefs.wxTemp(ctx) else 23
        val code = if (has) Prefs.wxCode(ctx) else 0
        val day = if (has) Prefs.wxDay(ctx) else true
        val city = if (real) Prefs.city(ctx).substringBefore(",") else "Your city"
        val desc = WeatherRepo.describe(code)
        c.drawText(city, pad, h * 0.19f, t(white, h * 0.12f, "sans-serif-medium", Typeface.BOLD))
        c.drawText("$temp°", pad, h * 0.58f, fit(t(white, 10f, "sans-serif-light"), "$temp°", w * 0.5f, h * 0.40f))
        WidgetArt.icon(c, WeatherRepo.iconKind(code), day, pad + h * 0.08f, h * 0.80f, h * 0.10f)
        c.drawText(desc, pad + h * 0.24f, h * 0.84f, t(Color.argb(235, 255, 255, 255), h * 0.09f, "sans-serif-medium"))
    }

    // ---------------- note: yellow card ----------------

    private fun note(ctx: Context, c: Canvas, w: Float, h: Float, id: Int) {
        val text = if (id >= 0) Prefs.noteText(ctx, id) else "Buy milk. Call home. Finish the project."
        val pad = w * 0.09f
        c.drawText("Notes", pad, h * 0.19f, t(Color.rgb(138, 109, 0), h * 0.11f, "sans-serif-medium", Typeface.BOLD))
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(58, 46, 0)
            textSize = h * 0.10f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, (w - pad * 2).toInt().coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(6)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        c.save()
        c.translate(pad, h * 0.27f)
        layout.draw(c)
        c.restore()
    }

    // ---------------- clock: black analog (preview only; the real widget uses AnalogClock) ----------------

    private fun analog(c: Canvas, w: Float, h: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.42f
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = Color.WHITE
            strokeWidth = r * 0.04f
        }
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val inner = if (i % 3 == 0) 0.80f else 0.88f
            c.drawLine(
                cx + (r * inner * Math.sin(a)).toFloat(), cy - (r * inner * Math.cos(a)).toFloat(),
                cx + (r * Math.sin(a)).toFloat(), cy - (r * Math.cos(a)).toFloat(), tick
            )
        }
        val cal = Calendar.getInstance()
        val hourA = Math.toRadians((cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60.0) * 30.0)
        val minA = Math.toRadians(cal.get(Calendar.MINUTE) * 6.0)
        tick.strokeWidth = r * 0.09f
        c.drawLine(cx, cy, cx + (r * 0.5f * Math.sin(hourA)).toFloat(), cy - (r * 0.5f * Math.cos(hourA)).toFloat(), tick)
        tick.strokeWidth = r * 0.06f
        c.drawLine(cx, cy, cx + (r * 0.78f * Math.sin(minA)).toFloat(), cy - (r * 0.78f * Math.cos(minA)).toFloat(), tick)
        c.drawCircle(cx, cy, r * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ORANGE })
    }
}
