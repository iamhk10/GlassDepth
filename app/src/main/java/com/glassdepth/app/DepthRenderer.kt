package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One drawing routine used by both the live wallpaper and the in-app preview.
 * Layers back to front: photo, clock, subject cutout. Each layer moves a different amount.
 */
class DepthRenderer(private val ctx: Context) {

    private var bg: Bitmap? = null
    private var fg: Bitmap? = null
    private var blurred: Bitmap? = null
    private var w = 0
    private var h = 0

    private val bgBase = RectF()
    private val lensRect = RectF()
    private val glassRect = RectF()
    private val glassPath = Path()
    private var glassRadius = 0f
    private var laidOutFor = ""

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val tintPaint = Paint().apply { color = Color.argb(46, 255, 255, 255) }
    private val sheenPaint = Paint()
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    }
    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private var minuteKey = -1L
    private var hh = "00"
    private var mm = "00"
    private var dateText = ""
    private val effects = Effects()

    fun setLayers(background: Bitmap?, foreground: Bitmap?) {
        bg = background
        fg = foreground
        blurred = background?.let { GlassRenderer.blur(it, 70) }
        laidOutFor = ""
    }

    fun hasLayers(): Boolean = bg != null

    fun resize(width: Int, height: Int) {
        w = width
        h = height
        laidOutFor = ""
    }

    /** Is the minute different from the last draw? Used so a still wallpaper redraws once a minute. */
    fun minuteChanged(): Boolean = System.currentTimeMillis() / 60000L != minuteKey

    private fun refreshTime() {
        val now = System.currentTimeMillis()
        minuteKey = now / 60000L
        val is24 = android.text.format.DateFormat.is24HourFormat(ctx)
        val d = Date(now)
        val loc = Locale.getDefault()
        hh = SimpleDateFormat(if (is24) "HH" else "hh", loc).format(d)
        mm = SimpleDateFormat("mm", loc).format(d)
        dateText = SimpleDateFormat("EEE, d MMM", loc).format(d)
    }

    private fun layout(cfg: WallCfg) {
        val key = "$w,$h,${cfg.y}"
        if (key == laidOutFor || w == 0 || h == 0) return
        laidOutFor = key
        val wf = w.toFloat()
        val hf = h.toFloat()
        bgBase.set(-0.05f * wf, -0.05f * hf, 1.05f * wf, 1.05f * hf)

        val gw = wf * 0.80f
        val gh = wf * 0.46f
        val cy = (hf * cfg.y / 100f).coerceIn(gh / 2f, hf - gh / 2f)
        glassRect.set((wf - gw) / 2f, cy - gh / 2f, (wf + gw) / 2f, cy + gh / 2f)
        glassRadius = gw * 0.10f
        glassPath.reset()
        glassPath.addRoundRect(glassRect, glassRadius, glassRadius, Path.Direction.CW)

        val gx = glassRect.centerX()
        val gy = glassRect.centerY()
        val lens = 1.06f
        lensRect.set(
            gx + (bgBase.left - gx) * lens, gy + (bgBase.top - gy) * lens,
            gx + (bgBase.right - gx) * lens, gy + (bgBase.bottom - gy) * lens
        )
        sheenPaint.shader = LinearGradient(
            glassRect.left, glassRect.top, glassRect.right, glassRect.bottom,
            intArrayOf(Color.argb(90, 255, 255, 255), Color.argb(0, 255, 255, 255), Color.argb(26, 255, 255, 255)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        rimPaint.strokeWidth = maxOf(2f, wf * 0.003f)
        rimPaint.shader = LinearGradient(
            glassRect.left, glassRect.top, glassRect.right, glassRect.bottom,
            intArrayOf(Color.argb(190, 255, 255, 255), Color.argb(26, 255, 255, 255), Color.argb(110, 255, 255, 255)),
            null, Shader.TileMode.CLAMP
        )
        timePaint.textSize = gh * 0.48f
        timePaint.setShadowLayer(gh * 0.04f, 0f, gh * 0.012f, Color.argb(70, 0, 0, 0))
        datePaint.textSize = gh * 0.11f
    }

    /** tx, ty are the tilt in -1..1. */
    fun draw(canvas: Canvas, cfg: WallCfg, tx: Float, ty: Float) {
        val photo = bg ?: return
        if (w == 0 || h == 0) return
        if (minuteChanged()) refreshTime()
        layout(cfg)

        val shift = w * 0.056f * (cfg.parallax / 100f)
        val bgX = tx * shift * 0.25f
        val bgY = ty * shift * 0.25f
        val clX = tx * shift * 0.60f
        val clY = ty * shift * 0.60f

        canvas.drawColor(Color.BLACK)

        canvas.save()
        canvas.translate(bgX, bgY)
        canvas.drawBitmap(photo, null, bgBase, bitmapPaint)
        canvas.restore()

        if (cfg.on) {
            val label = when {
                cfg.text.isNotBlank() -> cfg.text.trim()
                cfg.showDate -> dateText
                else -> ""
            }
            val sz = cfg.size.coerceIn(40, 160) / 100f
            val offX = (cfg.x - 50) / 100f * w
            if (cfg.style == ClockPainter.GLASS) {
                canvas.save()
                canvas.translate(offX, 0f)
                canvas.scale(sz, sz, w / 2f, glassRect.centerY() + clY)
                drawGlass(canvas, cfg, bgX, bgY, clX, clY, label)
                canvas.restore()
            } else {
                val cy = h * cfg.y / 100f
                canvas.save()
                canvas.translate(clX + offX, clY)
                canvas.scale(sz, sz, w / 2f, cy)
                ClockPainter.draw(canvas, w.toFloat(), h.toFloat(), cfg.style, hh, mm, label, cfg.color, cy, cfg.color2)
                canvas.restore()
            }
        }

        fg?.takeIf { cfg.depth }?.let {
            canvas.save()
            canvas.translate(tx * shift, ty * shift)
            canvas.drawBitmap(it, null, bgBase, bitmapPaint)
            canvas.restore()
        }

        effects.draw(canvas, cfg.effect, w, h)
    }

    private fun drawGlass(
        canvas: Canvas, cfg: WallCfg, bgX: Float, bgY: Float, cx: Float, cy: Float, label: String
    ) {
        timePaint.color = cfg.color
        datePaint.color = Color.argb(220, Color.red(cfg.color), Color.green(cfg.color), Color.blue(cfg.color))
        canvas.save()
        canvas.translate(cx, cy)
        canvas.clipPath(glassPath)
        blurred?.let {
            canvas.translate(bgX - cx, bgY - cy)
            canvas.drawBitmap(it, null, lensRect, bitmapPaint)
            canvas.translate(cx - bgX, cy - bgY)
        }
        canvas.drawRect(glassRect, tintPaint)
        canvas.drawRect(glassRect, sheenPaint)
        canvas.restore()

        canvas.save()
        canvas.translate(cx, cy)
        val inset = rimPaint.strokeWidth / 2f
        canvas.drawRoundRect(
            glassRect.left + inset, glassRect.top + inset,
            glassRect.right - inset, glassRect.bottom - inset,
            glassRadius - inset, glassRadius - inset, rimPaint
        )
        val fm = timePaint.fontMetrics
        val base = glassRect.centerY() - (fm.ascent + fm.descent) / 2f - glassRect.height() * 0.08f
        canvas.drawText("$hh:$mm", glassRect.centerX(), base, timePaint)
        canvas.drawText(label, glassRect.centerX(), glassRect.bottom - glassRect.height() * 0.16f, datePaint)
        canvas.restore()
    }
}
