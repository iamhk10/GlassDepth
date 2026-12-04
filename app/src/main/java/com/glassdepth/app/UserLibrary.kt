package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import java.io.File
import java.io.FileOutputStream

/**
 * Keeps every photo the user turned into a depth wallpaper (photo + subject cutout),
 * so they can switch between them later without picking the photo again.
 * Files live in the app's private storage.
 */
object UserLibrary {

    private fun dir(c: Context): File = File(c.filesDir, "mine").apply { mkdirs() }
    private fun bgFile(c: Context, id: Int) = File(dir(c), "bg_$id.jpg")
    private fun fgFile(c: Context, id: Int) = File(dir(c), "fg_$id.png")

    /** Newest first. */
    fun ids(c: Context): List<Int> {
        val re = Regex("bg_(\\d+)\\.jpg")
        return (dir(c).listFiles() ?: emptyArray<File>())
            .mapNotNull { re.matchEntire(it.name)?.groupValues?.get(1)?.toIntOrNull() }
            .sortedDescending()
    }

    fun add(c: Context, bg: Bitmap, fg: Bitmap?): Int {
        val id = (ids(c).maxOrNull() ?: 0) + 1
        FileOutputStream(bgFile(c, id)).use { bg.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        if (fg != null) {
            FileOutputStream(fgFile(c, id)).use { fg.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return id
    }

    fun delete(c: Context, id: Int) {
        bgFile(c, id).delete()
        fgFile(c, id).delete()
    }

    private fun decode(f: File, sample: Int): Bitmap? {
        if (!f.exists()) return null
        val o = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(f.absolutePath, o)
    }

    fun loadBg(c: Context, id: Int, sample: Int = 1): Bitmap? = decode(bgFile(c, id), sample)
    fun loadFg(c: Context, id: Int, sample: Int = 1): Bitmap? = decode(fgFile(c, id), sample)

    /** Small picture of photo + cutout, for the grid. */
    fun thumb(c: Context, id: Int): Bitmap? {
        val bg = loadBg(c, id, 4) ?: return null
        val out = Bitmap.createBitmap(bg.width, bg.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(bg, 0f, 0f, null)
        loadFg(c, id, 4)?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        return out
    }
}
