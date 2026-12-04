package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Online wallpaper catalog, like DepthX: new wallpapers appear without updating the app.
 * The catalog is one JSON file in the GitHub repo (folder catalog/). Each wallpaper is a pack of
 * images: bg.jpg (photo), fg.png (transparent subject) and preview.jpg.
 * Downloaded packs are cached on the phone, so they also work offline. Free, no server of ours.
 */
object Catalog {

    private const val BASE = "https://raw.githubusercontent.com/${UpdateChecker.REPO}/main/catalog/"
    private const val REFRESH_EVERY_MS = 10 * 60 * 1000L

    class Pack(
        val id: String, val name: String, val category: String,
        val preview: String, val bg: String, val fg: String,
        val style: Int, val color: Int, val y: Int, val effect: Int, val isNew: Boolean
    )

    private var lastRefresh = 0L

    private fun root(c: Context) = File(c.filesDir, "catalog").apply { mkdirs() }
    private fun packDir(c: Context, id: String) = File(root(c), "pack_$id").apply { mkdirs() }

    // ---------------- list ----------------

    private fun parse(text: String): List<Pack> {
        val out = mutableListOf<Pack>()
        val arr = JSONObject(text).optJSONArray("wallpapers") ?: return out
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.optString("id")
            if (id.isEmpty()) continue
            val color = try {
                Color.parseColor(o.optString("color", "#FFFFFF"))
            } catch (e: Exception) {
                Color.WHITE
            }
            out.add(
                Pack(
                    id = id,
                    name = o.optString("name", id),
                    category = o.optString("category", "More"),
                    preview = o.optString("preview", "packs/$id/preview.jpg"),
                    bg = o.optString("bg", "packs/$id/bg.jpg"),
                    fg = o.optString("fg", "packs/$id/fg.png"),
                    style = o.optInt("style", 0),
                    color = color,
                    y = o.optInt("y", 32),
                    effect = o.optInt("effect", 0),
                    isNew = o.optBoolean("new", false)
                )
            )
        }
        return out
    }

    /** What we saved last time. Instant, works offline. */
    fun cached(c: Context): List<Pack> = try {
        val f = File(root(c), "catalog.json")
        if (f.exists()) parse(f.readText()) else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    fun find(c: Context, id: String): Pack? = cached(c).firstOrNull { it.id == id }

    /** Downloads the catalog (background thread). Returns the new list, or null if unchanged or offline. */
    fun refresh(c: Context, force: Boolean = false): List<Pack>? {
        val now = System.currentTimeMillis()
        if (!force && now - lastRefresh < REFRESH_EVERY_MS) return null
        val text = get(BASE + "catalog.json") ?: return null
        lastRefresh = now
        return try {
            val list = parse(text)
            File(root(c), "catalog.json").writeText(text)
            list
        } catch (e: Exception) {
            null
        }
    }

    // ---------------- files ----------------

    private fun get(url: String): String? = try {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 8000
        con.readTimeout = 10000
        con.setRequestProperty("User-Agent", "GlassDepth-app")
        if (con.responseCode == 200) con.inputStream.bufferedReader().use { it.readText() } else null
    } catch (e: Exception) {
        null
    }

    private fun save(url: String, dest: File): Boolean = try {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 10000
        con.readTimeout = 20000
        con.setRequestProperty("User-Agent", "GlassDepth-app")
        if (con.responseCode != 200) {
            false
        } else {
            val tmp = File(dest.parentFile, dest.name + ".part")
            con.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            tmp.renameTo(dest)
        }
    } catch (e: Exception) {
        false
    }

    private fun url(path: String) = if (path.startsWith("http")) path else BASE + path

    private fun previewFile(c: Context, p: Pack) = File(packDir(c, p.id), "preview.jpg")
    private fun bgFile(c: Context, p: Pack) = File(packDir(c, p.id), "bg.jpg")
    private fun fgFile(c: Context, p: Pack) = File(packDir(c, p.id), "fg.png")

    private fun decode(f: File, maxSide: Int): Bitmap? {
        if (!f.exists()) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Small image for the grid. Downloaded once, then read from the phone. */
    fun preview(c: Context, p: Pack): Bitmap? {
        val f = previewFile(c, p)
        if (!f.exists() && !save(url(p.preview), f)) return null
        return decode(f, 400)
    }

    fun isDownloaded(c: Context, p: Pack) = bgFile(c, p).exists()

    /** Downloads the full images. Returns false if offline. */
    fun download(c: Context, p: Pack): Boolean {
        if (!bgFile(c, p).exists() && !save(url(p.bg), bgFile(c, p))) return false
        if (!fgFile(c, p).exists()) save(url(p.fg), fgFile(c, p)) // a pack may have no subject
        return true
    }

    fun loadBg(c: Context, p: Pack): Bitmap? = decode(bgFile(c, p), 1600)
    fun loadFg(c: Context, p: Pack): Bitmap? = decode(fgFile(c, p), 1600)
}
