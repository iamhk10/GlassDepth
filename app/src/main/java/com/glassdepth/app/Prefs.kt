package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.SeekBar

/** Look of one glass widget. All values are plain ints so they are easy to store. */
data class GlassStyle(
    val blur: Int = 60,     // 0..100
    val tint: Int = 18,     // 0..60 (% white frost)
    val corner: Int = 28,   // dp
    val posX: Int = 50,     // 0..100, widget centre as % of screen width
    val posY: Int = 30      // 0..100, widget centre as % of screen height
)

/** Settings of the live wallpaper clock. */
data class WallCfg(
    val style: Int = 0,
    val color: Int = 0xFFFFFFFF.toInt(),
    val color2: Int = 0,       // second colour for the Duo clocks, 0 = pick one automatically
    val y: Int = 34,
    val on: Boolean = true,
    val parallax: Int = 60,
    val where: Int = 0,      // 0 = home screen only, 1 = lock screen only, 2 = both
    val depth: Boolean = true, // subject cutout in front of the clock
    val size: Int = 100,       // clock size in %, 50..150
    val x: Int = 50,           // clock horizontal position, 0..100
    val text: String = "",     // custom line (name, quote) shown instead of the date
    val showDate: Boolean = true,
    val effect: Int = 0        // 0 none, 1 rain, 2 snow, 3 sakura, 4 fireflies, 5 twinkle
)

object Prefs {
    private const val FILE = "glassdepth"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ---- widgets ----

    private fun defaultPosY(c: Context, id: Int): Int {
        val name = AppWidgetManager.getInstance(c).getAppWidgetInfo(id)?.provider?.className ?: ""
        return when {
            name.endsWith("ClockWidget") -> 22
            name.endsWith("DateWidget") -> 38
            name.endsWith("BatteryWidget") -> 52
            name.endsWith("WeatherWidget") -> 62
            name.endsWith("NoteWidget") -> 72
            else -> 30
        }
    }

    fun widgetStyle(c: Context, id: Int): GlassStyle {
        val p = sp(c)
        val d = GlassStyle(posY = defaultPosY(c, id))
        return GlassStyle(
            blur = p.getInt("w${id}_blur", d.blur),
            tint = p.getInt("w${id}_tint", d.tint),
            corner = p.getInt("w${id}_corner", d.corner),
            posX = p.getInt("w${id}_x", d.posX),
            posY = p.getInt("w${id}_y", d.posY)
        )
    }

    fun saveWidgetStyle(c: Context, id: Int, s: GlassStyle) {
        sp(c).edit()
            .putInt("w${id}_blur", s.blur)
            .putInt("w${id}_tint", s.tint)
            .putInt("w${id}_corner", s.corner)
            .putInt("w${id}_x", s.posX)
            .putInt("w${id}_y", s.posY)
            .apply()
    }

    fun clearWidget(c: Context, id: Int) {
        sp(c).edit()
            .remove("w${id}_blur").remove("w${id}_tint").remove("w${id}_corner")
            .remove("w${id}_x").remove("w${id}_y").remove("w${id}_kind").remove("w${id}_note")
            .apply()
    }

    /** Which design (style index) a widget uses. */
    fun widgetKind(c: Context, id: Int): Int = sp(c).getInt("w${id}_kind", 0)
    fun setWidgetKind(c: Context, id: Int, v: Int) = sp(c).edit().putInt("w${id}_kind", v).apply()

    fun noteText(c: Context, id: Int): String =
        sp(c).getString("w${id}_note", "Tap to write a note") ?: ""

    fun setNoteText(c: Context, id: Int, v: String) = sp(c).edit().putString("w${id}_note", v).apply()

    // The gallery sets a style right before asking the launcher to pin a widget.
    // The widget's setup screen then picks it up (valid for 2 minutes).
    fun setPending(c: Context, providerClass: String, style: Int) {
        sp(c).edit()
            .putString("pending_cls", providerClass)
            .putInt("pending_style", style)
            .putLong("pending_time", System.currentTimeMillis())
            .apply()
    }

