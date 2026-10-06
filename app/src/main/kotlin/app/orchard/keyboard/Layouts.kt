package app.orchard.keyboard

enum class Layer { LETTERS, NUMBERS, SYMBOLS, EMOJI }

enum class Shift { OFF, ON, CAPS }

enum class KeyType { CHAR, SHIFT, DELETE, MODE_NUM, MODE_SYM, MODE_ABC, GLOBE, EMOJI, SPACE, RETURN }

class Key(val type: KeyType, val label: String = "", val weight: Float = 1f) {
    val rect = android.graphics.RectF()
    val special get() = type != KeyType.CHAR && type != KeyType.SPACE
}

object Layouts {
    private fun chars(s: String, weight: Float = 1f) = s.map { Key(KeyType.CHAR, it.toString(), weight) }

    private fun bottomRow(mode: Key, showGlobe: Boolean): List<Key> =
        if (showGlobe) {
            listOf(
                mode,
                Key(KeyType.EMOJI, weight = 1.1f),
                Key(KeyType.GLOBE, weight = 1.1f),
                Key(KeyType.SPACE, "space", 4.4f),
                Key(KeyType.RETURN, "return", 2.2f),
            )
        } else {
            listOf(
                mode,
                Key(KeyType.EMOJI, weight = 1.3f),
                Key(KeyType.SPACE, "space", 5.1f),
                Key(KeyType.RETURN, "return", 2.3f),
            )
        }

    fun build(layer: Layer, showGlobe: Boolean): List<List<Key>> = when (layer) {
        Layer.LETTERS, Layer.EMOJI -> listOf(
            chars("qwertyuiop"),
            chars("asdfghjkl"),
            listOf(Key(KeyType.SHIFT, weight = 1.5f)) + chars("zxcvbnm") + Key(KeyType.DELETE, weight = 1.5f),
            bottomRow(Key(KeyType.MODE_NUM, "123", if (showGlobe) 1.2f else 1.3f), showGlobe),
        )
        Layer.NUMBERS -> listOf(
            chars("1234567890"),
            chars("-/:;()$&@\""),
            listOf(Key(KeyType.MODE_SYM, "#+=", 1.5f)) + chars(".,?!'", 1.4f) + Key(KeyType.DELETE, weight = 1.5f),
            bottomRow(Key(KeyType.MODE_ABC, "ABC", if (showGlobe) 1.2f else 1.3f), showGlobe),
        )
        Layer.SYMBOLS -> listOf(
            chars("[]{}#%^*+="),
            chars("_\\|~<>€£¥•"),
            listOf(Key(KeyType.MODE_NUM, "123", 1.5f)) + chars(".,?!'", 1.4f) + Key(KeyType.DELETE, weight = 1.5f),
            bottomRow(Key(KeyType.MODE_ABC, "ABC", if (showGlobe) 1.2f else 1.3f), showGlobe),
        )
    }

    /** Swipe-down alternates for the letter keys: numbers on the top row, symbols below. */
    val flicks: Map<String, String> = mapOf(
        "q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5", "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0",
        "a" to "@", "s" to "#", "d" to "$", "f" to "%", "g" to "&", "h" to "-", "j" to "+", "k" to "(", "l" to ")",
        "z" to "*", "x" to "\"", "c" to "'", "v" to ":", "b" to ";", "n" to "!", "m" to "?",
    )

    /** Long-press alternates, shown in a popup row like on iOS. */
    val accents: Map<String, List<String>> = mapOf(
        "a" to listOf("à", "á", "â", "ä", "æ", "ã", "å", "ā"),
        "e" to listOf("è", "é", "ê", "ë", "ē", "ė", "ę"),
        "i" to listOf("î", "ï", "í", "ī", "į", "ì"),
        "o" to listOf("ô", "ö", "ò", "ó", "œ", "ø", "ō", "õ"),
        "u" to listOf("û", "ü", "ù", "ú", "ū"),
        "y" to listOf("ÿ", "ý"),
        "c" to listOf("ç", "ć", "č"),
        "n" to listOf("ñ", "ń"),
        "s" to listOf("ß", "ś", "š"),
        "z" to listOf("ž", "ź", "ż"),
        "l" to listOf("ł"),
        "?" to listOf("¿"),
        "!" to listOf("¡"),
        "$" to listOf("¢", "€", "£", "¥", "₩"),
        "-" to listOf("–", "—", "•"),
        "'" to listOf("‘", "’", "`"),
        "\"" to listOf("“", "”", "„", "»", "«"),
        "." to listOf("…"),
        "0" to listOf("°"),
        "&" to listOf("§"),
    )
}
