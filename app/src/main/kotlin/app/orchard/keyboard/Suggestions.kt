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
        // A word started with a capital may be a name or a place: complete from those lists (typed in lowercase they stay out of the way).
        if (matches.size < 2 && word.first().isUpperCase() && word.length >= 2) {
            val more = WordLists.nameCompletions(lower, 2).map { matchCase(word, it) }
            matches = (matches + more).distinctBy { it.lowercase() }.take(2)
        }
        // Rarer words that are not in the frequency list still complete, straight from the full dictionary.
        if (matches.size < 2) {
            val more = WordLists.dictionaryCompletions(lower, 2)
                .map { matchCase(word, it) }
            matches = (matches + more).distinctBy { it.lowercase() }.take(2)
        }
        // Nothing starts with what was typed, so offer fixes instead: the system checker's own suggestions (if its
        // switch is on) and our own spelling fix.
        if (matches.isEmpty()) {
            val system = if (SpellConfig.useSystem && SpellConfig.suggestInBar) {
                Speller.suggestions(word)
                    .filter { s -> s.isNotEmpty() && s.all { it.isLetter() || it == '\'' } && !s.equals(word, ignoreCase = true) }
                    .map { matchCase(word, it) }
            } else {
                emptyList()
            }
            // The correction table runs first when you press space, so its answer goes first here too.
            val table = AutoCorrect.fix(word)?.takeIf { f -> f.all { it.isLetter() || it == '\'' } }
            matches = (listOfNotNull(table) + system + listOfNotNull(Spelling.suggest(word, allowCapital = true, prev = prev)))
                .distinctBy { it.lowercase() }
                .take(2)
        }
        // A fix the keyboard would apply on space goes first, so you can see what is about to change.
        if (SpellConfig.suggestInBar) {
            Spelling.contextFix(word, allowCapital = true, prev = prev)?.let { fix ->
                matches = (listOf(fix) + matches).distinctBy { it.lowercase() }.take(2)
            }
        }
        val out = mutableListOf(Suggestion("\"$word\"", word))
        matches.forEach { out += Suggestion(it, it) }
        while (out.size < 3) out += Suggestion("", "")
        return out
    }

    private fun matchCase(typed: String, candidate: String): String = when {
        !(typed.length > 1 && typed.all { it.isUpperCase() }) && Casing.cased(candidate.lowercase()) != null -> Casing.cased(candidate.lowercase())!!
        typed.length > 1 && typed.all { it.isUpperCase() } -> candidate.uppercase()
        typed.first().isUpperCase() -> candidate.replaceFirstChar { it.uppercase() }
        else -> candidate
    }
}
