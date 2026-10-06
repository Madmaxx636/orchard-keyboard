package app.orchard.keyboard

data class Suggestion(val label: String, val text: String)

/** Prefix completion from the bundled frequency-ordered word list, plus what the user has typed ([Learner]). */
object Suggestions {
    fun forWord(word: String, prev: String): List<Suggestion> {
        if (word.isEmpty()) {
            val defaults = listOf("I", "The", "I'm")
            return (Learner.next(prev, 3) + WordLists.nextWords(prev) + defaults)
                .distinctBy { it.lowercase() }
                .take(3)
                .map { Suggestion(it, it) }
        }
        val lower = word.lowercase()
        val likely = WordLists.nextWords(prev)
        val base = WordLists.frequent.asSequence()
            .filter { it.length > lower.length && it.startsWith(lower, ignoreCase = true) }
            .take(30)
            .toList()
            .sortedByDescending { it in likely }   // stable: words that often follow the previous word come first
            .take(2)
        // Words you type yourself come first, then the general list. iOS puts the best guess in the middle slot.
        var matches = (Learner.completions(word, 2) + base)
            .distinctBy { it.lowercase() }
            .take(2)
            .map { matchCase(word, it) }
        // Rarer words that are not in the frequency list still complete, straight from the full dictionary.
        if (matches.size < 2) {
            val more = WordLists.dictionaryCompletions(lower, 2)
                .map { matchCase(word, it) }
            matches = (matches + more).distinctBy { it.lowercase() }.take(2)
        }
        // Nothing starts with what was typed, so offer the spelling fix in the middle slot instead.
        if (matches.isEmpty()) matches = listOfNotNull(Spelling.correct(word, allowCapital = true, prev = prev))
        val out = mutableListOf(Suggestion("\"$word\"", word))
        matches.forEach { out += Suggestion(it, it) }
        while (out.size < 3) out += Suggestion("", "")
        return out
    }

    private fun matchCase(typed: String, candidate: String): String = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> candidate.uppercase()
        typed.first().isUpperCase() -> candidate.replaceFirstChar { it.uppercase() }
        else -> candidate
    }
}
