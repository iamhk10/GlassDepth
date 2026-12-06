package com.glassdepth.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/**
 * Built-in wallpapers, drawn by code (no image files, no downloads).
 * Each scene has a back layer (sky, sun, far hills) and a front layer (near hills, trees, city)
 * so the clock can sit between them.
 */
object SceneFactory {

    private val BASE_NAMES = listOf(
        "Dusk peaks", "Pine night", "Desert gold", "Neon city",
        "Ocean moon", "Aurora", "Crimson haze", "Mint hills",
        "Rose dusk", "Deep space", "Snow peaks", "Sunset city"
    ) + MoreScenes.NAMES

    /** Scenes drawn by code first, then the big gallery (Gallery.kt) that is read from assets/scenes.jsonl. */
    val BASE_COUNT = BASE_NAMES.size

    @Volatile var NAMES: List<String> = BASE_NAMES
        private set

    @Volatile private var galleryCat = IntArray(0)

    /** Default clock look for a scene, like the reference wallpapers. */
    class Look(val style: Int, val color: Int, val y: Int, val effect: Int = 0, val color2: Int = 0)

    private const val BASE = 12
    private val W = Color.WHITE
    private val DARK = 0xFF111111.toInt()

    private val BASE_LOOKS = listOf(
        Look(2, W, 32), Look(8, W, 34, 4), Look(8, DARK, 32), Look(9, W, 32),
        Look(3, W, 30), Look(0, W, 32, 5), Look(10, W, 32), Look(8, 0xFF1B4332.toInt(), 32),
        Look(12, W, 34), Look(11, 0xFFA78BFA.toInt(), 30, 5), Look(8, 0xFF2B3A5A.toInt(), 30, 2), Look(6, W, 34)
    )

    @Volatile var CATEGORIES: List<String> = listOf("Nature", "City", "Space", "Animals", "Vehicles", "Night", "Minimal")
        private set

    /** Called once by Gallery after it has read the asset file. */
    @Synchronized
    fun attach(names: List<String>, cats: List<String>) {
        val c = CATEGORIES.toMutableList()
        val idx = IntArray(cats.size)
        for (i in cats.indices) {
            var k = c.indexOf(cats[i])
            if (k < 0) {
                c.add(cats[i])
                k = c.size - 1
            }
            idx[i] = k
        }
        galleryCat = idx
        CATEGORIES = c
        NAMES = BASE_NAMES + names
    }

    private val SCENE_CAT = intArrayOf(
        0, 0, 0, 1, 0, 5, 6, 6, 6, 2, 0, 1,          // built-in 0..11
        4, 3, 3, 4, 4, 4, 5, 3, 3, 5, 2, 5, 6, 1, 6, // night rider .. hoodie blue
        0, 1, 5                                        // sakura tree, rainy street, snow cabin
    )

    fun category(id: Int): Int =
        if (id < BASE_COUNT) SCENE_CAT.getOrElse(id) { 0 } else galleryCat.getOrElse(id - BASE_COUNT) { 0 }

    fun look(id: Int): Look = when {
        id >= BASE_COUNT -> Gallery.look(id - BASE_COUNT)
        id < BASE -> BASE_LOOKS[id.coerceIn(0, BASE - 1)]
        else -> MoreScenes.LOOKS[(id - BASE).coerceIn(0, MoreScenes.LOOKS.size - 1)]
    }

    /** True for scenes that carry the NEW badge. */
    fun isNew(id: Int): Boolean =
        if (id >= BASE_COUNT) Gallery.isNew(id - BASE_COUNT) else id >= BASE_COUNT - 6

