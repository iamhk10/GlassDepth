package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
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
    /** Memory cache for gallery thumbnails, about 40 MB. Older ones come back from the disk cache. */
    private val scenes = object : LruCache<Int, Bitmap>(40 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount
    }
    private var appCtx: Context? = null
    private var version = 0L

    /** Call once from MainActivity. Needed for the disk cache. */
    fun init(ctx: Context) {
        if (appCtx != null) return
        appCtx = ctx.applicationContext
        version = try {
            val c = ctx.applicationContext
            @Suppress("DEPRECATION")
            c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode
        } catch (e: Exception) {
            0L
        }
        // Remove thumbnails left by older builds.
        pool.execute {
            try {
                val dir = File(ctx.applicationContext.cacheDir, "gthumbs")
                dir.listFiles()?.forEach { if (!it.name.startsWith("v${version}_")) it.delete() }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    private fun cacheFile(id: Int): File? {
        val c = appCtx ?: return null
        val dir = File(c.cacheDir, "gthumbs")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "v${version}_$id.jpg")
    }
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
        scenes.get(id)?.let { done(it); return }
        if (!busy.add("s$id")) {
            main.postDelayed({ scene(id, done) }, 250)
            return
        }
        once("s$id", { loadScene(id) }, { scenes.put(id, it) }, done)
    }

    /** Disk cache first; otherwise draw the scene with its clock and save the result. */
    private fun loadScene(id: Int): Bitmap {
        val file = cacheFile(id)
        if (file != null && file.exists()) {
            val cached = BitmapFactory.decodeFile(file.absolutePath)
            if (cached != null) return cached
        }
        val w = 400
        val h = 867
        val pair = SceneFactory.build(id, w, h)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(pair.first, 0f, 0f, null)
        val look = SceneFactory.look(id)
        ClockPainter.draw(
            c, w.toFloat(), h.toFloat(), look.style, "10", "42", "Fri, 04 Dec",
            look.color, h * look.y / 100f, look.color2
        )
        c.drawBitmap(pair.second, 0f, 0f, null)
        pair.first.recycle()
        pair.second.recycle()
        try {
            if (file != null) FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        } catch (e: Exception) {
            // the cache is optional
        }
        return out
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
