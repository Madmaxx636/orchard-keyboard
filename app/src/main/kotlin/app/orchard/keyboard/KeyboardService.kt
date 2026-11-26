package app.orchard.keyboard

import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype

/** Whether [inputType] is a password field of any kind (text, visible, web or numeric). */
internal fun isPasswordField(inputType: Int): Boolean {
    val cls = inputType and InputType.TYPE_MASK_CLASS
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    return when (cls) {
        InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
}

class KeyboardService : InputMethodService(), KeyboardView.Listener {
    private lateinit var kv: KeyboardView

    private var shift = Shift.OFF
    private var lastShiftTap = 0L
    private var lastSpaceTime = 0L

    private var inputType = 0
    private var textMode = true          // false for URL/email/password style fields
    private var suggestionsOn = true
    /** False when the app asked for no personalised learning (incognito and similar fields): nothing typed there is remembered. */
    private var mayLearn = true
    private var currentWord = ""
    private var prevWord = ""
    /** Words whose auto-correction the user undid; we leave those alone for the rest of the session. */
    private val rejected = HashSet<String>()
    private var suggestions: List<Suggestion> = emptyList()

    /** (what the user typed, what we replaced it with) while backspace can still undo an auto-correction. */
    private var undo: Pair<String, String>? = null

    override fun onCreate() {
        super.onCreate()
        WordLists.init(this)
        if (Prefs.sound(this) && Prefs.soundStyle(this) == 0) KeySounds.prepare(this)
        Learner.init(this)
        Speller.onResult = { refreshSuggestions() }
        SpellConfig.load(this)
        syncSystemSpeller()
        getSharedPreferences("prefs", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefListener)
    }

    // Held in a field because SharedPreferences only keeps a weak reference to its listeners.
    private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        SpellConfig.load(this)
        syncSystemSpeller()
        if (::kv.isInitialized) refreshSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        Learner.save()
    }

    override fun onDestroy() {
        KeySounds.release()
        getSharedPreferences("prefs", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(prefListener)
        Speller.onResult = null
        Speller.shutdown()
        Learner.save()
        super.onDestroy()
    }

    /** Opens the system spell-checker session only while the switch is on, and closes it when it goes off. */
    private fun syncSystemSpeller() {
        if (SpellConfig.useSystem) Speller.init(this) else Speller.shutdown()
    }

    override fun onCreateInputView(): View {
        kv = KeyboardView(this)
        kv.listener = this
        return kv
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        inputType = info.inputType
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION

        textMode = cls == InputType.TYPE_CLASS_TEXT && variation !in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
        )
        suggestionsOn = textMode &&
            Prefs.suggestions(this) &&
            (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0

        mayLearn = (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
        kv.secretField = isPasswordField(inputType)
        kv.applyPrefs()
        kv.showMic = findVoiceIme() != null
        undo = null
        kv.layer = when (cls) {
            InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME -> Layer.NUMBERS
            else -> Layer.LETTERS
        }

        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val label = info.actionLabel?.toString() ?: when {
            returnActsAsEnter(info) -> "return"
            action == EditorInfo.IME_ACTION_GO -> "go"
            action == EditorInfo.IME_ACTION_SEARCH -> "search"
            action == EditorInfo.IME_ACTION_SEND -> "send"
            action == EditorInfo.IME_ACTION_NEXT -> "next"
            action == EditorInfo.IME_ACTION_DONE -> "done"
            action == EditorInfo.IME_ACTION_PREVIOUS -> "prev"
            else -> "return"
        }
        kv.setReturnKey(label)

        shift = Shift.OFF
        refreshShift()
        refreshSuggestions()
    }

    private fun returnActsAsEnter(info: EditorInfo): Boolean {
        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        return (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0 ||
            action == EditorInfo.IME_ACTION_NONE ||
            action == EditorInfo.IME_ACTION_UNSPECIFIED
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        refreshShift()
        refreshSuggestions()
    }

    // --- shift / auto-capitalisation -------------------------------------------------------

    private fun refreshShift() {
        if (!::kv.isInitialized) return
        if (shift != Shift.CAPS) {
            val caps = if (Prefs.autoCap(this)) currentInputConnection?.getCursorCapsMode(inputType) ?: 0 else 0
            shift = if (caps != 0) Shift.ON else Shift.OFF
        }
        kv.shift = shift
    }

    override fun onShift() {
        val now = SystemClock.uptimeMillis()
        shift = when {
            shift == Shift.ON && now - lastShiftTap < 350 -> Shift.CAPS
            shift == Shift.OFF -> Shift.ON
            else -> Shift.OFF
        }
        lastShiftTap = now
        kv.shift = shift
    }

    // --- typing ----------------------------------------------------------------------------

    override fun onText(text: String) {
        val ic = currentInputConnection ?: return
        var out = text
        if (textMode && text.length == 1) {
            if (text[0] in ".,!?;:") {
                tryAutoCorrect()
                learnBefore()
            }
            if (Prefs.smartPunct(this)) out = smartPunctuation(ic, text)
        }
        undo = null
        ic.commitText(out, 1)
        if (shift == Shift.ON) shift = Shift.OFF
        refreshShift()
        refreshSuggestions()
    }

    /** Curly quotes and em-dashes, chosen from what comes before the cursor. */
    private fun smartPunctuation(ic: android.view.inputmethod.InputConnection, text: String): String {
        val prev = ic.getTextBeforeCursor(1, 0)?.firstOrNull()
        val opening = prev == null || prev.isWhitespace() || prev in "([{\u2014\u2013-\u201C\u2018"
        return when (text) {
            "\"" -> if (opening) "\u201C" else "\u201D"
            "'" -> if (opening) "\u2018" else "\u2019"
            "-" -> if (prev == '-') { ic.deleteSurroundingText(1, 0); "\u2014" } else text
            else -> text
        }
    }

    /** Replaces the word before the cursor if it is a known typo or shortcut. Returns what changed, or null. */
    private fun tryAutoCorrect(): Pair<String, String>? {
        if (!textMode || !Prefs.autoCorrect(this)) return null
        val ic = currentInputConnection ?: return null
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        val word = before.takeLastWhile(::isWordChar)
        if (word.isEmpty() || word.lowercase() in rejected) return null
        val trimmed = before.dropLast(word.length).trimEnd()
        val sentenceStart = trimmed.isEmpty() || trimmed.last() in ".!?\n"
        val prev = previousWord(before.dropLast(word.length))
        var fixed = AutoCorrect.fix(word)
            ?: Casing.fix(word)
            ?: Spelling.contextFix(word, sentenceStart, prev)
            ?: Spelling.correct(word, sentenceStart, prev)
            ?: return null
        if (Prefs.smartPunct(this)) fixed = fixed.replace('\'', '\u2019')
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(fixed, 1)
        return word to fixed
    }

    override fun onDelete() {
        val ic = currentInputConnection
        val u = undo
        undo = null
        // Backspace right after an auto-correction puts back exactly what was typed.
        if (ic != null && u != null && ic.getTextBeforeCursor(u.second.length + 1, 0)?.toString() == u.second + " ") {
            ic.deleteSurroundingText(u.second.length + 1, 0)
            ic.commitText(u.first, 1)
            rejected.add(u.first.lowercase())
            return
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            return
        }
        val before = ic.getTextBeforeCursor(60, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        val trimmed = before.trimEnd()
        val n = (before.length - trimmed.length) + trimmed.takeLastWhile { !it.isWhitespace() }.length
        ic.deleteSurroundingText(n.coerceAtLeast(1), 0)
    }

    override fun onSpace() {
        val ic = currentInputConnection ?: return
        val now = SystemClock.uptimeMillis()
        val corrected = tryAutoCorrect()
        learnBefore()
        val before = ic.getTextBeforeCursor(2, 0)
        val doublePeriod = textMode && Prefs.doubleSpacePeriod(this) &&
            now - lastSpaceTime < 500 && before?.length == 2 &&
            before[1] == ' ' && before[0].isLetterOrDigit()
        if (doublePeriod) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
        } else {
            ic.commitText(" ", 1)
        }
        lastSpaceTime = now
        undo = corrected
        refreshShift()
        refreshSuggestions()
    }

    override fun onReturn() {
        val info = currentInputEditorInfo
        val ic = currentInputConnection ?: return
        tryAutoCorrect()
        learnBefore()
        undo = null
        if (info == null || returnActsAsEnter(info)) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        } else {
            ic.performEditorAction(info.imeOptions and EditorInfo.IME_MASK_ACTION)
        }
    }

    override fun onCursorMove(steps: Int) {
        val code = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
    }

    /** Another enabled keyboard that offers voice input (e.g. Google Voice Typing), if there is one. */
    private fun findVoiceIme(): Pair<InputMethodInfo, InputMethodSubtype?>? {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        for (info in imm.enabledInputMethodList) {
            if (info.packageName == packageName) continue
            val voice = imm.getEnabledInputMethodSubtypeList(info, true).firstOrNull { it.mode == "voice" }
            if (voice != null) return info to voice
            if (info.id.contains("voice", ignoreCase = true)) return info to null
        }
        return null
    }

    override fun onMic() {
        val (info, subtype) = findVoiceIme() ?: return
        try {
            if (subtype != null) switchInputMethod(info.id, subtype) else switchInputMethod(info.id)
        } catch (e: RuntimeException) {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
    }

    override fun onGlobeLong() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    // --- suggestions -----------------------------------------------------------------------

    private fun refreshSuggestions() {
        if (!::kv.isInitialized) return
        if (!suggestionsOn) {
            currentWord = ""
            suggestions = emptyList()
        } else {
            val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString().orEmpty()
            currentWord = before.takeLastWhile(::isWordChar)
            prevWord = previousWord(before.dropLast(currentWord.length))
            if (SpellConfig.useSystem && mayLearn && currentWord.length >= 3) Speller.request(currentWord)
            suggestions = Suggestions.forWord(currentWord, prevWord)
        }
        kv.suggestions = suggestions.map { it.label }
    }

    override fun onSuggestion(index: Int) {
        val s = suggestions.getOrNull(index) ?: return
        if (s.text.isEmpty()) return
        val ic = currentInputConnection ?: return
        if (currentWord.isNotEmpty()) ic.deleteSurroundingText(currentWord.length, 0)
        val inserted = if (Prefs.smartPunct(this)) s.text.replace('\'', '\u2019') else s.text
        ic.commitText(inserted + " ", 1)
        if (suggestionsOn && mayLearn && Prefs.learn(this)) Learner.learn(prevWord, s.text)
        lastSpaceTime = 0
        refreshShift()
        refreshSuggestions()
    }

    // --- learning --------------------------------------------------------------------------

    private fun isWordChar(c: Char) = c.isLetter() || c == '\'' || c == '\u2019'

    /** The word before [rest] (the text preceding the current word), or "" at the start of a sentence. */
    private fun previousWord(rest: String): String =
        if (rest.isNotEmpty() && rest.last().isWhitespace()) {
            rest.trimEnd().takeLastWhile(::isWordChar).lowercase().replace('\u2019', '\'')
        } else {
            ""
        }

    /** Records the word just finished, and the word before it. Skipped in password, email and URL fields, and where the app asks for no personalised learning. */
    private fun learnBefore() {
        if (!suggestionsOn || !mayLearn || !Prefs.learn(this)) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(60, 0)?.toString().orEmpty()
        val word = before.takeLastWhile(::isWordChar)
        if (word.length < 2) return
        val rest = before.dropLast(word.length)
        val trimmed = rest.trimEnd()
        val sentenceStart = trimmed.isEmpty() || trimmed.last() in ".!?\n"
        // A capital that is only there because the sentence started is not part of the word.
        val plainCapital = word[0].isUpperCase() && word.drop(1).all { !it.isUpperCase() } &&
            !word.startsWith("I'") && !word.startsWith("I\u2019")
        Learner.learn(previousWord(rest), if (sentenceStart && plainCapital) word.lowercase() else word)
    }
}
