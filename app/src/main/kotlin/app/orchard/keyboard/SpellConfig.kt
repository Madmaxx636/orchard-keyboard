package app.orchard.keyboard

import android.content.Context

/** The user's spelling settings, read from [Prefs] by [load] and consulted by the spelling code. */
object SpellConfig {
    /** How willing the keyboard is to change a word you typed. */
    enum class Strength(val minLength: Int, val twoEditsFrom: Int, val editCost: Double, val contextRatio: Int, val contextFloor: Int) {
        CAREFUL(6, Int.MAX_VALUE, 4.0, 50, 6000),   // only words of 6+ letters, one edit away
        BALANCED(5, 7, 4.0, 20, 2500),              // 5+ letters; two edits only for 7+ letters
        EAGER(4, 5, 3.0, 8, 1000),                 // 4+ letters; two edits from 5+ letters, and a second edit costs less
    }

    @Volatile var fixTypos = true            // fix unknown words using the word lists
    @Volatile var knownMisspellings = true   // fix known misspellings and contractions ("recieve", "dont")
    @Volatile var shortcuts = true           // text shortcuts ("omw")
    @Volatile var useContext = true          // fix wrong-but-real words by the word before them (teat -> test)
    @Volatile var strength = Strength.BALANCED
    @Volatile var keepNames = true           // leave capitalised mid-sentence words alone
    @Volatile var suggestInBar = true        // show a spelling fix in the suggestion bar
    @Volatile var useSystem = true           // Google edition: also ask the system spell checker

    fun load(c: Context) {
        fixTypos = Prefs.spellFix(c)
        knownMisspellings = Prefs.fixMisspellings(c)
        shortcuts = Prefs.shortcuts(c)
        useContext = Prefs.spellContext(c)
        strength = Strength.entries[Prefs.spellStrength(c).coerceIn(0, Strength.entries.size - 1)]
        keepNames = Prefs.spellNames(c)
        suggestInBar = Prefs.spellBar(c)
        useSystem = Prefs.spellSystem(c)
    }
}
