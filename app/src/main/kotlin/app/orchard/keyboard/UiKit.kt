package app.orchard.keyboard

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** How the on/off switches are drawn: the round green iOS 7+ one, the old oval ON/OFF one, or the wide glass capsule. */
enum class SwitchStyle { MODERN, CLASSIC, GLASS }

/**
 * Colours and shapes for the app's screens. They follow the keyboard's own Look, Theme and Accent settings, so the app
 * is dressed in the same era of iOS as the keyboard.
 */
class UiTheme(val dark: Boolean, val accent: Int, val look: Look = Look.DEFAULT) {
    // page
    var pageTop = 0; private set
    var pageBottom = 0; private set
    var pinstripe = false; private set
    var pinstripeLine = 0; private set
    // cards and rows
    var card = 0; private set
    var sheet = 0; private set               // opaque colour for pickers and alerts, which float over the page
    var cardRadiusDp = 10f; private set
    var sheetRadiusDp = 14f; private set
    var cardBorder = 0; private set
    var cardBorderDp = 0f; private set
    var groupMarginDp = 16f; private set
    var separator = 0; private set
    var separatorInsetDp = 16f; private set
    var rowBold = false; private set
    // text
    var label = 0; private set
    var secondary = 0; private set
    var headerColor = 0; private set
    var headerBold = false; private set
    var headerShadow = false; private set
    // title bar (the old iOS look, and iOS 7 to 12, had a bar with a centred title instead of a large title)
    var titleBar = false; private set
    var barTop = 0; private set
    var barBottom = 0; private set
    var barText = 0; private set
    // controls
    var pressed = 0; private set
    var searchFill = 0; private set
    var switchOff = 0; private set
    var switchStyle = SwitchStyle.MODERN; private set
    val green = 0xFF34C759.toInt()
    val red = 0xFFFF3B30.toInt()

    /** The page colour, for code that wants one flat colour. */
    val background get() = pageTop

    private fun c(v: Long) = v.toInt()

