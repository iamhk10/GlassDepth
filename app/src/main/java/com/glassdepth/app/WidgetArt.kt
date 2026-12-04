package com.glassdepth.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
 * Draws widget contents (on top of the glass panel) with a Canvas.
 * kind: 0 clock (previews only), 1 date, 2 battery, 3 weather, 4 note.
 * id < 0 means "preview": sample data is used instead of real data.
 */
object WidgetArt {

    private val QUOTES = listOf(
        "Small steps still move you forward.", "Make it simple, then make it great.",
        "Focus on today, not on everything.", "Done is better than perfect.",
        "Stay curious. Keep building.", "One good hour beats ten distracted ones.",
        "Your future self is watching.", "Start before you feel ready.",
        "Quiet effort adds up.", "Learn something new today.",
        "Consistency beats intensity.", "Breathe. Then begin."
    )

    private fun p(color: Int, size: Float, face: String = "sans-serif", st: Int = Typeface.NORMAL,
                  align: Paint.Align = Paint.Align.CENTER) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(face, st)
        textAlign = align
        setShadowLayer(size * 0.08f, 0f, size * 0.03f, Color.argb(60, 0, 0, 0))
    }

    private fun fit(paint: Paint, text: String, maxW: Float, maxSize: Float): Paint {
        paint.textSize = 100f
        val w = paint.measureText(text).coerceAtLeast(1f)
        paint.textSize = minOf(maxSize, 100f * maxW / w)
        return paint
    }

    private const val WHITE = Color.WHITE
    private val SOFT = Color.argb(215, 255, 255, 255)

    fun draw(ctx: Context, c: Canvas, kind: Int, style: Int, w: Float, h: Float, id: Int) {
        if (IosWidgetArt.draw(ctx, c, kind, style, w, h, id)) return
        when (kind) {
            0 -> clockPreview(c, style, w, h)
            1 -> date(c, style, w, h)
            2 -> battery(ctx, c, style, w, h, id)
            3 -> weather(ctx, c, style, w, h, id)
            else -> note(ctx, c, style, w, h, id)
        }
    }

    // ---------------- clock (only for gallery previews; the real widget uses TextClock) ----------------

    private fun clockPreview(c: Canvas, style: Int, w: Float, h: Float) {
        val now = Date()
        val hm = SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
        val hh = hm.substring(0, 2)
        val mm = hm.substring(3, 5)
        val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
        when (style) {
            0 -> {
                c.drawText(hm, w / 2f, h * 0.60f, fit(p(WHITE, 10f, "sans-serif-light"), hm, w * 0.62f, h * 0.55f))
                c.drawText(date, w / 2f, h * 0.82f, fit(p(SOFT, 10f), date, w * 0.6f, h * 0.12f))
            }
            1 -> {
                val t = fit(p(WHITE, 10f, "sans-serif-black"), "00", w * 0.55f, h * 0.5f)
                c.drawText(hh, w / 2f, h * 0.48f, t)
                c.drawText(mm, w / 2f, h * 0.48f + t.textSize * 0.85f, t)
            }
            2 -> {
                val s = hh + mm
                c.drawText(s, w / 2f, h * 0.64f, fit(p(WHITE, 10f, "sans-serif-condensed", Typeface.BOLD), s, w * 0.76f, h * 0.6f))
            }
            3 -> {
                c.drawText(hm, w / 2f, h * 0.50f, fit(p(WHITE, 10f, "sans-serif-light"), hm, w * 0.46f, h * 0.38f))
                c.drawText(date, w / 2f, h * 0.76f, fit(p(WHITE, 10f, "cursive", Typeface.ITALIC), date, w * 0.7f, h * 0.2f))
            }
            else -> analog(c, w, h)
        }
    }

    private fun analog(c: Canvas, w: Float, h: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.40f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = r * 0.06f; color = SOFT
        }
        c.drawCircle(cx, cy, r, ring)
        val cal = Calendar.getInstance()
        val hourA = Math.toRadians(((cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60.0) * 30.0) - 90.0)
        val minA = Math.toRadians(cal.get(Calendar.MINUTE) * 6.0 - 90.0)
        val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = WHITE
        }
        hand.strokeWidth = r * 0.10f
        c.drawLine(cx, cy, cx + (r * 0.5f * Math.cos(hourA)).toFloat(), cy + (r * 0.5f * Math.sin(hourA)).toFloat(), hand)
        hand.strokeWidth = r * 0.07f
        c.drawLine(cx, cy, cx + (r * 0.8f * Math.cos(minA)).toFloat(), cy + (r * 0.8f * Math.sin(minA)).toFloat(), hand)
    }

    // ---------------- date ----------------

    private fun date(c: Canvas, style: Int, w: Float, h: Float) {
        val now = Date()
        val loc = Locale.getDefault()
        when (style) {
            0 -> {
                val day = SimpleDateFormat("d", loc).format(now)
                val wk = SimpleDateFormat("EEEE", loc).format(now).uppercase()
                val mo = SimpleDateFormat("MMMM yyyy", loc).format(now)
                c.drawText(wk, w / 2f, h * 0.24f, fit(p(SOFT, 10f, "sans-serif-medium"), wk, w * 0.7f, h * 0.11f))
                c.drawText(day, w / 2f, h * 0.68f, fit(p(WHITE, 10f, "sans-serif-light"), day, w * 0.7f, h * 0.48f))
                c.drawText(mo, w / 2f, h * 0.88f, fit(p(SOFT, 10f), mo, w * 0.7f, h * 0.10f))
            }
            1 -> month(c, w, h)
            else -> {
                val s = SimpleDateFormat("EEE, d MMM", loc).format(now)
                c.drawText(s, w / 2f, h * 0.64f, fit(p(WHITE, 10f, "sans-serif-medium"), s, w * 0.8f, h * 0.42f))
            }
        }
    }

    private fun month(c: Canvas, w: Float, h: Float) {
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val title = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
        c.drawText(title, w / 2f, h * 0.14f, fit(p(WHITE, 10f, "sans-serif-medium"), title, w * 0.6f, h * 0.08f))
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val offset = (cal.get(Calendar.DAY_OF_WEEK) - cal.firstDayOfWeek + 7) % 7
        val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cw = w * 0.88f / 7f
        val left = w * 0.06f
        val small = h * 0.058f
        val letters = "SMTWTFS"
        val head = p(Color.argb(150, 255, 255, 255), small)
        for (i in 0 until 7) {
            val ch = letters[(cal.firstDayOfWeek - 1 + i) % 7].toString()
            c.drawText(ch, left + cw * (i + 0.5f), h * 0.26f, head)
        }
        val ch = (h * 0.62f) / 6f
        val num = p(WHITE, small)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255) }
        val dark = p(Color.rgb(20, 20, 30), small, "sans-serif-medium")
        for (d in 1..days) {
            val idx = offset + d - 1
            val x = left + cw * ((idx % 7) + 0.5f)
            val y = h * 0.34f + ch * ((idx / 7) + 0.5f)
            if (d == today) {
                c.drawCircle(x, y - small * 0.33f, small * 0.95f, ring)
                c.drawText(d.toString(), x, y, dark)
            } else {
                c.drawText(d.toString(), x, y, num)
            }
        }
    }

    // ---------------- battery ----------------

    private fun battery(ctx: Context, c: Canvas, style: Int, w: Float, h: Float, id: Int) {
        var pct = 78
        var charging = false
        if (id >= 0) {
            val s = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = s?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = s?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val st = s?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            if (level >= 0 && scale > 0) pct = level * 100 / scale
            charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        }
        val label = "$pct%"
        val sub = if (charging) "Charging" else "Battery"
        when (style) {
            0 -> {
                c.drawText(label, w * 0.30f, h * 0.60f, fit(p(WHITE, 10f, "sans-serif-medium"), label, w * 0.40f, h * 0.45f))
                c.drawText(sub, w * 0.70f, h * 0.44f, fit(p(SOFT, 10f), sub, w * 0.30f, h * 0.16f))
                val bar = RectF(w * 0.52f, h * 0.54f, w * 0.88f, h * 0.54f + h * 0.10f)
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
                c.drawRoundRect(bar, h, h, bp)
                bp.color = WHITE
                c.drawRoundRect(RectF(bar.left, bar.top, bar.left + bar.width() * pct / 100f, bar.bottom), h, h, bp)
            }
            1 -> {
                val r = minOf(w, h) * 0.34f
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE; strokeWidth = r * 0.24f; strokeCap = Paint.Cap.ROUND
                    color = Color.argb(70, 255, 255, 255)
                }
                val box = RectF(w / 2f - r, h / 2f - r, w / 2f + r, h / 2f + r)
                c.drawArc(box, 0f, 360f, false, ring)
                ring.color = WHITE
                c.drawArc(box, -90f, 360f * pct / 100f, false, ring)
                c.drawText(label, w / 2f, h / 2f + r * 0.28f, p(WHITE, r * 0.78f, "sans-serif-medium"))
            }
            else -> {
                val segW = w * 0.14f
                val gap = w * 0.025f
                val total = segW * 4 + gap * 3
                val startX = w * 0.08f
                val top = h * 0.30f
                val bp = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 4) {
                    val full = pct >= (i + 1) * 25 - 12
                    bp.color = if (full) WHITE else Color.argb(70, 255, 255, 255)
                    val x = startX + i * (segW + gap)
                    c.drawRoundRect(RectF(x, top, x + segW, h * 0.70f), segW / 2f, segW / 2f, bp)
                }
                c.drawText(label, startX + total + (w - startX - total) / 2f, h * 0.60f,
                    fit(p(WHITE, 10f, "sans-serif-medium"), label, (w - startX - total) * 0.85f, h * 0.38f))
            }
        }
    }

    // ---------------- weather ----------------

    private fun weather(ctx: Context, c: Canvas, style: Int, w: Float, h: Float, id: Int) {
        val real = id >= 0
        if (real && !Prefs.hasCity(ctx)) {
            c.drawText("Set your city", w / 2f, h * 0.48f, fit(p(WHITE, 10f, "sans-serif-medium"), "Set your city", w * 0.7f, h * 0.2f))
            c.drawText("in GlassDepth > Settings", w / 2f, h * 0.68f, fit(p(SOFT, 10f), "in GlassDepth > Settings", w * 0.8f, h * 0.12f))
            return
        }
        val temp = if (real && Prefs.hasWeather(ctx)) Prefs.wxTemp(ctx) else 23
        val feels = if (real && Prefs.hasWeather(ctx)) Prefs.wxFeels(ctx) else 26
        val code = if (real && Prefs.hasWeather(ctx)) Prefs.wxCode(ctx) else 0
        val day = if (real && Prefs.hasWeather(ctx)) Prefs.wxDay(ctx) else true
        val city = if (real) Prefs.city(ctx).substringBefore(",") else "Your city"
        val desc = WeatherRepo.describe(code)
        if (style == 0) {
            icon(c, WeatherRepo.iconKind(code), day, w * 0.22f, h * 0.5f, minOf(w * 0.14f, h * 0.30f))
            c.drawText("$temp°", w * 0.62f, h * 0.56f, fit(p(WHITE, 10f, "sans-serif-medium"), "$temp°", w * 0.30f, h * 0.46f))
            c.drawText(desc, w * 0.62f, h * 0.78f, fit(p(SOFT, 10f), desc, w * 0.40f, h * 0.14f))
        } else {
            c.drawText(city, w / 2f, h * 0.16f, fit(p(SOFT, 10f, "sans-serif-medium"), city, w * 0.7f, h * 0.10f))
            icon(c, WeatherRepo.iconKind(code), day, w * 0.28f, h * 0.52f, minOf(w, h) * 0.17f)
            c.drawText("$temp°", w * 0.68f, h * 0.60f, fit(p(WHITE, 10f, "sans-serif-light"), "$temp°", w * 0.40f, h * 0.36f))
            c.drawText("$desc, feels like $feels°", w / 2f, h * 0.88f,
                fit(p(SOFT, 10f), "$desc, feels like $feels°", w * 0.84f, h * 0.09f))
        }
    }

    fun icon(c: Canvas, kind: Int, day: Boolean, cx: Float, cy: Float, r: Float) {
        val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (day) Color.rgb(255, 205, 64) else Color.rgb(220, 226, 255) }
        val cloud = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(245, 255, 255, 255) }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = r * 0.12f
            color = Color.rgb(120, 200, 255)
        }
        fun cloudShape(x: Float, y: Float, s: Float) {
            c.drawCircle(x - s * 0.45f, y + s * 0.1f, s * 0.38f, cloud)
            c.drawCircle(x + s * 0.05f, y - s * 0.12f, s * 0.5f, cloud)
            c.drawCircle(x + s * 0.5f, y + s * 0.12f, s * 0.36f, cloud)
            c.drawRect(x - s * 0.45f, y + s * 0.1f, x + s * 0.5f, y + s * 0.48f, cloud)
        }
        when (kind) {
            0 -> c.drawCircle(cx, cy, r * 0.7f, sun)
            1 -> { c.drawCircle(cx + r * 0.35f, cy - r * 0.35f, r * 0.55f, sun); cloudShape(cx - r * 0.1f, cy + r * 0.15f, r) }
            2, 6 -> cloudShape(cx, cy, r)
            3, 5 -> {
                cloudShape(cx, cy - r * 0.2f, r)
                for (i in -1..1) c.drawLine(cx + i * r * 0.45f, cy + r * 0.55f, cx + i * r * 0.45f - r * 0.12f, cy + r * 0.9f, line)
            }
            else -> {
                cloudShape(cx, cy - r * 0.2f, r)
                for (i in -1..1) c.drawCircle(cx + i * r * 0.45f, cy + r * 0.75f, r * 0.07f, cloud)
            }
        }
    }

    // ---------------- note / quote ----------------

    private fun note(ctx: Context, c: Canvas, style: Int, w: Float, h: Float, id: Int) {
        val text: String
        val head: String
        if (style == 0) {
            head = "NOTE"
            text = if (id >= 0) Prefs.noteText(ctx, id) else "Buy milk. Call home. Finish the project."
        } else {
            head = "QUOTE OF THE DAY"
            text = QUOTES[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % QUOTES.size]
        }
        val pad = w * 0.08f
        c.drawText(head, pad, h * 0.17f, p(Color.argb(170, 255, 255, 255), h * 0.075f, "sans-serif-medium", Typeface.NORMAL, Paint.Align.LEFT))
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WHITE
            textSize = h * if (style == 0) 0.10f else 0.12f
            typeface = Typeface.create(if (style == 0) "sans-serif" else "serif", if (style == 0) Typeface.NORMAL else Typeface.ITALIC)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, (w - pad * 2).toInt().coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(if (style == 0) 6 else 5)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        c.save()
        c.translate(pad, h * 0.25f)
        layout.draw(c)
        c.restore()
    }
}
