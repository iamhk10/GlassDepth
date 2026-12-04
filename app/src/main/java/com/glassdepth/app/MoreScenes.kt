package com.glassdepth.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.glassdepth.app.SceneFactory.col
import com.glassdepth.app.SceneFactory.glow
import com.glassdepth.app.SceneFactory.pines
import com.glassdepth.app.SceneFactory.ridge
import com.glassdepth.app.SceneFactory.sky
import com.glassdepth.app.SceneFactory.skyline
import com.glassdepth.app.SceneFactory.stars
import java.util.Random

/**
 * More built-in wallpapers in the style of "clock behind the subject" posters.
 * Every subject is an original silhouette drawn with paths, so there are no image files.
 * The subject goes on the front layer, so the big clock sits behind it.
 */
object MoreScenes {

    val NAMES = listOf(
        "Night rider", "Misty deer", "Wolf rock", "Sail away", "Sports car",
        "Runway", "Cabin mist", "Lone bird", "Peek cat", "Lighthouse",
        "Astronaut", "Campfire", "Balloons", "Rooftop", "Hoodie blue",
        "Sakura tree", "Rainy street", "Snow cabin"
    )

    private val W = Color.WHITE
    private val DARK = 0xFF111111.toInt()

    val LOOKS = listOf(
        SceneFactory.Look(8, DARK, 30),            // Night rider
        SceneFactory.Look(0, W, 32),               // Misty deer
        SceneFactory.Look(10, W, 32),              // Wolf rock
        SceneFactory.Look(8, W, 30),               // Sail away
        SceneFactory.Look(8, W, 30),               // Sports car
        SceneFactory.Look(2, W, 30),               // Runway
        SceneFactory.Look(0, W, 30),               // Cabin mist
        SceneFactory.Look(9, 0xFFFFD640.toInt(), 30), // Lone bird
        SceneFactory.Look(0, 0xFF6EE7A0.toInt(), 32, 4), // Peek cat
        SceneFactory.Look(12, W, 30),              // Lighthouse
        SceneFactory.Look(0, DARK, 32),            // Astronaut
        SceneFactory.Look(11, 0xFFFFD640.toInt(), 30, 5), // Campfire
        SceneFactory.Look(9, 0xFFFF5C93.toInt(), 30),  // Balloons
        SceneFactory.Look(2, W, 30),               // Rooftop
        SceneFactory.Look(1, W, 36),               // Hoodie blue
        SceneFactory.Look(0, 0xFF7A1F4A.toInt(), 32, 3), // Sakura tree
        SceneFactory.Look(8, W, 30, 1),            // Rainy street
        SceneFactory.Look(3, W, 30, 2)             // Snow cabin
    )

    // ---------------- tiny helpers ----------------

    private fun fillPaint(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = c }

    private fun linePaint(c: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).also {
        it.color = c
        it.style = Paint.Style.STROKE
        it.strokeWidth = width
        it.strokeCap = Paint.Cap.ROUND
    }

    /** Polygon from (x, y) pairs given in units of s; y is measured upwards from baseY. */
    private fun poly(c: Canvas, cx: Float, baseY: Float, s: Float, p: Paint, vararg pts: Float) {
        val path = Path()
        var i = 0
        while (i < pts.size) {
            val x = cx + pts[i] * s
            val y = baseY - pts[i + 1] * s
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            i += 2
        }
        path.close()
        c.drawPath(path, p)
    }

    private fun circle(c: Canvas, cx: Float, baseY: Float, s: Float, x: Float, y: Float, r: Float, p: Paint) {
        c.drawCircle(cx + x * s, baseY - y * s, r * s, p)
    }

    private fun oval(c: Canvas, cx: Float, baseY: Float, s: Float, l: Float, b: Float, r: Float, t: Float, p: Paint) {
        c.drawOval(RectF(cx + l * s, baseY - t * s, cx + r * s, baseY - b * s), p)
    }

    private fun line(c: Canvas, cx: Float, baseY: Float, s: Float, x1: Float, y1: Float, x2: Float, y2: Float, p: Paint) {
        c.drawLine(cx + x1 * s, baseY - y1 * s, cx + x2 * s, baseY - y2 * s, p)
    }

    private fun ground(c: Canvas, w: Float, baseY: Float, h: Float, color: Int) {
        c.drawRect(0f, baseY, w, h, fillPaint(color))
    }

    private fun rock(c: Canvas, cx: Float, baseY: Float, width: Float, color: Int) {
        c.drawOval(RectF(cx - width / 2f, baseY - width * 0.10f, cx + width / 2f, baseY + width * 0.14f), fillPaint(color))
    }