    fun build(id: Int, w: Int, h: Int): Pair<Bitmap, Bitmap> {
        if (id >= BASE_COUNT) return Gallery.build(id - BASE_COUNT, w, h)
        val bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val fg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val b = Canvas(bg)
        val f = Canvas(fg)
        val r = Random(1000L + id)
        val wf = w.toFloat()
        val hf = h.toFloat()
        when (id) {
            0 -> {
                sky(b, wf, hf, hf * 0.75f, "#1B1040", "#7B2D8E", "#FF7A59")
                glow(b, wf * 0.5f, hf * 0.62f, wf * 0.22f, "#FFD3A0")
                ridge(b, wf, hf * 0.70f, hf * 0.10f, 1, "#4A2670")
                ridge(f, wf, hf * 0.80f, hf * 0.12f, 2, "#150F2E")
                ridge(f, wf, hf * 0.90f, hf * 0.08f, 3, "#0A0719")
            }
            1 -> {
                sky(b, wf, hf, hf * 0.8f, "#04121F", "#0A3340", "#0E4A4F")
                stars(b, wf, hf * 0.5f, 90, r)
                glow(b, wf * 0.72f, hf * 0.18f, wf * 0.10f, "#E8FFF8")
                ridge(b, wf, hf * 0.72f, hf * 0.08f, 4, "#0B2F36")
                pines(f, wf, hf * 0.86f, 18, wf * 0.16f, "#03100F", r)
                ridge(f, wf, hf * 0.93f, hf * 0.05f, 5, "#020909")
            }
            2 -> {
                sky(b, wf, hf, hf * 0.7f, "#FFB347", "#FF8C42", "#FF5E3A")
                glow(b, wf * 0.5f, hf * 0.50f, wf * 0.30f, "#FFF1C0")
                ridge(f, wf, hf * 0.78f, hf * 0.07f, 6, "#B5441F")
                ridge(f, wf, hf * 0.86f, hf * 0.08f, 7, "#7A2A14")
                ridge(f, wf, hf * 0.94f, hf * 0.06f, 8, "#3E150B")
            }
            3 -> {
                sky(b, wf, hf, hf * 0.78f, "#0F0024", "#4B0F73", "#FF2D95")
                stars(b, wf, hf * 0.4f, 50, r)
                skyline(b, wf, hf * 0.78f, hf * 0.16f, "#2A0A4A", false, r)
                skyline(f, wf, hf * 0.90f, hf * 0.20f, "#090014", true, r)
            }
            4 -> {
                sky(b, wf, hf, hf * 0.75f, "#02111F", "#07294A", "#0B3A66")
                stars(b, wf, hf * 0.5f, 60, r)
                glow(b, wf * 0.5f, hf * 0.30f, wf * 0.20f, "#EAF4FF")
                waves(f, wf, hf * 0.78f, hf * 0.22f, "#041A30")
                waves(f, wf, hf * 0.88f, hf * 0.12f, "#020D1A")
            }
            5 -> {
                sky(b, wf, hf, hf * 0.85f, "#010712", "#06182B", "#0B2A3A")
                stars(b, wf, hf * 0.6f, 110, r)
                aurora(b, wf, hf)
                ridge(f, wf, hf * 0.82f, hf * 0.08f, 9, "#0E2230")
                pines(f, wf, hf * 0.92f, 12, wf * 0.14f, "#020A10", r)
            }
            6 -> {
                sky(b, wf, hf, hf * 0.70f, "#1A0000", "#5C0A0C", "#C1121F")
                glow(b, wf * 0.5f, hf * 0.62f, wf * 0.35f, "#FF4D3D")
                ridge(b, wf, hf * 0.74f, hf * 0.04f, 10, "#6B0C10")
                fog(f, wf, hf)
                ridge(f, wf, hf * 0.92f, hf * 0.05f, 11, "#120000")
            }
            7 -> {
                sky(b, wf, hf, hf * 0.7f, "#D8F3DC", "#95D5B2", "#74C69D")
                glow(b, wf * 0.7f, hf * 0.22f, wf * 0.16f, "#FFFFFF")
                ridge(b, wf, hf * 0.70f, hf * 0.08f, 12, "#52B788")
                ridge(f, wf, hf * 0.80f, hf * 0.09f, 13, "#2D6A4F")
                ridge(f, wf, hf * 0.91f, hf * 0.07f, 14, "#1B4332")
            }
            8 -> {
                sky(b, wf, hf, hf * 0.75f, "#2D1B4E", "#B5446E", "#FF9E7A")
                glow(b, wf * 0.3f, hf * 0.58f, wf * 0.18f, "#FFE3CC")
                ridge(b, wf, hf * 0.70f, hf * 0.09f, 15, "#7A2E5C")
                ridge(f, wf, hf * 0.82f, hf * 0.10f, 16, "#3A1740")
                ridge(f, wf, hf * 0.92f, hf * 0.06f, 17, "#1B0A22")
            }
            9 -> {
                sky(b, wf, hf, hf * 0.9f, "#000000", "#070820", "#15174A")
                stars(b, wf, hf * 0.9f, 160, r)
                glow(b, wf * 0.68f, hf * 0.30f, wf * 0.20f, "#7C8CFF")
                ridge(f, wf, hf * 0.86f, hf * 0.06f, 18, "#0A0B24")
                ridge(f, wf, hf * 0.94f, hf * 0.04f, 19, "#03030F")
            }
            10 -> {
                sky(b, wf, hf, hf * 0.7f, "#A8C0FF", "#CFDBFF", "#EEF3FF")
                glow(b, wf * 0.5f, hf * 0.26f, wf * 0.10f, "#FFFFFF")
                ridge(b, wf, hf * 0.68f, hf * 0.14f, 20, "#B8C6EC")
                ridge(f, wf, hf * 0.80f, hf * 0.12f, 21, "#6C7FA8")
                ridge(f, wf, hf * 0.91f, hf * 0.08f, 22, "#2B3A5A")
            }
            11 -> {
                sky(b, wf, hf, hf * 0.78f, "#3A1C71", "#FF5E62", "#FF9966")
                glow(b, wf * 0.5f, hf * 0.64f, wf * 0.16f, "#FFF0C8")
                skyline(b, wf, hf * 0.80f, hf * 0.14f, "#8B2C4A", false, r)
                skyline(f, wf, hf * 0.92f, hf * 0.18f, "#1A0B1F", true, r)
            }
            else -> MoreScenes.draw(id - BASE, b, f, wf, hf, r)
        }
        return Pair(bg, fg)
    }

