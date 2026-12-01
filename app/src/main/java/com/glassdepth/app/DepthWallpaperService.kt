package com.glassdepth.app

import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.abs

/**
 * Live wallpaper. The drawing itself lives in DepthRenderer (shared with the app preview).
 *
 * Battery notes: nothing runs while the wallpaper is hidden, drawing is capped at about 30 fps,
 * and a frame is only drawn when the tilt changed or the minute changed.
 */
class DepthWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DepthEngine()

    inner class DepthEngine : Engine() {

        private val handler = Handler(Looper.getMainLooper())
        private val renderer = DepthRenderer(this@DepthWallpaperService)
        private val tilt = TiltSensor(this@DepthWallpaperService)

        private var visible = false
        private var cfg = WallCfg()
        private var loadedStamp = -1L

        private var curX = 0f
        private var curY = 0f
        private var lastDrawX = 999f
        private var lastDrawY = 999f
        private var needsRedraw = true

        private val frame = object : Runnable {
            override fun run() {
                if (!visible) return
                step()
                handler.postDelayed(this, FRAME_MS)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            renderer.resize(width, height)
            needsRedraw = true
            if (visible) draw()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(frame)
            if (visible) {
                reloadIfNeeded()
                tilt.start()
                handler.post(frame)
            } else {
                tilt.stop()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(frame)
            tilt.stop()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(frame)
            tilt.stop()
            super.onDestroy()
        }

        private fun reloadIfNeeded() {
            val ctx = applicationContext
            cfg = Prefs.wall(ctx)
            val stamp = WallpaperStore.stamp(ctx)
            if (stamp != loadedStamp || !renderer.hasLayers()) {
                loadedStamp = stamp
                val b = WallpaperStore.loadBackground(ctx) ?: GlassRenderer.fallbackGradient(540, 1200)
                renderer.setLayers(b, WallpaperStore.loadForeground(ctx))
            }
            needsRedraw = true
        }

        private fun step() {
            curX += (tilt.x - curX) * 0.25f
            curY += (tilt.y - curY) * 0.25f
            val moved = abs(curX - lastDrawX) > 0.002f || abs(curY - lastDrawY) > 0.002f
            if (moved || needsRedraw || renderer.minuteChanged()) {
                draw()
                lastDrawX = curX
                lastDrawY = curY
                needsRedraw = false
            }
        }

        private fun draw() {
            val holder = surfaceHolder
            if (!holder.surface.isValid) return
            var locked: Canvas? = null
            try {
                locked = holder.lockHardwareCanvas()
            } catch (e: Exception) {
                // surface went away between the check and the lock; skip this frame
            }
            val canvas = locked ?: return
            try {
                renderer.draw(canvas, cfg, curX, curY)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    companion object {
        private const val FRAME_MS = 33L // about 30 fps
    }
}
