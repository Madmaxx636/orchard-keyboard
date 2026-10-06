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

    fun forWord(word: String): List<Suggestion> {
        if (word.isEmpty()) {
            return listOf(Suggestion("I", "I"), Suggestion("The", "The"), Suggestion("I'm", "I'm"))
        }
        val lower = word.lowercase()
        val matches = words.asSequence()
            .filter { it.length > lower.length && it.startsWith(lower, ignoreCase = true) }
            .map { matchCase(word, it) }
            .take(2)
            .toList()
        val literal = Suggestion("\"$word\"", word)
        val out = mutableListOf(literal)
        // iOS puts the best completion in the middle slot.
        matches.forEach { out += Suggestion(it, it) }
        while (out.size < 3) out += Suggestion("", "")
        return if (matches.isNotEmpty()) listOf(out[0], out[1], out[2]) else out
    }

    private fun matchCase(typed: String, candidate: String): String = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> candidate.uppercase()
        typed.first().isUpperCase() -> candidate.replaceFirstChar { it.uppercase() }
        else -> candidate
    }
}
