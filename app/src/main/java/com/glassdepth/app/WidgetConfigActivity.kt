package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

/**
 * Opens when a widget is added (and from "reconfigure"). The user picks a design, tunes the glass and,
 * with X/Y, tells us where the widget sits on the home screen so the frosted crop lines up
 * with the wallpaper.
 */
class WidgetConfigActivity : AppCompatActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var kindIdx = 0
    private var styleIdx = 0
    private lateinit var preview: ImageView
    private lateinit var seekBlur: SeekBar
    private lateinit var seekTint: SeekBar
    private lateinit var seekCorner: SeekBar
    private lateinit var seekX: SeekBar
    private lateinit var seekY: SeekBar
    private lateinit var noteBox: EditText
    private val chips = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val providerName = AppWidgetManager.getInstance(this)
            .getAppWidgetInfo(widgetId)?.provider?.className ?: ""
        kindIdx = WidgetCatalog.indexOf(providerName)
        val kind = WidgetCatalog.kinds[kindIdx]
        styleIdx = (Prefs.takePending(this, providerName) ?: Prefs.widgetKind(this, widgetId))
            .coerceIn(0, kind.styles.size - 1)

        setContentView(R.layout.activity_widget_config)
        preview = findViewById(R.id.cfg_preview)
        seekBlur = findViewById(R.id.seek_blur)
        seekTint = findViewById(R.id.seek_tint)
        seekCorner = findViewById(R.id.seek_corner)
        seekX = findViewById(R.id.seek_x)
        seekY = findViewById(R.id.seek_y)
        noteBox = findViewById(R.id.cfg_note)

        val s = Prefs.widgetStyle(this, widgetId)
        seekBlur.progress = s.blur
        seekTint.progress = s.tint
        seekCorner.progress = s.corner
        seekX.progress = s.posX
        seekY.progress = s.posY

        val refresh = { _: Int -> renderPreview() }
        seekBlur.onProgress(refresh)
        seekTint.onProgress(refresh)
        seekCorner.onProgress(refresh)
        seekX.onProgress(refresh)
        seekY.onProgress(refresh)

        if (kindIdx == 4) {
            noteBox.visibility = View.VISIBLE
            noteBox.setText(Prefs.noteText(this, widgetId))
            noteBox.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    Prefs.setNoteText(this@WidgetConfigActivity, widgetId, s?.toString() ?: "")
                    renderPreview()
                }
            })
        }

        buildChips(kind)
        findViewById<MaterialButton>(R.id.btn_save).setOnClickListener { save() }
        renderPreview()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildChips(kind: WidgetKind) {
        val row = findViewById<LinearLayout>(R.id.cfg_styles)
        kind.styles.forEachIndexed { i, name ->
            val t = TextView(this).apply {
                text = name
                textSize = 13f
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { styleIdx = i; paintChips(); renderPreview() }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.marginEnd = dp(8)
            row.addView(t, lp)
            chips.add(t)
        }
        paintChips()
    }

    private fun paintChips() {
        chips.forEachIndexed { i, t ->
            val on = i == styleIdx
            t.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (on) 0xFF0A84FF.toInt() else 0x33787880)
            }
            t.setTextColor(Color.WHITE)
        }
    }

    private fun currentStyle() = GlassStyle(
        blur = seekBlur.progress, tint = seekTint.progress, corner = seekCorner.progress,
        posX = seekX.progress, posY = seekY.progress
    )

    private fun renderPreview() {
        val size = GlassRenderer.sizeFor(this, widgetId)
        val ios = IosWidgetArt.isIos(kindIdx, styleIdx)
        for (sb in listOf(seekBlur, seekTint, seekCorner, seekX, seekY)) {
            sb.isEnabled = !ios
            sb.alpha = if (ios) 0.3f else 1f
        }
        val card = if (ios) IosWidgetArt.card(this, size, kindIdx, 22)
        else GlassRenderer.glassCard(this, size, currentStyle())
        WidgetArt.draw(this, Canvas(card), kindIdx, styleIdx, card.width.toFloat(), card.height.toFloat(), widgetId)
        preview.setImageBitmap(card)
    }

    private fun save() {
        Prefs.saveWidgetStyle(this, widgetId, currentStyle())
        Prefs.setWidgetKind(this, widgetId, styleIdx)

        // Ask the provider to redraw this widget (onUpdate is not sent when a configure screen exists)
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)
        if (info != null) {
            val update = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
            sendBroadcast(update)
        }

        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
