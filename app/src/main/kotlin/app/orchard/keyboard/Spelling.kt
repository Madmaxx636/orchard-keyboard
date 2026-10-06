package app.orchard.keyboard

import android.content.Context

/**
 * Fixes misspellings that are one edit away from a common word.
 *
 * Words are only changed when they are not in the big dictionary (assets/dictionary.txt) and not something the
 * user has taught the keyboard; the replacement is the most frequent word in assets/words.txt one edit away.
 */
object Spelling {
    private const val MIN_LENGTH = 5
    private const val MAX_LENGTH = 20

    @Volatile private var rank: Map<String, Int> = emptyMap()
    @Volatile private var known: Set<String> = emptySet()

    /** Loads both lists once, off the main thread. Nothing is corrected until it has finished. */
    fun init(context: Context) {
        if (known.isNotEmpty()) return
        val app = context.applicationContext
        Thread {
            val r = HashMap<String, Int>()
            app.assets.open("words.txt").bufferedReader().useLines { lines ->
                lines.forEachIndexed { i, w -> r.putIfAbsent(w.trim(), i) }
            }
            val k = HashSet<String>(100_000)
            app.assets.open("dictionary.txt").bufferedReader().useLines { lines -> lines.forEach { k.add(it.trim()) } }
            rank = r
            known = k   // assigned last: its being non-empty is the "ready" signal
        }.start()
    }

    private fun isKnown(lower: String) = lower in known || lower in rank || Learner.contains(lower)

    /**
     * The corrected spelling of [word], or null to leave it alone.
     * [allowCapital] says whether a leading capital may be ordinary (sentence start) rather than a name.
     */
    fun correct(word: String, allowCapital: Boolean): String? {
        if (known.isEmpty()) return null
        if (word.length !in MIN_LENGTH..MAX_LENGTH) return null
        val lower = word.lowercase()
        if (!lower.all { it in 'a'..'z' }) return null              // apostrophes, accents, digits
        if (word.drop(1).any { it.isUpperCase() }) return null      // ALL CAPS and camelCase
        val capitalized = word[0].isUpperCase()
        if (capitalized && !allowCapital) return null               // mid-sentence capital: probably a name
        if (isKnown(lower)) return null

        // The system spell checker (Google edition only) may know fixes our own lists cannot, e.g. "definatly".
        Speller.lookup(word)?.let { s ->
            val ok = s.isNotEmpty() && s.none { it.isWhitespace() } && s[0].lowercaseChar() == lower[0] &&
                kotlin.math.abs(s.length - word.length) <= 3
            if (ok) return if (capitalized) s.replaceFirstChar { it.uppercase() } else s
        }

        // Typos rarely change the first letter, and requiring it keeps false positives down.
        val best = edits(lower)
            .filter { it[0] == lower[0] }
            .mapNotNull { c -> rank[c]?.let { c to it } }
            .minByOrNull { it.second }
            ?.first ?: return null
        return if (capitalized) best.replaceFirstChar { it.uppercase() } else best
    }

    /** Every string one deletion, swap, replacement or insertion away from [w]. */
    private fun edits(w: String): Set<String> {
        val out = HashSet<String>()
        for (i in w.indices) out += w.removeRange(i, i + 1)
        for (i in 0 until w.length - 1) {
            out += w.substring(0, i) + w[i + 1] + w[i] + w.substring(i + 2)
        }
        for (i in w.indices) for (c in 'a'..'z') if (c != w[i]) out += w.substring(0, i) + c + w.substring(i + 1)
        for (i in 0..w.length) for (c in 'a'..'z') out += w.substring(0, i) + c + w.substring(i)
        return out
    }
}
