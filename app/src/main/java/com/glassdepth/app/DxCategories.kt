package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * "Collection" screen: one row per category, each row scrolls sideways and has a "View All" link.
 * Tapping a card opens that wallpaper, "View All" opens the whole category in Explore.
 */
class DxCategories(private val a: MainActivity, private val onOpen: (String) -> Unit) {

    private val ctx: Context = a
    private var names: List<String> = a.categoryNames()
    private val list = RecyclerView(ctx)
    private val adapter = Rows()

    val view: View = build()

    private fun dp(v: Int) = Dx.dp(ctx, v)

    private fun build(): View {
        list.layoutManager = LinearLayoutManager(ctx)
        list.adapter = adapter
        list.setBackgroundColor(Dx.BG)
        list.clipToPadding = false
        list.setPadding(0, 0, 0, dp(24))
        list.overScrollMode = View.OVER_SCROLL_NEVER
        list.setItemViewCacheSize(4)
        return list
    }

    fun setNames(n: List<String>) {
        if (n == names) return
        names = n
        adapter.notifyDataSetChanged()
    }

    // ---------------- header ("Collection" + All free chip) ----------------

    private class Plain(v: View) : RecyclerView.ViewHolder(v)

    private fun headerView(): View {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(28), 0, dp(14))
        }
        col.addView(Dx.text(ctx, "Collection", 28f, Dx.TEXT, true))
        val chips = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        chips.addView(TextView(ctx).apply {
            text = "All free"
            textSize = 13f
            setTextColor(Dx.ACCENT)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(18), dp(7), dp(18), dp(7))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor((Dx.ACCENT and 0x00FFFFFF) or 0x26000000)
                setStroke(dp(1), (Dx.ACCENT and 0x00FFFFFF) or 0x66000000)
            }
        })
        chips.addView(Dx.icon(ctx, R.drawable.ic_star, 0xFFFFC107.toInt(), 26).apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(12)
        })
        col.addView(chips, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
        return col
    }

    // ---------------- one category row ----------------

    private class RowHolder(
        root: LinearLayout, val title: TextView, val all: TextView, val strip: RecyclerView
    ) : RecyclerView.ViewHolder(root)

    private fun newRow(): RowHolder {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(-1, -2)
        }
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(12))
        }
        val title = Dx.text(ctx, "", 22f, Dx.TEXT, true)
        val all = Dx.text(ctx, "View All  →", 12f, Dx.ACCENT, true).apply {
            setPadding(dp(8), dp(6), 0, dp(6))
        }
        head.addView(title, LinearLayout.LayoutParams(-2, -2))
        head.addView(Dx.icon(ctx, R.drawable.ic_verified, Dx.ACCENT, 20), LinearLayout.LayoutParams(dp(20), dp(20)).apply {
            marginStart = dp(8)
        })
        head.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        head.addView(all, LinearLayout.LayoutParams(-2, -2))
        root.addView(head, LinearLayout.LayoutParams(-1, -2))
        val strip = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
            clipToPadding = false
            setPadding(dp(14), 0, dp(14), 0)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        root.addView(strip, LinearLayout.LayoutParams(-1, -2))
        return RowHolder(root, title, all, strip)
    }

    private inner class Rows : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = names.size + 1
        override fun getItemViewType(position: Int) = if (position == 0) 0 else 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == 0) {
                val v = headerView()
                v.layoutParams = RecyclerView.LayoutParams(-1, -2)
                return Plain(v)
            }
            return newRow()
        }

        override fun onBindViewHolder(h: RecyclerView.ViewHolder, position: Int) {
            if (h !is RowHolder) return
            val cat = names[position - 1]
            h.title.text = cat
            val open = View.OnClickListener { onOpen(cat) }
            h.all.setOnClickListener(open)
            val ids = a.scenesOf(cat, 10)
            h.strip.adapter = Cards(ids, cat)
        }
    }

    // ---------------- cards inside a row ----------------

    private class CardHolder(val card: FrameLayout, val image: ImageView) : RecyclerView.ViewHolder(card)

    private inner class Cards(private val ids: List<Int>, private val cat: String) : RecyclerView.Adapter<CardHolder>() {
        // the last card is "View All"
        override fun getItemCount() = if (ids.isEmpty()) 0 else ids.size + 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardHolder {
            val w = (ctx.resources.displayMetrics.widthPixels * 0.43f).toInt()
            val card = FrameLayout(ctx)
            card.layoutParams = RecyclerView.LayoutParams(w, (w * 1.95f).toInt()).apply {
                setMargins(dp(6), 0, dp(6), 0)
            }
            card.background = Dx.rounded(ctx, Dx.SURFACE, 28)
            Dx.clipRound(ctx, card, 28)
            val img = ImageView(ctx)
            img.scaleType = ImageView.ScaleType.CENTER_CROP
            card.addView(img, FrameLayout.LayoutParams(-1, -1))
            Dx.press(card)
            return CardHolder(card, img)
        }

        override fun onBindViewHolder(h: CardHolder, position: Int) {
            h.card.removeAllViews()
            h.card.addView(h.image, FrameLayout.LayoutParams(-1, -1))
            if (position >= ids.size) {
                h.image.setImageDrawable(null)
                h.card.tag = null
                h.card.addView(TextView(ctx).apply {
                    text = "View All\n→"
                    textSize = 18f
                    setTextColor(Dx.ACCENT)
                    setTypeface(typeface, Typeface.BOLD)
                    gravity = Gravity.CENTER
                }, FrameLayout.LayoutParams(-1, -1))
                h.card.setOnClickListener { onOpen(cat) }
                return
            }
            val id = ids[position]
            h.card.tag = id
            h.image.setImageDrawable(null)
            val bind: (Bitmap) -> Unit = { b -> if (h.card.tag == id) h.image.setImageBitmap(b) }
            Thumbs.scene(id, bind)
            h.card.setOnClickListener { a.openScene(id) }
        }
    }
}
