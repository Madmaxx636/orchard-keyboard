package app.orchard.keyboard

import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.graphics.drawable.GradientDrawable

/** Everything the keyboard has learned, as a list you can search and remove from one word at a time. */
class LearnedWordsActivity : ThemedActivity() {
    private var all = listOf<Learner.LearnedWord>()
    private var shown = listOf<Learner.LearnedWord>()
    private var query = ""
    private lateinit var list: ListView
    private lateinit var empty: TextView
    private lateinit var count: TextView
    private lateinit var forgetAll: TextView

    private val adapter = object : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val w = shown[position]
            val rowView = ui.valueRow(w.word, "×${w.count}", chevron = false) { confirmForget(w) }
            return LinearLayout(this@LearnedWordsActivity).apply {
                orientation = LinearLayout.VERTICAL
                if (position > 0) addView(ui.hairline())
                addView(rowView, LinearLayout.LayoutParams(-1, -2))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Learner.init(this)
        applyTheme()
        val t = ui.theme

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.pageBackground()
        }

        // Navigation bar: back on the left, title in the middle, Forget All on the right.
        val nav = FrameLayout(this)
        if (t.titleBar) nav.background = ui.barBackground()
        val navText = if (t.titleBar) t.barText else null
        val destructive = if (t.titleBar && t.barTop != t.barBottom) 0xFFFFC2BD.toInt() else t.red   // red would vanish on a blue bar
        nav.addView(
            ui.text("‹ Settings", 17f, navText ?: t.accent).apply {
                setPadding(ui.dpi(16f), 0, ui.dpi(16f), 0)
                gravity = Gravity.CENTER_VERTICAL
                setOnClickListener { finish() }
            },
            FrameLayout.LayoutParams(-2, -1, Gravity.START),
        )
        nav.addView(ui.text("Learned Words", 17f, navText ?: t.label, bold = true), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        forgetAll = ui.text("Forget All", 17f, destructive).apply {
            setPadding(ui.dpi(16f), 0, ui.dpi(16f), 0)
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { confirmForgetAll() }
        }
        nav.addView(forgetAll, FrameLayout.LayoutParams(-2, -1, Gravity.END))
        root.addView(nav, LinearLayout.LayoutParams(-1, ui.dpi(52f)))

        // Search field.
        val search = EditText(this).apply {
            hint = "Search"
            setHintTextColor(t.secondary)
            setTextColor(t.label)
            textSize = 17f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            typeface = Fonts.get(this@LearnedWordsActivity, 400, 17f)
            maxLines = 1
            setSingleLine()
            background = GradientDrawable().apply { setColor(t.searchFill); cornerRadius = ui.dp(10f) }
            setPadding(ui.dpi(12f), 0, ui.dpi(12f), 0)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    query = s?.toString().orEmpty()
                    refresh()
                }
            })
        }
        root.addView(search, LinearLayout.LayoutParams(-1, ui.dpi(36f)).apply { setMargins(ui.dpi(16f), ui.dpi(4f), ui.dpi(16f), ui.dpi(12f)) })

        // The list inside a rounded card, with a message that shows instead when there is nothing to list.
        val body = FrameLayout(this)
        list = ListView(this).apply {
            divider = null
            dividerHeight = 0
            selector = android.graphics.drawable.ColorDrawable(0)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            background = GradientDrawable().apply {
                setColor(t.card)
                cornerRadius = ui.dp(t.cardRadiusDp)
                if (t.cardBorderDp > 0f) setStroke(maxOf(1, ui.dpi(t.cardBorderDp)), t.cardBorder)
            }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            adapter = this@LearnedWordsActivity.adapter
        }
        body.addView(list, FrameLayout.LayoutParams(-1, -2).apply { setMargins(ui.dpi(t.groupMarginDp), 0, ui.dpi(t.groupMarginDp), 0) })
        empty = ui.text("", 17f, t.secondary).apply { gravity = Gravity.CENTER; setPadding(ui.dpi(40f), ui.dpi(60f), ui.dpi(40f), 0) }
        body.addView(empty, FrameLayout.LayoutParams(-1, -2))
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))

        count = ui.footer("").apply { gravity = Gravity.CENTER; setPadding(ui.dpi(16f), ui.dpi(10f), ui.dpi(16f), ui.dpi(14f)) }
        root.addView(count, LinearLayout.LayoutParams(-1, -2))

        setContentView(root)
        refresh()
    }

    private fun refresh() {
        all = Learner.all()
        val q = query.trim().lowercase()
        shown = if (q.isEmpty()) all else all.filter { it.word.lowercase().contains(q) }
        adapter.notifyDataSetChanged()
        forgetAll.visibility = if (all.isEmpty()) View.INVISIBLE else View.VISIBLE
        empty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        empty.text = when {
            all.isEmpty() -> "Nothing learned yet.\n\nWords you type are added here after you have used them."
            else -> "No words match \"$query\"."
        }
        count.text = when {
            all.isEmpty() -> ""
            q.isEmpty() -> "${all.size} learned words. Tap one to forget it."
            else -> "${shown.size} of ${all.size} words."
        }
    }

    private fun confirmForget(w: Learner.LearnedWord) {
        ui.showActions("“${w.word}” — typed ${w.count} time${if (w.count == 1) "" else "s"}", listOf("Forget “${w.word}”" to true)) {
            Learner.remove(w.word.lowercase().replace('’', '\''))
            refresh()
        }
    }

    private fun confirmForgetAll() {
        ui.showAlert(
            "Forget All Learned Words?",
            "This removes every word and word pair the keyboard has learned from you.",
            "Forget All",
            destructive = true,
        ) {
            Learner.clear(this)
            refresh()
        }
    }
}
