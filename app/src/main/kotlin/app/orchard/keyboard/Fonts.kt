package app.orchard.keyboard

import android.content.Context
import android.graphics.Typeface

/**
 * Typefaces. When "Use Inter Font" is on, text is set in Inter (assets/fonts/Inter.ttf, SIL Open Font License), the
 * closest free match to the iPhone's SF Pro. It is one variable font: [get] picks a weight (100 to 900) and an optical
 * size (14 to 32; Inter, like SF, draws larger text with tighter, sharper shapes). With the switch off, or if the font
 * cannot be loaded, the system font is used instead.
 */
object Fonts {
    private val cache = HashMap<String, Typeface>()

    /** The weight a look's `fontFamily` name stands for. */
    internal fun weightFor(family: String): Int = when (family) {
        "sans-serif-thin" -> 200
        "sans-serif-light" -> 300
        "sans-serif-medium" -> 500
        "sans-serif-black" -> 800
        else -> 400
    }

    /** Inter's optical size axis only runs 14 to 32. */
    internal fun clampOpsz(size: Float) = size.coerceIn(14f, 32f)

    /** The text shown in the Settings font preview: letters whose shapes differ between Inter and Android's own font. */
    const val PREVIEW_SAMPLE = "The quick brown fox jumps over the lazy dog. Qg 1 R a 0123"

    /** Whether text is currently being drawn in Inter (the switch is on). */
    fun inUse(context: Context) = Prefs.useInter(context)

    /** Inter itself at [weight] and [opsz], whatever the switch says, or null if the font could not be loaded. */
    fun inter(context: Context, weight: Int, opsz: Float = 17f): Typeface? {
        val w = weight.coerceIn(100, 900)
        val o = clampOpsz(opsz).toInt()
        return synchronized(cache) {
            cache["$w/$o"] ?: try {
                Typeface.Builder(context.applicationContext.assets, "fonts/Inter.ttf")
                    .setFontVariationSettings("'wght' $w, 'opsz' $o")
                    .build()
            } catch (e: Exception) {
                null
            }?.also { cache["$w/$o"] = it }
        }
    }

    /** The typeface for ordinary text: Inter while the switch is on, otherwise (or if Inter fails to load) the system font. */
    fun get(context: Context, weight: Int, opsz: Float = 17f): Typeface =
        if (Prefs.useInter(context)) inter(context, weight, opsz) ?: system(weight) else system(weight)

    /** What the phone's own font gives for roughly this weight. */
    fun system(weight: Int): Typeface = when {
        weight <= 300 -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        weight in 500..599 -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        weight >= 600 -> Typeface.create("sans-serif-medium", Typeface.BOLD)
        else -> Typeface.DEFAULT
    }
}
