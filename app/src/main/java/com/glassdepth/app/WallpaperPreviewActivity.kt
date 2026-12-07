package com.glassdepth.app

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import kotlin.math.abs
import android.content.res.ColorStateList
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Opens the system screen that sets GlassDepth as the live wallpaper. */
fun Context.openLiveWallpaperPicker() {
    val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
        WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
        ComponentName(this, DepthWallpaperService::class.java)
    )
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        try {
            startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        } catch (e2: ActivityNotFoundException) {
            Toast.makeText(this, "Open Wallpapers in your phone settings and pick GlassDepth.", Toast.LENGTH_LONG).show()
        }
    }
}

/** Full-screen live preview: same drawing code as the real wallpaper, driven by gyro or finger. */
class DepthPreviewView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : View(ctx, attrs) {

    private val renderer = DepthRenderer(ctx)
    private val tilt = TiltSensor(ctx)
    private var curX = 0f
    private var curY = 0f
    private var touchX = 0f
    private var touchY = 0f
    private var touching = false

    var cfg: WallCfg = WallCfg()
        set(value) {
            field = value
            invalidate()
        }

    fun setLayers(bg: Bitmap?, fg: Bitmap?) {
        renderer.setLayers(bg, fg)
        invalidate()
    }

    /** When true the gyro starts and stops by itself as the view appears and disappears (used by Studio). */
    var autoTilt = false

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (autoTilt) {
            if (isVisible) {
                tilt.start()
                invalidate()
            } else {
                tilt.stop()
            }
        }
    }

    fun resume() {
        tilt.start()
        invalidate()
    }

    fun pause() {
        tilt.stop()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        renderer.resize(w, h)
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val tx = if (touching) touchX else tilt.x
        val ty = if (touching) touchY else tilt.y
        curX += (tx - curX) * 0.2f
        curY += (ty - curY) * 0.2f
        renderer.draw(canvas, cfg, curX, curY)
        if (abs(tx - curX) > 0.003f || abs(ty - curY) > 0.003f || tilt.available || cfg.effect != 0) {
            postInvalidateOnAnimation()
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                touching = true
                touchX = ((e.x / width) - 0.5f) * 2f
                touchY = ((e.y / height) - 0.5f) * 2f
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> touching = false
        }
        invalidate()
        return true
    }
}

/**
 * Wallpaper editor, laid out like DepthX: top bar (back, name, heart, full screen, Apply)
 * and a bottom sheet with tabs Clock | Colors | Position | Effects | Transform.
 */
class WallpaperPreviewActivity : AppCompatActivity() {

    private lateinit var depthView: DepthPreviewView
    private lateinit var panel: LinearLayout
    private lateinit var heart: ImageView
    private lateinit var expand: ImageView
    private var cfg = WallCfg()
    private var sceneId = -1
    private var userId = -1
    private var packId: String? = null
    private var favKey: String? = null
    private var bg: Bitmap? = null
    private var fg: Bitmap? = null
    private var fullScreen = false

