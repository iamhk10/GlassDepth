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
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Explore screen, laid out like DepthX: title and search on top, a row of six filter icons
 * (All, Shuffle, New, Favourites, Animated, My photos) and a two column grid of wallpaper cards.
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
        val FILTER_TITLES = listOf("All", "Shuffle", "New", "Favorites", "Animated", "My photos")
        val FILTER_ICONS = listOf(
            R.drawable.ic_grid, R.drawable.ic_shuffle, R.drawable.ic_gift,
            R.drawable.ic_star, R.drawable.ic_fire, R.drawable.ic_photo
        )
    }

    private val ctx: Context = a
    private var filter = 0
    private var category: String? = null
    private var query = ""
    private var packs: List<Catalog.Pack> = emptyList()
    private var items: List<Item> = emptyList()
    private val shuffleSeed = java.util.Random()
    private var seed = 1L

    private val title = Dx.text(ctx, "All", 22f, Dx.TEXT, false)
    private val search = EditText(ctx)
    private val status = Dx.text(ctx, "", 13f, Dx.MUTED)
    private val filterCells = mutableListOf<LinearLayout>()
    private val list = RecyclerView(ctx)
    private val adapter = CardAdapter()
    private val animated = HashSet<String>()

    val view: View = build()

    // ---------------- layout ----------------

    private fun dp(v: Int) = Dx.dp(ctx, v)

    private fun build(): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Dx.BG)
            setPadding(0, dp(6), 0, 0)
        }

        // top bar: title + search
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
        val searchBtn = Dx.icon(ctx, R.drawable.ic_search, Dx.TEXT, 24)
        searchBtn.setPadding(dp(12), dp(12), dp(12), dp(12))
        searchBtn.layoutParams = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER_VERTICAL or Gravity.END)
            .apply { marginEnd = dp(8) }
        searchBtn.setOnClickListener { toggleSearch(search.visibility != View.VISIBLE) }
        bar.addView(searchBtn)
        root.addView(bar, LinearLayout.LayoutParams(-1, dp(56)))

        // six filter icons with an underline under the selected one
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        FILTER_ICONS.forEachIndexed { i, res ->
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(10), 0, 0)
                setOnClickListener { setFilter(i, null) }
            }
            cell.addView(Dx.icon(ctx, res, Dx.MUTED, 24))
            cell.addView(View(ctx), LinearLayout.LayoutParams(dp(28), dp(3)).apply { topMargin = dp(8) })
            row.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
            filterCells.add(cell)
        }
        root.addView(row, LinearLayout.LayoutParams(-1, -2))
        root.addView(View(ctx).apply { setBackgroundColor(Dx.SURFACE2) }, LinearLayout.LayoutParams(-1, 1))

        status.setPadding(dp(20), dp(8), dp(20), 0)
        status.visibility = View.GONE
        root.addView(status, LinearLayout.LayoutParams(-1, -2))

        list.layoutManager = GridLayoutManager(ctx, 2)
        list.adapter = adapter
        list.clipToPadding = false
        list.setPadding(dp(10), dp(12), dp(10), dp(16))
        list.itemAnimator = null
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))

        packs = Catalog.cached(ctx)
        paintFilters()
        refreshList(true)
        refreshCatalog()
        return root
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
        filterCells.forEachIndexed { i, cell ->
            val on = i == filter
            (cell.getChildAt(0) as ImageView).setColorFilter(if (on) Dx.ACCENT else Dx.MUTED)
            cell.getChildAt(1).background = if (on) Dx.rounded(ctx, Dx.ACCENT, 2) else null
        }
        title.text = category ?: FILTER_TITLES[filter]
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

    private val FIRST = listOf("Amoled", "Bold Type", "Anime", "Superhero", "Movie", "Sports", "Landscape", "Nature", "Animals", "Vehicles", "Moto", "God", "Free design")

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
        val name = Dx.text(ctx, "", 13f, Color.WHITE, true)
        val heart = FrameLayout(ctx)
        val heartIcon = ImageView(ctx)
        val badge = Dx.text(ctx, "NEW", 10f, Dx.ON_ACCENT, true)
        val plus = LinearLayout(ctx)
    }

    private inner class CardAdapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val colW = (ctx.resources.displayMetrics.widthPixels - dp(20) - dp(24)) / 2
            val card = FrameLayout(ctx)
            card.layoutParams = RecyclerView.LayoutParams(-1, (colW * 1.9f).toInt()).apply {
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            card.background = Dx.rounded(ctx, Dx.SURFACE, 22)
            Dx.clipRound(ctx, card, 22)
            val h = Holder(card)
            h.image.scaleType = ImageView.ScaleType.CENTER_CROP
            card.addView(h.image, FrameLayout.LayoutParams(-1, -1))

            val scrim = View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, 0xB0000000.toInt())
                )
            }
            card.addView(scrim, FrameLayout.LayoutParams(-1, dp(84), Gravity.BOTTOM))
            h.name.maxLines = 1
            h.name.ellipsize = android.text.TextUtils.TruncateAt.END
            card.addView(h.name, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM or Gravity.START).apply {
                setMargins(dp(14), 0, dp(54), dp(14))
            })

            h.heartIcon.layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            h.heart.addView(h.heartIcon)
            card.addView(h.heart, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(0, 0, dp(10), dp(10))
            })

            h.badge.background = Dx.rounded(ctx, Dx.ACCENT, 8)
            h.badge.setPadding(dp(7), dp(2), dp(7), dp(2))
            card.addView(h.badge, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
                setMargins(dp(10), dp(10), 0, 0)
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
            h.name.text = it.title + if (it.effect) " ✦" else ""
            h.image.setImageDrawable(null)
            val isAdd = it.kind == ADD
            h.plus.visibility = if (isAdd) View.VISIBLE else View.GONE
            h.name.visibility = if (isAdd) View.GONE else View.VISIBLE
            h.heart.visibility = if (isAdd) View.GONE else View.VISIBLE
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
                when (it.kind) {
                    ADD -> requestPick()
                    SCENE -> open(Intent(ctx, WallpaperPreviewActivity::class.java).putExtra("scene", it.scene))
                    PACK -> open(Intent(ctx, WallpaperPreviewActivity::class.java).putExtra("pack", it.pack!!.id))
                    USER -> open(Intent(ctx, WallpaperPreviewActivity::class.java).putExtra("user", it.user))
                }
            }
            h.card.setOnLongClickListener { _ ->
                if (it.kind == USER) confirmDelete(it.user)
                it.kind == USER
            }

            if (animated.add(it.key) && position < 12) Dx.enter(h.card, position)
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
