package app.orchard.keyboard

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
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

/** Colours for the app's screens. They follow the keyboard's own Theme and Accent settings. */
class UiTheme(val dark: Boolean, val accent: Int) {
    val background = if (dark) 0xFF000000.toInt() else 0xFFF2F2F7.toInt()
    val card = if (dark) 0xFF1C1C1E.toInt() else 0xFFFFFFFF.toInt()
    val separator = if (dark) 0xFF38383A.toInt() else 0xFFC6C6C8.toInt()
    val label = if (dark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val secondary = 0xFF8E8E93.toInt()
    val pressed = if (dark) 0xFF2C2C2E.toInt() else 0xFFD1D1D6.toInt()
    val searchFill = if (dark) 0xFF1C1C1E.toInt() else 0xFFE3E3E8.toInt()
    val switchOff = if (dark) 0xFF39393D.toInt() else 0xFFE9E9EA.toInt()
    val green = 0xFF34C759.toInt()
    val red = 0xFFFF3B30.toInt()

    companion object {
        /** Dark when the keyboard's Theme is Dark, or System and the phone is in dark mode. */
        fun of(c: Context): UiTheme {
            val dark = when (Prefs.theme(c)) {
                1 -> false
                2 -> true
                else -> (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
            return UiTheme(dark, Accents.color(Prefs.accent(c)))
        }
    }
}

/** An activity that paints itself with the keyboard's theme, including the status and navigation bars. */
abstract class ThemedActivity : Activity() {
    lateinit var ui: Ui

    fun applyTheme() {
        val t = UiTheme.of(this)
        ui = Ui(this, t)
        window.setBackgroundDrawable(ColorDrawable(t.background))
        window.statusBarColor = t.background
        window.navigationBarColor = t.background
        var flags = window.decorView.systemUiVisibility
        val light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        flags = if (t.dark) flags and light.inv() else flags or light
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
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        includeFontPadding = false
    }

    fun largeTitle(s: String) = text(s, 34f, theme.label, bold = true).apply {
        setPadding(dpi(4f), dpi(24f), dpi(4f), dpi(8f))
    }

    fun header(s: String) = text(s.uppercase(), 13f, theme.secondary).apply {
        letterSpacing = 0.02f
        setPadding(dpi(32f), dpi(24f), dpi(16f), dpi(7f))
    }

    fun footer(s: CharSequence) = text(s, 13f, theme.secondary).apply {
        setPadding(dpi(32f), dpi(7f), dpi(32f), dpi(2f))
        setLineSpacing(0f, 1.1f)
    }

    // --- groups and rows -------------------------------------------------------------------------

    /** A rounded white (or dark grey) card holding [rows], with hairline separators between them. */
    fun group(vararg rows: View): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(theme.card); cornerRadius = dp(10f) }
        clipToOutline = true
        outlineProvider = ViewOutlineProvider.BACKGROUND
        rows.forEachIndexed { i, r ->
            if (i > 0) addView(separator())
            addView(r, LinearLayout.LayoutParams(-1, -2))
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dpi(16f), 0, dpi(16f), 0) }
    }

    /** A thin divider line, inset from the left like iOS. */
    fun hairline() = separator()

    private fun separator() = View(context).apply {
        setBackgroundColor(theme.separator)
        layoutParams = LinearLayout.LayoutParams(-1, maxOf(1, dpi(0.5f))).apply { leftMargin = dpi(16f) }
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
        addView(text(title, 17f, theme.label).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        addView(IosSwitch(context, theme, checked, onChange), LinearLayout.LayoutParams(dpi(51f), dpi(31f)))
        isClickable = true
        pressable(this)
        setOnClickListener { (getChildAt(1) as IosSwitch).toggle() }
    }

    /** "Title ........ value >": opens a picker or another screen. A coloured dot can lead the value. */
    fun valueRow(title: String, value: String, dot: Int? = null, chevron: Boolean = true, onClick: () -> Unit) = row {
        addView(text(title, 17f, theme.label).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        if (dot != null) {
            addView(View(context).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(dot) }
                layoutParams = LinearLayout.LayoutParams(dpi(14f), dpi(14f)).apply { rightMargin = dpi(8f) }
            })
        }
        addView(text(value, 17f, theme.secondary))
        if (chevron) addView(Chevron(context, theme.separator), LinearLayout.LayoutParams(dpi(20f), dpi(14f)).apply { leftMargin = dpi(6f) })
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

    private fun roundedCard(radius: Float = 14f) = GradientDrawable().apply { setColor(theme.card); cornerRadius = dp(radius) }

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

/** The round iOS toggle: a green track when on and a white knob that slides. */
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
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.color = blend(theme.switchOff, theme.green, position)
        c.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, paint)
        val pad = h * 0.07f
        val d = h - 2 * pad
        val x = pad + (w - 2 * pad - d) * position
        paint.color = 0x33000000
        c.drawCircle(x + d / 2, pad + d / 2 + h * 0.04f, d / 2, paint)    // soft shadow under the knob
        paint.color = 0xFFFFFFFF.toInt()
        c.drawCircle(x + d / 2, pad + d / 2, d / 2, paint)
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
        paint.color = 0x33000000
        c.drawCircle(x, cy + dp(1.5f), knob, paint)
        paint.color = 0xFFFFFFFF.toInt()
        c.drawCircle(x, cy, knob, paint)
    }
}
