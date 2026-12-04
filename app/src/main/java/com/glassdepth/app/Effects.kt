package com.glassdepth.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Light animated overlays: rain, snow, sakura petals, fireflies and twinkling stars.
 * Everything is drawn with simple shapes, so there are no image files. Particles are
 * created once per effect and move with the real frame time.
 */
class Effects {

    companion object {
        val NAMES = listOf("None", "Rain", "Snow", "Sakura", "Fireflies", "Twinkle")
        private const val MAX = 90
    }

    private val rnd = Random(7)
    private val x = FloatArray(MAX)
    private val y = FloatArray(MAX)
    private val v = FloatArray(MAX)   // speed, in screen heights per second
    private val a = FloatArray(MAX)   // angle or phase
    private val r = FloatArray(MAX)   // size factor 0..1
    private var builtFor = -1
    private var lastNs = 0L
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun count(effect: Int) = when (effect) {
        1 -> 90
        2 -> 70
        3 -> 28
        4 -> 30
        5 -> 70
        else -> 0
    }

    private fun build(effect: Int) {
        builtFor = effect
        for (i in 0 until MAX) {
            x[i] = rnd.nextFloat()
            y[i] = rnd.nextFloat()
            v[i] = 0.08f + rnd.nextFloat() * 0.10f
            a[i] = rnd.nextFloat() * 2f * PI.toFloat()
            r[i] = rnd.nextFloat()
        }
    }

    /** Advances and draws. Call once per frame. */
    fun draw(canvas: Canvas, effect: Int, w: Int, h: Int) {
        if (effect == 0 || w == 0 || h == 0) {
            lastNs = 0L
            return
        }
        if (effect != builtFor) build(effect)
        val now = System.nanoTime()
        val dt = if (lastNs == 0L) 0.016f else ((now - lastNs) / 1e9f).coerceIn(0f, 0.05f)
        lastNs = now
        val wf = w.toFloat()
        val hf = h.toFloat()
        val n = count(effect)
        when (effect) {
            1 -> rain(canvas, n, wf, hf, dt)
            2 -> snow(canvas, n, wf, hf, dt)
            3 -> sakura(canvas, n, wf, hf, dt)
            4 -> fireflies(canvas, n, wf, hf, dt)
            5 -> twinkle(canvas, n, wf, hf)
        }
    }

    private fun rain(c: Canvas, n: Int, w: Float, h: Float, dt: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = maxOf(1.5f, w * 0.0025f)
        for (i in 0 until n) {
            y[i] += (v[i] * 5f + 0.9f) * dt
            x[i] -= 0.12f * dt
            if (y[i] > 1.05f) { y[i] = -0.05f; x[i] = rnd.nextFloat() * 1.2f }
            if (x[i] < -0.1f) x[i] += 1.2f
            val len = h * (0.025f + r[i] * 0.03f)
            paint.color = Color.argb(70 + (r[i] * 90).toInt(), 200, 220, 255)
            val px = x[i] * w
            val py = y[i] * h
            c.drawLine(px, py, px - len * 0.14f, py - len, paint)
        }
    }

    private fun snow(c: Canvas, n: Int, w: Float, h: Float, dt: Float) {
        paint.style = Paint.Style.FILL
        for (i in 0 until n) {
            y[i] += (0.04f + r[i] * 0.07f) * dt
            a[i] += dt * (0.6f + r[i])
            x[i] += sin(a[i]) * 0.03f * dt
            if (y[i] > 1.04f) { y[i] = -0.04f; x[i] = rnd.nextFloat() }
            paint.color = Color.argb(140 + (r[i] * 100).toInt(), 255, 255, 255)
            c.drawCircle(x[i] * w, y[i] * h, w * (0.004f + r[i] * 0.008f), paint)
        }
    }

    private fun sakura(c: Canvas, n: Int, w: Float, h: Float, dt: Float) {
        paint.style = Paint.Style.FILL
        for (i in 0 until n) {
            y[i] += (0.05f + r[i] * 0.05f) * dt
            a[i] += dt * (0.8f + r[i])
            x[i] += (cos(a[i]) * 0.05f - 0.015f) * dt
            if (y[i] > 1.05f || x[i] < -0.08f) { y[i] = -0.05f; x[i] = rnd.nextFloat() * 1.1f }
            val size = w * (0.014f + r[i] * 0.012f)
            paint.color = if (r[i] > 0.5f) Color.argb(230, 255, 183, 205) else Color.argb(230, 255, 214, 226)
            c.save()
            c.translate(x[i] * w, y[i] * h)
            c.rotate(a[i] * 57.3f)
            c.scale(1f, 0.6f + 0.4f * cos(a[i] * 1.7f))
            c.drawOval(-size, -size * 0.55f, size, size * 0.55f, paint)
            c.restore()
        }
    }

    private fun fireflies(c: Canvas, n: Int, w: Float, h: Float, dt: Float) {
        paint.style = Paint.Style.FILL
        for (i in 0 until n) {
            a[i] += dt * (0.8f + r[i] * 1.4f)
            x[i] += cos(a[i] * 0.7f + i) * 0.02f * dt
            y[i] += sin(a[i] * 0.5f + i) * 0.015f * dt - 0.004f * dt
            if (y[i] < 0.2f) y[i] = 1.0f
            if (x[i] < 0f) x[i] += 1f
            if (x[i] > 1f) x[i] -= 1f
            val glow = 0.35f + 0.65f * (0.5f + 0.5f * sin(a[i] * 2f))
            val px = x[i] * w
            val py = y[i] * h
            val rad = w * (0.004f + r[i] * 0.004f)
            paint.color = Color.argb((60 * glow).toInt(), 255, 235, 90)
            c.drawCircle(px, py, rad * 3.2f, paint)
            paint.color = Color.argb((230 * glow).toInt(), 255, 240, 130)
            c.drawCircle(px, py, rad, paint)
        }
    }

    private fun twinkle(c: Canvas, n: Int, w: Float, h: Float) {
        paint.style = Paint.Style.FILL
        val t = System.nanoTime() / 1e9f
        for (i in 0 until n) {
            val tw = 0.5f + 0.5f * sin(t * (0.8f + r[i] * 2f) + a[i] * 3f)
            paint.color = Color.argb((60 + 190 * tw).toInt(), 255, 255, 255)
            c.drawCircle(x[i] * w, y[i] * h * 0.75f, w * (0.0015f + r[i] * 0.003f) * (0.6f + tw), paint)
        }
    }
}
