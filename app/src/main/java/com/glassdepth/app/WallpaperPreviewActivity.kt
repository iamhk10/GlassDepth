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

class WallpaperPreviewActivity : AppCompatActivity() {

    private lateinit var depthView: DepthPreviewView
    private var cfg = WallCfg()
    private var sceneId = -1
    private var userId = -1
    private var packId: String? = null
    private val whereChips = mutableListOf<TextView>()
    private val fxChips = mutableListOf<TextView>()
    private val tabViews = mutableListOf<TextView>()
    private var bg: Bitmap? = null
    private var fg: Bitmap? = null
    private val styleChips = mutableListOf<TextView>()
    private val colorDots = mutableListOf<View>()

    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFF111111.toInt(), 0xFFFFD640.toInt(), 0xFFFF7A45.toInt(),
        0xFFFF5C93.toInt(), 0xFF7CE7FF.toInt(), 0xFF6EE7A0.toInt(), 0xFFA78BFA.toInt()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        setContentView(R.layout.activity_preview)

        sceneId = intent.getIntExtra("scene", -1)
        userId = intent.getIntExtra("user", -1)
        packId = intent.getStringExtra("pack")
        cfg = Prefs.wall(this)
        if (sceneId >= 0) {
            // every built-in scene opens with its own clock look; the user can still change it
            val look = SceneFactory.look(sceneId)
            cfg = cfg.copy(
                style = look.style, color = look.color, y = look.y, on = true,
                effect = look.effect, size = 100, x = 50
            )
        }

        val pack = packId?.let { Catalog.find(this, it) }
        if (pack != null) {
            cfg = cfg.copy(
                style = pack.style, color = pack.color, y = pack.y, on = true,
                effect = pack.effect, size = 100, x = 50
            )
        }

        depthView = findViewById(R.id.depth_view)
        depthView.cfg = cfg
        findViewById<MaterialButton>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btn_apply).setOnClickListener { apply() }

        buildStyleChips()
        buildColorDots()
        buildWhereChips()
        buildEffectChips()
        buildTabs()
        findViewById<MaterialSwitch>(R.id.switch_date).apply {
            isChecked = cfg.showDate
            setOnCheckedChangeListener { _, on -> update(cfg.copy(showDate = on)) }
        }
        val seekSize = findViewById<SeekBar>(R.id.seek_size)
        val seekX = findViewById<SeekBar>(R.id.seek_x)
        seekSize.progress = (cfg.size - 50).coerceIn(0, 100)
        seekX.progress = cfg.x
        seekSize.onProgress { update(cfg.copy(size = 50 + it)) }
        seekX.onProgress { update(cfg.copy(x = it)) }
        findViewById<EditText>(R.id.edit_text).apply {
            setText(cfg.text)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) {
                    update(cfg.copy(text = e?.toString() ?: ""))
                }
            })
        }
        findViewById<MaterialSwitch>(R.id.switch_depth).apply {
            isChecked = cfg.depth
            setOnCheckedChangeListener { _, on -> update(cfg.copy(depth = on)) }
        }

        val seekY = findViewById<SeekBar>(R.id.seek_y)
        val seekTilt = findViewById<SeekBar>(R.id.seek_tilt)
        seekY.progress = cfg.y
        seekTilt.progress = cfg.parallax
        seekY.onProgress { update(cfg.copy(y = it)) }
        seekTilt.onProgress { update(cfg.copy(parallax = it)) }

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
                val w = 720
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

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildStyleChips() {
        val row = findViewById<LinearLayout>(R.id.styles)
        ClockPainter.NAMES.forEachIndexed { i, name ->
            val t = TextView(this).apply {
                text = name
                textSize = 13f
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { update(cfg.copy(style = i)); paintChips() }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.marginEnd = dp(8)
            row.addView(t, lp)
            styleChips.add(t)
        }
        paintChips()
    }

    private fun paintChips() {
        styleChips.forEachIndexed { i, t ->
            val on = i == cfg.style
            t.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (on) 0xFF0A84FF.toInt() else 0x33787880)
            }
            t.setTextColor(Color.WHITE)
        }
    }

    private fun buildColorDots() {
        val row = findViewById<LinearLayout>(R.id.colors)
        palette.forEach { color ->
            val v = View(this).apply {
                setOnClickListener { update(cfg.copy(color = color)); paintDots() }
            }
            val lp = LinearLayout.LayoutParams(dp(30), dp(30))
            lp.marginEnd = dp(10)
            row.addView(v, lp)
            colorDots.add(v)
        }
        paintDots()
    }

    private fun buildWhereChips() {
        val row = findViewById<LinearLayout>(R.id.where)
        listOf("Home", "Lock", "Both").forEachIndexed { i, name ->
            val t = TextView(this).apply {
                text = name
                textSize = 13f
                setPadding(dp(14), dp(6), dp(14), dp(6))
                setOnClickListener { update(cfg.copy(where = i)); paintWhere() }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.marginEnd = dp(8)
            row.addView(t, lp)
            whereChips.add(t)
        }
        paintWhere()
    }

    private fun paintWhere() {
        whereChips.forEachIndexed { i, t ->
            val on = i == cfg.where
            t.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (on) 0xFF0A84FF.toInt() else 0x33787880)
            }
            t.setTextColor(Color.WHITE)
        }
    }

    private fun buildEffectChips() {
        val row = findViewById<LinearLayout>(R.id.effects)
        Effects.NAMES.forEachIndexed { i, name ->
            val t = TextView(this).apply {
                text = name
                textSize = 13f
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { update(cfg.copy(effect = i)); paintFx() }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.marginEnd = dp(8)
            row.addView(t, lp)
            fxChips.add(t)
        }
        paintFx()
    }

    private fun paintFx() {
        fxChips.forEachIndexed { i, t ->
            val on = i == cfg.effect
            t.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (on) 0xFF0A84FF.toInt() else 0x33787880)
            }
            t.setTextColor(Color.WHITE)
        }
    }

    /** iOS style segmented control: Style | Layout | Effects. */
    private fun buildTabs() {
        val row = findViewById<LinearLayout>(R.id.tabs)
        row.background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(0x33787880)
        }
        row.setPadding(dp(2), dp(2), dp(2), dp(2))
        listOf("Style", "Layout", "Effects").forEachIndexed { i, name ->
            val t = TextView(this).apply {
                text = name
                textSize = 13f
                gravity = android.view.Gravity.CENTER
                setPadding(0, dp(7), 0, dp(7))
                setOnClickListener { showTab(i) }
            }
            row.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            tabViews.add(t)
        }
        showTab(0)
    }

    private fun showTab(which: Int) {
        findViewById<View>(R.id.sec_style).visibility = if (which == 0) View.VISIBLE else View.GONE
        findViewById<View>(R.id.sec_layout).visibility = if (which == 1) View.VISIBLE else View.GONE
        findViewById<View>(R.id.sec_fx).visibility = if (which == 2) View.VISIBLE else View.GONE
        tabViews.forEachIndexed { i, t ->
            val on = i == which
            t.background = if (on) GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(0xFF636366.toInt())
            } else null
            t.setTextColor(Color.WHITE)
            t.setTypeface(null, if (on) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    private fun paintDots() {
        colorDots.forEachIndexed { i, v ->
            val on = palette[i] == cfg.color
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette[i])
                setStroke(dp(if (on) 3 else 1), if (on) 0xFF0A84FF.toInt() else 0x55FFFFFF)
            }
        }
    }

    private fun apply() {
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