    private val tabNames = listOf("Clock", "Colors", "Position", "Effects", "Transform")
    private val tabCells = mutableListOf<LinearLayout>()
    private val sections = mutableListOf<View>()
    private val styleChips = mutableListOf<TextView>()
    private val fxChips = mutableListOf<TextView>()
    private val whereChips = mutableListOf<TextView>()
    private val colorDots = mutableListOf<View>()
    private val syncers = mutableListOf<() -> Unit>()

    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFF111111.toInt(), 0xFFFFD640.toInt(), 0xFFFF7A45.toInt(),
        0xFFFF5C93.toInt(), 0xFFFF3B30.toInt(), 0xFF7CE7FF.toInt(), 0xFF4DA3FF.toInt(),
        0xFF6EE7A0.toInt(), 0xFFA78BFA.toInt(), 0xFFFFB3C7.toInt(), 0xFFA8C7FA.toInt()
    )

    private fun dp(v: Int) = Dx.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        setContentView(R.layout.activity_preview)
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)

        Gallery.init(this)
        sceneId = intent.getIntExtra("scene", -1)
        userId = intent.getIntExtra("user", -1)
        packId = intent.getStringExtra("pack")
        cfg = Prefs.wall(this)
        var title = "My photo"
        if (sceneId >= 0) {
            val look = SceneFactory.look(sceneId)
            cfg = cfg.copy(
                style = look.style, color = look.color, color2 = look.color2, y = look.y, on = true,
                effect = look.effect, size = 100, x = 50
            )
            title = SceneFactory.NAMES[sceneId]
            favKey = sceneId.toString()
        }
        val pack = packId?.let { Catalog.find(this, it) }
        if (pack != null) {
            cfg = cfg.copy(
                style = pack.style, color = pack.color, y = pack.y, on = true,
                effect = pack.effect, size = 100, x = 50
            )
            title = pack.name
            favKey = "p:" + pack.id
        }

        depthView = findViewById(R.id.depth_view)
        depthView.cfg = cfg
        buildUi(title)
        loadLayers()
    }

    override fun onResume() {
        super.onResume()
        depthView.resume()
    }

    override fun onPause() {
        depthView.pause()
        super.onPause()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun update(c: WallCfg) {
        cfg = c
        depthView.cfg = c
    }

    private fun loadLayers() {
        Thread {
            val b: Bitmap?
            val f: Bitmap?
            if (packId != null) {
                val pk = Catalog.find(this, packId!!)
                var ok = pk != null
                if (pk != null && !Catalog.isDownloaded(this, pk)) ok = Catalog.download(this, pk)
                b = if (ok && pk != null) Catalog.loadBg(this, pk) else null
                f = if (ok && pk != null) Catalog.loadFg(this, pk) else null
                if (b == null) runOnUiThread {
                    Toast.makeText(this, "Could not download this wallpaper. Check your internet.", Toast.LENGTH_LONG).show()
                }
            } else if (sceneId >= 0) {
                val dm = resources.displayMetrics
                // Built at the real screen size (at least 1080 wide) so the wallpaper stays sharp.
                val w = dm.widthPixels.coerceIn(1080, 1440)
                val h = (w * dm.heightPixels.toFloat() / dm.widthPixels).toInt()
                val pair = SceneFactory.build(sceneId, w, h)
                b = pair.first
                f = pair.second
            } else if (userId >= 0) {
                b = UserLibrary.loadBg(this, userId)
                f = UserLibrary.loadFg(this, userId)
            } else {
                b = WallpaperStore.loadBackground(this)
                f = WallpaperStore.loadForeground(this)
            }
            runOnUiThread {
                bg = b
                fg = f
                depthView.setLayers(b ?: GlassRenderer.fallbackGradient(540, 1200), f)
            }
        }.start()
    }

    // ---------------- UI ----------------

    private fun circleBtn(res: Int, onClick: () -> Unit): ImageView = ImageView(this).apply {
        setImageResource(res)
        setColorFilter(Color.WHITE)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x66000000) }
        setOnClickListener { onClick() }
        Dx.press(this)
    }

    private fun buildUi(title: String) {
        val ui = findViewById<FrameLayout>(R.id.ui)

        // top bar
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        bar.addView(circleBtn(R.drawable.ic_back) { finish() }, LinearLayout.LayoutParams(dp(44), dp(44)))
        bar.addView(Dx.text(this, title, 18f, Color.WHITE, true).apply {
            setShadowLayer(8f, 0f, 2f, Color.BLACK)
            setPadding(dp(12), 0, 0, 0)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, -2, 1f))
        if (favKey != null) {
            heart = circleBtn(R.drawable.ic_heart_outline) { toggleFav() }
            bar.addView(heart, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) })
            paintHeart()
        }
        expand = circleBtn(R.drawable.ic_expand) { toggleFullScreen() }
        bar.addView(expand, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) })
        bar.addView(TextView(this).apply {
            text = "Apply"
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Dx.ON_ACCENT)
            gravity = Gravity.CENTER
            background = Dx.rounded(this@WallpaperPreviewActivity, Dx.ACCENT, 22)
            setPadding(dp(22), 0, dp(22), 0)
            setOnClickListener { applyWallpaper() }
            Dx.press(this)
        }, LinearLayout.LayoutParams(-2, dp(44)))
        ui.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        // bottom sheet
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val r = dp(28).toFloat()
            background = GradientDrawable().apply {
                setColor(0xF01E1F22.toInt())
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            setPadding(dp(8), dp(6), dp(8), dp(12))
        }
        ui.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabNames.forEachIndexed { i, name ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(12), 0, 0)
                setOnClickListener { showTab(i) }
            }
            cell.addView(Dx.text(this, name, 14f, Dx.MUTED))
            cell.addView(View(this), LinearLayout.LayoutParams(dp(26), dp(3)).apply { topMargin = dp(8) })
            tabRow.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
            tabCells.add(cell)
        }
        panel.addView(tabRow, LinearLayout.LayoutParams(-1, -2))
        panel.addView(View(this).apply { setBackgroundColor(Dx.SURFACE2) }, LinearLayout.LayoutParams(-1, 1))

        val holder = FrameLayout(this)
        panel.addView(holder, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        listOf(clockSection(), colorSection(), positionSection(), effectSection(), transformSection()).forEach {
            it.setPadding(dp(10), dp(6), dp(10), dp(4))
            holder.addView(it, FrameLayout.LayoutParams(-1, -2))
            sections.add(it)
        }
        showTab(0)

        ViewCompat.setOnApplyWindowInsetsListener(ui) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            bar.setPadding(dp(12), b.top + dp(8), dp(12), dp(8))
            panel.setPadding(dp(8), dp(6), dp(8), b.bottom + dp(12))
            insets
        }
    }

    private fun showTab(which: Int) {
        sections.forEachIndexed { i, s -> s.visibility = if (i == which) View.VISIBLE else View.GONE }
        tabCells.forEachIndexed { i, c ->
            val on = i == which
            (c.getChildAt(0) as TextView).setTextColor(if (on) Dx.ACCENT else Dx.MUTED)
            c.getChildAt(1).background = if (on) Dx.rounded(this, Dx.ACCENT, 2) else null
        }
    }

    private fun toggleFullScreen() {
        fullScreen = !fullScreen
        panel.animate().alpha(if (fullScreen) 0f else 1f)
            .translationY(if (fullScreen) panel.height.toFloat() else 0f).setDuration(240)
            .withEndAction { panel.visibility = if (fullScreen) View.GONE else View.VISIBLE }.start()
        if (!fullScreen) panel.visibility = View.VISIBLE
    }

    private fun paintHeart() {
        val on = favKey?.let { it in Prefs.favKeys(this) } == true
        heart.setImageResource(if (on) R.drawable.ic_heart else R.drawable.ic_heart_outline)
        heart.setColorFilter(if (on) Dx.HEART else Color.WHITE)
    }

    private fun toggleFav() {
        favKey?.let { Prefs.toggleFavKey(this, it) }
        paintHeart()
        Dx.pop(heart)
    }

    // ---------------- sections ----------------

    private fun chip(text: String, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 14f
        setPadding(dp(16), dp(9), dp(16), dp(9))
        setOnClickListener { onClick() }
        Dx.press(this)
    }

    private fun paintChips(chips: List<TextView>, selected: Int) {
        chips.forEachIndexed { i, t ->
            val on = i == selected
            t.background = Dx.rounded(this, if (on) Dx.PILL else Dx.SURFACE2, 20)
            t.setTextColor(if (on) 0xFFFFFFFF.toInt() else Dx.MUTED)
        }
    }

    private fun chipScroller(names: List<String>, into: MutableList<TextView>, pick: (Int) -> Unit, sel: () -> Int): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        names.forEachIndexed { i, n ->
            val c = chip(n) { pick(i); paintChips(into, sel()) }
            row.addView(c, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            into.add(c)
        }
        paintChips(into, sel())
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
    }

    private fun switchRow(text: String, on: Boolean, change: (Boolean) -> Unit) = MaterialSwitch(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(Dx.TEXT)
        isChecked = on
        setOnCheckedChangeListener { _, v -> change(v) }
    }

    private fun clockSection(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(chipScroller(ClockPainter.NAMES, styleChips, { update(cfg.copy(style = it)) }, { cfg.style }))
        col.addView(switchRow("Show clock", cfg.on) { update(cfg.copy(on = it)) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        col.addView(switchRow("Show date", cfg.showDate) { update(cfg.copy(showDate = it)) })
        return col
    }

    private fun colorSection(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        palette.forEach { color ->
            val v = View(this).apply { setOnClickListener { update(cfg.copy(color = color, color2 = 0)); paintDots() } }
            row.addView(v, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(12) })
            colorDots.add(v)
        }
        paintDots()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        })
        col.addView(Dx.text(this, "Pick the colour of the clock text.", 12f, Dx.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
        return col
    }

    private fun paintDots() {
        colorDots.forEachIndexed { i, v ->
            val on = palette[i] == cfg.color
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette[i])
                setStroke(dp(if (on) 3 else 1), if (on) Dx.ACCENT else 0x55FFFFFF)
            }
        }
    }

    private fun positionSection(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(stepper("Horizontal", 0, 100, 5, 50, { cfg.x }) { update(cfg.copy(x = it)) })
        col.addView(stepper("Vertical", 0, 100, 5, 34, { cfg.y }) { update(cfg.copy(y = it)) })
        col.addView(stepper("Size", 50, 150, 5, 100, { cfg.size }) { update(cfg.copy(size = it)) })
        return col
    }

    private fun effectSection(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(chipScroller(Effects.NAMES, fxChips, { update(cfg.copy(effect = it)) }, { cfg.effect }))
        col.addView(switchRow("Depth effect (subject in front of the clock)", cfg.depth) { update(cfg.copy(depth = it)) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        col.addView(stepper("Tilt", 0, 100, 10, 60, { cfg.parallax }) { update(cfg.copy(parallax = it)) })
        col.addView(Dx.text(this, "Effects pause by themselves when battery saver is on.", 12f, Dx.MUTED))
        return col
    }

    private fun transformSection(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(Dx.text(this, "Show the clock on", 13f, Dx.MUTED))
        col.addView(chipScroller(listOf("Home", "Lock", "Both"), whereChips, { update(cfg.copy(where = it)) }, { cfg.where }),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        col.addView(Dx.text(this, "Phones draw their own clock on the lock screen. Pick Home to avoid two clocks.", 12f, Dx.MUTED),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        col.addView(EditText(this).apply {
            hint = "Your name or a quote (replaces the date)"
            setHintTextColor(Dx.MUTED)
            setTextColor(Dx.TEXT)
            textSize = 14f
            setSingleLine()
            setText(cfg.text)
            background = Dx.rounded(this@WallpaperPreviewActivity, Dx.SURFACE2, 16)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            filters = arrayOf(android.text.InputFilter.LengthFilter(40))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) {
                    update(cfg.copy(text = e?.toString() ?: ""))
                }
            })
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        return col
    }

    /** One row: label, minus, slider, plus, value and a reset icon. */
    private fun stepper(
        label: String, min: Int, max: Int, step: Int, default: Int,
        get: () -> Int, set: (Int) -> Unit
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(Dx.text(this, label, 13f, Dx.MUTED), LinearLayout.LayoutParams(dp(78), -2))
        val value = Dx.text(this, "", 13f, Dx.TEXT).apply { gravity = Gravity.END }
        val seek = SeekBar(this).apply {
            this.max = max - min
            progressTintList = ColorStateList.valueOf(Dx.ACCENT)
            thumbTintList = ColorStateList.valueOf(Dx.ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(Dx.SURFACE2)
        }
        fun sync() {
            seek.progress = (get() - min).coerceIn(0, max - min)
            value.text = get().toString()
        }
        fun change(v: Int) {
            set(v.coerceIn(min, max))
            sync()
        }
        seek.onProgress { p ->
            if (get() != p + min) set(p + min)
            value.text = (p + min).toString()
        }
        fun small(res: Int, tap: () -> Unit) = Dx.icon(this, res, Dx.ACCENT, 20).apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { tap() }
        }
        row.addView(small(R.drawable.ic_remove) { change(get() - step) })
        row.addView(seek, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(small(R.drawable.ic_add) { change(get() + step) })
        row.addView(value, LinearLayout.LayoutParams(dp(34), -2))
        row.addView(small(R.drawable.ic_reset) { change(default) })
        syncers.add { sync() }
        sync()
        return row
    }

    private fun applyWallpaper() {
        val b = bg
        Thread {
            if ((sceneId >= 0 || userId >= 0 || packId != null) && b != null) WallpaperStore.save(this, b, fg)
            Prefs.saveWall(this, cfg)
            runOnUiThread {
                WidgetUpdater.updateAll(this)
                openLiveWallpaperPicker()
            }
        }.start()
    }
}
