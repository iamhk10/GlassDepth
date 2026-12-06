package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject

/**
 * The big built-in wallpaper gallery (anime style scenery, heroes, sports, bikes, animals, god symbols, abstract...).
 *
 * Every wallpaper is a short list of drawing steps (gradients, shapes, lines) stored in assets/scenes.jsonl.
 * The steps use a 1000 x 2200 canvas and are drawn at the real screen size, so the picture is sharp
 * at any resolution, with no blur and no download. Each scene has a back layer and a front layer
 * (front layer = the subject that sits in front of the clock for the depth effect).
 */
object Gallery {

    private class Meta(
        val name: String, val cat: String, val style: Int, val color: Int,
        val y: Int, val effect: Int, val isNew: Boolean, val color2: Int = 0
    )

    private var lines: List<String> = emptyList()
    private var metas: List<Meta> = emptyList()
    private var ready = false

    @Synchronized
    fun init(ctx: Context) {
        if (ready) return
        ready = true
        try {
            val ls = ArrayList<String>()
            ctx.applicationContext.assets.open("scenes.jsonl").bufferedReader(Charsets.UTF_8).useLines { seq ->
                seq.forEach { if (it.isNotEmpty()) ls.add(it) }
            }
            val arr = JSONArray(ls[0])
            val out = ArrayList<Meta>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Meta(
                        o.getString("n"), o.optString("c", "More"), o.optInt("s", 0),
                        parse(o.optString("k", "#FFFFFFFF")), o.optInt("y", 32), o.optInt("e", 0), o.optInt("w", 0) == 1,
                        if (o.has("k2")) parse(o.getString("k2")) else 0
                    )
                )
            }
            lines = ls
            metas = out
            SceneFactory.attach(out.map { it.name }, out.map { it.cat })
        } catch (e: Exception) {
            lines = emptyList()
            metas = emptyList()
        }
    }

    fun count(): Int = metas.size

    fun isNew(i: Int): Boolean = metas.getOrNull(i)?.isNew == true

    fun look(i: Int): SceneFactory.Look {
        val m = metas.getOrNull(i) ?: return SceneFactory.Look(0, Color.WHITE, 32)
        return SceneFactory.Look(m.style, m.color, m.y, m.effect, m.color2)
    }

    fun build(i: Int, w: Int, h: Int): Pair<Bitmap, Bitmap> {
        val bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val fg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val line = lines.getOrNull(i + 1)
        if (line == null) {
            Canvas(bg).drawColor(0xFF202124.toInt())
            return Pair(bg, fg)
        }
        val o = JSONObject(line)
        draw(Canvas(bg), o.getJSONArray("b"), w, h)
        draw(Canvas(fg), o.getJSONArray("f"), w, h)
        return Pair(bg, fg)
    }

    // ---------------- drawing steps ----------------

    private fun parse(s: String): Int {
        val v = s.removePrefix("#").toLong(16).toInt()
        return if (s.length <= 7) v or (0xFF shl 24) else v
    }

    private fun stops(a: JSONArray): Pair<IntArray, FloatArray> {
        val n = a.length()
        val cols = IntArray(n)
        val pos = FloatArray(n)
        for (i in 0 until n) {
            val s = a.getJSONArray(i)
            pos[i] = s.getDouble(0).toFloat()
            cols[i] = parse(s.getString(1))
        }
        return Pair(cols, pos)
    }

    private fun path(a: JSONArray, sx: Float, sy: Float, close: Boolean): Path {
        val p = Path()
        var i = 0
        while (i + 1 < a.length()) {
            val x = a.getDouble(i).toFloat() * sx
            val y = a.getDouble(i + 1).toFloat() * sy
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            i += 2
        }
        if (close) p.close()
        return p
    }

    private fun draw(c: Canvas, ops: JSONArray, w: Int, h: Int) {
        val sx = w / 1000f
        val sy = h / 2200f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val oval = RectF()
        for (n in 0 until ops.length()) {
            val o = ops.getJSONArray(n)
            p.shader = null
            p.style = Paint.Style.FILL
            when (o.getString(0)) {
                "g" -> {
                    val (cols, pos) = stops(o.getJSONArray(5))
                    p.shader = LinearGradient(
                        o.getDouble(1).toFloat() * sx, o.getDouble(2).toFloat() * sy,
                        o.getDouble(3).toFloat() * sx, o.getDouble(4).toFloat() * sy, cols, pos, Shader.TileMode.CLAMP
                    )
                    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                }
                "rg" -> {
                    val cx = o.getDouble(1).toFloat() * sx
                    val cy = o.getDouble(2).toFloat() * sy
                    val r = o.getDouble(3).toFloat() * sx
                    val (cols, pos) = stops(o.getJSONArray(4))
                    p.shader = RadialGradient(cx, cy, r, cols, pos, Shader.TileMode.CLAMP)
                    c.drawCircle(cx, cy, r, p)
                }
                "c" -> {
                    val cx = o.getDouble(1).toFloat() * sx
                    val cy = o.getDouble(2).toFloat() * sy
                    val r = o.getDouble(3).toFloat() * sx
                    p.color = parse(o.getString(4))
                    c.drawCircle(cx, cy, r, p)
                }
                "e" -> {
                    val cx = o.getDouble(1).toFloat() * sx
                    val cy = o.getDouble(2).toFloat() * sy
                    val rx = o.getDouble(3).toFloat() * sx
                    val ry = o.getDouble(4).toFloat() * sy
                    p.color = parse(o.getString(5))
                    oval.set(cx - rx, cy - ry, cx + rx, cy + ry)
                    c.drawOval(oval, p)
                }
                "r" -> {
                    val x = o.getDouble(1).toFloat() * sx
                    val y = o.getDouble(2).toFloat() * sy
                    val rw = o.getDouble(3).toFloat() * sx
                    val rh = o.getDouble(4).toFloat() * sy
                    val rad = o.optDouble(6, 0.0).toFloat() * sx
                    p.color = parse(o.getString(5))
                    if (rad > 0f) c.drawRoundRect(x, y, x + rw, y + rh, rad, rad, p) else c.drawRect(x, y, x + rw, y + rh, p)
                }
                "rs" -> {
                    val v = o.getJSONArray(1)
                    p.color = parse(o.getString(2))
                    var i = 0
                    while (i + 3 < v.length()) {
                        val x = v.getDouble(i).toFloat() * sx
                        val y = v.getDouble(i + 1).toFloat() * sy
                        c.drawRect(x, y, x + v.getDouble(i + 2).toFloat() * sx, y + v.getDouble(i + 3).toFloat() * sy, p)
                        i += 4
                    }
                }
                "d" -> {
                    val v = o.getJSONArray(1)
                    p.color = parse(o.getString(2))
                    var i = 0
                    while (i + 2 < v.length()) {
                        c.drawCircle(v.getDouble(i).toFloat() * sx, v.getDouble(i + 1).toFloat() * sy, v.getDouble(i + 2).toFloat() * sx, p)
                        i += 3
                    }
                }
                "p" -> {
                    p.color = parse(o.getString(2))
                    c.drawPath(path(o.getJSONArray(1), sx, sy, true), p)
                }
                "pg" -> {
                    val (cols, pos) = stops(o.getJSONArray(6))
                    p.shader = LinearGradient(
                        o.getDouble(2).toFloat() * sx, o.getDouble(3).toFloat() * sy,
                        o.getDouble(4).toFloat() * sx, o.getDouble(5).toFloat() * sy, cols, pos, Shader.TileMode.CLAMP
                    )
                    c.drawPath(path(o.getJSONArray(1), sx, sy, true), p)
                }
                "l" -> {
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = o.getDouble(2).toFloat() * sx
                    p.strokeCap = Paint.Cap.ROUND
                    p.strokeJoin = Paint.Join.ROUND
                    p.color = parse(o.getString(3))
                    val pts = o.getJSONArray(1)
                    if (pts.length() >= 4) {
                        c.drawPath(path(pts, sx, sy, false), p)
                    } else if (pts.length() >= 2) {
                        c.drawPoint(pts.getDouble(0).toFloat() * sx, pts.getDouble(1).toFloat() * sy, p)
                    }
                }
                "t" -> {
                    p.textAlign = Paint.Align.CENTER
                    p.textSize = o.getDouble(4).toFloat() * sx
                    p.typeface = Typeface.DEFAULT
                    p.color = parse(o.getString(5))
                    c.drawText(o.getString(1), o.getDouble(2).toFloat() * sx, o.getDouble(3).toFloat() * sy, p)
                }
            }
        }
    }
}
