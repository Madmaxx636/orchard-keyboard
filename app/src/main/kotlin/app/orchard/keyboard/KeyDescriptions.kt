package app.orchard.keyboard

/** What a screen reader says for each key, in words ("period", not "."). Kept apart from the view so it can be tested. */
object KeyDescriptions {
    private val names = mapOf(
        '.' to "period", ',' to "comma", '?' to "question mark", '!' to "exclamation mark", '\'' to "apostrophe",
        '"' to "quotation mark", '-' to "hyphen", '/' to "slash", ':' to "colon", ';' to "semicolon",
        '(' to "left parenthesis", ')' to "right parenthesis", '$' to "dollar sign", '&' to "ampersand", '@' to "at sign",
        '#' to "number sign", '%' to "percent sign", '^' to "caret", '*' to "asterisk", '+' to "plus", '=' to "equals",
        '_' to "underscore", '\\' to "backslash", '|' to "vertical bar", '~' to "tilde", '<' to "less than",
        '>' to "greater than", '[' to "left bracket", ']' to "right bracket", '{' to "left brace", '}' to "right brace",
        '€' to "euro sign", '£' to "pound sign", '¥' to "yen sign", '•' to "bullet",
    )

    /** The names of the emoji panel's tabs, in the order of [Emojis.tabIcons]. */
    val emojiTabs = listOf(
        "Recent emoji", "Faces", "Hands and people", "Animals and nature", "Food and drink",
        "Activities and travel", "Objects", "Symbols", "Flags",
    )

    fun forKey(key: Key, shift: Shift, layer: Layer, returnLabel: String): String = when (key.type) {
        KeyType.CHAR -> forCharacter(key.label, shift, layer)
        KeyType.SHIFT -> when (shift) {
            Shift.OFF -> "shift"
            Shift.ON -> "shift, on"
            Shift.CAPS -> "caps lock, on"
        }
        KeyType.DELETE -> "delete"
        KeyType.MODE_NUM -> "numbers"
        KeyType.MODE_SYM -> "more symbols"
        KeyType.MODE_ABC -> "letters"
        KeyType.EMOJI -> "emoji"
        KeyType.SPACE -> "space"
        KeyType.RETURN -> if (returnLabel == "prev") "previous" else returnLabel
    }

    fun forCharacter(label: String, shift: Shift, layer: Layer): String {
        if (label.length != 1) return label
        val c = label[0]
        names[c]?.let { return it }
        return if (c.isLetter() && shift != Shift.OFF && layer == Layer.LETTERS) "capital ${c.uppercaseChar()}" else label
    }

    /** What to say for the suggestion in a slot. The first one, in quotes, is the word as typed. */
    fun forSuggestion(text: String): String =
        if (text.length >= 2 && text.startsWith("\"") && text.endsWith("\"")) "keep ${text.trim('"')} as typed" else text
}
