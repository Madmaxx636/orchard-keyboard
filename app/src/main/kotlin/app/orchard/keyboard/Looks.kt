package app.orchard.keyboard

/**
 * How the keyboard is drawn: colours (optionally gradients), key shape, border, gloss, shadow and lettering.
 *
 * Every field is plain data so a look can be checked without a phone. [bgBottom], [keyBottom] and [specialBottom] turn
 * the matching colour into a top-to-bottom gradient. Colours may be translucent (the glass look relies on that).
 */
class KeyStyle(
    val bg: Int,
    val key: Int,
    val special: Int,
    val shadow: Int,
    /** Letters on a key. */
    val text: Int,
    val divider: Int,
    val bgBottom: Int? = null,
    val keyBottom: Int? = null,
    val specialBottom: Int? = null,
    /** Lettering and icons drawn straight on the keyboard background (suggestion bar, emoji tabs, arrows). */
    val onBg: Int = text,
    /** Labels on the grey function keys (shift, 123, space, return). */
    val specialText: Int = text,
    val border: Int = 0,
    val borderWidthDp: Float = 0f,
    val shadowDyDp: Float = 1f,
    val gloss: Boolean = false,
    val radiusDp: Float = 5.5f,
    val fontFamily: String = "sans-serif",
    val letterSp: Float = 24f,
    /** Whether the plain "return" key takes the accent colour. The early eras drew it like the other function keys. */
    val accentReturn: Boolean = true,
)

/** The keyboard's visual styles. Each is an approximation drawn from memory, not a copy, and has a light and a dark variant. */
enum class Look(val label: String, val years: String, private val light: KeyStyle, private val dark: KeyStyle) {
    FLAT(
        "Flat", "2013–2018",
        light = KeyStyle(
            bg = 0xFFD3D6DC.toInt(), key = 0xFFFFFFFF.toInt(), special = 0xFFB4B9C2.toInt(),
            shadow = 0xFF8B8D92.toInt(), shadowDyDp = 1f, text = 0xFF000000.toInt(), divider = 0x33000000,
            radiusDp = 4.5f, fontFamily = "sans-serif-light", letterSp = 25f,
        ),
        dark = KeyStyle(
            bg = 0xFF1E1E20.toInt(), key = 0xFF4D4D50.toInt(), special = 0xFF323234.toInt(),
            shadow = 0xFF0C0C0D.toInt(), shadowDyDp = 1f, text = 0xFFFFFFFF.toInt(), divider = 0x44FFFFFF,
            radiusDp = 4.5f, fontFamily = "sans-serif-light", letterSp = 25f,
        ),
    ),
    MODERN(
        "Modern", "2019–2025",
        light = KeyStyle(
            bg = 0xFFD1D4D9.toInt(), key = 0xFFFFFFFF.toInt(), special = 0xFFADB3BC.toInt(),
            shadow = 0xFF888B90.toInt(), text = 0xFF000000.toInt(), divider = 0x33000000,
        ),
        dark = KeyStyle(
            bg = 0xFF2A2A2C.toInt(), key = 0xFF6A6A6C.toInt(), special = 0xFF444446.toInt(),
            shadow = 0xFF141415.toInt(), text = 0xFFFFFFFF.toInt(), divider = 0x44FFFFFF,
        ),
    ),
    GLASS(
        "Glass", "2025",
        light = KeyStyle(
            bg = 0xFFE6EAF2.toInt(), bgBottom = 0xFFD2D9E6.toInt(),
            key = 0xD9FFFFFF.toInt(), keyBottom = 0xB3FFFFFF.toInt(),
            special = 0x80FFFFFF.toInt(), specialBottom = 0x59FFFFFF.toInt(),
            shadow = 0x24000000, shadowDyDp = 2f,
            text = 0xFF1C1C1E.toInt(), divider = 0x22000000,
            border = 0xF2FFFFFF.toInt(), borderWidthDp = 1f, radiusDp = 9f, letterSp = 24f,
        ),
        dark = KeyStyle(
            bg = 0xFF1A1B21.toInt(), bgBottom = 0xFF0F1014.toInt(),
            key = 0x40FFFFFF, keyBottom = 0x2AFFFFFF,
            special = 0x26FFFFFF, specialBottom = 0x18FFFFFF,
            shadow = 0x66000000, shadowDyDp = 2f,
            text = 0xFFFFFFFF.toInt(), divider = 0x44FFFFFF,
            border = 0x4DFFFFFF, borderWidthDp = 1f, radiusDp = 9f, letterSp = 24f,
        ),
    );

    fun style(dark: Boolean) = if (dark) this.dark else this.light

    companion object {
        /** The look used until one is chosen: today's iPhone keyboard. */
        val DEFAULT = MODERN

        fun fromIndex(i: Int) = entries[i.coerceIn(0, entries.size - 1)]
    }
}
