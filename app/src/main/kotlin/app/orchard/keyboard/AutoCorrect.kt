package app.orchard.keyboard

/** Small typo/shortcut table. Intentionally conservative: only fixes things that are almost never intended. */
object AutoCorrect {
    private val map = mapOf(
        "i" to "I", "i'm" to "I'm", "i'll" to "I'll", "i've" to "I've", "i'd" to "I'd",
        "im" to "I'm", "ive" to "I've",
        "dont" to "don't", "cant" to "can't", "wont" to "won't", "didnt" to "didn't",
        "doesnt" to "doesn't", "isnt" to "isn't", "wasnt" to "wasn't", "couldnt" to "couldn't",
        "wouldnt" to "wouldn't", "shouldnt" to "shouldn't", "havent" to "haven't", "hasnt" to "hasn't",
        "arent" to "aren't", "werent" to "weren't", "youre" to "you're", "theyre" to "they're",
        "thats" to "that's", "whats" to "what's",
        "teh" to "the", "adn" to "and", "taht" to "that", "thier" to "their", "recieve" to "receive",
        "definately" to "definitely", "seperate" to "separate", "occured" to "occurred", "untill" to "until",
        "wierd" to "weird", "becuase" to "because", "beleive" to "believe", "freind" to "friend",
        "realy" to "really", "tommorow" to "tomorrow", "tomorow" to "tomorrow", "alot" to "a lot",
        "omw" to "On my way!",
    )

    /** The corrected form of [word], or null when it should be left alone. */
    fun fix(word: String): String? {
        val w = word.replace('’', '\'')
        val replacement = map[w.lowercase()] ?: return null
        val cased = when {
            replacement[0].isUpperCase() -> replacement
            w.length > 1 && w.all { it.isUpperCase() || it == '\'' } && !replacement.contains(' ') -> replacement.uppercase()
            w[0].isUpperCase() -> replacement.replaceFirstChar { it.uppercase() }
            else -> replacement
        }
        return if (cased == w) null else cased
    }
}
