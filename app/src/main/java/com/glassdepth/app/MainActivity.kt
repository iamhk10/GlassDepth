package com.glassdepth.app

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * App shell: five tabs in a floating bar (Collection, Wallpapers, Studio, Widgets, Settings),
 * Wallpapers is the start tab. Pages are built once and cross-fade when you switch tabs.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var box: FrameLayout
    private lateinit var nav: BottomNavigationView
    private lateinit var explore: DxExplore
    private lateinit var categories: DxCategories
    private lateinit var studio: DxStudio
    private lateinit var pages: DxPages
    private val built = HashMap<Int, View>()
    private var current: View? = null

    private val picker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) explore.importPhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Gallery.init(this)
        Thumbs.init(this)
        val root = findViewById<View>(R.id.root)
        root.setBackgroundColor(Dx.BG)
        // Android 15 draws apps edge to edge, so keep content below the status bar.
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            v.setPadding(0, bars.top, 0, 0)
            // the floating bar sits above the system gesture bar
            val sys = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val navView = v.findViewById<View>(R.id.nav)
            val lp = navView.layoutParams as android.widget.LinearLayout.LayoutParams
            lp.bottomMargin = Dx.dp(this, 10) + sys.bottom
            navView.layoutParams = lp
            insets
        }

        box = findViewById(R.id.pages)
        nav = findViewById(R.id.nav)
        explore = DxExplore(this) {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        categories = DxCategories(this) { cat ->
            explore.setFilter(0, cat)
            nav.selectedItemId = R.id.nav_wall
        }
        studio = DxStudio(this) { nav.selectedItemId = R.id.nav_wall }
        pages = DxPages(this)
        // soft yellow glow under the floating bar
        nav.outlineSpotShadowColor = Dx.ACCENT
        nav.outlineAmbientShadowColor = Dx.ACCENT

        nav.setOnItemSelectedListener { item ->
            show(item.itemId)
            true
        }
        nav.selectedItemId = R.id.nav_wall
        if (savedInstanceState == null) {
            val splash = DxSplash(this)
            addContentView(splash, android.view.ViewGroup.LayoutParams(-1, -1))
            splash.start()
        }
        UpdateChecker.check(this, false)
    }

    override fun onResume() {
        super.onResume()
        if (::explore.isInitialized) explore.onResume()
    }

    private fun pageFor(id: Int): View = built.getOrPut(id) {
        when (id) {
            R.id.nav_cats -> categories.view
            R.id.nav_wall -> explore.view
            R.id.nav_studio -> studio.view
            R.id.nav_widgets -> pages.widgets()
            else -> pages.settings()
        }.also { box.addView(it, FrameLayout.LayoutParams(-1, -1)); it.visibility = View.GONE }
    }

    private fun show(id: Int) {
        val next = pageFor(id)
        val old = current
        if (old === next) return
        current = next
        if (id == R.id.nav_studio) studio.onShown()
        next.alpha = 0f
        next.visibility = View.VISIBLE
        next.animate().alpha(1f).setDuration(220).start()
        old?.animate()?.alpha(0f)?.setDuration(160)?.withEndAction {
            if (current !== old) old.visibility = View.GONE
        }?.start()
    }

    // ---- used by the Categories and Explore screens ----

    fun categoryNames(): List<String> = explore.categories()

    fun countIn(cat: String): Int {
        var n = 0
        for (i in 0 until SceneFactory.NAMES.size) if (SceneFactory.CATEGORIES[SceneFactory.category(i)] == cat) n++
        return n + Catalog.cached(this).count { it.category == cat }
    }

    /** First built-in scene of a category, used as the card cover. -1 when only online packs exist. */
    fun firstSceneOf(cat: String): Int {
        for (i in 0 until SceneFactory.NAMES.size) if (SceneFactory.CATEGORIES[SceneFactory.category(i)] == cat) return i
        return -1
    }

    /** Built-in scene ids of a category, at most [max], used for the rows on the Collection screen. */
    fun scenesOf(cat: String, max: Int): List<Int> {
        val out = ArrayList<Int>()
        for (i in 0 until SceneFactory.NAMES.size) {
            if (SceneFactory.CATEGORIES[SceneFactory.category(i)] == cat) {
                out.add(i)
                if (out.size >= max) break
            }
        }
        return out
    }

    fun openScene(id: Int) {
        startActivity(android.content.Intent(this, WallpaperPreviewActivity::class.java).putExtra("scene", id))
    }

    fun openStudio() {
        nav.selectedItemId = R.id.nav_studio
    }

    fun onCatalogChanged() {
        if (::categories.isInitialized) categories.setNames(categoryNames())
    }
}
