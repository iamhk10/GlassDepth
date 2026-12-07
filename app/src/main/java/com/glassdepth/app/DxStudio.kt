package com.glassdepth.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AlertDialog

/**
 * Studio: a phone preview of the wallpaper that is applied right now, with the clock settings under it
 * in five tabs (Basics, Typography, Effects, Transform, Date). Every change is saved at once, so the live
 * wallpaper follows it.
 */
class DxStudio(private val a: MainActivity, private val goToWallpapers: () -> Unit) {

    private val ctx: Context = a
    private var cfg = Prefs.wall(ctx)
    private var stamp = -1L
    private val preview = DepthPreviewView(ctx)
    private val frame = FrameLayout(ctx)
    private val holder = FrameLayout(ctx)
    private val content = FrameLayout(ctx)
    private val tabLabels = mutableListOf<TextView>()
    private val tabLines = mutableListOf<View>()
    private val tabs = listOf("Basics", "Typography", "Effects", "Transform", "Date")
    private var tab = 0
    private val styleChips = mutableListOf<TextView>()
    private val fxChips = mutableListOf<TextView>()
    private val whereChips = mutableListOf<TextView>()
    private val colorDots = mutableListOf<View>()
    private var hint: View? = null

    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFF111111.toInt(), 0xFFFFD640.toInt(), 0xFFFF7A45.toInt(),
        0xFFFF5C93.toInt(), 0xFFFF3B30.toInt(), 0xFF7CE7FF.toInt(), 0xFF4DA3FF.toInt(),
        0xFF6EE7A0.toInt(), 0xFFA78BFA.toInt(), 0xFFFFB3C7.toInt(), 0xFFFF9E1B.toInt()
    )

    val view: View = build()

    private fun dp(v: Int) = Dx.dp(ctx, v)

    // ---------------- layout ----------------

    private fun build(): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Dx.BG)
            setPadding(0, dp(6), 0, 0)
        }

        // top bar: title and two round buttons
        val bar = FrameLayout(ctx)
        bar.addView(Dx.text(ctx, "Studio", 24f, Dx.TEXT, true).apply { setPadding(dp(20), 0, 0, 0) },
            FrameLayout.LayoutParams(-2, -1, Gravity.CENTER_VERTICAL or Gravity.START))
        val btns = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        btns.addView(roundBtn(R.drawable.ic_wallpaper) { goToWallpapers() })
        btns.addView(roundBtn(R.drawable.ic_reset) { confirmReset() }, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(10) })
        bar.addView(btns, FrameLayout.LayoutParams(-2, -1, Gravity.CENTER_VERTICAL or Gravity.END).apply { marginEnd = dp(16) })
        root.addView(bar, LinearLayout.LayoutParams(-1, dp(56)))

        // phone preview
        frame.background = GradientDrawable().apply {
            cornerRadius = dp(26).toFloat()
            setColor(Color.BLACK)
            setStroke(dp(2), 0xFF2A2A2E.toInt())
        }
        Dx.clipRound(ctx, frame, 26)
        preview.autoTilt = true
        frame.addView(preview, FrameLayout.LayoutParams(-1, -1))
        hint = hintPill().also {
            frame.addView(it, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(14) })
        }
        holder.addView(frame, FrameLayout.LayoutParams(dp(200), dp(400), Gravity.CENTER))
        holder.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val dm = ctx.resources.displayMetrics
            val hh = v.height - dp(12)
            val ww = (hh * dm.widthPixels.toFloat() / dm.heightPixels).toInt()
            val lp = frame.layoutParams
            if (lp.height != hh || lp.width != ww) {
                lp.height = hh
                lp.width = ww
                frame.layoutParams = lp
            }
        }
        root.addView(holder, LinearLayout.LayoutParams(-1, 0, 1f))

        // settings panel under the preview
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0E0E10.toInt())
        }
        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.forEachIndexed { i, name ->
            val cell = FrameLayout(ctx)
            val t = Dx.text(ctx, name, 13f, Dx.MUTED).apply { gravity = Gravity.CENTER }
            val line = View(ctx).apply { setBackgroundColor(Dx.ACCENT); visibility = View.INVISIBLE }
            cell.addView(t, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
            cell.addView(line, FrameLayout.LayoutParams(-1, dp(2), Gravity.BOTTOM))
            cell.setOnClickListener { selectTab(i) }
            tabRow.addView(cell, LinearLayout.LayoutParams(0, dp(46), 1f))
            tabLabels.add(t)
            tabLines.add(line)
        }
        panel.addView(tabRow, LinearLayout.LayoutParams(-1, -2))
        panel.addView(View(ctx).apply { setBackgroundColor(Dx.SURFACE2) }, LinearLayout.LayoutParams(-1, 1))
        panel.addView(content, LinearLayout.LayoutParams(-1, dp(196)))
        root.addView(panel, LinearLayout.LayoutParams(-1, -2))

        selectTab(0)
        return root
    }

    private fun roundBtn(res: Int, click: () -> Unit) = FrameLayout(ctx).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor((Dx.ACCENT and 0x00FFFFFF) or 0x22000000)
            setStroke(dp(2), Dx.ACCENT)
        }
        addView(Dx.icon(ctx, res, Dx.ACCENT, 20).apply { layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER) })
        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
        setOnClickListener { click() }
        Dx.press(this)
    }

    private fun hintPill(): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Dx.rounded(ctx, 0xE61C1C1F.toInt(), 22)
            setPadding(dp(12), dp(8), dp(14), dp(8))
        }
        row.addView(Dx.icon(ctx, R.drawable.ic_help, Dx.ACCENT, 16), LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) })
        row.addView(Dx.text(ctx, "Preview may differ slightly.", 11f, Dx.TEXT))
        row.addView(Dx.text(ctx, "Dismiss", 11f, Dx.ACCENT, true).apply {
            setPadding(dp(8), dp(4), 0, dp(4))
            setOnClickListener { row.visibility = View.GONE }
        })
        return row
    }

    // ---------------- tabs ----------------

    private fun selectTab(i: Int) {
        tab = i
        tabLabels.forEachIndexed { k, t -> t.setTextColor(if (k == i) Dx.ACCENT else Dx.MUTED) }
        tabLines.forEachIndexed { k, l -> l.visibility = if (k == i) View.VISIBLE else View.INVISIBLE }
        content.removeAllViews()
        styleChips.clear(); fxChips.clear(); whereChips.clear(); colorDots.clear()
        val body = when (i) {
            0 -> basics()
            1 -> typography()
            2 -> effects()
            3 -> transform()
            else -> date()
        }
        content.addView(ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }, FrameLayout.LayoutParams(-1, -1))
    }

    private fun column(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(6), dp(16), dp(12))
    }

    private fun update(c: WallCfg) {
        cfg = c
        Prefs.saveWall(ctx, c)
        preview.cfg = c
    }

    /** One row: name, value in yellow, reset icon, and a slider. */
    private fun slider(name: String, min: Int, max: Int, def: Int, get: () -> Int, set: (Int) -> Unit): View {
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(2)) }
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(Dx.text(ctx, name, 13f, Dx.TEXT, true), LinearLayout.LayoutParams(0, -2, 1f))
        val value = Dx.text(ctx, "", 13f, Dx.ACCENT, true)
        head.addView(value)
        val seek = SeekBar(ctx).apply {
            this.max = max - min
            progress = get() - min
            progressTintList = android.content.res.ColorStateList.valueOf(Dx.ACCENT)
            thumbTintList = android.content.res.ColorStateList.valueOf(Dx.ACCENT)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0xFF2E2E33.toInt())
        }
        value.text = get().toString() + "%"
        head.addView(Dx.icon(ctx, R.drawable.ic_reset, Dx.MUTED, 16).apply {
            setPadding(dp(8), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(16))
            setOnClickListener { seek.progress = def - min }
        })
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                value.text = (p + min).toString() + "%"
                set(p + min)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(head)
        box.addView(seek, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        return box
    }

    private fun basics(): View {
        val col = column()
        col.addView(slider("Font Size", 50, 150, 100, { cfg.size }) { update(cfg.copy(size = it)) })
        col.addView(slider("Horizontal Position", 0, 100, 50, { cfg.x }) { update(cfg.copy(x = it)) })
        col.addView(slider("Vertical Position", 0, 100, 34, { cfg.y }) { update(cfg.copy(y = it)) })
        return col
    }

    private fun chips(names: List<String>, store: MutableList<TextView>, selected: () -> Int, pick: (Int) -> Unit): View {
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        names.forEachIndexed { i, n ->
            val c = TextView(ctx).apply {
                text = n
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnClickListener { pick(i); paintChips(names, store, selected) }
            }
            row.addView(c, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            store.add(c)
        }
        paintChips(names, store, selected)
        return HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun paintChips(names: List<String>, store: MutableList<TextView>, selected: () -> Int) {
        store.forEachIndexed { i, c ->
            val on = i == selected()
            c.setTextColor(if (on) Dx.ON_ACCENT else Dx.TEXT)
            c.setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
            c.background = Dx.rounded(ctx, if (on) Dx.ACCENT else Dx.SURFACE2, 18)
        }
    }

    private fun typography(): View {
        val col = column()
        col.addView(Dx.text(ctx, "Clock style", 13f, Dx.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        col.addView(chips(ClockPainter.NAMES, styleChips, { cfg.style }) { update(cfg.copy(style = it)) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        col.addView(Dx.text(ctx, "Colour", 13f, Dx.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(16) })
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        palette.forEach { color ->
            val v = View(ctx).apply { setOnClickListener { update(cfg.copy(color = color, color2 = 0)); paintDots() } }
            row.addView(v, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(12) })
            colorDots.add(v)
        }
        paintDots()
        col.addView(HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(row) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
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

    private fun effects(): View {
        val col = column()
        col.addView(Dx.text(ctx, "Animation", 13f, Dx.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        col.addView(chips(Effects.NAMES, fxChips, { cfg.effect }) { update(cfg.copy(effect = it)) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        col.addView(slider("Tilt Strength", 0, 100, 60, { cfg.parallax }) { update(cfg.copy(parallax = it)) })
        return col
    }

    private fun toggle(label: String, sub: String, on: Boolean, change: (Boolean) -> Unit): View {
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(4)) }
        val tx = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        tx.addView(Dx.text(ctx, label, 14f, Dx.TEXT, true))
        tx.addView(Dx.text(ctx, sub, 11f, Dx.MUTED))
        row.addView(tx, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Switch(ctx).apply {
            isChecked = on
            setOnCheckedChangeListener { _, v -> change(v) }
        })
        return row
    }

    private fun transform(): View {
        val col = column()
        col.addView(toggle("Depth effect", "Subject stays in front of the clock", cfg.depth) { update(cfg.copy(depth = it)) })
        col.addView(toggle("Show clock", "Turn the wallpaper clock on or off", cfg.on) { update(cfg.copy(on = it)) })
        col.addView(Dx.text(ctx, "Clock on", 13f, Dx.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
        col.addView(chips(listOf("Home", "Lock", "Both"), whereChips, { cfg.where }) { update(cfg.copy(where = it)) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        return col
    }

    private fun date(): View {
        val col = column()
        col.addView(toggle("Show date", "Small line above the clock", cfg.showDate) { update(cfg.copy(showDate = it)) })
        col.addView(Dx.text(ctx, "Your own text", 13f, Dx.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
        col.addView(EditText(ctx).apply {
            hint = "Name or a quote (replaces the date)"
            setHintTextColor(Dx.MUTED)
            setTextColor(Dx.TEXT)
            textSize = 14f
            setSingleLine()
            setText(cfg.text)
            background = Dx.rounded(ctx, Dx.SURFACE2, 16)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(t: CharSequence?, s: Int, c: Int, af: Int) {}
                override fun onTextChanged(t: CharSequence?, s: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) {
                    update(cfg.copy(text = e?.toString() ?: ""))
                }
            })
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        return col
    }

    // ---------------- lifecycle ----------------

    /** Called every time the tab is opened: picks up a newly applied wallpaper and changed settings. */
    fun onShown() {
        cfg = Prefs.wall(ctx)
        val s = WallpaperStore.stamp(ctx)
        if (s != stamp) {
            stamp = s
            Thread {
                val bg = WallpaperStore.loadBackground(ctx, 2)
                val fg = WallpaperStore.loadForeground(ctx, 2)
                a.runOnUiThread { preview.setLayers(bg ?: GlassRenderer.fallbackGradient(540, 1200), fg) }
            }.start()
        }
        preview.cfg = cfg
        selectTab(tab)
    }

    private fun confirmReset() {
        AlertDialog.Builder(ctx)
            .setTitle("Reset clock settings?")
            .setMessage("Size, position, colour, style and effects go back to the defaults.")
            .setPositiveButton("Reset") { _, _ ->
                update(WallCfg())
                selectTab(tab)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
