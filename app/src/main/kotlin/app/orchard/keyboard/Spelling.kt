package app.orchard.keyboard

import kotlin.math.abs
import kotlin.math.ln

/**
 * Fixes misspellings that are one or two edits away from a common word, as the settings in [SpellConfig] allow.
 *
 * Words are only changed when they are not in the big dictionary and not something the user has taught the
 * keyboard.
 */
object Spelling {
    private const val MAX_LENGTH = 20

    private fun isKnown(lower: String) = WordLists.contains(lower) || Learner.contains(lower)

    /** The fix to apply to a finished word, or null to leave it alone. Off when "fix typos" is off. */
    fun correct(word: String, allowCapital: Boolean, prev: String = ""): String? =
        if (SpellConfig.fixTypos) find(word, allowCapital, prev) else null

    /** The fix to show in the suggestion bar while typing. Off when "show spelling fix in the bar" is off. */
    fun suggest(word: String, allowCapital: Boolean, prev: String = ""): String? =
        if (SpellConfig.suggestInBar) find(word, allowCapital, prev) else null

    /**
     * The corrected spelling of [word], or null to leave it alone.
     * [allowCapital] says whether a leading capital may be ordinary (sentence start) rather than a name.
     */
    private fun find(word: String, allowCapital: Boolean, prev: String): String? {
        if (!WordLists.ready) return null
        val strength = SpellConfig.strength
        if (word.length !in strength.minLength..MAX_LENGTH) return null
        val lower = word.lowercase()
        if (!lower.all { it in 'a'..'z' }) return null              // apostrophes, accents, digits
        if (word.drop(1).any { it.isUpperCase() }) return null      // ALL CAPS and camelCase
        val capitalized = word[0].isUpperCase()
        if (capitalized && !allowCapital && SpellConfig.keepNames) return null   // mid-sentence capital: probably a name
        if (isKnown(lower)) return null

        // The system spell checker (Google edition only) may know fixes our own lists cannot.
        if (SpellConfig.useSystem) {
            Speller.lookup(word)?.let { s ->
                val ok = s.isNotEmpty() && s.none { it.isWhitespace() } && s[0].lowercaseChar() == lower[0] &&
                    abs(s.length - word.length) <= 3
                if (ok) return if (capitalized) s.replaceFirstChar { it.uppercase() } else s
            }
        }

        val best = nearest(lower, prev) ?: return null
        return if (capitalized) best.replaceFirstChar { it.uppercase() } else best
    }

    /**
     * The best common word within two edits of [lower]: same first letter (typos rarely change it), then
     * fewest edits, then most frequent (and, if [prev] is known, likelier after it). A second edit costs as much as a word 16 times rarer, so a one-edit
     * fix wins unless a two-edit one is far more common. Two edits are only allowed for longer words.
     */
    private fun nearest(lower: String, prev: String): String? {
        val pool = WordLists.pool(lower[0]) ?: return null
        val strength = SpellConfig.strength
        val maxEdits = if (lower.length >= strength.twoEditsFrom) 2 else 1
        val likelyNext = WordLists.nextWords(prev)
        var best: String? = null
        var bestCost = Double.MAX_VALUE
        for (i in pool.words.indices) {
            val c = pool.words[i]
            if (abs(c.length - lower.length) > maxEdits) continue
            val d = editDistance(lower, c, maxEdits)
            if (d == 0 || d > maxEdits) continue
            // A word that often follows the previous word is worth as much as one 8 times more common.
            val context = if (c in likelyNext) CONTEXT_BONUS else 0.0
            val cost = d * strength.editCost + ln(pool.ranks[i] + 2.0) / LN2 - context
            if (cost < bestCost) {
                bestCost = cost
                best = c
            }
        }
        return best
    }

    private const val CONTEXT_BONUS = 3.0
    private val LN2 = ln(2.0)
}

/**
 * Edit distance counting insert, delete, replace and swap-of-neighbours as one edit each.
 * Returns [max] + 1 as soon as it is certain the distance exceeds [max].
 */
internal fun editDistance(a: String, b: String, max: Int): Int {
    if (abs(a.length - b.length) > max) return max + 1
    val prev2 = IntArray(b.length + 1)
    var prev = IntArray(b.length + 1) { it }
    var cur = IntArray(b.length + 1)
    var older = prev2
    for (i in 1..a.length) {
        cur[0] = i
        var rowMin = cur[0]
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var v = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, older[j - 2] + 1)
            cur[j] = v
            if (v < rowMin) rowMin = v
        }
        if (rowMin > max) return max + 1
        val t = older
        older = prev
        prev = cur
        cur = t
    }
    return prev[b.length]
}
