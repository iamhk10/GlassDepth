package com.glassdepth.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface

/**
 * Big wallpaper clocks. Drawn with a Canvas so they can be outlined, stretched and faded.
 * Only system fonts are used, so the app needs no font files.
 */
object ClockPainter {

    val NAMES = listOf("Tall", "Stack", "Fade", "Thin", "Script", "Glass", "iOS", "iOS serif")
    const val GLASS = 5

    private fun paint(face: String, style: Int = Typeface.NORMAL) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(face, style)
        textAlign = Paint.Align.CENTER
    }

    private fun fit(p: Paint, text: String, targetW: Float) {
        p.textSize = 100f
        val w = p.measureText(text).coerceAtLeast(1f)
        p.textSize = 100f * targetW / w
    }

    /** cy = vertical centre in pixels. hh and mm are already zero padded. */
    fun draw(
        canvas: Canvas, w: Float, h: Float, style: Int,
        hh: String, mm: String, date: String, color: Int, cy: Float
    ) {
        when (style) {
            0 -> tall(canvas, w, hh + mm, date, color, cy)
            1 -> stack(canvas, w, hh, mm, date, color, cy)
            2 -> fade(canvas, w, "$hh$mm", date, color, cy)
            3 -> thin(canvas, w, "$hh:$mm", date, color, cy)
            6 -> ios(canvas, w, "$hh:$mm", date, color, cy, "sans-serif-black", Typeface.NORMAL)
            7 -> ios(canvas, w, "$hh:$mm", date, color, cy, "serif", Typeface.BOLD)
            else -> script(canvas, w, "$hh:$mm", date, color, cy)
        }
    }

    /** Lock screen look: small date line on top, one big heavy time line below. */
    private fun ios(
        c: Canvas, w: Float, time: String, date: String, color: Int, cy: Float, face: String, st: Int
    ) {
        val p = paint(face, st).apply { this.color = color }
        fit(p, time, w * 0.80f)
        p.textSize = p.textSize.coerceAtMost(w * 0.30f)
        val base = cy + p.textSize * 0.35f
        c.drawText(time, w / 2f, base, p)
        val d = paint("sans-serif-medium").apply {
            this.color = Color.argb(225, Color.red(color), Color.green(color), Color.blue(color))
        }
        d.textSize = w * 0.050f
        c.drawText(date, w / 2f, base - p.textSize * 0.92f, d)
    }

    private fun tall(c: Canvas, w: Float, time: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-condensed", Typeface.BOLD).apply {
            style = Paint.Style.STROKE
            this.color = color
        }
        fit(p, time, w * 0.72f)
        p.strokeWidth = w * 0.007f
        val sy = 2.3f
        c.save()
        c.scale(1f, sy, 0f, cy)
        c.drawText(time, w / 2f, cy + p.textSize * 0.36f, p)
        c.restore()
        val bottom = cy + p.textSize * 0.36f * sy
        val d = paint("sans-serif-medium").apply { this.color = color; letterSpacing = 0.25f }
        d.textSize = w * 0.035f
        c.drawText(date.uppercase(), w / 2f, bottom + w * 0.08f, d)
    }

    private fun stack(c: Canvas, w: Float, hh: String, mm: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-black").apply { this.color = color }
        fit(p, "00", w * 0.50f)
        val b1 = cy - p.textSize * 0.06f
        val b2 = b1 + p.textSize * 0.82f
        c.drawText(hh, w / 2f, b1, p)
        c.drawText(mm, w / 2f, b2, p)
        val d = paint("sans-serif-medium").apply { this.color = color; letterSpacing = 0.2f }
        d.textSize = w * 0.04f
        c.drawText(date.uppercase(), w / 2f, b2 + w * 0.10f, d)
    }

    private fun fade(c: Canvas, w: Float, time: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-condensed", Typeface.BOLD)
        fit(p, time, w * 0.62f)
        val sy = 2.0f
        val top = cy - p.textSize * 0.36f * sy
        val bottom = cy + p.textSize * 0.36f * sy
        p.shader = LinearGradient(
            0f, top, 0f, bottom,
            color, Color.argb(30, Color.red(color), Color.green(color), Color.blue(color)),
            Shader.TileMode.CLAMP
        )
        c.save()
        c.scale(1f, sy, 0f, cy)
        c.drawText(time, w / 2f, cy + p.textSize * 0.36f, p)
        c.restore()
        val d = paint("cursive", Typeface.ITALIC).apply { this.color = Color.rgb(255, 214, 64) }
        d.textSize = w * 0.07f
        c.drawText(date, w / 2f, cy + w * 0.03f, d)
    }

    private fun thin(c: Canvas, w: Float, time: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-thin").apply { this.color = color }
        fit(p, time, w * 0.74f)
        c.drawText(time, w / 2f, cy + p.textSize * 0.35f, p)
        val d = paint("sans-serif-light").apply { this.color = color; letterSpacing = 0.3f }
        d.textSize = w * 0.032f
        c.drawText(date.uppercase(), w / 2f, cy + p.textSize * 0.35f + w * 0.08f, d)
    }

    private fun script(c: Canvas, w: Float, time: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-light").apply { this.color = color }
        fit(p, time, w * 0.50f)
        c.drawText(time, w / 2f, cy, p)
        val d = paint("cursive", Typeface.ITALIC).apply { this.color = color }
        fit(d, date, w * 0.66f)
        d.textSize = d.textSize.coerceAtMost(w * 0.11f)
        c.drawText(date, w / 2f, cy + d.textSize * 1.25f, d)
    }
}