    init {
        when (look) {
            Look.MODERN -> {
                pageTop = if (dark) c(0xFF000000) else c(0xFFF2F2F7); pageBottom = pageTop
                card = if (dark) c(0xFF1C1C1E) else c(0xFFFFFFFF); sheet = card
                separator = if (dark) c(0xFF38383A) else c(0xFFC6C6C8)
                label = if (dark) c(0xFFFFFFFF) else c(0xFF000000)
                secondary = if (dark) c(0xFF8E8E93) else c(0xFF787880); headerColor = secondary
                pressed = if (dark) c(0xFF2C2C2E) else c(0xFFD1D1D6)
                searchFill = if (dark) c(0xFF1C1C1E) else c(0xFFE3E3E8)
                switchOff = if (dark) c(0xFF39393D) else c(0xFFE9E9EA)
            }
            Look.FLAT -> {
                pageTop = if (dark) c(0xFF000000) else c(0xFFEFEFF4); pageBottom = pageTop
                card = if (dark) c(0xFF1C1C1E) else c(0xFFFFFFFF); sheet = card
                cardRadiusDp = 0f; sheetRadiusDp = 12f; groupMarginDp = 0f
                cardBorder = if (dark) c(0xFF38383A) else c(0xFFC8C7CC); cardBorderDp = 0.5f
                separator = cardBorder
                label = if (dark) c(0xFFFFFFFF) else c(0xFF000000)
                secondary = if (dark) c(0xFF8E8E93) else c(0xFF76767B); headerColor = secondary
                titleBar = true
                barTop = if (dark) c(0xFF1C1C1E) else c(0xFFF7F7F7); barBottom = barTop; barText = label
                pressed = if (dark) c(0xFF2C2C2E) else c(0xFFD9D9DE)
                searchFill = if (dark) c(0xFF1C1C1E) else c(0xFFE0E0E5)
                switchOff = if (dark) c(0xFF39393D) else c(0xFFE9E9EA)
            }
            Look.ORIGINAL, Look.SKEUOMORPHIC -> {
                val original = look == Look.ORIGINAL
                pinstripe = true
                pageTop = if (dark) c(0xFF2A2E35) else c(0xFFC9CFD7); pageBottom = pageTop
                pinstripeLine = if (dark) c(0xFF24272D) else c(0xFFC0C7D0)
                card = if (dark) c(0xFF3E434C) else c(0xFFFFFFFF); sheet = card
                cardRadiusDp = 8f; sheetRadiusDp = 8f; groupMarginDp = 10f
                cardBorder = if (dark) c(0xFF15171B) else c(0xFFABABAB); cardBorderDp = 1f
                separator = if (dark) c(0xFF2B2F36) else c(0xFFD4D4D4); separatorInsetDp = 0f
                rowBold = true
                label = if (dark) c(0xFFFFFFFF) else c(0xFF000000)
                secondary = if (dark) c(0xFFC4CBD7) else c(0xFF3F4960)
                headerColor = if (dark) c(0xFFD2D8E2) else c(0xFF3F4960); headerBold = true; headerShadow = !dark
                titleBar = true
                barTop = when { dark && original -> c(0xFF4F5B70); dark -> c(0xFF59616F); original -> c(0xFF7F95B6); else -> c(0xFF8FA3C0) }
                barBottom = when { dark && original -> c(0xFF2A3345); dark -> c(0xFF323844); original -> c(0xFF4B6890); else -> c(0xFF57729A) }
                barText = c(0xFFFFFFFF)
                pressed = if (dark) c(0xFF4A505B) else c(0xFFD9E4F7)
                searchFill = if (dark) c(0xFF33373E) else c(0xFFDDE2E8)
                switchOff = if (dark) c(0xFF4B505A) else c(0xFFE0E0E0)
                switchStyle = SwitchStyle.CLASSIC
            }
            Look.GLASS -> {
                pageTop = if (dark) c(0xFF0D0F15) else c(0xFFE7EEF9); pageBottom = if (dark) c(0xFF1A1625) else c(0xFFF4E9F3)
                card = if (dark) c(0x1AFFFFFF) else c(0xB8FFFFFF); sheet = if (dark) c(0xFF25262D) else c(0xFFF7F8FC)
                cardRadiusDp = 26f; sheetRadiusDp = 28f; groupMarginDp = 16f
                cardBorder = if (dark) c(0x33FFFFFF) else c(0xF2FFFFFF); cardBorderDp = 1f
                separator = if (dark) c(0x2EFFFFFF) else c(0x1F000000)
                label = if (dark) c(0xFFFFFFFF) else c(0xFF1C1C1E)
                secondary = if (dark) c(0xFFA5A5AD) else c(0xFF6B6B72); headerColor = secondary
                pressed = if (dark) c(0x22FFFFFF) else c(0x1A000000)
                searchFill = if (dark) c(0x1FFFFFFF) else c(0x80FFFFFF)
                switchOff = if (dark) c(0x40FFFFFF) else c(0x2E7B7B80)
                switchStyle = SwitchStyle.GLASS
            }
        }
    }

