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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Widgets, Request and Settings screens, in the same dark Material look as Explore. */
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

    // ---------------- request ----------------

    fun request(): View {
        val (sv, col) = page("Request", "Tell me which wallpaper or widget you want next.")
        val g = card(col)
        val box = field("Example: a cricket stadium wallpaper with rain", 5)
        g.addView(box, lp(-1, -2))
        g.addView(pill("Send request", true) {
            val text = box.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(a, "Write your idea first", Toast.LENGTH_SHORT).show()
            } else {
                val q = Uri.encode("Request: " + text.take(40))
                openLink("https://github.com/${UpdateChecker.REPO}/issues/new?title=$q&body=" + Uri.encode(text))
            }
        }, lp(-1, -2, 14))
        g.addView(
            Dx.text(a, "This opens GitHub with your idea filled in. You need a free GitHub account to send it.", 12f, Dx.MUTED),
            lp(-1, -2, 12)
        )
        return sv
    }

    // ---------------- settings ----------------

    private lateinit var cityStatus: TextView
    private lateinit var updateStatus: TextView

    fun settings(): View {
        val (sv, col) = page("Settings", "Everything stays on your phone. No account, no ads.")

        section(col, "Weather city")
        val g1 = card(col)
        g1.addView(Dx.text(a, "Used by the weather widget. Weather comes from Open-Meteo, which is free.", 13f, Dx.MUTED), lp(-1, -2, 0, 0, 10))
        val input = field("City name")
        g1.addView(input, lp(-1, -2))
        g1.addView(pill("Search and save", true) { searchCity(input.text.toString().trim()) }, lp(-1, -2, 12))
        cityStatus = Dx.text(a, if (Prefs.hasCity(a)) "Saved: ${Prefs.city(a)}" else "No city yet", 13f, Dx.ACCENT)
        g1.addView(cityStatus, lp(-1, -2, 10))

        section(col, "Lock screen clock")
        val g2 = card(col)
        g2.addView(
            Dx.text(
                a,
                "Your phone draws its own clock on the lock screen, so two clocks can show. " +
                    "In the wallpaper editor open Transform and pick Clock on: Home to keep only the phone clock, " +
                    "or turn the phone's lock screen clock off and pick Lock or Both.", 13f, Dx.MUTED
            )
        )

        section(col, "Battery")
        val g3 = card(col)
        g3.addView(Dx.text(a, "If widgets update late or the wallpaper stops, set GlassDepth to unrestricted battery use.", 13f, Dx.MUTED), lp(-1, -2, 0, 0, 12))
        g3.addView(pill("Open battery settings", false) {
            try {
                a.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                a.startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }, lp(-1, -2))

        section(col, "Updates")
        val gu = card(col)
        gu.addView(Dx.text(a, "Installed: ${UpdateChecker.installedName(a)}", 15f, Dx.TEXT))
        updateStatus = Dx.text(a, "You get a popup here when a new version is out.", 13f, Dx.MUTED)
        gu.addView(updateStatus, lp(-1, -2, 4, 0, 12))
        gu.addView(pill("Check for updates", false) {
            updateStatus.text = "Checking…"
            UpdateChecker.check(a, true) { msg -> if (msg.isNotEmpty()) updateStatus.text = msg }
        }, lp(-1, -2))

        section(col, "Share")
        val gs = card(col)
        gs.addView(Dx.text(a, "Like GlassDepth? Send it to a friend. It is free and has no ads.", 13f, Dx.MUTED), lp(-1, -2, 0, 0, 12))
        gs.addView(pill("Share app", true) {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "GlassDepth: free glass widgets and depth wallpapers, no ads.\nhttps://github.com/${UpdateChecker.REPO}/releases/latest")
            }
            a.startActivity(Intent.createChooser(i, "Share GlassDepth"))
        }, lp(-1, -2))

        section(col, "About")
        val g4 = card(col)
        g4.addView(Dx.text(a, "GlassDepth", 17f, Dx.TEXT, true))
        g4.addView(Dx.text(a, "Free forever, no ads, no tracking. Photos are cut out on your phone and never uploaded.", 13f, Dx.MUTED), lp(-1, -2, 4))

        section(col, "Developer")
        val dev = card(col)
        val top = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(a).apply {
            text = "HK"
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
        who.addView(Dx.text(a, "Himanshu Kumar Sah", 17f, Dx.TEXT, true))
        who.addView(Dx.text(a, "EEE student · Hardware, AI and exploration", 13f, Dx.MUTED), lp(-1, -2, 2))
        top.addView(who, LinearLayout.LayoutParams(0, -2, 1f))
        dev.addView(top)
        dev.addView(
            Dx.text(
                a,
                "I build free apps for everyone. GlassDepth is made with Kotlin, ML Kit and Open-Meteo, " +
                    "and it works fully on your phone with no server and no account.", 13f, Dx.MUTED
            ), lp(-1, -2, 14)
        )
        dev.addView(pill("GitHub · iamhk10", false) { openLink("https://github.com/iamhk10") }, lp(-1, -2, 14))
        dev.addView(Dx.text(a, "Found a bug or want a new wallpaper or widget? Send it on GitHub. Every idea is welcome.", 12f, Dx.MUTED), lp(-1, -2, 12))
        col.addView(Dx.text(a, "Made in India with love for Android", 12f, Dx.MUTED).apply { gravity = Gravity.CENTER }, lp(-1, -2, 20, 0, 8))
        return sv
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