    fun takePending(c: Context, providerClass: String): Int? {
        val p = sp(c)
        val ok = p.getString("pending_cls", null) == providerClass &&
            System.currentTimeMillis() - p.getLong("pending_time", 0L) < 120_000L
        val v = if (ok) p.getInt("pending_style", 0) else null
        p.edit().remove("pending_cls").apply()
        return v
    }

    // ---- live wallpaper ----

    fun wall(c: Context): WallCfg {
        val p = sp(c)
        return WallCfg(
            style = p.getInt("wp_style", 0),
            color = p.getInt("wp_color", 0xFFFFFFFF.toInt()),
            color2 = p.getInt("wp_color2", 0),
            y = p.getInt("wp_clock_y", 34),
            on = p.getBoolean("wp_clock_on", true),
            parallax = p.getInt("wp_parallax", 60),
            where = p.getInt("wp_where", 0),
            depth = p.getBoolean("wp_depth", true),
            size = p.getInt("wp_size", 100),
            x = p.getInt("wp_x", 50),
            text = p.getString("wp_text", "") ?: "",
            showDate = p.getBoolean("wp_show_date", true),
            effect = p.getInt("wp_effect", 0)
        )
    }

    fun saveWall(c: Context, w: WallCfg) {
        sp(c).edit()
            .putInt("wp_style", w.style)
            .putInt("wp_color", w.color)
            .putInt("wp_color2", w.color2)
            .putInt("wp_clock_y", w.y)
            .putBoolean("wp_clock_on", w.on)
            .putInt("wp_parallax", w.parallax)
            .putInt("wp_where", w.where)
            .putBoolean("wp_depth", w.depth)
            .putInt("wp_size", w.size)
            .putInt("wp_x", w.x)
            .putString("wp_text", w.text)
            .putBoolean("wp_show_date", w.showDate)
            .putInt("wp_effect", w.effect)
            .apply()
    }

    // ---- favourite built-in wallpapers ----

    fun favs(c: Context): Set<Int> =
        (sp(c).getStringSet("fav_scenes", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet()

    /** Keys: "12" for a built-in scene, "p:misty-peak" for an online pack. */
    fun favKeys(c: Context): Set<String> = sp(c).getStringSet("fav_scenes", emptySet()) ?: emptySet()

    fun toggleFavKey(c: Context, key: String): Boolean {
        val cur = favKeys(c).toMutableSet()
        val on = cur.add(key)
        if (!on) cur.remove(key)
        sp(c).edit().putStringSet("fav_scenes", cur).apply()
        return on
    }

    // ---- weather ----

    fun city(c: Context): String = sp(c).getString("city_name", "") ?: ""
    fun lat(c: Context): Float = sp(c).getFloat("city_lat", 0f)
    fun lon(c: Context): Float = sp(c).getFloat("city_lon", 0f)
    fun hasCity(c: Context): Boolean = city(c).isNotEmpty()

    fun saveCity(c: Context, name: String, lat: Float, lon: Float) {
        sp(c).edit().putString("city_name", name).putFloat("city_lat", lat)
            .putFloat("city_lon", lon).apply()
    }

    fun saveWeather(c: Context, temp: Int, feels: Int, code: Int, isDay: Boolean) {
        sp(c).edit().putInt("wx_temp", temp).putInt("wx_feels", feels).putInt("wx_code", code)
            .putBoolean("wx_day", isDay).putLong("wx_time", System.currentTimeMillis()).apply()
    }

    fun hasWeather(c: Context): Boolean = sp(c).getLong("wx_time", 0L) > 0L
    fun wxTemp(c: Context): Int = sp(c).getInt("wx_temp", 0)
    fun wxFeels(c: Context): Int = sp(c).getInt("wx_feels", 0)
    fun wxCode(c: Context): Int = sp(c).getInt("wx_code", 0)
    fun wxDay(c: Context): Boolean = sp(c).getBoolean("wx_day", true)
    fun wxAgeMs(c: Context): Long = System.currentTimeMillis() - sp(c).getLong("wx_time", 0L)
}

/** Small helper so seek bar code stays readable. */
fun SeekBar.onProgress(block: (Int) -> Unit) {
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            block(progress)
        }

        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    })
}