    companion object {
        /** Dark when the keyboard's Theme is Dark, or System and the phone is in dark mode. */
        fun of(c: Context): UiTheme {
            val dark = when (Prefs.theme(c)) {
                1 -> false
                2 -> true
                else -> (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
            return UiTheme(dark, Accents.color(Prefs.accent(c)), Look.fromIndex(Prefs.look(c)))
        }
    }
}

/** The page behind the rows: a fine pinstripe for the early looks. */
class PinstripeDrawable(private val base: Int, private val line: Int, private val density: Float) : Drawable() {
    private val paint = Paint()

    override fun draw(c: Canvas) {
        c.drawColor(base)
        paint.color = line
        var x = bounds.left.toFloat()
        while (x < bounds.right) {
            c.drawRect(x, bounds.top.toFloat(), x + 1.5f * density, bounds.bottom.toFloat(), paint)
            x += 5f * density
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = android.graphics.PixelFormat.OPAQUE
}

/** An activity that paints itself with the keyboard's theme, including the status and navigation bars. */
abstract class ThemedActivity : Activity() {
    lateinit var ui: Ui

    fun applyTheme() {
        val t = UiTheme.of(this)
        ui = Ui(this, t)
        window.setBackgroundDrawable(ui.pageBackground())
        val statusColor = if (t.titleBar) t.barTop else t.pageTop
        window.statusBarColor = statusColor
        window.navigationBarColor = t.pageBottom
        // Dark icons on a light bar, light icons on a dark one.
        fun luminance(c: Int) = (0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)) / 255
        var flags = window.decorView.systemUiVisibility
        flags = if (luminance(statusColor) > 0.5) flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        flags = if (luminance(t.pageBottom) > 0.5) flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        window.decorView.systemUiVisibility = flags
    }
}

/** Builders for iOS-looking pieces: grouped rows, switches, pickers, alerts. */
class Ui(private val context: Context, val theme: UiTheme) {
    fun dp(v: Float) = v * context.resources.displayMetrics.density
    fun dpi(v: Float) = dp(v).toInt()

    // --- text ----------------------------------------------------------------------------------

    fun text(s: CharSequence, sizeSp: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = s
        textSize = sizeSp
        setTextColor(color)
        typeface = Fonts.get(context, if (bold) 600 else 400, sizeSp)
        includeFontPadding = false
    }

    private val density get() = context.resources.displayMetrics.density

    fun largeTitle(s: String) = text(s, 34f, theme.label, bold = true).apply {
        typeface = Fonts.get(context, 700, 32f)
        setPadding(dpi(4f), dpi(24f), dpi(4f), dpi(8f))
    }

    /** The screen's title: a large one, or (for the early looks and iOS 7 to 12) a centred one on a title bar. */
    fun screenTitle(s: String): View = if (theme.titleBar) titleBar(s) else largeTitle(s).apply { setPadding(dpi(20f), dpi(24f), dpi(20f), 0) }

    fun titleBar(s: String): View = FrameLayout(context).apply {
        background = barBackground()
        addView(
            text(s, 18f, theme.barText, bold = true).apply {
                if (theme.headerShadow || theme.look == Look.ORIGINAL || theme.look == Look.SKEUOMORPHIC) {
                    setShadowLayer(1f, 0f, -dp(1f), 0xAA000000.toInt())
                }
                gravity = Gravity.CENTER
            },
            FrameLayout.LayoutParams(-2, -2, Gravity.CENTER),
        )
        layoutParams = LinearLayout.LayoutParams(-1, dpi(52f))
    }

    /** The bar's own fill, with a hairline under it. */
    fun barBackground(): Drawable = android.graphics.drawable.LayerDrawable(
        arrayOf(
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(theme.barTop, theme.barBottom)),
            GradientDrawable().apply { setColor(theme.separator) },
        ),
    ).apply { setLayerGravity(1, Gravity.BOTTOM); setLayerHeight(1, maxOf(1, dpi(0.5f))) }

    /** The page behind everything: pinstripes, a soft gradient, or one flat colour, depending on the look. */
    fun pageBackground(): Drawable = when {
        theme.pinstripe -> PinstripeDrawable(theme.pageTop, theme.pinstripeLine, density)
        theme.pageTop != theme.pageBottom -> GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(theme.pageTop, theme.pageBottom))
        else -> ColorDrawable(theme.pageTop)
    }

    private val sideInset get() = dpi(theme.groupMarginDp + 16f)

    fun header(s: String) = if (theme.headerBold) {
        text(s, 17f, theme.headerColor, bold = true).apply {
            if (theme.headerShadow) setShadowLayer(0.5f, 0f, dp(1f), 0xCCFFFFFF.toInt())
            setPadding(sideInset, dpi(20f), dpi(16f), dpi(7f))
        }
    } else {
        text(s.uppercase(), 13f, theme.headerColor).apply {
            letterSpacing = 0.02f
            setPadding(sideInset, dpi(24f), dpi(16f), dpi(7f))
        }
    }

    fun footer(s: CharSequence) = text(s, 13f, theme.secondary).apply {
        setPadding(sideInset, dpi(7f), sideInset, dpi(2f))
        setLineSpacing(0f, 1.1f)
    }

    // --- groups and rows -------------------------------------------------------------------------

    /** A rounded white (or dark grey) card holding [rows], with hairline separators between them. */
    fun group(vararg rows: View): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(theme.card)
            cornerRadius = dp(theme.cardRadiusDp)
            if (theme.cardBorderDp > 0f) setStroke(maxOf(1, dpi(theme.cardBorderDp)), theme.cardBorder)
        }
        clipToOutline = true
        outlineProvider = ViewOutlineProvider.BACKGROUND
        rows.forEachIndexed { i, r ->
            if (i > 0) addView(separator())
            addView(r, LinearLayout.LayoutParams(-1, -2))
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dpi(theme.groupMarginDp), 0, dpi(theme.groupMarginDp), 0) }
    }

    /** A thin divider line, inset from the left like iOS. */
    fun hairline() = separator()

    private fun separator() = View(context).apply {
        setBackgroundColor(theme.separator)
        layoutParams = LinearLayout.LayoutParams(-1, maxOf(1, dpi(0.5f))).apply { leftMargin = dpi(theme.separatorInsetDp) }
    }

    private fun pressable(row: View) {
        row.background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), ColorDrawable(theme.pressed))
            addState(intArrayOf(), ColorDrawable(0))
        }
    }

    private fun row(content: LinearLayout.() -> Unit) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dpi(44f)
        setPadding(dpi(16f), dpi(8f), dpi(16f), dpi(8f))
        content()
    }

    private fun spacer() = View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }

    fun switchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) = row {
        addView(text(title, 17f, theme.label, bold = theme.rowBold).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        val (w, h) = when (theme.switchStyle) {
            SwitchStyle.MODERN -> 51f to 31f
            SwitchStyle.CLASSIC -> 79f to 27f
            SwitchStyle.GLASS -> 66f to 32f
        }
        addView(IosSwitch(context, theme, checked, onChange), LinearLayout.LayoutParams(dpi(w), dpi(h)))
        isClickable = true
        pressable(this)
        setOnClickListener { (getChildAt(1) as IosSwitch).toggle() }
    }

    /** "Title ........ value >": opens a picker or another screen. A coloured dot can lead the value. */
    fun valueRow(title: String, value: String, dot: Int? = null, chevron: Boolean = true, onClick: () -> Unit) = row {
        addView(text(title, 17f, theme.label, bold = theme.rowBold).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        if (dot != null) {
            addView(View(context).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(dot) }
                layoutParams = LinearLayout.LayoutParams(dpi(14f), dpi(14f)).apply { rightMargin = dpi(8f) }
            })
        }
        addView(text(value, 17f, theme.secondary))
        if (chevron) addView(Chevron(context, if (theme.separatorInsetDp == 0f) theme.secondary else theme.separator), LinearLayout.LayoutParams(dpi(20f), dpi(14f)).apply { leftMargin = dpi(6f) })
        isClickable = true
        pressable(this)
        setOnClickListener { onClick() }
    }

    fun buttonRow(title: String, color: Int = theme.accent, onClick: () -> Unit) = row {
        addView(text(title, 17f, color), LinearLayout.LayoutParams(-2, -2))
        isClickable = true
        pressable(this)
        setOnClickListener { onClick() }
    }

    fun contentRow(view: View) = row { addView(view, LinearLayout.LayoutParams(-1, -2)) }

    /** A title with its current value on one line and a slider under it. [onCommit] fires when the finger lifts. */
    fun sliderRow(title: String, min: Int, max: Int, value: Int, format: (Int) -> String, onCommit: (Int) -> Unit) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dpi(16f), dpi(10f), dpi(16f), dpi(6f))
        val valueLabel = text(format(value), 17f, theme.secondary)
        addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(text(title, 17f, theme.label).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
                addView(valueLabel)
            },
            LinearLayout.LayoutParams(-1, -2),
        )
        addView(
            IosSlider(context, theme, min, max, value, { valueLabel.text = format(it) }, onCommit),
            LinearLayout.LayoutParams(-1, dpi(36f)).apply { topMargin = dpi(4f) },
        )
    }

    // --- sheets and alerts -----------------------------------------------------------------------

    private fun dialog(gravity: Int): Dialog = Dialog(context, android.R.style.Theme_Translucent_NoTitleBar).apply {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(0))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.4f)
            setGravity(gravity)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun roundedCard() = GradientDrawable().apply { setColor(theme.sheet); cornerRadius = dp(theme.sheetRadiusDp) }

    /** A list that slides up from the bottom with a check beside the current choice, like an iOS picker. */
    fun showPicker(title: String, options: List<String>, selected: Int, dots: List<Int>? = null, onPick: (Int) -> Unit) {
        val d = dialog(Gravity.BOTTOM)
        val sheet = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(10f), 0, dpi(10f), dpi(10f))
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; background = roundedCard() }
        list.clipToOutline = true
        list.outlineProvider = ViewOutlineProvider.BACKGROUND
        list.addView(text(title, 13f, theme.secondary, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(16f), dpi(14f), dpi(16f), dpi(12f))
        }, LinearLayout.LayoutParams(-1, -2))
        options.forEachIndexed { i, name ->
            list.addView(separator().apply { (layoutParams as LinearLayout.LayoutParams).leftMargin = 0 })
            list.addView(
                row {
                    minimumHeight = dpi(56f)
                    if (dots != null) {
                        addView(View(context).apply {
                            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(dots[i]) }
                            layoutParams = LinearLayout.LayoutParams(dpi(18f), dpi(18f)).apply { rightMargin = dpi(12f) }
                        })
                    }
                    addView(text(name, 20f, theme.label).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
                    if (i == selected) addView(Check(context, theme.accent), LinearLayout.LayoutParams(dpi(22f), dpi(22f)))
                    isClickable = true
                    pressable(this)
                    setOnClickListener { d.dismiss(); onPick(i) }
                },
                LinearLayout.LayoutParams(-1, -2),
            )
        }
        sheet.addView(list, LinearLayout.LayoutParams(-1, -2))
        sheet.addView(cancelButton(d), LinearLayout.LayoutParams(-1, dpi(56f)).apply { topMargin = dpi(8f) })
        present(d, sheet, slideUp = true)
    }

    /** Centred action buttons over a Cancel button, like an iOS action sheet. Destructive actions are red. */
    fun showActions(title: String, actions: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
        val d = dialog(Gravity.BOTTOM)
        val sheet = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(10f), 0, dpi(10f), dpi(10f))
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; background = roundedCard() }
        list.clipToOutline = true
        list.outlineProvider = ViewOutlineProvider.BACKGROUND
        list.addView(text(title, 13f, theme.secondary, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(16f), dpi(14f), dpi(16f), dpi(12f))
        }, LinearLayout.LayoutParams(-1, -2))
        actions.forEachIndexed { i, (name, destructive) ->
            list.addView(separator().apply { (layoutParams as LinearLayout.LayoutParams).leftMargin = 0 })
            list.addView(
                row {
                    minimumHeight = dpi(56f)
                    gravity = Gravity.CENTER
                    addView(text(name, 20f, if (destructive) theme.red else theme.accent))
                    isClickable = true
                    pressable(this)
                    setOnClickListener { d.dismiss(); onPick(i) }
                },
                LinearLayout.LayoutParams(-1, -2),
            )
        }
        sheet.addView(list, LinearLayout.LayoutParams(-1, -2))
        sheet.addView(cancelButton(d), LinearLayout.LayoutParams(-1, dpi(56f)).apply { topMargin = dpi(8f) })
        present(d, sheet, slideUp = true)
    }

    private fun cancelButton(d: Dialog) = FrameLayout(context).apply {
        background = roundedCard()
        addView(text("Cancel", 20f, theme.accent, bold = true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -1))
        isClickable = true
        setOnClickListener { d.dismiss() }
    }

    /** A centred two-button alert. The confirm button is red when [destructive]. */
    fun showAlert(title: String, message: String, confirm: String, destructive: Boolean = false, onConfirm: () -> Unit) {
        val d = dialog(Gravity.CENTER)
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedCard()
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
        }
        box.addView(text(title, 17f, theme.label, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(20f), dpi(20f), dpi(20f), dpi(4f))
        }, LinearLayout.LayoutParams(-1, -2))
        box.addView(text(message, 13f, theme.label).apply {
            gravity = Gravity.CENTER
            setPadding(dpi(20f), dpi(0f), dpi(20f), dpi(20f))
        }, LinearLayout.LayoutParams(-1, -2))
        box.addView(separator().apply { (layoutParams as LinearLayout.LayoutParams).leftMargin = 0 })
        val buttons = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        fun button(label: String, color: Int, bold: Boolean, action: () -> Unit) = FrameLayout(context).apply {
            addView(text(label, 17f, color, bold).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -1))
            isClickable = true
            pressable(this)
            setOnClickListener { d.dismiss(); action() }
        }
        buttons.addView(button("Cancel", theme.accent, false) {}, LinearLayout.LayoutParams(0, dpi(44f), 1f))
        buttons.addView(View(context).apply { setBackgroundColor(theme.separator) }, LinearLayout.LayoutParams(maxOf(1, dpi(0.5f)), dpi(44f)))
        buttons.addView(button(confirm, if (destructive) theme.red else theme.accent, true, onConfirm), LinearLayout.LayoutParams(0, dpi(44f), 1f))
        box.addView(buttons, LinearLayout.LayoutParams(-1, dpi(44f)))
        val frame = FrameLayout(context).apply { setPadding(dpi(48f), 0, dpi(48f), 0) }
        frame.addView(box, FrameLayout.LayoutParams(-1, -2))
        present(d, frame, slideUp = false)
    }

    private fun present(d: Dialog, content: View, slideUp: Boolean) {
        d.setContentView(content)
        d.show()
        if (slideUp) {
            content.post {
                content.translationY = content.height.toFloat()
                ValueAnimator.ofFloat(content.height.toFloat(), 0f).apply {
                    duration = 280
                    interpolator = DecelerateInterpolator(2f)
                    addUpdateListener { content.translationY = it.animatedValue as Float }
                    start()
                }
            }
        } else {
            content.alpha = 0f
            content.scaleX = 1.08f
            content.scaleY = 1.08f
            content.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start()
        }
    }
}

