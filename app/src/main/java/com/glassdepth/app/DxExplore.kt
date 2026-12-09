package com.glassdepth.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView

/**
 * Wallpapers screen: title with search / My photos / grid size on top, a row of five tabs
 * (Favorites, All, New, Animated, Random) where the selected tab shows its name in yellow,
 * and a staggered grid of wallpaper cards. A yellow "Set As Wallpaper" button floats above the bar.
 */
class DxExplore(
    private val a: MainActivity,
    private val requestPick: () -> Unit
) {
    private class Item(
        val key: String, val title: String, val category: String, val kind: Int,
        val scene: Int = -1, val pack: Catalog.Pack? = null, val user: Int = -1, val effect: Boolean = false,
        val isNew: Boolean = false
    )

    private companion object {
        const val SCENE = 0
        const val PACK = 1
        const val USER = 2
        const val ADD = 3
        // internal filter numbers: 0 All, 1 Random, 2 New, 3 Favorites, 4 Animated, 5 My photos
        val FILTER_TITLES = listOf("All", "Random", "New", "Favorites", "Animated", "My photos")
        val TAB_FILTERS = listOf(3, 0, 2, 4, 1)
        val TAB_ICONS = listOf(
            R.drawable.ic_heart_outline, R.drawable.ic_wallpaper, R.drawable.ic_star,
            R.drawable.ic_fire, R.drawable.ic_shuffle
        )
        val RATIOS = floatArrayOf(1.55f, 1.85f, 2.0f, 1.7f, 2.15f, 1.9f)
    }

    private val ctx: Context = a
    private var filter = 0
    private var category: String? = null
    private var query = ""
    private var packs: List<Catalog.Pack> = emptyList()
    private var items: List<Item> = emptyList()
    private val shuffleSeed = java.util.Random()
    private var seed = 1L

    private val title = Dx.text(ctx, "Wallpapers", 22f, Dx.TEXT, true)
    private var span = 2
    private val tabLabels = mutableListOf<TextView>()
    private val tabIcons = mutableListOf<ImageView>()
    private val tabBars = mutableListOf<View>()
    private lateinit var setBtn: TextView
    private lateinit var upBtn: FrameLayout
    private val search = EditText(ctx)
    private val status = Dx.text(ctx, "", 13f, Dx.MUTED)
    private val list = RecyclerView(ctx)
    private val gridManager = androidx.recyclerview.widget.StaggeredGridLayoutManager(2, androidx.recyclerview.widget.StaggeredGridLayoutManager.VERTICAL)
    private val adapter = CardAdapter()
    private val animated = HashSet<String>()

    val view: View = build()

    // ---------------- layout ----------------

    private fun dp(v: Int) = Dx.dp(ctx, v)

    private fun build(): View {
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Dx.BG)
            setPadding(0, dp(6), 0, 0)
        }

        // top bar: title, search, My photos, grid size
        val bar = FrameLayout(ctx)
        title.setPadding(dp(20), 0, 0, 0)
        bar.addView(title, FrameLayout.LayoutParams(-2, -1, Gravity.CENTER_VERTICAL or Gravity.START))
        search.apply {
            hint = "Search wallpapers"
            setHintTextColor(Dx.MUTED)
            setTextColor(Dx.TEXT)
            textSize = 16f
            setSingleLine()
            background = null
            visibility = View.GONE
            setPadding(dp(20), 0, dp(56), 0)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(t: CharSequence?, s: Int, c: Int, af: Int) {}
                override fun onTextChanged(t: CharSequence?, s: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) {
                    query = e?.toString()?.trim() ?: ""
                    refreshList(false)
                }
            })
        }
        bar.addView(search, FrameLayout.LayoutParams(-1, -1))
        val icons = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun barIcon(res: Int, tint: Int, click: () -> Unit) = Dx.icon(ctx, res, tint, 24).apply {
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener { click() }
        }
        icons.addView(barIcon(R.drawable.ic_search, Dx.TEXT) { toggleSearch(search.visibility != View.VISIBLE) })
        icons.addView(barIcon(R.drawable.ic_photo, Dx.ACCENT) { setFilter(5, null) })
        val gridBtn = barIcon(R.drawable.ic_grid, Dx.TEXT) {}
        gridBtn.setOnClickListener {
            span = if (span == 2) 3 else 2
            gridManager.spanCount = span
            adapter.notifyDataSetChanged()
        }
        icons.addView(gridBtn)
        bar.addView(icons, FrameLayout.LayoutParams(-2, -1, Gravity.CENTER_VERTICAL or Gravity.END).apply { marginEnd = dp(8) })
        column.addView(bar, LinearLayout.LayoutParams(-1, dp(56)))

        // five tabs: the selected one shows its name instead of the icon
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        TAB_ICONS.forEachIndexed { i, res ->
            val cell = FrameLayout(ctx)
            val ic = Dx.icon(ctx, res, Dx.MUTED, 24)
            ic.layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
            val label = Dx.text(ctx, FILTER_TITLES[TAB_FILTERS[i]], 13f, Dx.ACCENT, true).apply {
                gravity = Gravity.CENTER
                visibility = View.GONE
            }
            val line = View(ctx).apply { setBackgroundColor(Dx.ACCENT); visibility = View.INVISIBLE }
            cell.addView(ic)
            cell.addView(label, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
            cell.addView(line, FrameLayout.LayoutParams(-1, dp(2), Gravity.BOTTOM))
            cell.setOnClickListener { setFilter(TAB_FILTERS[i], null) }
            row.addView(cell, LinearLayout.LayoutParams(0, dp(52), 1f))
            tabIcons.add(ic)
            tabLabels.add(label)
            tabBars.add(line)
        }
        column.addView(row, LinearLayout.LayoutParams(-1, -2))
        column.addView(View(ctx).apply { setBackgroundColor(Dx.SURFACE2) }, LinearLayout.LayoutParams(-1, 1))

        status.setPadding(dp(20), dp(8), dp(20), 0)
        status.visibility = View.GONE
        column.addView(status, LinearLayout.LayoutParams(-1, -2))

        list.layoutManager = gridManager
        list.adapter = adapter
        list.clipToPadding = false
        list.setPadding(dp(10), dp(12), dp(10), dp(90))
        list.itemAnimator = null
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                val first = IntArray(3)
                gridManager.findFirstVisibleItemPositions(first)
                val show = first[0] > 5
                if (show != (upBtn.visibility == View.VISIBLE)) {
                    upBtn.visibility = if (show) View.VISIBLE else View.GONE
                }
            }
        })
        column.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))

        // floating buttons
        val root = FrameLayout(ctx)
        root.addView(column, FrameLayout.LayoutParams(-1, -1))
        setBtn = TextView(ctx).apply {
            text = "Set As Wallpaper"
            textSize = 15f
            setTextColor(Dx.ON_ACCENT)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = Dx.rounded(ctx, Dx.ACCENT, 24)
            setPadding(dp(24), 0, dp(24), 0)
            elevation = dp(6).toFloat()
            setOnClickListener { setFromView() }
        }
        Dx.press(setBtn)
        upBtn = FrameLayout(ctx).apply {
            background = Dx.rounded(ctx, Dx.ACCENT, 18)
            elevation = dp(6).toFloat()
            visibility = View.GONE
            addView(Dx.icon(ctx, R.drawable.ic_up, Dx.ON_ACCENT, 26).apply {
                layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
            })
            setOnClickListener { list.smoothScrollToPosition(0) }
        }
        val btnRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        btnRow.addView(setBtn, LinearLayout.LayoutParams(-2, dp(48)))
        btnRow.addView(upBtn, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(12) })
        root.addView(btnRow, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = dp(16) })

        packs = Catalog.cached(ctx)
        paintFilters()
        refreshList(true)
        refreshCatalog()
        return root
    }

    /** Opens the editor for the wallpaper in the middle of the screen. */
    private fun setFromView() {
        var pos = -1
        for (xf in floatArrayOf(0.3f, 0.7f, 0.5f)) {
            val v = list.findChildViewUnder(list.width * xf, list.height * 0.5f)
            if (v != null) {
                pos = list.getChildAdapterPosition(v)
                break
            }
        }
        val candidate = items.getOrNull(pos)
        val it = if (candidate != null && candidate.kind != ADD) candidate else items.firstOrNull { it.kind != ADD }
        if (it == null) {
            android.widget.Toast.makeText(ctx, "Nothing to set yet.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        openItem(it)
    }

    private fun toggleSearch(on: Boolean) {
        search.visibility = if (on) View.VISIBLE else View.GONE
        title.visibility = if (on) View.GONE else View.VISIBLE
        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (on) {
            search.requestFocus()
            imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT)
        } else {
            search.setText("")
            imm.hideSoftInputFromWindow(search.windowToken, 0)
        }
    }

    private fun paintFilters() {
        val sel = TAB_FILTERS.indexOf(filter)
        for (i in TAB_FILTERS.indices) {
            val on = i == sel
            tabIcons[i].visibility = if (on) View.GONE else View.VISIBLE
            tabLabels[i].visibility = if (on) View.VISIBLE else View.GONE
            tabBars[i].visibility = if (on) View.VISIBLE else View.INVISIBLE
        }
        title.text = category ?: if (filter == 5) "My photos" else "Wallpapers"
    }

    /** Called by the Categories screen and by the filter icons. */
    fun setFilter(f: Int, cat: String?) {
        filter = f
        category = cat
        if (f == 1) seed = shuffleSeed.nextLong()
        paintFilters()
        refreshList(true)
    }

    fun onResume() {
        refreshCatalog()
        if (filter == 5) refreshList(false)
    }

    // ---------------- data ----------------

    private fun refreshCatalog() {
        Thread {
            val l = Catalog.refresh(ctx) ?: return@Thread
            a.runOnUiThread {
                packs = l
                refreshList(false)
                a.onCatalogChanged()
            }
        }.start()
    }

    private val FIRST = listOf("Amoled", "Bold Type", "Glow Lines", "Anime", "Superhero", "Movie", "Sports", "Landscape", "Nature", "Animals", "Vehicles", "Moto", "God", "Free design")

    /** Category order for the Collection screen: the main ones first, then the rest. */
    fun categories(): List<String> {
        val all = (SceneFactory.CATEGORIES + packs.map { it.category }).distinct()
        return FIRST.filter { it in all } + all.filter { it !in FIRST }
    }

    private fun all(): List<Item> {
        val out = mutableListOf<Item>()
        for (p in packs) out.add(Item("p:" + p.id, p.name, p.category, PACK, pack = p, effect = p.effect != 0, isNew = p.isNew))
        for (i in 0 until SceneFactory.NAMES.size) {
            out.add(
                Item(
                    i.toString(), SceneFactory.NAMES[i], SceneFactory.CATEGORIES[SceneFactory.category(i)],
                    SCENE, scene = i, effect = SceneFactory.look(i).effect != 0,
                    isNew = SceneFactory.isNew(i)
                )
            )
        }
        return out
    }

    private fun refreshList(animate: Boolean) {
        val favs = Prefs.favKeys(ctx)
        var out: List<Item> = when (filter) {
            1 -> all().shuffled(java.util.Random(seed))
            2 -> all().filter { it.isNew }
            3 -> all().filter { it.key in favs }
            4 -> all().filter { it.effect }
            5 -> {
                val mine = UserLibrary.ids(ctx).map { Item("u:$it", "My photo", "Mine", USER, user = it) }
                listOf(Item("add", "Add photo", "Mine", ADD)) + mine
            }
            else -> all()
        }
        category?.let { c -> if (filter != 5) out = out.filter { it.category == c } }
        if (query.isNotEmpty()) out = out.filter { it.kind == ADD || it.title.contains(query, ignoreCase = true) }
        items = out
        if (animate) animated.clear()
        adapter.notifyDataSetChanged()
        if (animate) list.scrollToPosition(0)
        val empty = out.isEmpty()
        status.visibility = if (empty) View.VISIBLE else View.GONE
        if (empty) status.text = if (filter == 3) "No favorites yet. Tap the heart on a wallpaper." else "Nothing here."
    }

    // ---------------- my photos ----------------

    fun importPhoto(uri: Uri) {
        setFilter(5, null)
        status.visibility = View.VISIBLE
        status.text = "Cutting out the subject…"
        Thread {
            val bg = try {
                WallpaperStore.decodeAndFit(ctx, uri)
            } catch (e: Exception) {
                null
            }
            a.runOnUiThread {
                if (bg == null) {
                    status.text = "Could not read this photo. Try another one."
                    return@runOnUiThread
                }
                SubjectCutout.extract(bg) { fg ->
                    Thread {
                        val id = UserLibrary.add(ctx, bg, fg)
                        a.runOnUiThread {
                            refreshList(false)
                            status.visibility = View.GONE
                            ctx.startActivity(Intent(ctx, WallpaperPreviewActivity::class.java).putExtra("user", id))
                        }
                    }.start()
                }
            }
        }.start()
    }

    // ---------------- cards ----------------

    private inner class Holder(val card: FrameLayout) : RecyclerView.ViewHolder(card) {
        val image = ImageView(ctx)
        val heart = FrameLayout(ctx)
        val heartIcon = ImageView(ctx)
        val badge = Dx.text(ctx, "NEW", 10f, Dx.ON_ACCENT, true)
        val play = FrameLayout(ctx)
        val plus = LinearLayout(ctx)
    }

    private fun cardHeight(key: String): Int {
        val colW = (ctx.resources.displayMetrics.widthPixels - dp(20) - span * dp(12)) / span
        val r = RATIOS[(key.hashCode() and 0x7FFFFFFF) % RATIOS.size]
        return (colW * r).toInt()
    }

    private inner class CardAdapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val card = FrameLayout(ctx)
            card.layoutParams = androidx.recyclerview.widget.StaggeredGridLayoutManager.LayoutParams(-1, dp(300)).apply {
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            card.background = Dx.rounded(ctx, Dx.SURFACE, 22)
            Dx.clipRound(ctx, card, 22)
            val h = Holder(card)
            h.image.scaleType = ImageView.ScaleType.CENTER_CROP
            card.addView(h.image, FrameLayout.LayoutParams(-1, -1))

            h.heartIcon.layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            h.heart.addView(h.heartIcon)
            card.addView(h.heart, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(8), dp(8), 0)
            })

            h.badge.background = Dx.rounded(ctx, Dx.ACCENT, 8)
            h.badge.setPadding(dp(7), dp(3), dp(7), dp(3))
            card.addView(h.badge, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply {
                setMargins(dp(10), 0, 0, dp(10))
            })

            // small play button on wallpapers that have an animated effect
            h.play.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
            h.play.addView(Dx.icon(ctx, R.drawable.ic_play, Color.WHITE, 16).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
            })
            card.addView(h.play, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(0, 0, dp(10), dp(10))
            })

            h.plus.orientation = LinearLayout.VERTICAL
            h.plus.gravity = Gravity.CENTER
            h.plus.addView(Dx.icon(ctx, R.drawable.ic_add, Dx.ACCENT, 40))
            h.plus.addView(Dx.text(ctx, "Add a photo", 14f, Dx.ACCENT).apply { setPadding(0, dp(8), 0, 0) })
            card.addView(h.plus, FrameLayout.LayoutParams(-1, -1))
            Dx.press(card)
            return h
        }

        override fun onBindViewHolder(h: Holder, position: Int) {
            val it = items[position]
            h.card.tag = it.key
            h.card.animate().cancel()
            h.card.alpha = 1f
            h.card.translationY = 0f
            (h.card.layoutParams as ViewGroup.MarginLayoutParams).height = cardHeight(it.key)
            h.card.contentDescription = it.title
            h.image.setImageDrawable(null)
            val isAdd = it.kind == ADD
            h.plus.visibility = if (isAdd) View.VISIBLE else View.GONE
            h.heart.visibility = if (isAdd) View.GONE else View.VISIBLE
            h.play.visibility = if (it.effect && !isAdd) View.VISIBLE else View.GONE
            h.badge.visibility = if (it.isNew && !isAdd && it.kind != USER) View.VISIBLE else View.GONE

            paintHeart(h, it.key in Prefs.favKeys(ctx))
            h.heart.setOnClickListener { _ ->
                val on = Prefs.toggleFavKey(ctx, it.key)
                paintHeart(h, on)
                Dx.pop(h.heart)
                if (filter == 3 && !on) refreshList(false)
            }

            val bind: (Bitmap) -> Unit = { b -> if (h.card.tag == it.key) h.image.setImageBitmap(b) }
            when (it.kind) {
                SCENE -> Thumbs.scene(it.scene, bind)
                PACK -> Thumbs.pack(ctx, it.pack!!, bind)
                USER -> Thumbs.user(ctx, it.user, bind)
            }

            h.card.setOnClickListener { _ ->
                if (it.kind == ADD) requestPick() else openItem(it)
            }
            h.card.setOnLongClickListener { _ ->
                if (it.kind == USER) confirmDelete(it.user)
                it.kind == USER
            }

            if (animated.add(it.key) && position < 12) Dx.enter(h.card, position)
        }
    }

    private fun openItem(it: Item) {
        when (it.kind) {
            SCENE -> open(Intent(ctx, WallpaperPreviewActivity::class.java).putExtra("scene", it.scene))
            PACK -> open(Intent(ctx, WallpaperPreviewActivity::class.java).putExtra("pack", it.pack!!.id))
            USER -> open(Intent(ctx, WallpaperPreviewActivity::class.java).putExtra("user", it.user))
        }
    }

    private fun paintHeart(h: Holder, on: Boolean) {
        h.heart.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (on) Dx.ACCENT else 0x66000000)
        }
        h.heartIcon.setImageResource(if (on) R.drawable.ic_heart else R.drawable.ic_heart_outline)
        h.heartIcon.setColorFilter(if (on) Dx.ON_ACCENT else Color.WHITE)
    }

    private fun open(i: Intent) {
        ctx.startActivity(i)
        a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun confirmDelete(id: Int) {
        AlertDialog.Builder(ctx)
            .setTitle("Delete this photo?")
            .setMessage("It is removed from My photos on this phone.")
            .setPositiveButton("Delete") { _, _ ->
                UserLibrary.delete(ctx, id)
                Thumbs.forgetUser(id)
                refreshList(false)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

}
