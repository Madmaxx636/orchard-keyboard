package app.orchard.keyboard

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class SettingsActivity : Activity() {
    private lateinit var status: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        col.addView(TextView(this).apply {
            text = "Orchard Keyboard"
            textSize = 28f
            setTextColor(Color.BLACK)
        })
        col.addView(TextView(this).apply {
            setText(R.string.edition_note)
            textSize = 13f
            setPadding(0, dp(8), 0, 0)
        })
        status = TextView(this).apply {
            textSize = 15f
            setPadding(0, dp(8), 0, dp(16))
        }
        col.addView(status)

        col.addView(button("1. Enable the keyboard") {
            startActivity(android.content.Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        col.addView(button("2. Switch to it") {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })

        col.addView(EditText(this).apply {
            hint = "3. Tap here to try it out"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        col.addView(heading("Appearance"))
        col.addView(choice("Theme", "theme", listOf("System", "Light", "Dark"), Prefs.theme(this)))
        col.addView(choice("Accent color", "accent", listOf("Blue", "Green", "Orange", "Pink", "Purple"), Prefs.accent(this)))
        col.addView(choice("Keyboard height", "size", listOf("Compact", "Standard", "Tall"), Prefs.size(this)))
        col.addView(choice("One-handed mode", "one_handed", listOf("Off", "Left hand", "Right hand"), Prefs.oneHanded(this)))

        col.addView(heading("Typing"))
        col.addView(toggle("Auto-correction (fix words as you finish them)", "auto_correct", Prefs.autoCorrect(this)))
        col.addView(toggle("Smart punctuation (curly quotes, em-dash)", "smart_punct", Prefs.smartPunct(this)))
        col.addView(toggle("Auto-capitalization", "auto_cap", Prefs.autoCap(this)))
        col.addView(toggle("Word suggestions", "suggestions", Prefs.suggestions(this)))
        col.addView(toggle("Learn from what I type", "learn", Prefs.learn(this)))
        col.addView(button("Forget learned words") {
            android.app.AlertDialog.Builder(this)
                .setTitle("Forget learned words?")
                .setMessage("This deletes the words and word pairs the keyboard has learned from you.")
                .setPositiveButton("Forget") { _, _ ->
                    Learner.clear(this)
                    android.widget.Toast.makeText(this, "Learned words deleted", android.widget.Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        })
        col.addView(toggle("Double space inserts a period", "double_space", Prefs.doubleSpacePeriod(this)))

        col.addView(heading("Spelling"))
        col.addView(toggle("Fix common misspellings and contractions", "fix_misspellings", Prefs.fixMisspellings(this)))
        col.addView(toggle("Fix other typos using the word lists", "spell_fix", Prefs.spellFix(this)))
        col.addView(toggle("Fix wrong words using context (teat to test)", "spell_context", Prefs.spellContext(this)))
        col.addView(choice("Spelling strength", "spell_strength", listOf("Careful", "Balanced", "Eager"), Prefs.spellStrength(this)))
        col.addView(toggle("Text shortcuts (e.g. omw)", "shortcuts", Prefs.shortcuts(this)))
        col.addView(toggle("Leave capitalized words (names) alone", "spell_names", Prefs.spellNames(this)))
        col.addView(toggle("Show spelling fix in the suggestion bar", "spell_bar", Prefs.spellBar(this)))
        col.addView(toggle("Also ask the system spell checker", "spell_system", Prefs.spellSystem(this)))
        col.addView(TextView(this).apply {
            setText(R.string.system_check_note)
            textSize = 13f
            setPadding(0, dp(2), 0, dp(6))
        })
        col.addView(TextView(this).apply {
            text = "Careful: words of 6+ letters, one edit away. Balanced: 5+ letters, two edits for long words. " +
                "Eager: 4+ letters and bolder fixes. Strength also sets how sure the context fixes must be. " +
                "Backspace right after a correction always undoes it."
            textSize = 13f
            setPadding(0, dp(4), 0, 0)
        })

        col.addView(heading("Feel"))
        col.addView(toggle("Haptic feedback", "haptic", Prefs.haptic(this)))
        col.addView(toggle("Key click sound", "sound", Prefs.sound(this)))
        col.addView(toggle("Key pop-up preview", "popups", Prefs.popups(this)))

        col.addView(TextView(this).apply {
            text = "Tips: hold a letter for accents, hold the space bar to move the cursor, hold the emoji key for one-handed mode or to switch keyboards, double-tap shift for caps lock, and say \"omw\" for a shortcut."
            textSize = 13f
            setPadding(0, dp(20), 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(col) })
    }

    override fun onResume() {
        super.onResume()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = runCatching {
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.contains(packageName) == true
        }.getOrDefault(false)
        status.text = when {
            current -> "Active: Orchard Keyboard is your current keyboard."
            enabled -> "Enabled, but not selected. Use step 2 to switch to it."
            else -> "Not enabled yet. Start with step 1."
        }
    }

    private fun heading(label: String) = TextView(this).apply {
        text = label
        textSize = 18f
        setTextColor(Color.BLACK)
        setPadding(0, dp(24), 0, dp(4))
    }

    /** A button that cycles through [options] and stores the index. */
    private fun choice(label: String, key: String, options: List<String>, initial: Int) = Button(this).apply {
        var index = initial.coerceIn(0, options.size - 1)
        isAllCaps = false
        text = "$label: ${options[index]}"
        setOnClickListener {
            index = (index + 1) % options.size
            Prefs.set(this@SettingsActivity, key, index)
            text = "$label: ${options[index]}"
        }
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun toggle(label: String, key: String, initial: Boolean) = Switch(this).apply {
        text = label
        textSize = 16f
        isChecked = initial
        setPadding(0, dp(8), 0, dp(8))
        setOnCheckedChangeListener { _: View, checked: Boolean -> Prefs.set(this@SettingsActivity, key, checked) }
    }
}
