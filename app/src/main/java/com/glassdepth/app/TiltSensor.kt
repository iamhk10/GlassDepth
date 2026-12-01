package com.glassdepth.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.exp

/**
 * Turns the gyroscope into a smooth tilt value in -1..1 for x and y.
 * The angle slowly fades back to centre, so gyro drift never builds up.
 */
class TiltSensor(ctx: Context) : SensorEventListener {

    // If the depth motion feels inverted on your phone, flip these to -1f.
    private val signX = 1f
    private val signY = 1f

    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var lastNs = 0L
    private var angX = 0f
    private var angY = 0f

    @Volatile var x = 0f
        private set
    @Volatile var y = 0f
        private set

    val available: Boolean get() = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null

    fun start() {
        sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let {
            sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sm.unregisterListener(this)
        lastNs = 0L
        angX = 0f
        angY = 0f
        x = 0f
        y = 0f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        val now = event.timestamp
        if (lastNs != 0L) {
            val dt = (now - lastNs) / 1_000_000_000f
            if (dt in 0f..0.2f) {
                val decay = exp(-dt / 0.9f)
                angX = (angX + event.values[1] * dt) * decay
                angY = (angY + event.values[0] * dt) * decay
                x = (signX * angX / 0.35f).coerceIn(-1f, 1f)
                y = (signY * angY / 0.35f).coerceIn(-1f, 1f)
            }
        }
        lastNs = now
    }
}
