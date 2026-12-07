package com.glassdepth.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Start screen: a ring of yellow dots turns, then pulls together into a small cluster,
 * the app name sits at the bottom. It fades away by itself after about 1.8 seconds.
 */
class DxSplash(ctx: Context) : FrameLayout(ctx) {

    private val dots = object : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Dx.ACCENT }
        var t = 0f

        override fun onDraw(c: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val d = resources.displayMetrics.density
            val ring = 52f * d
            // 0..0.62 the ring spins, 0.62..1 the dots gather in the middle
            val gather = ((t - 0.62f) / 0.38f).coerceIn(0f, 1f)
            val ease = gather * gather * (3f - 2f * gather)
            val n = 7
            for (i in 0 until n) {
                val a = i * 2f * PI.toFloat() / n + t * 2f * PI.toFloat() * 1.3f
                val r = ring * (1f - 0.72f * ease)
                val rad = (9f - 2f * ease + (if (i % 2 == 0) 1f else -1f) * 1.2f * ease) * d
                c.drawCircle(cx + cos(a) * r, cy + sin(a) * r, rad, p)
            }
        }
    }

    private var anim: ValueAnimator? = null

    init {
        setBackgroundColor(Dx.BG)
        isClickable = true
        elevation = 100f
        addView(dots, LayoutParams(-1, -1))
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        col.addView(Dx.text(ctx, "GlassDepth", 24f, Dx.TEXT, true))
        col.addView(TextView(ctx).apply {
            text = "Σ T Σ Я П I T Y"
            textSize = 10f
            setTextColor(0xFF6C6C75.toInt())
            letterSpacing = 0.3f
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = Dx.dp(ctx, 6) })
        addView(col, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = Dx.dp(ctx, 72)
        })
    }

    fun start() {
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1500
            interpolator = LinearInterpolator()
            addUpdateListener {
                dots.t = it.animatedValue as Float
                dots.invalidate()
            }
            withEnd { fadeOut() }
            start()
        }
    }

    private fun ValueAnimator.withEnd(block: () -> Unit) {
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) = block()
        })
    }

    private fun fadeOut() {
        animate().alpha(0f).setDuration(300).withEndAction {
            (parent as? ViewGroup)?.removeView(this)
        }.start()
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }
}
