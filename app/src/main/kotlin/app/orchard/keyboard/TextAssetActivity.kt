package app.orchard.keyboard

import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

/** Shows one bundled text file (credits, a license) under a back button and a title, in the current look. */
class TextAssetActivity : ThemedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme()
        val t = ui.theme
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Credits"
        val body = try {
            assets.open(intent.getStringExtra(EXTRA_ASSET) ?: "licenses/credits.txt").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "This text could not be loaded."
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.pageBackground()
        }
        val nav = FrameLayout(this)
        if (t.titleBar) nav.background = ui.barBackground()
        val navText = if (t.titleBar) t.barText else null
        nav.addView(
            ui.text("‹ Settings", 17f, navText ?: t.accent).apply {
                setPadding(ui.dpi(16f), 0, ui.dpi(16f), 0)
                gravity = Gravity.CENTER_VERTICAL
                setOnClickListener { finish() }
            },
            FrameLayout.LayoutParams(-2, -1, Gravity.START),
        )
        nav.addView(ui.text(title, 17f, navText ?: t.label, bold = true), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        root.addView(nav, LinearLayout.LayoutParams(-1, ui.dpi(52f)))

        val text = ui.text(body, 15f, t.label).apply {
            setLineSpacing(0f, 1.15f)
            setTextIsSelectable(true)
            setPadding(ui.dpi(20f), ui.dpi(16f), ui.dpi(20f), ui.dpi(32f))
        }
        root.addView(ScrollView(this).apply { addView(text) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    companion object {
        const val EXTRA_TITLE = "title"
        const val EXTRA_ASSET = "asset"
    }
}
