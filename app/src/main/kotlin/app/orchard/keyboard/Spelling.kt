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
    private const val UNRANKED = 60_000

    private fun isKnown(lower: String) = WordLists.contains(lower) || Learner.contains(lower)

    /** The fix to apply to a finished word, or null to leave it alone. Off when "fix typos" is off. */
    fun correct(word: String, allowCapital: Boolean, prev: String = ""): String? =
        if (SpellConfig.fixTypos) find(word, allowCapital, prev) else null

    /** The fix to show in the suggestion bar while typing. Off when "show spelling fix in the bar" is off. */
    fun suggest(word: String, allowCapital: Boolean, prev: String = ""): String? =
        if (SpellConfig.suggestInBar) find(word, allowCapital, prev) else null

    /**
     * Fixes a word that is wrong for what comes before it, even if it is a real word: "teat" after "a" becomes "test",
     * and "ia" after "this" becomes "is". It only acts when all of these hold, so ordinary words are safe:
     * the pair "[prev] [word]" never occurs in ordinary text; a word one edit away does occur after [prev];
     * and that word is at least [SpellConfig.Strength.contextRatio] times more common than the typed one.
     * Off when "fix wrong words using context" is off. The typed word must itself be rare (see
     * [SpellConfig.Strength.contextFloor]), and a missing or extra last letter is ignored, because that is usually a
     * different form of a real word ("owns", "executables"), not a slip.
     */
    fun contextFix(word: String, allowCapital: Boolean, prev: String): String? {
        if (!SpellConfig.useContext || prev.isEmpty() || !WordLists.ready) return null
        val lower = word.lowercase()
        if (word.length !in 2..MAX_LENGTH || !lower.all { it in 'a'..'z' }) return null
        if (word.drop(1).any { it.isUpperCase() }) return null
        val capitalized = word[0].isUpperCase()
        if (capitalized && !allowCapital && SpellConfig.keepNames) return null
        if (Learner.contains(lower)) return null                  // the user has taught the keyboard this word
        if (WordLists.pairLevel(prev, lower) > 0) return null     // this pair is normal, leave it
        val pool = WordLists.pool(lower[0]) ?: return null
        val ratio = SpellConfig.strength.contextRatio
        // Words outside the commonest 50,000 count as rare, but not as infinitely rare: valid rare words are everywhere.
        val typedRank = WordLists.rank(lower) ?: UNRANKED
        if (typedRank < SpellConfig.strength.contextFloor) return null   // a common word: never second-guess it
        var best: String? = null
        var bestLevel = 0
        var bestRank = Int.MAX_VALUE
        for (i in pool.words.indices) {
            val c = pool.words[i]
            if (c == lower || abs(c.length - lower.length) > 1) continue
            val rank = pool.ranks[i]
            if (typedRank < ratio.toLong() * (rank + 1)) continue   // not enough more common than what was typed
            if (editDistance(lower, c, 1) != 1) continue
            val plausibility = typoPlausibility(lower, c)
            if (plausibility < 0) continue                            // not a slip a finger would make
            val level = WordLists.pairLevel(prev, c)
            if (level == 0) continue                                  // does not fit after the previous word either
            val score = level + plausibility
            if (score > bestLevel || (score == bestLevel && rank < bestRank)) {
                best = c
                bestLevel = score
                bestRank = rank
            }
        }
        val fix = best ?: return null
        return if (capitalized) fix.replaceFirstChar { it.uppercase() } else fix
    }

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
            if (isInflection(lower, c)) continue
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

    private val suffixes = setOf("s", "es", "d", "ed", "ing", "er", "ers", "ly")

    /** Whether [typed] is just [base] plus an ending ("executables" / "executable"): a real form, not a slip. */
    private fun isInflection(typed: String, base: String) =
        typed.length > base.length && typed.startsWith(base) && typed.substring(base.length) in suffixes
    private val LN2 = ln(2.0)
}

/**
 * How plausible it is that [typed] is [intended] mistyped, for words one edit apart: -1 if a finger would not make
 * that slip (a substitution between keys that are not neighbours, e.g. t for m), otherwise a bonus to add to a
 * candidate's score (larger = more likely): neighbouring-key substitutions and swapped letters beat a missing or extra letter.
 */
internal fun typoPlausibility(typed: String, intended: String): Int {
    if (typed.length != intended.length) {
        // A missing or extra letter. At the very end it is usually a real inflection (own/owns, then/the), so skip it.
        val shorter = if (typed.length < intended.length) typed else intended
        val at = shorter.indices.firstOrNull { typed[it] != intended[it] } ?: shorter.length
        return if (at >= shorter.length) -1 else 0
    }
    val i = typed.indices.firstOrNull { typed[it] != intended[it] } ?: return -1
    val rest = i + 1
    if (typed.substring(rest) == intended.substring(rest)) {
        return if (keysAreNeighbours(typed[i], intended[i])) 4 else -1
    }
    val swapped = rest < typed.length && typed[i] == intended[rest] && typed[rest] == intended[i] &&
        typed.substring(rest + 1) == intended.substring(rest + 1)
    return if (swapped) 2 else -1
}

private val keyRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

/** Whether two letters sit next to each other on a QWERTY keyboard (the rows are staggered by half a key). */
internal fun keysAreNeighbours(a: Char, b: Char): Boolean {
    fun x(c: Char): Double? {
        for ((row, letters) in keyRows.withIndex()) {
            val col = letters.indexOf(c)
            if (col >= 0) return col + row * 0.5
        }
        return null
    }
    fun y(c: Char) = keyRows.indexOfFirst { c in it }
    val xa = x(a) ?: return false
    val xb = x(b) ?: return false
    return a != b && abs(y(a) - y(b)) <= 1 && abs(xa - xb) <= 1.0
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
