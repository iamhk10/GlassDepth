package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

/**
 * Grid thumbnails. Built once in the background, then kept in memory.
 * Built-in scenes are drawn with their own clock look; online packs and user photos are loaded from disk.
 */
object Thumbs {
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newFixedThreadPool(2)
    private val scenes = HashMap<Int, Bitmap>()
    private val packs = HashMap<String, Bitmap>()
    private val users = HashMap<Int, Bitmap>()
    private val busy = HashSet<String>()

    private fun once(key: String, work: () -> Bitmap?, store: (Bitmap) -> Unit, done: (Bitmap) -> Unit) {
        pool.execute {
            val b = work()
            main.post {
                busy.remove(key)
                if (b != null) {
                    store(b)
                    done(b)
                }
            }
        }
    }

    fun scene(id: Int, done: (Bitmap) -> Unit) {
        scenes[id]?.let { done(it); return }
        if (!busy.add("s$id")) {
            main.postDelayed({ scene(id, done) }, 250)
            return
        }
        once("s$id", {
            val w = 270
            val h = 585
            val pair = SceneFactory.build(id, w, h)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            c.drawBitmap(pair.first, 0f, 0f, null)
            val look = SceneFactory.look(id)
            ClockPainter.draw(
                c, w.toFloat(), h.toFloat(), look.style, "10", "42", "Fri, 04 Dec",
                look.color, h * look.y / 100f
            )
            c.drawBitmap(pair.second, 0f, 0f, null)
            out
        }, { scenes[id] = it }, done)
    }

    fun pack(ctx: Context, p: Catalog.Pack, done: (Bitmap) -> Unit) {
        packs[p.id]?.let { done(it); return }
        if (!busy.add("p${p.id}")) {
            main.postDelayed({ pack(ctx, p, done) }, 250)
            return
        }
        once("p${p.id}", { Catalog.preview(ctx, p) }, { packs[p.id] = it }, done)
    }

    fun user(ctx: Context, id: Int, done: (Bitmap) -> Unit) {
        users[id]?.let { done(it); return }
        if (!busy.add("u$id")) {
            main.postDelayed({ user(ctx, id, done) }, 250)
            return
        }
        once("u$id", { UserLibrary.thumb(ctx, id) }, { users[id] = it }, done)
    }

    fun forgetUser(id: Int) {
        users.remove(id)
    }

    @Suppress("unused")
    val noBitmapColor = Color.TRANSPARENT
}