/** The on/off switch, drawn as the look's era did: round and green, the old oval ON/OFF, or a wide glass capsule. */
class IosSwitch(
    context: Context,
    private val theme: UiTheme,
    checked: Boolean,
    private val onChange: (Boolean) -> Unit,
) : View(context) {
    var isOn = checked
        private set
    private var position = if (checked) 1f else 0f        // 0 = off, 1 = on
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d get() = resources.displayMetrics.density

    fun toggle() {
        isOn = !isOn
        ValueAnimator.ofFloat(position, if (isOn) 1f else 0f).apply {
            duration = 200
            addUpdateListener { position = it.animatedValue as Float; invalidate() }
            start()
        }
        onChange(isOn)
    }

    init { setOnClickListener { toggle() } }

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(shift: Int) = (((a shr shift) and 0xFF) * (1 - t) + ((b shr shift) and 0xFF) * t).toInt()
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    override fun onDraw(c: Canvas) {
        when (theme.switchStyle) {
            SwitchStyle.MODERN -> drawModern(c)
            SwitchStyle.CLASSIC -> drawClassic(c)
            SwitchStyle.GLASS -> drawGlass(c)
        }
    }

    private fun drawModern(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = null
        paint.color = blend(theme.switchOff, theme.green, position)
        c.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, paint)
        val pad = h * 0.07f
        val dia = h - 2 * pad
        val x = pad + (w - 2 * pad - dia) * position
        paint.color = 0x33000000
        c.drawCircle(x + dia / 2, pad + dia / 2 + h * 0.04f, dia / 2, paint)    // soft shadow under the knob
        paint.color = 0xFFFFFFFF.toInt()
        c.drawCircle(x + dia / 2, pad + dia / 2, dia / 2, paint)
    }

    /** The iOS 1 to 6 switch: an oval with ON or OFF written in it and a rounded grey knob. */
    private fun drawClassic(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val inset = d * 0.5f
        val track = RectF(inset, inset, w - inset, h - inset)
        paint.style = Paint.Style.FILL
        paint.color = 0xFF000000.toInt()      // opaque, so the gradient is used as it is
        paint.shader = LinearGradient(0f, 0f, 0f, h, blend(0xFFF6F6F6.toInt(), 0xFF6A9BE0.toInt(), position), blend(0xFFD2D2D2.toInt(), 0xFF1C5BC4.toInt(), position), Shader.TileMode.CLAMP)
        c.drawRoundRect(track, h / 2, h / 2, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = d
        paint.color = 0xFF7D7D7D.toInt()
        c.drawRoundRect(track, h / 2, h / 2, paint)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Fonts.get(context, 700, 14f)
        paint.textSize = 13f * d
        val textY = h / 2 - (paint.ascent() + paint.descent()) / 2
        if (position > 0.5f) {
            paint.color = 0xFFFFFFFF.toInt()
            c.drawText("ON", w * 0.27f, textY, paint)
        } else {
            paint.color = 0xFF707070.toInt()
            c.drawText("OFF", w * 0.73f, textY, paint)
        }
        val knobW = w * 0.5f
        val pad = d * 1.5f
        val x = pad + (w - knobW - 2 * pad) * position
        val knob = RectF(x, pad, x + knobW, h - pad)
        paint.color = 0xFF000000.toInt()
        paint.shader = LinearGradient(0f, 0f, 0f, h, 0xFFFFFFFF.toInt(), 0xFFCFCFCF.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(knob, (h - 2 * pad) / 2, (h - 2 * pad) / 2, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = 0xFF8A8A8A.toInt()
        c.drawRoundRect(knob, (h - 2 * pad) / 2, (h - 2 * pad) / 2, paint)
        paint.style = Paint.Style.FILL
        paint.typeface = Typeface.DEFAULT
    }

    /** The iOS 26 switch: a wide translucent capsule with a long glass knob. */
    private fun drawGlass(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = blend(theme.switchOff, (0xE6 shl 24) or (theme.green and 0xFFFFFF), position)
        c.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = d
        paint.color = if (theme.dark) 0x40FFFFFF else 0x99FFFFFF.toInt()
        c.drawRoundRect(d / 2, d / 2, w - d / 2, h - d / 2, h / 2, h / 2, paint)
        paint.style = Paint.Style.FILL
        val pad = d * 2f
        val knobW = h * 1.4f
        val x = pad + (w - knobW - 2 * pad) * position
        val knob = RectF(x, pad, x + knobW, h - pad)
        paint.color = 0x30000000
        c.drawRoundRect(knob.left, knob.top + d * 1.5f, knob.right, knob.bottom + d * 1.5f, (h - 2 * pad) / 2, (h - 2 * pad) / 2, paint)
        paint.color = 0xF5FFFFFF.toInt()
        c.drawRoundRect(knob, (h - 2 * pad) / 2, (h - 2 * pad) / 2, paint)
    }
}

/** The grey ">" at the end of a row that opens something. */
class Chevron(context: Context, private val color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(c: Canvas) {
        val u = resources.displayMetrics.density
        paint.color = color
        paint.strokeWidth = 2.2f * u
        val x = width - 4 * u
        val cy = height / 2f
        c.drawPath(Path().apply { moveTo(x - 6 * u, cy - 6 * u); lineTo(x, cy); lineTo(x - 6 * u, cy + 6 * u) }, paint)
    }
}

/** The tick beside the chosen option in a picker. */
class Check(context: Context, private val color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(c: Canvas) {
        val u = resources.displayMetrics.density
        paint.color = color
        paint.strokeWidth = 2.6f * u
        val cx = width / 2f
        val cy = height / 2f
        c.drawPath(Path().apply { moveTo(cx - 7 * u, cy); lineTo(cx - 2 * u, cy + 5 * u); lineTo(cx + 7 * u, cy - 6 * u) }, paint)
    }
}

/** The iOS slider: a thin track filled with the accent colour up to a round white knob. */
class IosSlider(
    context: Context,
    private val theme: UiTheme,
    private val min: Int,
    private val max: Int,
    value: Int,
    private val onLive: (Int) -> Unit,
    private val onCommit: (Int) -> Unit,
) : View(context) {
    var value = value.coerceIn(min, max)
        private set
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun dp(v: Float) = v * resources.displayMetrics.density

    private fun fractionAt(x: Float): Float {
        val knob = dp(14f)
        return ((x - knob) / (width - 2 * knob)).coerceIn(0f, 1f)
    }

    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)      // stop the page scrolling while dragging
                val v = min + Math.round(fractionAt(e.x) * (max - min))
                if (v != value) {
                    value = v
                    onLive(v)
                    invalidate()
                }
            }
            android.view.MotionEvent.ACTION_UP -> onCommit(value)
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val knob = dp(14f)
        val cy = height / 2f
        val frac = (value - min).toFloat() / (max - min)
        val x = knob + (width - 2 * knob) * frac
        val trackH = dp(4f)
        paint.color = theme.switchOff
        c.drawRoundRect(knob, cy - trackH / 2, width - knob, cy + trackH / 2, trackH / 2, trackH / 2, paint)
        paint.color = theme.accent
        c.drawRoundRect(knob, cy - trackH / 2, x, cy + trackH / 2, trackH / 2, trackH / 2, paint)
        // A white knob has to stand out from a white card: a layered shadow and a thin edge.
        paint.color = 0x1F000000
        c.drawCircle(x, cy + dp(2.5f), knob + dp(1.5f), paint)
        paint.color = 0x33000000
        c.drawCircle(x, cy + dp(1.5f), knob + dp(0.5f), paint)
        paint.color = 0xFFFFFFFF.toInt()
        c.drawCircle(x, cy, knob, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(0.75f)
        paint.color = 0x40000000
        c.drawCircle(x, cy, knob - dp(0.4f), paint)
        paint.style = Paint.Style.FILL
    }
}
