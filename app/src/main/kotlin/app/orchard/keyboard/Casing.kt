package app.orchard.keyboard

import android.content.Context

/**
 * Words that have a fixed capitalisation: brands (YouTube, iPhone), acronyms (USB, GPS), days, months, languages,
 * countries and big cities, plus names that are not ordinary words (Ouagadougou). Used to fix a word you typed in
 * lowercase and to show the right capitals in the suggestion bar.
 *
 * Words that are also everyday words (apple, windows, march, ram) are left out on purpose, because the keyboard cannot
 * tell which one you meant. Backspace right after a fix puts back what you typed.
 */
object Casing {
    @Volatile private var table: Map<String, String> = emptyMap()

    fun init(context: Context) {
        if (table.isNotEmpty()) return
        val app = context.applicationContext
        Thread {
            app.assets.open("casing.txt").bufferedReader().useLines { setData(it.toList()) }
        }.start()
    }

    /** Lines are "lowercase<TAB>Cased"; lines starting with # are comments. Also used by tests. */
    internal fun setData(lines: List<String>) {
        val m = HashMap<String, String>()
        for (l in lines) {
            if (l.startsWith("#")) continue
            val p = l.split('\t')
            if (p.size == 2 && p[0].isNotEmpty()) m[p[0]] = p[1]
        }
        table = m
    }

    /** The proper form of a lowercase word, or null if it has none. */
    fun cased(lower: String): String? =
        table[lower] ?: if (WordLists.isNameOnly(lower)) lower.replaceFirstChar { it.uppercase() } else null

    /**
     * What [word] should be rewritten to, or null to leave it. Only a word typed in lowercase (or with just its first
     * letter capital, which is what automatic capitalisation gives) is touched; ALL CAPS and mixed case are yours.
     */
    fun fix(word: String): String? {
        if (word.length < 2) return null
        val key = word.lowercase()
        if (word != key && word != key.replaceFirstChar { it.uppercase() }) return null
        val target = cased(key) ?: return null
        return if (target == word) null else target
    }
}