    private fun perspectiveRoad(c: Canvas, w: Float, h: Float, horizon: Float, road: Int, stripe: Int, dashed: Boolean) {
        val p = fillPaint(road)
        val path = Path()
        path.moveTo(w * 0.47f, horizon)
        path.lineTo(w * 0.53f, horizon)
        path.lineTo(w * 1.25f, h)
        path.lineTo(w * -0.25f, h)
        path.close()
        c.drawPath(path, p)
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.shader = LinearGradient(0f, horizon, 0f, h, Color.TRANSPARENT, stripe, Shader.TileMode.CLAMP)
            it.style = Paint.Style.STROKE
            it.strokeWidth = w * 0.012f
            if (dashed) it.pathEffect = android.graphics.DashPathEffect(floatArrayOf(w * 0.07f, w * 0.05f), 0f)
        }
        c.drawLine(w * 0.5f, horizon, w * 0.5f, h, lp)
    }

    // ---------------- subjects ----------------

    private fun person(c: Canvas, cx: Float, baseY: Float, s: Float, body: Int, cap: Boolean) {
        val p = fillPaint(body)
        poly(c, cx, baseY, s, p,
            -0.05f, 0.73f, -0.20f, 0.68f, -0.27f, 0.40f, -0.24f, 0.30f,
            0.24f, 0.30f, 0.27f, 0.40f, 0.20f, 0.68f, 0.05f, 0.73f)
        poly(c, cx, baseY, s, p, -0.17f, 0.31f, -0.02f, 0.31f, -0.03f, 0f, -0.18f, 0f)
        poly(c, cx, baseY, s, p, 0.02f, 0.31f, 0.17f, 0.31f, 0.18f, 0f, 0.03f, 0f)
        circle(c, cx, baseY, s, 0f, 0.82f, 0.075f, p)
        if (cap) {
            c.drawArc(RectF(cx - 0.085f * s, baseY - 0.915f * s, cx + 0.085f * s, baseY - 0.76f * s), 180f, 180f, true, p)
            c.drawRect(cx, baseY - 0.835f * s, cx + 0.15f * s, baseY - 0.815f * s, p)
        }
    }

    private fun quadruped(c: Canvas, cx: Float, baseY: Float, s: Float, body: Int, deer: Boolean) {
        val p = fillPaint(body)
        oval(c, cx, baseY, s, -0.30f, 0.28f, 0.22f, 0.50f, p)
        for (x in floatArrayOf(-0.26f, -0.19f, 0.10f, 0.17f)) {
            poly(c, cx, baseY, s, p, x, 0.36f, x + 0.04f, 0.36f, x + 0.035f, 0f, x + 0.005f, 0f)
        }
        poly(c, cx, baseY, s, p, 0.12f, 0.42f, 0.25f, 0.80f, 0.34f, 0.77f, 0.27f, 0.38f)
        oval(c, cx, baseY, s, 0.26f, 0.72f, 0.43f, 0.84f, p)
        if (deer) {
            val a = linePaint(body, 0.012f * s)
            for (k in 0..1) {
                val o = k * 0.06f
                line(c, cx, baseY, s, 0.31f + o, 0.84f, 0.27f + o, 1.06f, a)
                line(c, cx, baseY, s, 0.285f + o, 0.95f, 0.21f + o, 1.01f, a)
                line(c, cx, baseY, s, 0.272f + o, 1.02f, 0.34f + o, 1.09f, a)
            }
            poly(c, cx, baseY, s, p, -0.30f, 0.48f, -0.34f, 0.44f, -0.30f, 0.42f)
        } else {
            poly(c, cx, baseY, s, p, 0.30f, 0.83f, 0.31f, 0.93f, 0.36f, 0.84f)
            poly(c, cx, baseY, s, p, 0.37f, 0.83f, 0.40f, 0.92f, 0.42f, 0.82f)
            poly(c, cx, baseY, s, p, -0.30f, 0.46f, -0.47f, 0.30f, -0.45f, 0.22f, -0.28f, 0.38f)
        }
    }

    private fun sailboat(c: Canvas, cx: Float, baseY: Float, s: Float, hull: Int, sail: Int) {
        poly(c, cx, baseY, s, fillPaint(hull), -0.30f, 0.06f, 0.32f, 0.06f, 0.22f, -0.03f, -0.20f, -0.03f)
        poly(c, cx, baseY, s, fillPaint(hull), -0.006f, 0.80f, 0.006f, 0.80f, 0.006f, 0.06f, -0.006f, 0.06f)
        poly(c, cx, baseY, s, fillPaint(sail), 0.012f, 0.78f, 0.012f, 0.11f, 0.31f, 0.11f)
        poly(c, cx, baseY, s, fillPaint(sail), -0.012f, 0.70f, -0.012f, 0.11f, -0.27f, 0.11f)
    }

    private fun car(c: Canvas, cx: Float, baseY: Float, s: Float, body: Int, glass: Int) {
        val p = fillPaint(body)
        poly(c, cx, baseY, s, p,
            -0.50f, 0.10f, -0.48f, 0.22f, -0.30f, 0.26f, -0.20f, 0.42f,
            0.18f, 0.42f, 0.34f, 0.27f, 0.48f, 0.22f, 0.50f, 0.10f)
        val g = fillPaint(glass)
        poly(c, cx, baseY, s, g, -0.17f, 0.28f, -0.10f, 0.38f, -0.01f, 0.38f, -0.01f, 0.28f)
        poly(c, cx, baseY, s, g, 0.02f, 0.28f, 0.02f, 0.38f, 0.15f, 0.38f, 0.26f, 0.28f)
        val tyre = fillPaint(0xFF0A0A0A.toInt())
        val rim = fillPaint(0xFF8A8A8A.toInt())
        for (x in floatArrayOf(-0.30f, 0.30f)) {
            circle(c, cx, baseY, s, x, 0.085f, 0.09f, tyre)
            circle(c, cx, baseY, s, x, 0.085f, 0.04f, rim)
        }
    }

    private fun plane(c: Canvas, cx: Float, baseY: Float, s: Float, body: Int) {
        val p = fillPaint(body)
        poly(c, cx, baseY, s, p,
            -0.50f, 0.10f, -0.05f, 0.125f, 0.05f, 0.125f, 0.50f, 0.10f,
            0.50f, 0.08f, 0.05f, 0.07f, -0.05f, 0.07f, -0.50f, 0.08f)
        oval(c, cx, baseY, s, -0.045f, 0.03f, 0.045f, 0.17f, p)
        poly(c, cx, baseY, s, p, -0.012f, 0.14f, 0.012f, 0.14f, 0.004f, 0.33f, -0.004f, 0.33f)
        poly(c, cx, baseY, s, p, -0.12f, 0.15f, 0.12f, 0.15f, 0.12f, 0.145f, -0.12f, 0.145f)
        for (x in floatArrayOf(-0.22f, 0.22f)) circle(c, cx, baseY, s, x, 0.065f, 0.03f, p)
    }

    private fun house(c: Canvas, cx: Float, baseY: Float, s: Float, wall: Int, lit: Int) {
        val p = fillPaint(wall)
        c.drawRect(cx - 0.20f * s, baseY - 0.22f * s, cx + 0.20f * s, baseY, p)
        poly(c, cx, baseY, s, p, -0.26f, 0.22f, 0f, 0.42f, 0.26f, 0.22f)
        c.drawRect(cx + 0.10f * s, baseY - 0.42f * s, cx + 0.15f * s, baseY - 0.28f * s, p)
        val w = fillPaint(lit)
        c.drawRect(cx - 0.14f * s, baseY - 0.16f * s, cx - 0.06f * s, baseY - 0.08f * s, w)
        c.drawRect(cx + 0.06f * s, baseY - 0.16f * s, cx + 0.14f * s, baseY - 0.08f * s, w)
        c.drawRect(cx - 0.02f * s, baseY - 0.14f * s, cx + 0.02f * s, baseY, w)
    }

    private fun bird(c: Canvas, cx: Float, baseY: Float, s: Float, body: Int, belly: Int, branch: Int) {
        line(c, cx, baseY, s, -0.75f, 0.0f, 0.75f, 0.04f, linePaint(branch, 0.022f * s))
        val p = fillPaint(body)
        oval(c, cx, baseY, s, -0.10f, 0.02f, 0.12f, 0.28f, p)
        circle(c, cx, baseY, s, 0.10f, 0.31f, 0.062f, p)
        poly(c, cx, baseY, s, p, 0.15f, 0.32f, 0.23f, 0.30f, 0.15f, 0.28f)
        poly(c, cx, baseY, s, p, -0.08f, 0.14f, -0.34f, 0.04f, -0.32f, 0.0f, -0.06f, 0.07f)
        oval(c, cx, baseY, s, -0.02f, 0.04f, 0.12f, 0.20f, fillPaint(belly))
    }

    private fun cat(c: Canvas, cx: Float, baseY: Float, s: Float, h: Float, body: Int, eye: Int) {
        val p = fillPaint(body)
        c.drawRect(cx - 0.19f * s, baseY - 0.16f * s, cx + 0.19f * s, h, p)
        oval(c, cx, baseY, s, -0.21f, 0.02f, 0.21f, 0.36f, p)
        poly(c, cx, baseY, s, p, -0.20f, 0.24f, -0.18f, 0.46f, -0.05f, 0.34f)
        poly(c, cx, baseY, s, p, 0.20f, 0.24f, 0.18f, 0.46f, 0.05f, 0.34f)
        for (x in floatArrayOf(-0.09f, 0.09f)) {
            circle(c, cx, baseY, s, x, 0.20f, 0.05f, fillPaint(eye))
            circle(c, cx, baseY, s, x, 0.20f, 0.022f, fillPaint(Color.BLACK))
        }
        poly(c, cx, baseY, s, fillPaint(0xFFFF8FA3.toInt()), -0.016f, 0.13f, 0.016f, 0.13f, 0f, 0.105f)
    }

    private fun lighthouse(c: Canvas, cx: Float, baseY: Float, s: Float, tower: Int, stripe: Int, lamp: Int) {
        val p = fillPaint(tower)
        poly(c, cx, baseY, s, p, -0.07f, 0f, 0.07f, 0f, 0.045f, 0.60f, -0.045f, 0.60f)
        val sp = fillPaint(stripe)
        poly(c, cx, baseY, s, sp, -0.0615f, 0.14f, 0.0615f, 0.14f, 0.0575f, 0.22f, -0.0575f, 0.22f)
        poly(c, cx, baseY, s, sp, -0.0505f, 0.38f, 0.0505f, 0.38f, 0.0465f, 0.46f, -0.0465f, 0.46f)
        poly(c, cx, baseY, s, p, -0.065f, 0.62f, 0.065f, 0.62f, 0.065f, 0.60f, -0.065f, 0.60f)
        poly(c, cx, baseY, s, fillPaint(lamp), -0.035f, 0.68f, 0.035f, 0.68f, 0.035f, 0.62f, -0.035f, 0.62f)
        poly(c, cx, baseY, s, p, -0.05f, 0.68f, 0f, 0.75f, 0.05f, 0.68f)
        val beam = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.shader = LinearGradient(
                cx, 0f, cx + 0.9f * s, 0f,
                Color.argb(120, Color.red(lamp), Color.green(lamp), Color.blue(lamp)), Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        poly(c, cx, baseY, s, beam, 0.03f, 0.65f, 0.95f, 0.78f, 0.95f, 0.52f)
    }

    private fun astronaut(c: Canvas, cx: Float, baseY: Float, s: Float, suit: Int, visor: Int) {
        val p = fillPaint(suit)
        poly(c, cx, baseY, s, p, -0.11f, 0.80f, 0.11f, 0.80f, 0.13f, 0.45f, 0.10f, 0.40f, -0.10f, 0.40f, -0.13f, 0.45f)
        poly(c, cx, baseY, s, p, -0.17f, 0.78f, -0.11f, 0.79f, -0.11f, 0.47f, -0.18f, 0.47f)
        poly(c, cx, baseY, s, p, 0.11f, 0.79f, 0.17f, 0.78f, 0.18f, 0.47f, 0.11f, 0.47f)
        poly(c, cx, baseY, s, p, -0.17f, 0.80f, -0.11f, 0.80f, -0.11f, 0.52f, -0.17f, 0.52f)
        poly(c, cx, baseY, s, p, -0.10f, 0.41f, -0.01f, 0.41f, -0.015f, 0f, -0.105f, 0f)
        poly(c, cx, baseY, s, p, 0.01f, 0.41f, 0.10f, 0.41f, 0.105f, 0f, 0.015f, 0f)
        circle(c, cx, baseY, s, 0f, 0.89f, 0.085f, p)
        oval(c, cx, baseY, s, -0.06f, 0.855f, 0.06f, 0.925f, fillPaint(visor))
    }

    private fun tent(c: Canvas, cx: Float, baseY: Float, s: Float, cloth: Int, fire: Int) {
        poly(c, cx, baseY, s, fillPaint(cloth), -0.30f, 0f, 0f, 0.36f, 0.30f, 0f)
        poly(c, cx, baseY, s, fillPaint(Color.argb(210, Color.red(fire), Color.green(fire), Color.blue(fire))),
            -0.07f, 0f, 0f, 0.20f, 0.07f, 0f)
        val fx = cx + 0.46f * s
        val halo = Paint().also {
            it.shader = RadialGradient(
                fx, baseY, 0.5f * s,
                Color.argb(150, Color.red(fire), Color.green(fire), Color.blue(fire)), Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(fx, baseY, 0.5f * s, halo)
        poly(c, fx, baseY, s, fillPaint(0xFFFF8A00.toInt()), -0.05f, 0f, 0f, 0.14f, 0.05f, 0f)
        poly(c, fx, baseY, s, fillPaint(0xFFFFE066.toInt()), -0.025f, 0f, 0f, 0.08f, 0.025f, 0f)
    }

    private fun balloon(c: Canvas, cx: Float, bottom: Float, s: Float, a: Int, b: Int, stripe: Int) {
        val top = bottom - s * 0.62f
        val r = s * 0.20f
        val ccy = top + r
        c.drawCircle(cx, ccy, r, fillPaint(a))
        c.drawOval(RectF(cx - r * 0.55f, ccy - r, cx + r * 0.55f, ccy + r), fillPaint(b))
        c.drawOval(RectF(cx - r * 0.18f, ccy - r, cx + r * 0.18f, ccy + r), fillPaint(stripe))
        val rope = linePaint(0xFF3A2A20.toInt(), s * 0.006f)
        c.drawLine(cx - r * 0.55f, ccy + r * 0.85f, cx - s * 0.03f, bottom - s * 0.06f, rope)
        c.drawLine(cx + r * 0.55f, ccy + r * 0.85f, cx + s * 0.03f, bottom - s * 0.06f, rope)
        c.drawRect(cx - s * 0.035f, bottom - s * 0.06f, cx + s * 0.035f, bottom, fillPaint(0xFF5A3A24.toInt()))
    }

    private fun sitter(c: Canvas, cx: Float, baseY: Float, s: Float, body: Int) {
        val p = fillPaint(body)
        circle(c, cx, baseY, s, 0f, 0.56f, 0.085f, p)
        circle(c, cx, baseY, s, 0f, 0.55f, 0.07f, p)
        poly(c, cx, baseY, s, p, -0.12f, 0.47f, 0.12f, 0.47f, 0.16f, 0.20f, 0.15f, 0.05f, -0.15f, 0.05f, -0.16f, 0.20f)
        oval(c, cx, baseY, s, -0.22f, 0f, 0.22f, 0.14f, p)
    }

    private fun rider(c: Canvas, cx: Float, baseY: Float, s: Float, body: Int, accent: Int) {
        val wheel = linePaint(body, 0.035f * s)
        for (x in floatArrayOf(-0.28f, 0.30f)) {
            circle(c, cx, baseY, s, x, 0.14f, 0.13f, wheel)
            circle(c, cx, baseY, s, x, 0.14f, 0.03f, fillPaint(accent))
        }
        val p = fillPaint(body)
        poly(c, cx, baseY, s, p, -0.25f, 0.16f, -0.12f, 0.34f, 0.14f, 0.36f, 0.24f, 0.26f, 0.30f, 0.14f, 0.05f, 0.12f)
        poly(c, cx, baseY, s, fillPaint(accent), -0.02f, 0.36f, 0.14f, 0.36f, 0.20f, 0.30f, 0.0f, 0.30f)
        line(c, cx, baseY, s, 0.28f, 0.14f, 0.20f, 0.42f, linePaint(body, 0.02f * s))
        line(c, cx, baseY, s, 0.19f, 0.44f, 0.08f, 0.45f, linePaint(body, 0.02f * s))
        poly(c, cx, baseY, s, p, -0.10f, 0.34f, -0.18f, 0.56f, -0.08f, 0.64f, 0.10f, 0.54f, 0.14f, 0.45f, 0.0f, 0.34f)
        circle(c, cx, baseY, s, 0.12f, 0.64f, 0.065f, p)
        line(c, cx, baseY, s, 0.03f, 0.56f, 0.15f, 0.46f, linePaint(body, 0.04f * s))
    }

    // ---------------- scenes ----------------

    fun draw(id: Int, b: Canvas, f: Canvas, wf: Float, hf: Float, r: Random) {
        when (id) {
            0 -> { // Night rider
                sky(b, wf, hf, hf * 0.64f, "#FFB300", "#FF8F00", "#FF6D00")
                glow(b, wf * 0.5f, hf * 0.55f, wf * 0.20f, "#FFE082")
                ridge(b, wf, hf * 0.64f, hf * 0.06f, 30, "#8D3B00")
                perspectiveRoad(f, wf, hf, hf * 0.64f, 0xFF1A1208.toInt(), 0xFFFFC107.toInt(), true)
                rider(f, wf * 0.5f, hf * 0.86f, wf * 1.05f, 0xFF0B0B0B.toInt(), 0xFFFFC107.toInt())
            }
            1 -> { // Misty deer
                sky(b, wf, hf, hf * 0.8f, "#9DB8A6", "#6F9480", "#3F6654")
                pines(b, wf, hf * 0.70f, 14, wf * 0.20f, "#52786A", r)
                pines(b, wf, hf * 0.78f, 12, wf * 0.24f, "#2F5445", r)
                ground(f, wf, hf * 0.88f, hf, 0xFF173126.toInt())
                rock(f, wf * 0.5f, hf * 0.88f, wf * 0.95f, 0xFF173126.toInt())
                quadruped(f, wf * 0.46f, hf * 0.88f, wf * 0.90f, 0xFF0C1C15.toInt(), true)
            }
            2 -> { // Wolf rock
                sky(b, wf, hf, hf * 0.8f, "#12000A", "#5A0612", "#B3132B")
                glow(b, wf * 0.5f, hf * 0.50f, wf * 0.16f, "#FF6A4D")
                ridge(b, wf, hf * 0.72f, hf * 0.08f, 31, "#3B060F")
                ground(f, wf, hf * 0.88f, hf, 0xFF090003.toInt())
                rock(f, wf * 0.5f, hf * 0.88f, wf * 0.9f, 0xFF090003.toInt())
                quadruped(f, wf * 0.46f, hf * 0.88f, wf * 0.85f, 0xFF0F0206.toInt(), false)
            }
            3 -> { // Sail away
                sky(b, wf, hf, hf * 0.70f, "#FFB347", "#FF8A3D", "#FF5E3A")
                glow(b, wf * 0.5f, hf * 0.62f, wf * 0.14f, "#FFF3C4")
                SceneFactory.waves(f, wf, hf * 0.78f, hf * 0.12f, "#C2481F")
                sailboat(f, wf * 0.5f, hf * 0.80f, wf * 1.15f, 0xFF2A0F0A.toInt(), 0xFFFFF1DC.toInt())
                SceneFactory.waves(f, wf, hf * 0.86f, hf * 0.10f, "#7A2210")
                SceneFactory.waves(f, wf, hf * 0.94f, hf * 0.08f, "#3E0F08")
            }
            4 -> { // Sports car
                sky(b, wf, hf, hf * 0.8f, "#2C2F36", "#555A66", "#8B909C")
                ridge(b, wf, hf * 0.70f, hf * 0.06f, 32, "#3B3F49")
                ground(f, wf, hf * 0.86f, hf, 0xFF16181D.toInt())
                rock(f, wf * 0.3f, hf * 0.86f, wf * 0.7f, 0xFF16181D.toInt())
                rock(f, wf * 0.8f, hf * 0.87f, wf * 0.6f, 0xFF101216.toInt())
                car(f, wf * 0.5f, hf * 0.86f, wf * 1.0f, 0xFFD62828.toInt(), 0xFF1B1B1F.toInt())
            }
            5 -> { // Runway
                sky(b, wf, hf, hf * 0.62f, "#12002B", "#3D0A6B", "#8B2FD4")
                stars(b, wf, hf * 0.3f, 40, r)
                perspectiveRoad(f, wf, hf, hf * 0.64f, 0xFF0A0214.toInt(), 0xFFC77DFF.toInt(), false)
                plane(f, wf * 0.5f, hf * 0.66f, wf * 0.9f, 0xFF05000C.toInt())
            }
            6 -> { // Cabin mist
                sky(b, wf, hf, hf * 0.8f, "#2E1F6B", "#6D4FB8", "#C9A0F2")
                stars(b, wf, hf * 0.4f, 60, r)
                val cloud = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = col("#8F6BD6") }
                for (i in 0..9) {
                    f.drawCircle(wf * i / 8f, hf * (0.86f + 0.012f * (i % 3)), wf * 0.16f, cloud)
                }
                f.drawRect(0f, hf * 0.90f, wf, hf, cloud)
                house(f, wf * 0.5f, hf * 0.88f, wf * 0.85f, 0xFF1B1245.toInt(), 0xFFFFD66B.toInt())
                val cloud2 = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = col("#6A47B8") }
                for (i in 0..9) f.drawCircle(wf * i / 8f, hf * 0.94f, wf * 0.14f, cloud2)
                f.drawRect(0f, hf * 0.94f, wf, hf, cloud2)
            }
            7 -> { // Lone bird
                sky(b, wf, hf, hf * 0.9f, "#0B2A33", "#17555C", "#2E8A7A")
                glow(b, wf * 0.65f, hf * 0.58f, wf * 0.14f, "#FFE08A")
                pines(b, wf, hf * 0.9f, 16, wf * 0.30f, "#0C3A3E", r)
                bird(f, wf * 0.5f, hf * 0.82f, wf * 1.0f, 0xFF081418.toInt(), 0xFFFFB347.toInt(), 0xFF05100F.toInt())
            }
            8 -> { // Peek cat
                sky(b, wf, hf, hf * 0.9f, "#031A0B", "#0B3B1C", "#175C2C")
                val fly = Paint(Paint.ANTI_ALIAS_FLAG)
                repeat(30) {
                    fly.color = Color.argb(160 + r.nextInt(90), 255, 235, 90)
                    b.drawCircle(r.nextFloat() * wf, hf * (0.35f + r.nextFloat() * 0.55f), 2f + r.nextFloat() * 3f, fly)
                }
                val grass = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = col("#0D4A20") }
                cat(f, wf * 0.5f, hf * 0.86f, wf * 1.15f, hf, 0xFF050505.toInt(), 0xFFFFD43B.toInt())
                for (i in 0 until 60) {
                    val x = wf * i / 59f
                    val hh = hf * (0.05f + r.nextFloat() * 0.06f)
                    val g = Path()
                    g.moveTo(x - wf * 0.012f, hf)
                    g.lineTo(x, hf * 0.93f - hh)
                    g.lineTo(x + wf * 0.012f, hf)
                    g.close()
                    f.drawPath(g, grass)
                }
                f.drawRect(0f, hf * 0.96f, wf, hf, grass)
            }
            9 -> { // Lighthouse
                sky(b, wf, hf, hf * 0.8f, "#0B1F3A", "#2B4C7E", "#7FA2CC")
                val cl = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = Color.argb(70, 255, 255, 255) }
                for (i in 0..5) b.drawOval(RectF(wf * (i * 0.2f - 0.1f), hf * (0.12f + 0.07f * (i % 3)), wf * (i * 0.2f + 0.2f), hf * (0.17f + 0.07f * (i % 3))), cl)
                SceneFactory.waves(f, wf, hf * 0.86f, hf * 0.12f, "#10243F")
                ground(f, wf, hf * 0.90f, hf, 0xFF081425.toInt())
                rock(f, wf * 0.5f, hf * 0.90f, wf * 0.55f, 0xFF081425.toInt())
                lighthouse(f, wf * 0.5f, hf * 0.89f, hf * 0.62f, 0xFFF2F2F2.toInt(), 0xFFD62828.toInt(), 0xFFFFE9A8.toInt())
                SceneFactory.waves(f, wf, hf * 0.95f, hf * 0.08f, "#050E1C")
            }
            10 -> { // Astronaut
                sky(b, wf, hf, hf * 0.78f, "#8E7A88", "#D9A58E", "#F3CDB0")
                glow(b, wf * 0.3f, hf * 0.45f, wf * 0.24f, "#FFF0E0")
                ridge(b, wf, hf * 0.66f, hf * 0.12f, 33, "#A47B76")
                ridge(b, wf, hf * 0.74f, hf * 0.08f, 34, "#7C5A5F")
                ground(f, wf, hf * 0.90f, hf, 0xFF3A2A30.toInt())
                ridge(f, wf, hf * 0.90f, hf * 0.03f, 35, "#3A2A30")
                astronaut(f, wf * 0.5f, hf * 0.905f, hf * 0.58f, 0xFFE8E4E1.toInt(), 0xFF2A2F3A.toInt())
            }
            11 -> { // Campfire
                sky(b, wf, hf, hf * 0.85f, "#030612", "#0A1630", "#15294F")
                stars(b, wf, hf * 0.5f, 100, r)
                pines(b, wf, hf * 0.80f, 14, wf * 0.26f, "#07101F", r)
                ground(f, wf, hf * 0.88f, hf, 0xFF04080F.toInt())
                tent(f, wf * 0.38f, hf * 0.88f, wf * 0.85f, 0xFF0B1426.toInt(), 0xFFFFA630.toInt())
            }
            12 -> { // Balloons
                sky(b, wf, hf, hf * 0.9f, "#7DB7FF", "#C8B6FF", "#FFD1E8")
                val cl = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = Color.argb(150, 255, 255, 255) }
                for (i in 0..7) b.drawCircle(wf * i / 6f, hf * (0.80f + 0.015f * (i % 3)), wf * 0.12f, cl)
                balloon(f, wf * 0.34f, hf * 0.66f, wf * 1.0f, 0xFFFF5C93.toInt(), 0xFFFFD640.toInt(), 0xFFFFFFFF.toInt())
                balloon(f, wf * 0.72f, hf * 0.58f, wf * 0.7f, 0xFF4F8CFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF5C93.toInt())
                balloon(f, wf * 0.58f, hf * 0.88f, wf * 0.5f, 0xFFA78BFA.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD640.toInt())
            }
            13 -> { // Rooftop
                sky(b, wf, hf, hf * 0.75f, "#050505", "#1B1B1F", "#3A3A44")
                stars(b, wf, hf * 0.5f, 110, r)
                skyline(b, wf, hf * 0.70f, hf * 0.12f, "#2C2C34", false, r)
                skyline(b, wf, hf * 0.78f, hf * 0.16f, "#16161B", true, r)
                f.drawRect(0f, hf * 0.86f, wf, hf, fillPaint(0xFF0A0A0C.toInt()))
                f.drawRect(0f, hf * 0.86f, wf, hf * 0.865f, fillPaint(0xFF52525B.toInt()))
                sitter(f, wf * 0.5f, hf * 0.86f, hf * 0.62f, 0xFF050506.toInt())
            }
            14 -> { // Hoodie blue
                val flat = Paint().also { it.color = col("#1F6BFF") }
                b.drawRect(0f, 0f, wf, hf, flat)
                glow(b, wf * 0.5f, hf * 0.62f, wf * 0.28f, "#5C9BFF")
                person(f, wf * 0.5f, hf * 1.0f, hf * 0.62f, 0xFF0A1A44.toInt(), true)
                f.drawRect(0f, hf * 0.995f, wf, hf, fillPaint(0xFF0A1A44.toInt()))
            }
            15 -> { // Sakura tree
                sky(b, wf, hf, hf * 0.85f, "#FFE3EE", "#FFC1D9", "#FF9EC4")
                glow(b, wf * 0.72f, hf * 0.58f, wf * 0.16f, "#FFF6E8")
                ridge(b, wf, hf * 0.74f, hf * 0.06f, 40, "#F08DB5")
                ground(f, wf, hf * 0.90f, hf, 0xFF3A1A2C.toInt())
                ridge(f, wf, hf * 0.90f, hf * 0.025f, 41, "#3A1A2C")
                val bark = fillPaint(0xFF2A1420.toInt())
                poly(f, wf * 0.22f, hf * 0.90f, hf * 0.6f, bark, -0.03f, 0f, 0.03f, 0f, 0.022f, 0.42f, 0.0f, 0.55f, -0.02f, 0.42f)
                val br = linePaint(0xFF2A1420.toInt(), hf * 0.012f)
                f.drawLine(wf * 0.22f, hf * 0.60f, wf * 0.42f, hf * 0.50f, br)
                f.drawLine(wf * 0.22f, hf * 0.64f, wf * 0.04f, hf * 0.52f, br)
                val bloom = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 46) {
                    val ang = r.nextFloat() * 6.283f
                    val rad = r.nextFloat() * wf * 0.26f
                    bloom.color = if (i % 3 == 0) col("#FF8FB8") else if (i % 3 == 1) col("#FFB3CF") else col("#F06A9D")
                    f.drawCircle(wf * 0.22f + kotlin.math.cos(ang) * rad * 1.1f, hf * 0.50f + kotlin.math.sin(ang) * rad * 0.7f, wf * (0.03f + r.nextFloat() * 0.03f), bloom)
                }
            }
            16 -> { // Rainy street
                sky(b, wf, hf, hf * 0.7f, "#0A1220", "#1D2B45", "#3C506E")
                skyline(b, wf, hf * 0.70f, hf * 0.22f, "#14203A", true, r)
                perspectiveRoad(f, wf, hf, hf * 0.70f, 0xFF0B1220.toInt(), 0xFF7FB2FF.toInt(), true)
                val lamp = wf * 0.82f
                glow(f, lamp, hf * 0.52f, wf * 0.05f, "#FFE9A8")
                f.drawRect(lamp - wf * 0.006f, hf * 0.52f, lamp + wf * 0.006f, hf * 0.90f, fillPaint(0xFF05080F.toInt()))
                person(f, wf * 0.42f, hf * 0.93f, hf * 0.50f, 0xFF05080F.toInt(), false)
                val canopy = fillPaint(0xFFD62828.toInt())
                f.drawArc(RectF(wf * 0.42f - hf * 0.13f, hf * 0.93f - hf * 0.50f * 1.10f, wf * 0.42f + hf * 0.13f, hf * 0.93f - hf * 0.50f * 0.80f), 180f, 180f, true, canopy)
                f.drawLine(wf * 0.42f, hf * 0.93f - hf * 0.50f * 0.95f, wf * 0.42f, hf * 0.93f - hf * 0.50f * 0.70f, linePaint(0xFF05080F.toInt(), hf * 0.004f))
            }
            17 -> { // Snow cabin
                sky(b, wf, hf, hf * 0.8f, "#06122B", "#14315E", "#2E5C94")
                stars(b, wf, hf * 0.45f, 90, r)
                glow(b, wf * 0.25f, hf * 0.22f, wf * 0.07f, "#EAF4FF")
                pines(b, wf, hf * 0.80f, 14, wf * 0.26f, "#0A2A3C", r)
                ground(f, wf, hf * 0.86f, hf, 0xFFDCE8F7.toInt())
                ridge(f, wf, hf * 0.86f, hf * 0.04f, 42, "#DCE8F7")
                house(f, wf * 0.5f, hf * 0.875f, wf * 0.95f, 0xFF1C2A44.toInt(), 0xFFFFC857.toInt())
                poly(f, wf * 0.5f, hf * 0.875f, wf * 0.95f, fillPaint(0xFFF4F8FF.toInt()),
                    -0.27f, 0.22f, 0f, 0.43f, 0.27f, 0.22f, 0.22f, 0.21f, 0f, 0.385f, -0.22f, 0.21f)
                pines(f, wf, hf * 0.97f, 6, wf * 0.30f, "#0A2A3C", r)
            }
        }
    }
}
