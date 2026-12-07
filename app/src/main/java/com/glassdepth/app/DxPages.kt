package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Widgets and Settings screens. */
class DxPages(private val a: MainActivity) {

    private fun dp(v: Int) = Dx.dp(a, v)

    private fun lp(w: Int, h: Int, top: Int = 0, end: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply {
            topMargin = dp(top)
            marginEnd = dp(end)
            bottomMargin = dp(bottom)
        }

    private fun page(title: String, sub: String): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(24))
        }
        col.addView(Dx.text(a, title, 24f, Dx.TEXT, true).apply { setPadding(dp(4), 0, 0, 0) }, lp(-1, -2))
        col.addView(Dx.text(a, sub, 14f, Dx.MUTED).apply { setPadding(dp(4), 0, 0, 0) }, lp(-1, -2, 4, 0, 10))
        val sv = ScrollView(a).apply {
            setBackgroundColor(Dx.BG)
            isVerticalScrollBarEnabled = false
            addView(col)
        }
        return Pair(sv, col)
    }

    private fun section(col: LinearLayout, t: String) {
        col.addView(Dx.text(a, t, 13f, Dx.ACCENT, true).apply { setPadding(dp(6), 0, 0, 0) }, lp(-1, -2, 20, 0, 8))
    }

    private fun card(col: LinearLayout): LinearLayout {
        val g = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = Dx.rounded(a, Dx.SURFACE, 24)
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        col.addView(g, lp(-1, -2))
        return g
    }

    private fun pill(t: String, filled: Boolean, onClick: () -> Unit) = TextView(a).apply {
        text = t
        textSize = 15f
        gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (filled) Dx.ON_ACCENT else Dx.ACCENT)
        background = Dx.rounded(a, if (filled) Dx.ACCENT else Dx.PILL, 26)
        setPadding(dp(20), dp(13), dp(20), dp(13))
        setOnClickListener { onClick() }
        Dx.press(this)
    }

    private fun field(hintText: String, lines: Int = 1) = EditText(a).apply {
        hint = hintText
        setHintTextColor(Dx.MUTED)
        setTextColor(Dx.TEXT)
        textSize = 15f
        if (lines == 1) setSingleLine() else {
            minLines = lines
            gravity = Gravity.TOP
        }
        background = Dx.rounded(a, Dx.SURFACE2, 16)
        setPadding(dp(14), dp(12), dp(14), dp(12))
    }

    // ---------------- widgets ----------------

    fun widgets(): View {
        val (sv, col) = page("Widgets", "Tap a design, then place it on your home screen.")
        val tileW = (a.resources.displayMetrics.widthPixels - dp(32) - dp(12)) / 2
        WidgetCatalog.kinds.forEachIndexed { ki, kind ->
            section(col, kind.title)
            var row: LinearLayout? = null
            kind.styles.forEachIndexed { si, name ->
                if (si % 2 == 0) {
                    row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
                    col.addView(row, lp(-1, -2, 0, 0, 12))
                }
                row?.addView(tile(ki, si, name, tileW), lp(tileW, -2, 0, if (si % 2 == 0) 12 else 0))
            }
        }
        return sv
    }

    private fun tile(ki: Int, si: Int, name: String, tileW: Int): View {
        val kind = WidgetCatalog.kinds[ki]
        val pw = tileW - dp(24)
        val ph = (pw / kind.aspects[si]).toInt().coerceAtLeast(dp(64))
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = Dx.rounded(a, Dx.SURFACE, 22)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener { pin(ki, si) }
        }
        Dx.press(box)
        box.addView(ImageView(a).apply {
            setImageBitmap(WidgetCatalog.preview(a, ki, si, pw, ph))
        }, LinearLayout.LayoutParams(pw, ph))
        box.addView(Dx.text(a, name, 13f, Dx.TEXT).apply { setPadding(dp(2), dp(8), 0, 0) })
        return box
    }

    private fun pin(ki: Int, si: Int) {
        val kind = WidgetCatalog.kinds[ki]
        val mgr = AppWidgetManager.getInstance(a)
        if (mgr.isRequestPinAppWidgetSupported) {
            Prefs.setPending(a, kind.provider.name, si)
            mgr.requestPinAppWidget(ComponentName(a, kind.provider), null, null)
        } else {
            Toast.makeText(a, "Your launcher cannot add widgets from here. Long-press the home screen and open Widgets.", Toast.LENGTH_LONG).show()
        }
    }

    // ---------------- settings ----------------

    private lateinit var cityStatus: TextView
    private lateinit var updateStatus: TextView

    /** A rounded card with an icon, a title and an arrow. Tap it to open or close the body below. */
    private fun expandable(col: LinearLayout, iconRes: Int, title: String): LinearLayout {
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = Dx.rounded(a, Dx.SURFACE, 22)
        }
        val head = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(16), dp(18))
        }
        head.addView(Dx.icon(a, iconRes, Dx.ACCENT, 22), LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(16) })
        head.addView(Dx.text(a, title, 15f, Dx.TEXT, true), LinearLayout.LayoutParams(0, -2, 1f))
        val arrow = Dx.icon(a, R.drawable.ic_chevron, Dx.MUTED, 24)
        head.addView(arrow, LinearLayout.LayoutParams(dp(24), dp(24)))
        val body = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), dp(18))
            visibility = View.GONE
        }
        head.setOnClickListener {
            val open = body.visibility != View.VISIBLE
            body.visibility = if (open) View.VISIBLE else View.GONE
            arrow.animate().rotation(if (open) 180f else 0f).setDuration(180).start()
        }
        Dx.press(head)
        card.addView(head)
        card.addView(body)
        col.addView(card, lp(-1, -2, 0, 0, 12))
        return body
    }

    fun settings(): View {
        val col = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(32))
        }
        val sv = ScrollView(a).apply {
            setBackgroundColor(Dx.BG)
            isVerticalScrollBarEnabled = false
            addView(col)
        }

        // title, "All free" chip and a star
        col.addView(Dx.text(a, "Settings", 26f, Dx.TEXT, true).apply { gravity = Gravity.CENTER }, lp(-1, -2))
        val chips = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        chips.addView(TextView(a).apply {
            text = "All free"
            textSize = 12f
            setTextColor(Dx.ACCENT)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(16), dp(6), dp(16), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor((Dx.ACCENT and 0x00FFFFFF) or 0x26000000)
                setStroke(dp(1), (Dx.ACCENT and 0x00FFFFFF) or 0x66000000)
            }
        })
        chips.addView(Dx.icon(a, R.drawable.ic_star, 0xFFFFC107.toInt(), 24), LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginStart = dp(10) })
        col.addView(chips, lp(-1, -2, 10, 0, 20))

        // everything is free
        val free = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor((Dx.ACCENT and 0x00FFFFFF) or 0x1F000000)
                setStroke(dp(2), (Dx.ACCENT and 0x00FFFFFF) or 0x99000000.toInt())
            }
        }
        free.addView(FrameLayout(a).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Dx.ACCENT) }
            addView(Dx.icon(a, R.drawable.ic_check, Dx.ON_ACCENT, 22).apply {
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            })
        }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(14) })
        val ft = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        ft.addView(Dx.text(a, "Everything is free", 15f, Dx.TEXT, true))
        ft.addView(Dx.text(a, "No ads, no account, no payment", 12f, Dx.MUTED))
        free.addView(ft, LinearLayout.LayoutParams(0, -2, 1f))
        free.addView(TextView(a).apply {
            text = "Free"
            textSize = 11f
            setTextColor(Dx.ON_ACCENT)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = Dx.rounded(a, Dx.ACCENT, 14)
        })
        col.addView(free, lp(-1, -2, 0, 0, 12))

        // App & Permission: weather city + battery
        val perm = expandable(col, R.drawable.ic_shield, "App & Permission")
        perm.addView(Dx.text(a, "Weather city", 14f, Dx.TEXT, true))
        perm.addView(Dx.text(a, "Used by the weather widget. Weather comes from Open-Meteo, which is free.", 12f, Dx.MUTED), lp(-1, -2, 2, 0, 10))
        val input = field("City name")
        perm.addView(input, lp(-1, -2))
        perm.addView(pill("Search and save", true) { searchCity(input.text.toString().trim()) }, lp(-1, -2, 12))
        cityStatus = Dx.text(a, if (Prefs.hasCity(a)) "Saved: ${Prefs.city(a)}" else "No city yet", 12f, Dx.ACCENT)
        perm.addView(cityStatus, lp(-1, -2, 8, 0, 16))
        perm.addView(Dx.text(a, "Battery", 14f, Dx.TEXT, true))
        perm.addView(Dx.text(a, "If widgets update late or the wallpaper stops, set GlassDepth to unrestricted battery use.", 12f, Dx.MUTED), lp(-1, -2, 2, 0, 10))
        perm.addView(pill("Open battery settings", false) {
            try {
                a.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                a.startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }, lp(-1, -2))

        // Clock Settings
        val clock = expandable(col, R.drawable.ic_clock, "Clock Settings")
        clock.addView(
            Dx.text(
                a,
                "Your phone draws its own clock on the lock screen, so two clocks can show. " +
                    "Open Studio, go to Transform and pick Clock on: Home to keep only the phone clock, " +
                    "or turn the phone's lock screen clock off and pick Lock or Both.", 12f, Dx.MUTED
            ), lp(-1, -2, 0, 0, 12)
        )
        clock.addView(pill("Open Studio", true) { a.openStudio() }, lp(-1, -2))

        // Animation Settings
        val anim = expandable(col, R.drawable.ic_sparkle, "Animation Settings")
        anim.addView(Dx.text(a, "Falling effect on the wallpaper. It pauses by itself when battery saver is on.", 12f, Dx.MUTED), lp(-1, -2, 0, 0, 10))
        val fxRow = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        val fxChips = mutableListOf<TextView>()
        fun paintFx() {
            val cur = Prefs.wall(a).effect
            fxChips.forEachIndexed { i, c ->
                val on = i == cur
                c.setTextColor(if (on) Dx.ON_ACCENT else Dx.TEXT)
                c.background = Dx.rounded(a, if (on) Dx.ACCENT else Dx.SURFACE2, 18)
            }
        }
        Effects.NAMES.forEachIndexed { i, n ->
            val c = TextView(a).apply {
                text = n
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnClickListener {
                    Prefs.saveWall(a, Prefs.wall(a).copy(effect = i))
                    paintFx()
                }
            }
            fxRow.addView(c, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            fxChips.add(c)
        }
        paintFx()
        anim.addView(android.widget.HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(fxRow) })

        // Updates
        val upd = expandable(col, R.drawable.ic_refresh, "Updates")
        upd.addView(Dx.text(a, "Installed: ${UpdateChecker.installedName(a)}", 14f, Dx.TEXT))
        updateStatus = Dx.text(a, "You get a popup here when a new version is out.", 12f, Dx.MUTED)
        upd.addView(updateStatus, lp(-1, -2, 4, 0, 12))
        upd.addView(pill("Check for updates", false) {
            updateStatus.text = "Checking…"
            UpdateChecker.check(a, true) { msg -> if (msg.isNotEmpty()) updateStatus.text = msg }
        }, lp(-1, -2))

        // Support & About: about, request, developer
        val sup = expandable(col, R.drawable.ic_help, "Support & About")
        sup.addView(Dx.text(a, "GlassDepth", 16f, Dx.TEXT, true))
        sup.addView(Dx.text(a, "Free forever, no ads, no tracking. Photos are cut out on your phone and never uploaded.", 12f, Dx.MUTED), lp(-1, -2, 4, 0, 16))
        sup.addView(Dx.text(a, "Request a wallpaper or widget", 14f, Dx.TEXT, true))
        val box = field("Example: a cricket stadium wallpaper with rain", 3)
        sup.addView(box, lp(-1, -2, 8))
        sup.addView(pill("Send request", true) {
            val text = box.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(a, "Write your idea first", Toast.LENGTH_SHORT).show()
            } else {
                val q = Uri.encode("Request: " + text.take(40))
                openLink("https://github.com/${UpdateChecker.REPO}/issues/new?title=$q&body=" + Uri.encode(text))
            }
        }, lp(-1, -2, 10))
        sup.addView(Dx.text(a, "This opens GitHub with your idea filled in. You need a free GitHub account to send it.", 11f, Dx.MUTED), lp(-1, -2, 8, 0, 16))
        val top = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(a).apply {
            text = "Σ"
            textSize = 18f
            setTextColor(Dx.ON_ACCENT)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Dx.ACCENT)
            }
        }, LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(14) })
        val who = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        who.addView(Dx.text(a, "ΣTΣЯПITY", 17f, Dx.TEXT, true))
        who.addView(Dx.text(a, "EEE student · Hardware, AI and exploration", 12f, Dx.MUTED), lp(-1, -2, 2))
        top.addView(who, LinearLayout.LayoutParams(0, -2, 1f))
        sup.addView(top)
        sup.addView(
            Dx.text(
                a,
                "I build free apps for everyone. GlassDepth is made with Kotlin, ML Kit and Open-Meteo, " +
                    "and it works fully on your phone with no server and no account.", 12f, Dx.MUTED
            ), lp(-1, -2, 12)
        )
        sup.addView(pill("GitHub · iamhk10", false) { openLink("https://github.com/iamhk10") }, lp(-1, -2, 12))

        // share card
        val share = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = Dx.rounded(a, Dx.SURFACE2, 22)
            setOnClickListener { shareApp() }
        }
        Dx.press(share)
        share.addView(FrameLayout(a).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF2F2F34.toInt()) }
            addView(Dx.icon(a, R.drawable.ic_share, Dx.TEXT, 20).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            })
        }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(14) })
        val st = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        st.addView(Dx.text(a, "Share it with Friend", 15f, Dx.TEXT, true))
        st.addView(Dx.text(a, "Spread the word and help others discover amazing wallpapers", 12f, Dx.MUTED), lp(-1, -2, 2))
        share.addView(st, LinearLayout.LayoutParams(0, -2, 1f))
        share.addView(Dx.icon(a, R.drawable.ic_chevron_right, Dx.MUTED, 24), LinearLayout.LayoutParams(dp(24), dp(24)))
        col.addView(share, lp(-1, -2, 4, 0, 0))

        // social connect row
        col.addView(Dx.text(a, "SOCIAL CONNECT", 11f, Dx.MUTED).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.15f
        }, lp(-1, -2, 28, 0, 14))
        val social = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun socialIcon(res: Int, click: () -> Unit) {
            social.addView(Dx.icon(a, res, Dx.TEXT, 26).apply {
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener { click() }
            }, LinearLayout.LayoutParams(dp(56), dp(56)))
        }
        socialIcon(R.drawable.ic_code) { openLink("https://github.com/iamhk10") }
        socialIcon(R.drawable.ic_request) { openLink("https://github.com/${UpdateChecker.REPO}/issues") }
        socialIcon(R.drawable.ic_share) { shareApp() }
        socialIcon(R.drawable.ic_refresh) { UpdateChecker.check(a, true) }
        col.addView(social, lp(-1, -2))

        // footer
        col.addView(Dx.text(a, "GlassDepth", 26f, Dx.TEXT, true).apply { gravity = Gravity.CENTER }, lp(-1, -2, 28))
        col.addView(TextView(a).apply {
            text = "Σ T Σ Я П I T Y"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(0xFF6C6C75.toInt())
            letterSpacing = 0.3f
        }, lp(-1, -2, 6, 0, 8))
        col.addView(Dx.text(a, "Made in India with love for Android", 11f, Dx.MUTED).apply { gravity = Gravity.CENTER }, lp(-1, -2, 14, 0, 0))
        return sv
    }

    private fun shareApp() {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "GlassDepth: free glass widgets and depth wallpapers, no ads.\nhttps://github.com/${UpdateChecker.REPO}/releases/latest")
        }
        a.startActivity(Intent.createChooser(i, "Share GlassDepth"))
    }

    private fun openLink(url: String) {
        try {
            a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(a, url, Toast.LENGTH_LONG).show()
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
                Prefs.saveCity(a, r.first, r.second, r.third)
                loaded = WeatherRepo.refresh(a)
            }
            a.runOnUiThread {
                cityStatus.text = when {
                    r == null -> "City not found, or you are offline."
                    loaded -> "Saved: ${r.first}"
                    else -> "Saved: ${r.first}. Weather will load when you are online."
                }
                if (r != null) WidgetUpdater.updateAll(a)
            }
        }.start()
    }
}
