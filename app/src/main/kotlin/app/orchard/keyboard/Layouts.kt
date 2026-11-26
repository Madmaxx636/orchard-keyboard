package app.orchard.keyboard

enum class Layer { LETTERS, NUMBERS, SYMBOLS, EMOJI, NUMPAD }

enum class Shift { OFF, ON, CAPS }

enum class KeyType { CHAR, SHIFT, DELETE, MODE_NUM, MODE_SYM, MODE_ABC, EMOJI, SPACE, RETURN }

class Key(val type: KeyType, val label: String = "", val weight: Float = 1f) {
    val rect = android.graphics.RectF()
    val special get() = type != KeyType.CHAR && type != KeyType.SPACE
}

/** Where the rows of keys sit, so a touch can be matched to a row, or to none. */
object KeyGrid {
    /**
     * The row a touch at [y] belongs to, or null if it is in the empty space above the first row or below the last one
     * (the Bottom Spacing is there so a thumb resting on it presses nothing). Taps in the gaps between rows, and a
     * little way past the outer edges ([gapV] / 2), still count, so a slightly high or low tap hits the nearest key.
     */
    fun rowAt(y: Float, top: Float, keyH: Float, gapV: Float, rowCount: Int): Int? {
        val bottom = top + (rowCount - 1) * (keyH + gapV) + keyH
        if (y < top - gapV / 2 || y > bottom + gapV / 2) return null
        return kotlin.math.floor((y - top + gapV / 2) / (keyH + gapV)).toInt().coerceIn(0, rowCount - 1)
    }
}

object Layouts {
    private fun chars(s: String, weight: Float = 1f) = s.map { Key(KeyType.CHAR, it.toString(), weight) }

    private fun bottomRow(mode: Key): List<Key> = listOf(
        mode,
        Key(KeyType.EMOJI, weight = 1.3f),
        Key(KeyType.SPACE, "space", 5.1f),
        Key(KeyType.RETURN, "return", 2.3f),
    )

    fun build(layer: Layer): List<List<Key>> = when (layer) {
        Layer.LETTERS, Layer.EMOJI -> listOf(
            chars("qwertyuiop"),
            chars("asdfghjkl"),
            listOf(Key(KeyType.SHIFT, weight = 1.5f)) + chars("zxcvbnm") + Key(KeyType.DELETE, weight = 1.5f),
            bottomRow(Key(KeyType.MODE_NUM, "123", 1.3f)),
        )
        Layer.NUMBERS -> listOf(
            chars("1234567890"),
            chars("-/:;()$&@\""),
            listOf(Key(KeyType.MODE_SYM, "#+=", 1.5f)) + chars(".,?!'", 1.4f) + Key(KeyType.DELETE, weight = 1.5f),
            bottomRow(Key(KeyType.MODE_ABC, "ABC", 1.3f)),
        )
        // A phone-style number pad: reached by holding 123, left with ABC.
        Layer.NUMPAD -> listOf(
            chars("123", 2.6f) + Key(KeyType.DELETE, weight = 2.2f),
            chars("456", 2.6f) + Key(KeyType.CHAR, ".", 2.2f),
            chars("789", 2.6f) + Key(KeyType.CHAR, "-", 2.2f),
            listOf(Key(KeyType.MODE_ABC, "ABC", 2.6f), Key(KeyType.CHAR, "0", 2.6f), Key(KeyType.SPACE, "space", 2.6f), Key(KeyType.RETURN, "return", 2.2f)),
        )
        Layer.SYMBOLS -> listOf(
            chars("[]{}#%^*+="),
            chars("_\\|~<>€£¥•"),
            listOf(Key(KeyType.MODE_NUM, "123", 1.5f)) + chars(".,?!'", 1.4f) + Key(KeyType.DELETE, weight = 1.5f),
            bottomRow(Key(KeyType.MODE_ABC, "ABC", 1.3f)),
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
