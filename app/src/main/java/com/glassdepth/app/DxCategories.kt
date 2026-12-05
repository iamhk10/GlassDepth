package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/**
 * "Collection" screen: big category cards you swipe sideways. The centre card is full size,
 * the cards at the sides are smaller. Tapping Explore opens the wallpaper grid for that category.
 */
class DxCategories(private val a: MainActivity, private val onOpen: (String) -> Unit) {

    private val ctx: Context = a
    private var names: List<String> = SceneFactory.CATEGORIES
    private val list = RecyclerView(ctx)
    private val adapter = Adapter()

    val view: View = build()

    private fun dp(v: Int) = Dx.dp(ctx, v)

    private fun build(): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Dx.BG)
            setPadding(0, dp(6), 0, 0)
        }
        root.addView(Dx.text(ctx, "Collection", 24f, Dx.TEXT, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        root.addView(Dx.text(ctx, "Swipe to explore", 14f, Dx.MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(12))
        }, LinearLayout.LayoutParams(-1, -2))

        val sidePad = (ctx.resources.displayMetrics.widthPixels * 0.14f).toInt()
        list.layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
        list.adapter = adapter
        list.clipToPadding = false
        list.setPadding(sidePad, dp(8), sidePad, dp(24))
        list.overScrollMode = View.OVER_SCROLL_NEVER
        PagerSnapHelper().attachToRecyclerView(list)
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) = scaleChildren()
        })
        list.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> scaleChildren() }
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    fun setNames(n: List<String>) {
        if (n == names) return
        names = n
        adapter.notifyDataSetChanged()
    }

    /** Cards far from the centre get smaller and dimmer. */
    private fun scaleChildren() {
        val mid = list.width / 2f
        for (i in 0 until list.childCount) {
            val c = list.getChildAt(i)
            val d = abs((c.left + c.right) / 2f - mid) / list.width.toFloat()
            val s = (1f - d * 0.45f).coerceIn(0.82f, 1f)
            c.scaleX = s
            c.scaleY = s
            c.alpha = (1f - d * 0.9f).coerceIn(0.55f, 1f)
        }
    }

    private class Holder(val card: FrameLayout) : RecyclerView.ViewHolder(card) {
        val image = ImageView(card.context)
        val name = TextView(card.context)
        val count = TextView(card.context)
        val go = TextView(card.context)
    }

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = names.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val dm = ctx.resources.displayMetrics
            val w = (dm.widthPixels * 0.72f).toInt()
            val h = parent.height.takeIf { it > 0 }?.let { (it - dp(40)).coerceAtMost((w * 1.7f).toInt()) } ?: (w * 1.5f).toInt()
            val card = FrameLayout(ctx)
            card.layoutParams = RecyclerView.LayoutParams(w, h).apply { setMargins(dp(6), 0, dp(6), 0) }
            card.background = Dx.rounded(ctx, Dx.SURFACE, 30)
            Dx.clipRound(ctx, card, 30)
            val hd = Holder(card)
            hd.image.scaleType = ImageView.ScaleType.CENTER_CROP
            card.addView(hd.image, FrameLayout.LayoutParams(-1, -1))
            card.addView(View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, 0xCC000000.toInt())
                )
            }, FrameLayout.LayoutParams(-1, dp(190), Gravity.BOTTOM))

            val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            hd.name.apply { textSize = 26f; setTextColor(Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD) }
            hd.count.apply { textSize = 13f; setTextColor(0xCCFFFFFF.toInt()) }
            hd.go.apply {
                text = "Explore"
                textSize = 15f
                setTextColor(Dx.ON_ACCENT)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                background = Dx.rounded(ctx, Dx.ACCENT, 22)
                setPadding(dp(26), dp(11), dp(26), dp(11))
            }
            col.addView(hd.name)
            col.addView(hd.count, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) })
            col.addView(hd.go, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(14) })
            card.addView(col, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM or Gravity.START).apply {
                setMargins(dp(22), 0, dp(22), dp(24))
            })
            Dx.press(card)
            return hd
        }

        override fun onBindViewHolder(h: Holder, position: Int) {
            val n = names[position]
            h.card.tag = n
            h.name.text = n
            h.count.text = a.countIn(n).toString() + " wallpapers"
            h.image.setImageDrawable(null)
            val first = a.firstSceneOf(n)
            val bind: (Bitmap) -> Unit = { b -> if (h.card.tag == n) h.image.setImageBitmap(b) }
            if (first >= 0) Thumbs.scene(first, bind)
            val open = View.OnClickListener { onOpen(n) }
            h.card.setOnClickListener(open)
            h.go.setOnClickListener(open)
            scaleChildren()
        }
    }
}
