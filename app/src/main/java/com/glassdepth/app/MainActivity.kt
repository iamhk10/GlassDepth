package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * iPhone-style app shell: black screen, large titles, grouped dark cards,
 * a segmented control on the wallpapers tab, translucent tab bar.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var pageWidgets: View
    private lateinit var pageWall: View
    private lateinit var pageSettings: View
    private lateinit var photoStatus: TextView
    private lateinit var cityStatus: TextView
    private lateinit var builtinBox: LinearLayout
    private lateinit var mineBox: LinearLayout
    private lateinit var segBuiltin: TextView
    private lateinit var segMine: TextView
    private var catKey = "All"       // "All", "Favorites" or a category name
    private var query = ""
    private var packs: List<Catalog.Pack> = emptyList()
    private lateinit var chipRow: LinearLayout
    private lateinit var gridBox: LinearLayout
    private lateinit var pageRequest: View
    private lateinit var updateStatus: TextView
    private val packThumbs = HashMap<String, Bitmap>()
    private val packPending = HashMap<String, ImageView>()
    private val packLoading = HashSet<String>()
    private val thumbPool = java.util.concurrent.Executors.newFixedThreadPool(2)

    private class Tile(val key: String, val name: String, val category: String, val scene: Int, val pack: Catalog.Pack?)
    private val thumbCache = arrayOfNulls<Bitmap>(SceneFactory.NAMES.size)
    private val pendingThumbs = HashMap<Int, ImageView>()
    private var thumbsStarted = false

    private val white = Color.WHITE
    private val gray = 0xFF8E8E93.toInt()
    private val blue = 0xFF0A84FF.toInt()
    private val card = 0xFF1C1C1E.toInt()

    private val picker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) processPhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.root).setBackgroundColor(Color.BLACK)

        pageWidgets = findViewById(R.id.page_widgets)
        pageWall = findViewById(R.id.page_wall)
        pageSettings = findViewById(R.id.page_settings)
        pageRequest = findViewById(R.id.page_request)

        buildWidgetsPage(findViewById(R.id.list_widgets))
        buildWallPage(findViewById(R.id.list_wall))
        buildRequestPage(findViewById(R.id.list_request))
        buildSettingsPage(findViewById(R.id.list_settings))

        val nav = findViewById<BottomNavigationView>(R.id.nav)
        nav.isItemActiveIndicatorEnabled = false
        nav.setOnItemSelectedListener { item ->
            pageWidgets.visibility = if (item.itemId == R.id.nav_widgets) View.VISIBLE else View.GONE
            pageWall.visibility = if (item.itemId == R.id.nav_wall) View.VISIBLE else View.GONE
            pageSettings.visibility = if (item.itemId == R.id.nav_settings) View.VISIBLE else View.GONE
            pageRequest.visibility = if (item.itemId == R.id.nav_request) View.VISIBLE else View.GONE
            true
        }
        nav.selectedItemId = R.id.nav_wall
        UpdateChecker.check(this, false)
    }

    override fun onResume() {
        super.onResume()
        if (::mineBox.isInitialized) buildMine()
        if (::gridBox.isInitialized) refreshCatalog()
    }

    // ---------------- small UI helpers ----------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = sp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun lp(w: Int, h: Int, top: Int = 0, end: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply {
            topMargin = dp(top)
            marginEnd = dp(end)
            bottomMargin = dp(bottom)
        }

    /** Large iOS title with a gray sub line. */
    private fun largeTitle(list: LinearLayout, title: String, sub: String) {
        list.addView(label(title, 34f, white, true).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, lp(-1, -2, 0, 0, 0))
        list.addView(label(sub, 15f, gray), lp(-1, -2, 2, 0, 6))
    }

    /** Small gray uppercase section header, like iOS grouped lists. */
    private fun section(list: LinearLayout, title: String) {
        list.addView(label(title.uppercase(), 13f, gray).apply {
            setPadding(dp(16), 0, 0, 0)
        }, lp(-1, -2, 22, 0, 6))
    }

    /** Inset grouped card with padding. */
    private fun group(list: LinearLayout): LinearLayout {
        val g = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, 12)
            setPadding(dp(16), dp(12), dp(16), dp(14))
        }
        list.addView(g, lp(-1, -2))
        return g
    }

    private fun bluePill(text: String, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 16f
        setTextColor(white)
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        background = rounded(blue, 14)
        setPadding(0, dp(14), 0, dp(14))
        setOnClickListener { onClick() }
    }

    private fun grayPill(text: String, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 16f
        setTextColor(blue)
        gravity = Gravity.CENTER
        background = rounded(0xFF2C2C2E.toInt(), 14)
        setPadding(0, dp(14), 0, dp(14))
        setOnClickListener { onClick() }
    }

    // ---------------- widgets tab ----------------

    private fun buildWidgetsPage(list: LinearLayout) {
        largeTitle(list, "Widgets", "Tap a design, then place it on your home screen.")
        val tileW = (resources.displayMetrics.widthPixels - dp(32) - dp(12)) / 2
        WidgetCatalog.kinds.forEachIndexed { ki, kind ->
            section(list, kind.title)
            var row: LinearLayout? = null
            kind.styles.forEachIndexed { si, name ->
                if (si % 2 == 0) {
                    row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                    list.addView(row, lp(-1, -2, 0, 0, 12))
                }
                row?.addView(widgetTile(ki, si, name, tileW), lp(tileW, -2, 0, if (si % 2 == 0) 12 else 0))
            }
        }
    }

    private fun widgetTile(ki: Int, si: Int, name: String, tileW: Int): View {
        val kind = WidgetCatalog.kinds[ki]
        val pw = tileW - dp(24)
        val ph = (pw / kind.aspects[si]).toInt().coerceAtLeast(dp(64))
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, 16)
            setPadding(dp(12), dp(12), dp(12), dp(10))
            setOnClickListener { pin(ki, si) }
        }
        box.addView(ImageView(this).apply {
            setImageBitmap(WidgetCatalog.preview(this@MainActivity, ki, si, pw, ph))
        }, LinearLayout.LayoutParams(pw, ph))
        box.addView(label(name, 13f, white).apply { setPadding(0, dp(8), 0, 0) })
        return box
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
        largeTitle(list, "Wallpapers", "The clock sits behind the subject and moves as you tilt.")

        // segmented control
        val seg = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(0xFF1C1C1E.toInt(), 10)
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        segBuiltin = segButton("Built-in") { showSeg(0) }
        segMine = segButton("My photos") { showSeg(1) }
        seg.addView(segBuiltin, LinearLayout.LayoutParams(0, -2, 1f))
        seg.addView(segMine, LinearLayout.LayoutParams(0, -2, 1f))
        list.addView(seg, lp(-1, -2, 10, 0, 14))

        builtinBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mineBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        list.addView(builtinBox, lp(-1, -2))
        list.addView(mineBox, lp(-1, -2))

        buildBuiltin()
        buildMine()
        showSeg(0)
    }

    private fun segButton(text: String, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.CENTER
        setPadding(0, dp(8), 0, dp(8))
        setOnClickListener { onClick() }
    }

    private fun showSeg(which: Int) {
        builtinBox.visibility = if (which == 0) View.VISIBLE else View.GONE
        mineBox.visibility = if (which == 1) View.VISIBLE else View.GONE
        for ((i, t) in listOf(segBuiltin, segMine).withIndex()) {
            val on = i == which
            t.background = if (on) rounded(0xFF636366.toInt(), 8) else null
            t.setTextColor(white)
            t.setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun tileSize(): Pair<Int, Int> {
        val dm = resources.displayMetrics
        val w = (dm.widthPixels - dp(32) - dp(20)) / 3
        return Pair(w, (w * dm.heightPixels.toFloat() / dm.widthPixels).toInt())
    }

    private fun clipRound(iv: ImageView) {
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.background = rounded(card, 14)
        iv.clipToOutline = true
        iv.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
            }
        }
    }

    private fun buildBuiltin() {
        builtinBox.removeAllViews()
        packs = Catalog.cached(this)

        val search = EditText(this).apply {
            hint = "Search wallpapers"
            setHintTextColor(gray)
            setTextColor(white)
            setSingleLine()
            textSize = 15f
            background = rounded(0xFF1C1C1E.toInt(), 10)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) {
                    query = e?.toString()?.trim() ?: ""
                    rebuildGrid()
                }
            })
        }
        builtinBox.addView(search, lp(-1, -2, 0, 0, 10))

        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scroll.addView(chipRow)
        builtinBox.addView(scroll, lp(-1, -2, 0, 0, 14))

        gridBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        builtinBox.addView(gridBox, lp(-1, -2))

        rebuildChips()
        rebuildGrid()
        refreshCatalog()
    }

    /** Pulls the newest catalog from GitHub in the background and redraws if it changed. */
    private fun refreshCatalog() {
        Thread {
            val list = Catalog.refresh(this) ?: return@Thread
            runOnUiThread {
                packs = list
                rebuildChips()
                rebuildGrid()
            }
        }.start()
    }

    private fun categoryList(): List<String> =
        (SceneFactory.CATEGORIES + packs.map { it.category }).distinct()

    private fun rebuildChips() {
        chipRow.removeAllViews()
        val keys = listOf("All", "Favorites") + categoryList()
        if (catKey !in keys) catKey = "All"
        for (k in keys) {
            val on = k == catKey
            val chip = TextView(this).apply {
                text = if (k == "Favorites") "♥ Favorites" else k
                textSize = 14f
                setTextColor(white)
                setPadding(dp(14), dp(7), dp(14), dp(7))
                background = rounded(if (on) blue else 0xFF1C1C1E.toInt(), 16)
                setOnClickListener { catKey = k; rebuildChips(); rebuildGrid() }
            }
            chipRow.addView(chip, lp(-2, -2, 0, 8))
        }
    }

    private fun allTiles(): List<Tile> {
        val out = mutableListOf<Tile>()
        for (p in packs) out.add(Tile("p:" + p.id, p.name, p.category, -1, p))
        for (i in 0 until SceneFactory.NAMES.size) {
            out.add(Tile(i.toString(), SceneFactory.NAMES[i], SceneFactory.CATEGORIES[SceneFactory.category(i)], i, null))
        }
        return out
    }

    private fun rebuildGrid() {
        gridBox.removeAllViews()
        packPending.clear()
        pendingThumbs.clear()
        val favs = Prefs.favKeys(this)
        val tiles = allTiles().filter {
            val catOk = when (catKey) {
                "All" -> true
                "Favorites" -> it.key in favs
                else -> it.category == catKey
            }
            catOk && (query.isEmpty() || it.name.contains(query, ignoreCase = true))
        }
        if (tiles.isEmpty()) {
            val msg = if (catKey == "Favorites") "Nothing here yet. Tap the heart on a wallpaper to save it."
            else "No wallpapers found."
            gridBox.addView(label(msg, 14f, gray).apply {
                gravity = Gravity.CENTER
                background = rounded(card, 12)
                setPadding(dp(16), dp(28), dp(16), dp(28))
            }, lp(-1, -2))
            return
        }

        val (tileW, tileH) = tileSize()
        var row: LinearLayout? = null
        tiles.forEachIndexed { pos, t ->
            if (pos % 3 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                gridBox.addView(row, lp(-1, -2, 0, 0, 12))
            }
            val tile = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val frame = FrameLayout(this)
            val iv = ImageView(this)
            clipRound(iv)
            iv.setOnClickListener {
                val i = Intent(this, WallpaperPreviewActivity::class.java)
                if (t.pack != null) i.putExtra("pack", t.pack.id) else i.putExtra("scene", t.scene)
                startActivity(i)
            }
            frame.addView(iv, FrameLayout.LayoutParams(-1, -1))
            val isFav = t.key in favs
            val heart = TextView(this).apply {
                text = if (isFav) "♥" else "♡"
                textSize = 20f
                setTextColor(if (isFav) 0xFFFF375F.toInt() else white)
                setShadowLayer(6f, 0f, 2f, Color.BLACK)
                setPadding(dp(8), dp(4), dp(8), dp(4))
                setOnClickListener {
                    val now = Prefs.toggleFavKey(this@MainActivity, t.key)
                    text = if (now) "♥" else "♡"
                    setTextColor(if (now) 0xFFFF375F.toInt() else white)
                }
            }
            frame.addView(heart, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
            if (t.pack?.isNew == true) {
                frame.addView(TextView(this).apply {
                    text = "NEW"
                    textSize = 10f
                    setTextColor(white)
                    setTypeface(typeface, Typeface.BOLD)
                    background = rounded(blue, 8)
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
                    topMargin = dp(8)
                    marginStart = dp(8)
                })
            }
            if (t.pack != null) bindPackThumb(iv, t.pack) else bindSceneThumb(iv, t.scene)
            tile.addView(frame, LinearLayout.LayoutParams(tileW, tileH))
            val fx = if (t.pack != null) t.pack.effect != 0 else SceneFactory.look(t.scene).effect != 0
            tile.addView(label(t.name + if (fx) " ✦" else "", 12f, gray).apply { setPadding(dp(2), dp(4), 0, 0) })
            row?.addView(tile, lp(tileW, -2, 0, if (pos % 3 == 2) 0 else 10))
        }
        ensureThumbs()
    }

    private fun bindSceneThumb(iv: ImageView, id: Int) {
        val cached = thumbCache[id]
        if (cached != null) iv.setImageBitmap(cached) else pendingThumbs[id] = iv
    }

    private fun bindPackThumb(iv: ImageView, p: Catalog.Pack) {
        val cached = packThumbs[p.id]
        if (cached != null) {
            iv.setImageBitmap(cached)
            return
        }
        packPending[p.id] = iv
        if (packLoading.add(p.id)) {
            thumbPool.execute {
                val b = Catalog.preview(this, p)
                runOnUiThread {
                    packLoading.remove(p.id)
                    if (b != null) {
                        packThumbs[p.id] = b
                        packPending.remove(p.id)?.setImageBitmap(b)
                    }
                }
            }
        }
    }

    /** Draws every scene thumbnail once, in the background, with its own clock look. */
    private fun ensureThumbs() {
        if (thumbsStarted) return
        thumbsStarted = true
        val dm = resources.displayMetrics
        Thread {
            val w = 270
            val h = (w * dm.heightPixels.toFloat() / dm.widthPixels).toInt()
            for (id in 0 until SceneFactory.NAMES.size) {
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
                runOnUiThread {
                    thumbCache[id] = out
                    pendingThumbs.remove(id)?.setImageBitmap(out)
                }
            }
        }.start()
    }

    /** "My photos": add button, status line and the saved photos grid. */
    private fun buildMine() {
        mineBox.removeAllViews()
        mineBox.addView(bluePill("Add a photo") {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }, lp(-1, -2, 0, 0, 8))
        photoStatus = label("The subject is cut out on your phone. Nothing is uploaded.", 13f, gray)
        mineBox.addView(photoStatus, lp(-1, -2, 0, 0, 14))

        val ids = UserLibrary.ids(this)
        if (ids.isEmpty()) {
            mineBox.addView(label("No photos yet. Add one and it will show up here.", 14f, gray).apply {
                gravity = Gravity.CENTER
                background = rounded(card, 12)
                setPadding(dp(16), dp(28), dp(16), dp(28))
            }, lp(-1, -2))
            return
        }
        val (tileW, tileH) = tileSize()
        var row: LinearLayout? = null
        ids.forEachIndexed { i, id ->
            if (i % 3 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                mineBox.addView(row, lp(-1, -2, 0, 0, 12))
            }
            val iv = ImageView(this)
            clipRound(iv)
            iv.setOnClickListener {
                startActivity(Intent(this, WallpaperPreviewActivity::class.java).putExtra("user", id))
            }
            iv.setOnLongClickListener {
                AlertDialog.Builder(this)
                    .setTitle("Delete this photo?")
                    .setMessage("It is removed from My photos on this phone.")
                    .setPositiveButton("Delete") { _, _ ->
                        UserLibrary.delete(this, id)
                        buildMine()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
                true
            }
            row?.addView(iv, lp(tileW, tileH, 0, if (i % 3 == 2) 0 else 10))
            Thread {
                val t = UserLibrary.thumb(this, id)
                if (t != null) runOnUiThread { iv.setImageBitmap(t) }
            }.start()
        }
        mineBox.addView(label("Tap to open. Press and hold to delete.", 12f, gray), lp(-1, -2, 0, 0, 0))
    }

    /** decode -> cut out subject -> save to My photos -> open the preview */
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
                        val id = UserLibrary.add(this, bg, fg)
                        runOnUiThread {
                            buildMine()
                            photoStatus.text = if (fg != null) "Subject found. Depth effect is on."
                            else "No clear subject found, so this photo will be flat."
                            startActivity(Intent(this, WallpaperPreviewActivity::class.java).putExtra("user", id))
                        }
                    }.start()
                }
            }
        }.start()
    }

    // ---------------- request tab ----------------

    private fun buildRequestPage(list: LinearLayout) {
        largeTitle(list, "Request", "Tell me which wallpaper or widget you want next.")
        section(list, "Your idea")
        val g = group(list)
        val box = EditText(this).apply {
            hint = "Example: a cricket stadium wallpaper with rain"
            setHintTextColor(gray)
            setTextColor(white)
            textSize = 15f
            minLines = 4
            gravity = Gravity.TOP
            background = rounded(0xFF2C2C2E.toInt(), 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        g.addView(box, lp(-1, -2))
        g.addView(bluePill("Send request") {
            val text = box.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(this, "Write your idea first", Toast.LENGTH_SHORT).show()
            } else {
                val q = Uri.encode("Request: " + text.take(40))
                openLink("https://github.com/${UpdateChecker.REPO}/issues/new?title=$q&body=" + Uri.encode(text))
            }
        }, lp(-1, -2, 10))
        g.addView(label("This opens GitHub with your idea filled in. You need a free GitHub account to send it.", 12f, gray), lp(-1, -2, 10))
    }

    // ---------------- settings tab ----------------

    private fun buildSettingsPage(list: LinearLayout) {
        largeTitle(list, "Settings", "Everything stays on your phone. No account, no ads.")

        section(list, "Weather city")
        val g1 = group(list)
        g1.addView(label("Used by the weather widget. Weather comes from Open-Meteo, which is free.", 13f, gray), lp(-1, -2, 0, 0, 10))
        val input = EditText(this).apply {
            hint = "City name"
            setHintTextColor(gray)
            setTextColor(white)
            setSingleLine()
            background = rounded(0xFF2C2C2E.toInt(), 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        g1.addView(input, lp(-1, -2))
        g1.addView(bluePill("Search and save") { searchCity(input.text.toString().trim()) }, lp(-1, -2, 10))
        cityStatus = label(if (Prefs.hasCity(this)) "Saved: ${Prefs.city(this)}" else "No city yet", 13f, blue)
        g1.addView(cityStatus, lp(-1, -2, 8))

        section(list, "Lock screen clock")
        val g2 = group(list)
        g2.addView(label(
            "Your phone draws its own clock on the lock screen, so two clocks can show. " +
                "In the wallpaper editor pick Clock on: Home to keep only the phone clock, " +
                "or turn the phone's lock screen clock off and pick Lock or Both.", 13f, gray))

        section(list, "Battery")
        val g3 = group(list)
        g3.addView(label("If widgets update late or the wallpaper stops, set GlassDepth to unrestricted battery use.", 13f, gray), lp(-1, -2, 0, 0, 10))
        g3.addView(grayPill("Open battery settings") {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }, lp(-1, -2))

        section(list, "Updates")
        val gu = group(list)
        gu.addView(label("Installed: ${UpdateChecker.installedName(this)}", 14f, white))
        updateStatus = label("You get a popup here when a new version is out.", 13f, gray)
        gu.addView(updateStatus, lp(-1, -2, 4, 0, 10))
        gu.addView(grayPill("Check for updates") {
            updateStatus.text = "Checking…"
            UpdateChecker.check(this, true) { msg -> if (msg.isNotEmpty()) updateStatus.text = msg }
        }, lp(-1, -2))

        section(list, "About")
        val g4 = group(list)
        g4.addView(label("GlassDepth", 17f, white, true))
        g4.addView(label("Free forever, no ads, no tracking. Photos are cut out on your phone and never uploaded.", 13f, gray), lp(-1, -2, 4))

        section(list, "Developer")
        val dev = group(list)
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(this).apply {
            text = "HK"
            textSize = 18f
            setTextColor(white)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(blue)
            }
        }, LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(14) })
        val who = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        who.addView(label("Himanshu Kumar Sah", 17f, white, true))
        who.addView(label("EEE student · Hardware, AI and exploration", 13f, gray), lp(-1, -2, 2))
        top.addView(who, LinearLayout.LayoutParams(0, -2, 1f))
        dev.addView(top)
        dev.addView(label(
            "I build free apps for everyone. GlassDepth is made with Kotlin, ML Kit and Open-Meteo, " +
                "and it works fully on your phone with no server and no account.", 13f, gray), lp(-1, -2, 12))
        dev.addView(grayPill("GitHub · iamhk10") { openLink("https://github.com/iamhk10") }, lp(-1, -2, 12))
        dev.addView(label("Found a bug or want a new wallpaper or widget? Send it on GitHub. Every idea is welcome.", 12f, gray), lp(-1, -2, 10))
        list.addView(label("Made in India with love for Android", 12f, gray).apply {
            gravity = Gravity.CENTER
        }, lp(-1, -2, 18, 0, 8))
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show()
        }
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
