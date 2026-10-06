package app.orchard.keyboard

import android.content.Context

data class Suggestion(val label: String, val text: String)

/**
 * Prefix completion from a bundled list of the 20,000 most common English words, most frequent first
 * (assets/words.txt, from the google-10000-english project).
 */
object Suggestions {
    @Volatile private var words: List<String> = emptyList()

    /** Loads the word list once, off the main thread. Until it finishes, only the literal word is offered. */
    fun init(context: Context) {
        if (words.isNotEmpty()) return
        val app = context.applicationContext
        Thread {
            words = app.assets.open("words.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim() }
                    .filter { it.length > 1 || it == "a" || it == "i" }
                    .toList()
            }
        }.start()
    }

    fun forWord(word: String, prev: String): List<Suggestion> {
        if (word.isEmpty()) {
            val defaults = listOf("I", "The", "I'm")
            return (Learner.next(prev, 3) + defaults)
                .distinctBy { it.lowercase() }
                .take(3)
                .map { Suggestion(it, it) }
        }
        val lower = word.lowercase()
        val base = words.asSequence()
            .filter { it.length > lower.length && it.startsWith(lower, ignoreCase = true) }
            .take(2)
            .toList()
        // Words you type yourself come first, then the general list. iOS puts the best guess in the middle slot.
        var matches = (Learner.completions(word, 2) + base)
            .distinctBy { it.lowercase() }
            .take(2)
            .map { matchCase(word, it) }
        // Nothing starts with what was typed, so offer the spelling fix in the middle slot instead.
        if (matches.isEmpty()) matches = listOfNotNull(Spelling.correct(word, allowCapital = true))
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
