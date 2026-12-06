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

    val NAMES = listOf("Tall", "Stack", "Fade", "Thin", "Script", "Glass", "iOS", "iOS serif",
        "Tall fill", "Split", "Outline stack", "Pixel", "Tilt", "Duo", "Duo line", "Duo block")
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
        hh: String, mm: String, date: String, color: Int, cy: Float, color2: Int = 0
    ) {
        when (style) {
            13 -> duo(canvas, w, hh, mm, date, color, if (color2 != 0) color2 else accentOf(color), cy, 0)
            14 -> duo(canvas, w, hh, mm, date, color, if (color2 != 0) color2 else accentOf(color), cy, 1)
            15 -> duo(canvas, w, hh, mm, date, color, if (color2 != 0) color2 else accentOf(color), cy, 2)
            0 -> tall(canvas, w, hh + mm, date, color, cy)
            1 -> stack(canvas, w, hh, mm, date, color, cy)
            2 -> fade(canvas, w, "$hh$mm", date, color, cy)
            3 -> thin(canvas, w, "$hh:$mm", date, color, cy)
            6 -> ios(canvas, w, "$hh:$mm", date, color, cy, "sans-serif-black", Typeface.NORMAL)
            7 -> ios(canvas, w, "$hh:$mm", date, color, cy, "serif", Typeface.BOLD)
            8 -> tallFill(canvas, w, hh + mm, date, color, cy)
            9 -> split(canvas, w, hh, mm, date, color, cy)
            10 -> outlineStack(canvas, w, hh, mm, date, color, cy)
            11 -> pixel(canvas, w, hh, mm, date, color, cy)
            12 -> tilt(canvas, w, "$hh:$mm", date, color, cy)
            else -> script(canvas, w, "$hh:$mm", date, color, cy)
        }
    }

    /** Second colour for the two tone clocks when the wallpaper does not give one. */
    fun accentOf(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        if (hsv[1] < 0.15f) {
            // white or grey text: use a bright blue
            return 0xFF2F6BFF.toInt()
        }
        hsv[0] = (hsv[0] + 180f) % 360f
        hsv[1] = hsv[1].coerceAtLeast(0.7f)
        hsv[2] = 1f
        return Color.HSVToColor(hsv)
    }

    /**
     * Very tall, heavy one line clock like the "Collection" wallpapers: hours in one colour,
     * minutes in a second colour. mode 0 = both solid, 1 = hours as an outline, 2 = solid with a thin outline of the other colour.
     */
    private fun duo(
        c: Canvas, w: Float, hh: String, mm: String, date: String,
        col1: Int, col2: Int, cy: Float, mode: Int
    ) {
        val fill = paint("sans-serif-condensed", Typeface.BOLD).apply { textAlign = Paint.Align.LEFT }
        fit(fill, hh + mm, w * 0.84f)
        val total = fill.measureText(hh + mm)
        val hw = fill.measureText(hh)
        val x0 = (w - total) / 2f
        val sy = 1.7f
        val base = cy + fill.textSize * 0.36f
        val top = cy - fill.textSize * 0.36f * sy
        c.save()
        c.scale(1f, sy, 0f, cy)
        if (mode == 1) {
            val line = Paint(fill).apply {
                style = Paint.Style.STROKE
                strokeWidth = w * 0.0075f
                color = col1
            }
            c.drawText(hh, x0, base, line)
            c.drawText(mm, x0 + hw, base, Paint(fill).apply { color = col2 })
        } else {
            c.drawText(hh, x0, base, Paint(fill).apply { color = col1 })
            c.drawText(mm, x0 + hw, base, Paint(fill).apply { color = col2 })
            if (mode == 2) {
                val edge = Paint(fill).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.004f
                    color = 0x66000000
                }
                c.drawText(hh + mm, x0, base, edge)
            }
        }
        c.restore()
        val d = paint("sans-serif-black").apply { color = col1; letterSpacing = 0.05f }
        d.textSize = w * 0.04f
        c.drawText(date.uppercase(), w / 2f, top - w * 0.02f, d)
    }

    private fun rgba(color: Int, a: Int) = Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))

    /** Tall solid digits that fade towards the bottom, small date line on top. */
    private fun tallFill(c: Canvas, w: Float, time: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-condensed", Typeface.BOLD)
        fit(p, time, w * 0.76f)
        val sy = 2.5f
        val top = cy - p.textSize * 0.36f * sy
        val bottom = cy + p.textSize * 0.36f * sy
        p.shader = LinearGradient(0f, top, 0f, bottom, color, rgba(color, 70), Shader.TileMode.CLAMP)
        c.save()
        c.scale(1f, sy, 0f, cy)
        c.drawText(time, w / 2f, cy + p.textSize * 0.36f, p)
        c.restore()
        val d = paint("sans-serif-medium").apply { this.color = rgba(color, 230) }
        d.textSize = w * 0.045f
        c.drawText(date, w / 2f, top - w * 0.03f, d)
    }

    /** One line: hours solid, minutes outlined. */
    private fun split(c: Canvas, w: Float, hh: String, mm: String, date: String, color: Int, cy: Float) {
        val fill = paint("sans-serif-condensed", Typeface.BOLD).apply {
            this.color = color
            textAlign = Paint.Align.LEFT
        }
        fit(fill, hh + mm, w * 0.86f)
        val line = Paint(fill).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = w * 0.008f
        }
        val hw = fill.measureText(hh)
        val total = fill.measureText(hh + mm)
        val x0 = (w - total) / 2f
        val sy = 1.9f
        val base = cy + fill.textSize * 0.36f
        c.save()
        c.scale(1f, sy, 0f, cy)
        c.drawText(hh, x0, base, fill)
        c.drawText(mm, x0 + hw, base, line)
        c.restore()
        val d = paint("sans-serif-medium").apply { this.color = rgba(color, 230) }
        d.textSize = w * 0.04f
        c.drawText(date, w / 2f, cy - fill.textSize * 0.36f * sy - w * 0.03f, d)
    }

    /** Hours above minutes, both just outlines. */
    private fun outlineStack(c: Canvas, w: Float, hh: String, mm: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-black").apply {
            this.style = Paint.Style.STROKE
            this.color = color
        }
        fit(p, "00", w * 0.56f)
        p.strokeWidth = w * 0.009f
        val b1 = cy - p.textSize * 0.06f
        val b2 = b1 + p.textSize * 0.86f
        c.drawText(hh, w / 2f, b1, p)
        c.drawText(mm, w / 2f, b2, p)
        val d = paint("sans-serif-medium").apply { this.color = rgba(color, 230); letterSpacing = 0.2f }
        d.textSize = w * 0.038f
        c.drawText(date.uppercase(), w / 2f, b2 + w * 0.09f, d)
    }

    private val FONT = arrayOf(
        "111101101101111", "010110010010111", "111001111100111", "111001111001111",
        "101101111001001", "111100111001111", "111100111101111", "111001001001001",
        "111101111101111", "111101111001111"
    )

    /** Dot matrix digits, hours above minutes. */
    private fun pixel(c: Canvas, w: Float, hh: String, mm: String, date: String, color: Int, cy: Float) {
        val cell = w * 0.64f / 7f
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val x0 = (w - cell * 7f) / 2f
        val y0 = cy - cell * 6f
        fun block(txt: String, top: Float) {
            for ((i, ch) in txt.withIndex()) {
                val g = FONT[(ch - '0').coerceIn(0, 9)]
                for (row in 0 until 5) for (col in 0 until 3) {
                    if (g[row * 3 + col] == '1') {
                        val cx = x0 + (i * 4 + col + 0.5f) * cell
                        val cyy = top + (row + 0.5f) * cell
                        c.drawCircle(cx, cyy, cell * 0.44f, dot)
                    }
                }
            }
        }
        block(hh, y0)
        block(mm, y0 + cell * 7f)
        val d = paint("sans-serif-medium").apply { this.color = rgba(color, 230); letterSpacing = 0.2f }
        d.textSize = w * 0.04f
        c.drawText(date.uppercase(), w / 2f, y0 - cell * 0.8f, d)
    }

    /** Heavy time on a slant, date above. */
    private fun tilt(c: Canvas, w: Float, time: String, date: String, color: Int, cy: Float) {
        val p = paint("sans-serif-black").apply { this.color = color }
        fit(p, time, w * 0.82f)
        p.textSize = p.textSize.coerceAtMost(w * 0.30f)
        c.save()
        c.rotate(-9f, w / 2f, cy)
        c.drawText(time, w / 2f, cy + p.textSize * 0.35f, p)
        val d = paint("sans-serif-medium").apply { this.color = rgba(color, 230); letterSpacing = 0.15f }
        d.textSize = w * 0.045f
        c.drawText(date.uppercase(), w / 2f, cy - p.textSize * 0.62f, d)
        c.restore()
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
