package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {

    private lateinit var pageWidgets: View
    private lateinit var pageWall: View
    private lateinit var pageSettings: View
    private lateinit var photoStatus: TextView
    private lateinit var cityStatus: TextView

    private val white = Color.WHITE
    private val soft = 0xB3FFFFFF.toInt()
    private val accent = 0xFF7CE7FF.toInt()

    private val picker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) processPhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.root).background = PinstripeDrawable(resources.displayMetrics.density)

        pageWidgets = findViewById(R.id.page_widgets)
        pageWall = findViewById(R.id.page_wall)
        pageSettings = findViewById(R.id.page_settings)

        buildWidgetsPage(findViewById(R.id.list_widgets))
        buildWallPage(findViewById(R.id.list_wall))
        buildSettingsPage(findViewById(R.id.list_settings))

        findViewById<BottomNavigationView>(R.id.nav).setOnItemSelectedListener { item ->
            pageWidgets.visibility = if (item.itemId == R.id.nav_widgets) View.VISIBLE else View.GONE
            pageWall.visibility = if (item.itemId == R.id.nav_wall) View.VISIBLE else View.GONE
            pageSettings.visibility = if (item.itemId == R.id.nav_settings) View.VISIBLE else View.GONE
            true
        }
    }

    // ---------------- small UI helpers ----------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = sp
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun roundBg(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
        setStroke(dp(1), 0x22FFFFFF)
    }

    private fun lp(w: Int, h: Int, top: Int = 0, end: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply {
            topMargin = dp(top)
            marginEnd = dp(end)
            bottomMargin = dp(bottom)
        }

    private fun header(list: LinearLayout, title: String, sub: String) {
        list.addView(label(title, 30f, white).apply {
            typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
        })
        list.addView(label(sub, 14f, soft), lp(-1, -2, 4, 0, 8))
    }

    // ---------------- widgets tab ----------------

    private fun buildWidgetsPage(list: LinearLayout) {
        header(list, "Widgets", "Tap a design, then place it on your home screen.")
        val tileW = (resources.displayMetrics.widthPixels - dp(40) - dp(12)) / 2
        WidgetCatalog.kinds.forEachIndexed { ki, kind ->
            list.addView(label(kind.title, 18f, white, true), lp(-1, -2, 22))
            var row: LinearLayout? = null
            kind.styles.forEachIndexed { si, name ->
                if (si % 2 == 0) {
                    row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                    list.addView(row, lp(-1, -2, 10))
                }
                row?.addView(widgetTile(ki, si, name, tileW), lp(tileW, -2, 0, 12))
            }
        }
    }

    private fun widgetTile(ki: Int, si: Int, name: String, tileW: Int): View {
        val kind = WidgetCatalog.kinds[ki]
        val pw = tileW - dp(20)
        val ph = (pw / kind.aspects[si]).toInt().coerceAtLeast(dp(64))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(0xFF17171F.toInt(), 18)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener { pin(ki, si) }
        }
        card.addView(ImageView(this).apply {
            setImageBitmap(WidgetCatalog.preview(this@MainActivity, ki, si, pw, ph))
        }, LinearLayout.LayoutParams(pw, ph))
        card.addView(label(name, 13f, soft).apply { setPadding(0, dp(8), 0, 0) })
        return card
    }

    private fun pin(ki: Int, si: Int) {
        val kind = WidgetCatalog.kinds[ki]
        val mgr = AppWidgetManager.getInstance(this)
        if (mgr.isRequestPinAppWidgetSupported) {
            Prefs.setPending(this, kind.provider.name, si)
            mgr.requestPinAppWidget(ComponentName(this, kind.provider), null, null)
        } else {
            Toast.makeText(this, "Your launcher cannot add widgets from here. Long-press the home screen and open Widgets.", Toast.LENGTH_LONG).show()
        }
    }

    // ---------------- wallpapers tab ----------------

    private fun buildWallPage(list: LinearLayout) {
        header(list, "Depth wallpapers", "The clock sits behind the subject and moves as you tilt the phone.")
        photoStatus = label("", 13f, accent)
        list.addView(photoStatus, lp(-1, -2, 0, 0, 10))

        val dm = resources.displayMetrics
        val tileW = (dm.widthPixels - dp(40) - dp(20)) / 3
        val tileH = (tileW * dm.heightPixels.toFloat() / dm.widthPixels).toInt()
        val thumbs = mutableListOf<ImageView>()

        // tile 0: the user's own photo, the rest are built-in scenes
        val total = SceneFactory.NAMES.size + 1
        var row: LinearLayout? = null
        for (i in 0 until total) {
            if (i % 3 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                list.addView(row, lp(-1, -2, 0, 0, 12))
            }
            val tile = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            if (i == 0) {
                val add = FrameLayout(this).apply {
                    background = roundBg(0xFF17171F.toInt(), 14)
                    setOnClickListener {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
                add.addView(label("+\nMy photo", 14f, white).apply { gravity = Gravity.CENTER },
                    FrameLayout.LayoutParams(-1, -1))
                tile.addView(add, LinearLayout.LayoutParams(tileW, tileH))
                tile.addView(label("Your photo", 11f, soft).apply { setPadding(0, dp(4), 0, 0) })
            } else {
                val id = i - 1
                val iv = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = roundBg(0xFF17171F.toInt(), 14)
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
                        }
                    }
                    setOnClickListener {
                        startActivity(Intent(this@MainActivity, WallpaperPreviewActivity::class.java).putExtra("scene", id))
                    }
                }
                thumbs.add(iv)
                tile.addView(iv, LinearLayout.LayoutParams(tileW, tileH))
                tile.addView(label(SceneFactory.NAMES[id], 11f, soft).apply { setPadding(0, dp(4), 0, 0) })
            }
            row?.addView(tile, lp(tileW, -2, 0, if (i % 3 == 2) 0 else 10))
        }
        loadThumbs(thumbs, tileH, tileW)
    }

    private fun loadThumbs(views: List<ImageView>, tileH: Int, tileW: Int) {
        Thread {
            val w = 270
            val h = (w * tileH.toFloat() / tileW).toInt()
            for (id in views.indices) {
                val pair = SceneFactory.build(id, w, h)
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                c.drawBitmap(pair.first, 0f, 0f, null)
                ClockPainter.draw(c, w.toFloat(), h.toFloat(), 0, "10", "42", "", Color.WHITE, h * 0.34f)
                c.drawBitmap(pair.second, 0f, 0f, null)
                runOnUiThread { views[id].setImageBitmap(out) }
            }
        }.start()
    }

    /** decode -> cut out subject -> save -> open the preview */
    private fun processPhoto(uri: Uri) {
        photoStatus.text = "Cutting out the subject…"
        Thread {
            val bg = try {
                WallpaperStore.decodeAndFit(this, uri)
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (bg == null) {
                    photoStatus.text = "Could not read this photo. Try another one."
                    return@runOnUiThread
                }
                SubjectCutout.extract(bg) { fg ->
                    Thread {
                        WallpaperStore.save(this, bg, fg)
                        runOnUiThread {
                            photoStatus.text = if (fg != null) "Subject found. Depth effect is on."
                            else "No clear subject found, so this photo will be flat."
                            WidgetUpdater.updateAll(this)
                            startActivity(Intent(this, WallpaperPreviewActivity::class.java).putExtra("scene", -1))
                        }
                    }.start()
                }
            }
        }.start()
    }

    // ---------------- settings tab ----------------

    private fun buildSettingsPage(list: LinearLayout) {
        header(list, "Settings", "Everything stays on your phone. No account, no ads.")

        list.addView(label("Weather city", 18f, white, true), lp(-1, -2, 18))
        list.addView(label("Used by the weather widget. Weather comes from Open-Meteo, which is free.", 13f, soft), lp(-1, -2, 2, 0, 8))
        val input = EditText(this).apply {
            hint = "City name"
            setHintTextColor(soft)
            setTextColor(white)
            setSingleLine()
        }
        list.addView(input, lp(-1, -2))
        val search = MaterialButton(this).apply { text = "Search and save" }
        list.addView(search, lp(-1, -2, 8))
        cityStatus = label(if (Prefs.hasCity(this)) "Saved: ${Prefs.city(this)}" else "No city yet", 13f, accent)
        list.addView(cityStatus, lp(-1, -2, 8))
        search.setOnClickListener { searchCity(input.text.toString().trim()) }

        list.addView(label("Battery", 18f, white, true), lp(-1, -2, 28))
        list.addView(label("If widgets update late or the wallpaper stops, set GlassDepth to unrestricted battery use.", 13f, soft), lp(-1, -2, 2, 0, 8))
        val battery = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
            .apply { text = "Open battery settings" }
        battery.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
        list.addView(battery, lp(-1, -2))

        list.addView(label("About", 18f, white, true), lp(-1, -2, 28))
        list.addView(label("GlassDepth 1.0. Free forever, no ads, no tracking. Photos are cut out on your phone and never uploaded.", 13f, soft), lp(-1, -2, 2))
    }

    private fun searchCity(name: String) {
        if (name.isEmpty()) {
            cityStatus.text = "Type a city name first"
            return
        }
        cityStatus.text = "Searching…"
        Thread {
            val r = WeatherRepo.searchCity(name)
            var loaded = false
            if (r != null) {
                Prefs.saveCity(this, r.first, r.second, r.third)
                loaded = WeatherRepo.refresh(this)
            }
            runOnUiThread {
                cityStatus.text = when {
                    r == null -> "City not found, or you are offline."
                    loaded -> "Saved: ${r.first}"
                    else -> "Saved: ${r.first}. Weather will load when you are online."
                }
                if (r != null) WidgetUpdater.updateAll(this)
            }
        }.start()
    }
}

/** Dark background with very faint vertical lines. */
private class PinstripeDrawable(density: Float) : Drawable() {
    private val bg = Paint().apply { color = 0xFF0B0B10.toInt() }
    private val line = Paint().apply {
        color = 0x0DFFFFFF
        strokeWidth = maxOf(1f, density)
    }
    private val step = 5f * density

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawRect(b, bg)
        var x = b.left.toFloat()
        while (x < b.right) {
            canvas.drawLine(x, b.top.toFloat(), x, b.bottom.toFloat(), line)
            x += step
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
