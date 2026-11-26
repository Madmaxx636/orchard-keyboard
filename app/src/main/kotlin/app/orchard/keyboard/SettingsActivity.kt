package app.orchard.keyboard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

/** The app's Settings screen, laid out like an iOS Settings page and coloured to match the keyboard's theme. */
class SettingsActivity : ThemedActivity() {
    private lateinit var scroll: ScrollView

    /** Kept across redraws so what you typed in it survives changing a setting. */
    private val tryField by lazy {
        EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP
            textSize = 17f
            background = null
            setPadding(0, 0, 0, 0)
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Learner.init(this)
    }

    // Redrawn every time the screen comes back, so the setup status and learned-word count stay current.
    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val scrollY = if (::scroll.isInitialized) scroll.scrollY else 0
        applyTheme()
        val t = ui.theme
        scroll = ScrollView(this).apply {
            background = ui.pageBackground()
            isVerticalScrollBarEnabled = false
            overScrollMode = ScrollView.OVER_SCROLL_NEVER
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, ui.dpi(48f))
        }
        scroll.addView(col, ViewGroup.LayoutParams(-1, -2))

        col.addView(ui.screenTitle("Orchard Keyboard"))
        col.addView(ui.text(getString(R.string.edition_name), 15f, t.secondary).apply {
            setPadding(ui.dpi(20f), ui.dpi(if (t.titleBar) 12f else 2f), ui.dpi(20f), ui.dpi(4f))
        })

        // --- setup ----------------------------------------------------------------------------
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = runCatching {
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.contains(packageName) == true
        }.getOrDefault(false)
        col.addView(ui.header("Setup"))
        col.addView(
            ui.group(
                ui.valueRow("Enable Keyboard", if (enabled) "On" else "Off") {
                    startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                },
                ui.valueRow("Switch Keyboard", if (current) "Active" else "") { imm.showInputMethodPicker() },
            ),
        )
        col.addView(
            ui.footer(
                when {
                    current -> "Orchard Keyboard is your current keyboard."
                    enabled -> "Enabled, but not selected. Tap Switch Keyboard to use it."
                    else -> "Not enabled yet. Tap Enable Keyboard and turn it on."
                },
            ),
        )

        // --- try it ---------------------------------------------------------------------------
        tryField.typeface = Fonts.get(this, 400, 17f)
        tryField.setTextColor(t.label)
        tryField.setHintTextColor(t.secondary)
        tryField.hint = "Type here to try it out"
        (tryField.parent as? ViewGroup)?.removeView(tryField)
        col.addView(ui.header("Try It"))
        col.addView(ui.group(ui.contentRow(tryField)))

        // --- appearance -----------------------------------------------------------------------
        col.addView(ui.header("Appearance"))
        col.addView(
            ui.group(
                picker("Keyboard Look", "look2", Look.entries.map { it.label }, Prefs.look(this)),
                picker("Theme", "theme", listOf("System", "Light", "Dark"), Prefs.theme(this)),
                picker("Accent Color", "accent", Accents.names, Prefs.accent(this), dots = Accents.colors.toList()),
                picker("Keyboard Height", "size", listOf("Compact", "Standard", "Tall", "Extra Tall"), Prefs.size(this)),
                ui.switchRow("Inter Font", Prefs.useInter(this)) { Prefs.set(this, "use_inter", it); render() },
                picker("One-Handed Mode", "one_handed", listOf("Off", "Left Hand", "Right Hand"), Prefs.oneHanded(this)),
                ui.sliderRow("Bottom Spacing", 0, Prefs.MAX_BOTTOM_SPACE, Prefs.bottomSpace(this), { "$it pt" }) {
                    Prefs.set(this, "bottom_space", it)
                },
            ),
        )
        col.addView(ui.footer("Bottom Spacing adds empty room under the last row of keys, which helps if your thumb catches the edge of the screen or the gesture bar. The default is ${Prefs.DEFAULT_BOTTOM_SPACE}."))
        col.addView(
            ui.footer(
                "Look restyles the keyboard to a style from a different era: " + Look.entries.joinToString("; ") { "${it.label} (${it.years})" } +
                    ". Theme and accent color apply to the keyboard and to this app. For the glossy early looks, Dark is the black variant. " +
                    "Inter is a free typeface that is the closest match to the iPhone's own, which cannot be used on Android.",
            ),
        )

        // --- font preview ---------------------------------------------------------------------
        col.addView(ui.header("Font Preview"))
        col.addView(ui.group(ui.contentRow(fontPreview())))
        col.addView(ui.footer("The same text in Inter and in your phone's own font. The one marked \"in use\" is what the keyboard and this app are drawn in; the Inter Font switch above changes it."))

        // --- typing ---------------------------------------------------------------------------
        col.addView(ui.header("Typing"))
        col.addView(
            ui.group(
                toggle("Auto-Correction", "auto_correct", Prefs.autoCorrect(this)),
                toggle("Smart Punctuation", "smart_punct", Prefs.smartPunct(this)),
                toggle("Auto-Capitalization", "auto_cap", Prefs.autoCap(this)),
                toggle("Word Suggestions", "suggestions", Prefs.suggestions(this)),
                toggle("Double-Space Period", "double_space", Prefs.doubleSpacePeriod(this)),
                toggle("Learn From What I Type", "learn", Prefs.learn(this)),
            ),
        )
        col.addView(
            ui.group(
                toggle("Hold for Accents", "hold_alternates", Prefs.holdForAlternates(this)),
                toggle("Swipe Down for Numbers", "flick_down", Prefs.flickDown(this)),
                toggle("Hold 123 for Number Pad", "hold_numpad", Prefs.holdForNumpad(this)),
            ).apply { (layoutParams as LinearLayout.LayoutParams).topMargin = ui.dpi(16f) },
        )
        col.addView(ui.footer("Hold for Accents shows é, ñ, ü and the like when you hold a letter. Swipe Down for Numbers types the small number or symbol on a key. Turn either off if they trigger by accident. Hold 123 opens a phone-style number pad; ABC returns to letters."))
        col.addView(ui.footer("Smart Punctuation turns quotes into curly quotes and two hyphens into a dash."))

        col.addView(
            ui.group(
                ui.valueRow("Learned Words", Learner.size().toString()) {
                    startActivity(Intent(this, LearnedWordsActivity::class.java))
                },
            ).apply { (layoutParams as LinearLayout.LayoutParams).topMargin = ui.dpi(16f) },
        )
        col.addView(ui.footer("Words the keyboard has learned from you. They stay on this phone, and you can remove them one by one."))

        // --- spelling -------------------------------------------------------------------------
        col.addView(ui.header("Spelling"))
        col.addView(
            ui.group(
                toggle("Fix Common Misspellings", "fix_misspellings", Prefs.fixMisspellings(this)),
                toggle("Fix Other Typos", "spell_fix", Prefs.spellFix(this)),
                toggle("Fix Wrong Words Using Context", "spell_context", Prefs.spellContext(this)),
                picker("Strength", "spell_strength", listOf("Careful", "Balanced", "Eager"), Prefs.spellStrength(this)),
                toggle("Text Shortcuts", "shortcuts", Prefs.shortcuts(this)),
                toggle("Leave Names Alone", "spell_names", Prefs.spellNames(this)),
                toggle("Show Fix in Suggestion Bar", "spell_bar", Prefs.spellBar(this)),
            ),
        )
        col.addView(
            ui.footer(
                "Context fixes read the word before: \"a teat\" becomes \"a test\". Careful: words of 6+ letters, one edit away. " +
                    "Balanced: 5+ letters, two edits for long words. Eager: 4+ letters and bolder fixes. " +
                    "Backspace right after a correction undoes it.",
            ),
        )
        col.addView(
            ui.group(toggle("System Spell Checker", "spell_system", Prefs.spellSystem(this)))
                .apply { (layoutParams as LinearLayout.LayoutParams).topMargin = ui.dpi(16f) },
        )
        col.addView(ui.footer(getString(R.string.system_check_note)))

        // --- sounds and haptics ---------------------------------------------------------------
        col.addView(ui.header("Sounds & Haptics"))
        val iPhoneStyle = Prefs.soundStyle(this) == 0
        val soundRows = mutableListOf(
            toggle("Key Clicks", "sound", Prefs.sound(this)),
            picker("Click Sound", "sound_style", listOf("iPhone Style", "Android System"), Prefs.soundStyle(this)),
        )
        if (iPhoneStyle) {
            val tones = KeySounds.Tone.entries.map { it.label }
            val tone = Prefs.soundTone(this).coerceIn(0, tones.size - 1)
            soundRows += ui.valueRow("Click Tone", tones[tone]) {
                ui.showPicker("Click Tone", tones, tone) { i ->
                    Prefs.set(this, "sound_tone", i)
                    render()
                    KeySounds.preview(this)
                }
            }
            soundRows += ui.sliderRow("Volume", 0, 100, Prefs.soundVolume(this), { "$it%" }) {
                Prefs.set(this, "sound_volume", it)
                KeySounds.preview(this)
            }
            soundRows += ui.sliderRow("Pitch", -30, 30, Prefs.soundPitch(this), { if (it > 0) "+$it%" else "$it%" }) {
                Prefs.set(this, "sound_pitch", it)
                KeySounds.preview(this)
            }
            soundRows += ui.buttonRow("Play Sample") { KeySounds.preview(this) }
        }
        soundRows += toggle("Haptic Feedback", "haptic", Prefs.haptic(this))
        soundRows += toggle("Key Pop-Ups", "popups", Prefs.popups(this))
        col.addView(ui.group(*soundRows.toTypedArray()))
        col.addView(
            ui.footer(
                "iPhone Style uses synthesized clicks with a different tone for letters, delete and space. " +
                    "Soft is the default; Classic is the original click, Deep is lower, Crisp is sharper. Letting go of a slider plays a sample.",
            ),
        )

        // --- about ----------------------------------------------------------------------------
        col.addView(ui.header("About"))
        fun openText(title: String, asset: String) = startActivity(
            Intent(this, TextAssetActivity::class.java).putExtra(TextAssetActivity.EXTRA_TITLE, title).putExtra(TextAssetActivity.EXTRA_ASSET, asset),
        )
        col.addView(
            ui.group(
                ui.valueRow("Credits", "") { openText("Credits", "licenses/credits.txt") },
                ui.valueRow("Inter Font License", "") { openText("Inter Font License", "fonts/Inter-OFL.txt") },
                ui.valueRow("Word List License", "") { openText("Word List License", "licenses/SCOWL-copyright.txt") },
            ),
        )
        col.addView(ui.footer("Version " + packageManager.getPackageInfo(packageName, 0).versionName))
        col.addView(ui.footer(getString(R.string.edition_note)).apply { setPadding(ui.dpi(32f), 0, ui.dpi(32f), 0) })
        col.addView(
            ui.footer("Hold space to move the cursor, hold the emoji key for one-handed mode, and double-tap shift for caps lock. " +
                "Hold a letter for accents and swipe down on a letter for its number once you turn those on under Typing."),
        )

        setContentView(scroll)
        scroll.post { scroll.scrollY = scrollY }
    }

    /** The same sample in Inter and in the system font, one above the other, with "in use" marking the active one. */
    private fun fontPreview(): LinearLayout {
        val t = ui.theme
        val inUse = Fonts.inUse(this)
        fun block(name: String, active: Boolean, regular: android.graphics.Typeface, bold: android.graphics.Typeface) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.text(if (active) "$name · in use" else name, 13f, if (active) t.accent else t.secondary, bold = active))
            addView(ui.text(Fonts.PREVIEW_SAMPLE, 20f, t.label).apply { typeface = regular; setPadding(0, ui.dpi(4f), 0, 0) })
            addView(ui.text("Orchard Keyboard  space  return", 20f, t.label).apply { typeface = bold; setPadding(0, ui.dpi(2f), 0, 0) })
        }
        val inter = Fonts.inter(this, 400, 20f)
        val interBold = Fonts.inter(this, 600, 20f)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            if (inter != null && interBold != null) {
                addView(block("Inter", inUse, inter, interBold))
            } else {
                addView(ui.text("Inter could not be loaded on this phone.", 15f, t.secondary))
            }
            addView(
                block("Phone's own font", !inUse || inter == null, Fonts.system(400), Fonts.system(600)),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dpi(14f) },
            )
        }
    }

    private fun toggle(title: String, key: String, current: Boolean) =
        ui.switchRow(title, current) { Prefs.set(this, key, it) }

    /** A row showing the current choice; tapping it slides up a list. Changing it redraws the screen so colours follow. */
    private fun picker(title: String, key: String, options: List<String>, current: Int, dots: List<Int>? = null) =
        ui.valueRow(title, options[current.coerceIn(0, options.size - 1)], dot = dots?.get(current.coerceIn(0, options.size - 1))) {
            ui.showPicker(title, options, current, dots) { i ->
                Prefs.set(this, key, i)
                render()
            }
        }
}