    // ---------- drawing helpers ----------

    internal fun col(s: String) = Color.parseColor(s)

    internal fun sky(c: Canvas, w: Float, h: Float, horizon: Float, top: String, mid: String, low: String) {
        val p = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, horizon,
                intArrayOf(col(top), col(mid), col(low)), floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w, h, p)
    }

    internal fun glow(c: Canvas, cx: Float, cy: Float, r: Float, color: String) {
        val base = col(color)
        val halo = Paint().apply {
            shader = RadialGradient(
                cx, cy, r * 3.2f,
                intArrayOf(Color.argb(120, Color.red(base), Color.green(base), Color.blue(base)), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r * 3.2f, halo)
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = base })
    }

    internal fun stars(c: Canvas, w: Float, maxY: Float, n: Int, r: Random) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(n) {
            p.color = Color.argb(90 + r.nextInt(150), 255, 255, 255)
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * maxY, 1f + r.nextFloat() * 2.2f, p)
        }
    }

    internal fun noise(x: Float, seed: Int): Float {
        val s = seed * 1.7f
        return (sin(x * 2f * PI.toFloat() * 1.3f + s) * 0.5f +
            sin(x * 2f * PI.toFloat() * 3.1f + s * 2.3f) * 0.3f +
            sin(x * 2f * PI.toFloat() * 7.7f + s * 4.1f) * 0.2f) * 0.5f + 0.5f
    }

    /** Soft hills: top edge at baseY - amp * noise, filled down to the bottom of the canvas. */
    internal fun ridge(c: Canvas, w: Float, baseY: Float, amp: Float, seed: Int, color: String) {
        val path = Path()
        val steps = 80
        path.moveTo(0f, c.height.toFloat())
        for (i in 0..steps) {
            val x = w * i / steps
            path.lineTo(x, baseY - amp * noise(i.toFloat() / steps, seed))
        }
        path.lineTo(w, c.height.toFloat())
        path.close()
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = col(color) })
    }

    internal fun pines(c: Canvas, w: Float, baseY: Float, n: Int, size: Float, color: String, r: Random) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = col(color) }
        repeat(n) {
            val x = (it + r.nextFloat()) * w / n
            val s = size * (0.6f + r.nextFloat() * 0.9f)
            val path = Path()
            for (tier in 0..3) {
                val top = baseY - s + tier * s * 0.22f
                val half = s * (0.16f + tier * 0.08f)
                path.moveTo(x, top)
                path.lineTo(x - half, top + s * 0.34f)
                path.lineTo(x + half, top + s * 0.34f)
                path.close()
            }
            path.addRect(x - s * 0.03f, baseY - s * 0.1f, x + s * 0.03f, baseY + s * 0.05f, Path.Direction.CW)
            c.drawPath(path, p)
        }
        c.drawRect(0f, baseY, w, c.height.toFloat(), p)
    }

    internal fun skyline(c: Canvas, w: Float, baseY: Float, maxH: Float, color: String, lit: Boolean, r: Random) {
        val p = Paint().apply { this.color = col(color) }
        val win = Paint().apply { this.color = Color.argb(200, 255, 214, 120) }
        var x = 0f
        while (x < w) {
            val bw = w * (0.05f + r.nextFloat() * 0.07f)
            val bh = maxH * (0.25f + r.nextFloat() * 0.75f)
            c.drawRect(x, baseY - bh, x + bw, c.height.toFloat(), p)
            if (lit) {
                var wy = baseY - bh + bw * 0.25f
                while (wy < baseY - bw * 0.2f) {
                    var wx = x + bw * 0.18f
                    while (wx < x + bw * 0.8f) {
                        if (r.nextInt(3) == 0) c.drawRect(wx, wy, wx + bw * 0.1f, wy + bw * 0.12f, win)
                        wx += bw * 0.25f
                    }
                    wy += bw * 0.3f
                }
            }
            x += bw + w * 0.005f
        }
    }

    internal fun waves(c: Canvas, w: Float, baseY: Float, amp: Float, color: String) {
        val path = Path()
        path.moveTo(0f, c.height.toFloat())
        val steps = 90
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            path.lineTo(w * t, baseY - amp * 0.25f * (sin(t * 2f * PI.toFloat() * 5f) * 0.5f + 0.5f))
        }
        path.lineTo(w, c.height.toFloat())
        path.close()
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = col(color) })
    }

    internal fun aurora(c: Canvas, w: Float, h: Float) {
        val colors = listOf("#2CFFB0", "#2C9BFF", "#9B5CFF")
        for ((i, cs) in colors.withIndex()) {
            val base = col(cs)
            val path = Path()
            val top = h * (0.18f + i * 0.07f)
            path.moveTo(0f, top)
            for (s in 0..60) {
                val t = s / 60f
                path.lineTo(w * t, top + h * 0.05f * sin(t * 2f * PI.toFloat() * (1.2f + i * 0.4f) + i))
            }
            path.lineTo(w, top + h * 0.28f)
            path.lineTo(0f, top + h * 0.28f)
            path.close()
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, top - h * 0.05f, 0f, top + h * 0.28f,
                    Color.argb(150, Color.red(base), Color.green(base), Color.blue(base)), Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            c.drawPath(path, p)
        }
    }

    internal fun fog(c: Canvas, w: Float, h: Float) {
        val p = Paint().apply {
            shader = LinearGradient(
                0f, h * 0.70f, 0f, h * 0.95f,
                Color.TRANSPARENT, Color.argb(190, 40, 0, 0), Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, h * 0.70f, w, h, p)
    }
}
