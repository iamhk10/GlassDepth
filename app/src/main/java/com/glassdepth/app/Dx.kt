package com.glassdepth.app

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.TextView
import android.view.animation.DecelerateInterpolator

/** Colours and small view helpers shared by all screens (dark Material look). */
object Dx {
    val BG = 0xFF131314.toInt()
    val SURFACE = 0xFF1E1F22.toInt()
    val SURFACE2 = 0xFF2B2D31.toInt()
    val ACCENT = 0xFFA8C7FA.toInt()
    val ON_ACCENT = 0xFF062E6F.toInt()
    val PILL = 0xFF2F4A73.toInt()
    val TEXT = 0xFFE3E3E3.toInt()
    val MUTED = 0xFFC4C7CF.toInt()
    val HEART = 0xFFFF5C8A.toInt()

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun rounded(c: Context, color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(c, radiusDp).toFloat()
    }

    fun text(c: Context, t: String, sp: Float, color: Int = TEXT, bold: Boolean = false) = TextView(c).apply {
        text = t
        textSize = sp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    fun icon(c: Context, res: Int, tint: Int = TEXT, sizeDp: Int = 24) = ImageView(c).apply {
        setImageResource(res)
        setColorFilter(tint, PorterDuff.Mode.SRC_IN)
        layoutParams = android.widget.LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp))
    }

    fun clipRound(c: Context, v: View, radiusDp: Int) {
        v.clipToOutline = true
        v.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(c, radiusDp).toFloat())
            }
        }
    }

    /** Small press animation: the view shrinks a little while a finger is on it. */
    fun press(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }

    /** Fade and slide up, with a short delay by position, used when grids appear. */
    fun enter(v: View, index: Int) {
        v.alpha = 0f
        v.translationY = dp(v.context, 24).toFloat()
        v.animate().alpha(1f).translationY(0f)
            .setStartDelay((index.coerceAtMost(8) * 35).toLong())
            .setDuration(280).setInterpolator(DecelerateInterpolator()).start()
    }

    /** Heart pop used when a wallpaper is added to favourites. */
    fun pop(v: View) {
        v.animate().scaleX(1.35f).scaleY(1.35f).setDuration(110).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
        }.start()
    }

    val noColor = Color.TRANSPARENT
}
