package app.orchard.keyboard

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LooksTest {
    private fun channel(c: Int, shift: Int) = ((c shr shift) and 0xFF) / 255.0
    private fun alpha(c: Int) = ((c shr 24) and 0xFF) / 255.0

    /** [top] drawn over opaque [under]. */
    private fun over(top: Int, under: Int): Int {
        val a = alpha(top)
        fun mix(shift: Int) = (channel(top, shift) * a + channel(under, shift) * (1 - a)) * 255
        return (0xFF shl 24) or (mix(16).toInt() shl 16) or (mix(8).toInt() shl 8) or mix(0).toInt()
    }

    private fun mid(a: Int, b: Int?): Int {
        if (b == null) return a
        fun m(shift: Int) = ((((a shr shift) and 0xFF) + ((b shr shift) and 0xFF)) / 2)
        return ((((a shr 24) and 0xFF) + ((b shr 24) and 0xFF)) / 2 shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
    }

    private fun luminance(c: Int): Double {
        fun lin(v: Double) = if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(channel(c, 16)) + 0.7152 * lin(channel(c, 8)) + 0.0722 * lin(channel(c, 0))
    }

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private val everyStyle = Look.entries.flatMap { look -> listOf(false, true).map { dark -> Triple(look, dark, look.style(dark)) } }

    @Test
    fun theDefaultLookIsTodaysKeyboardExactlyAsItShippedBefore() {
        assertEquals(Look.MODERN, Look.DEFAULT)
        val light = Look.MODERN.style(false)
        assertEquals(0xFFD1D4D9.toInt(), light.bg)
        assertEquals(0xFFFFFFFF.toInt(), light.key)
        assertEquals(0xFFADB3BC.toInt(), light.special)
        assertEquals(5.5f, light.radiusDp, 0f)
        val dark = Look.MODERN.style(true)
        assertEquals(0xFF2A2A2C.toInt(), dark.bg)
        assertEquals(0xFF6A6A6C.toInt(), dark.key)
        assertEquals(0xFF444446.toInt(), dark.special)
        assertEquals(null, light.bgBottom)        // flat, no gradient: nothing new is drawn
        assertEquals(false, light.gloss)
    }

    @Test
    fun lettersAreReadableOnKeysInEveryLookAndMode() {
        for ((look, dark, s) in everyStyle) {
            val keyFill = over(mid(s.key, s.keyBottom), mid(s.bg, s.bgBottom))
            val ratio = contrast(s.text, keyFill)
            assertTrue("$look dark=$dark letters ${"%.1f".format(ratio)}:1", ratio >= 4.5)
        }
    }

    @Test
    fun functionKeyLabelsAreReadableInEveryLookAndMode() {
        for ((look, dark, s) in everyStyle) {
            val fill = over(mid(s.special, s.specialBottom), mid(s.bg, s.bgBottom))
            val ratio = contrast(s.specialText, fill)
            assertTrue("$look dark=$dark function keys ${"%.1f".format(ratio)}:1", ratio >= 3.0)
        }
    }

    @Test
    fun suggestionsAndTabsAreReadableOnTheBackgroundInEveryLook() {
        for ((look, dark, s) in everyStyle) {
            for (bg in listOf(s.bg, s.bgBottom ?: s.bg)) {
                val ratio = contrast(s.onBg, bg)
                assertTrue("$look dark=$dark background text ${"%.1f".format(ratio)}:1", ratio >= 4.5)
            }
        }
    }

    @Test
    fun keysStandOutFromTheBackground() {
        for ((look, dark, s) in everyStyle) {
            val keyFill = over(mid(s.key, s.keyBottom), mid(s.bg, s.bgBottom))
            val ratio = contrast(keyFill, mid(s.bg, s.bgBottom))
            assertTrue("$look dark=$dark key vs background ${"%.2f".format(ratio)}:1", ratio >= 1.15)
        }
    }

    @Test
    fun looksAreDistinctAndTheIndexLookupIsSafe() {
        assertEquals(5, Look.entries.size)
        assertEquals(5, Look.entries.map { it.label }.toSet().size)
        assertEquals(Look.ORIGINAL, Look.fromIndex(-4))
        assertEquals(Look.GLASS, Look.fromIndex(99))
        assertEquals(Look.MODERN, Look.fromIndex(Look.DEFAULT.ordinal))
        // No two looks may be drawn the same: some difference in colours, shape or lettering in each mode.
        fun signature(s: KeyStyle) = listOf(s.bg, s.bgBottom, s.key, s.keyBottom, s.special, s.border, s.radiusDp, s.fontFamily, s.letterSp, s.gloss)
        for (dark in listOf(false, true)) for (a in Look.entries) for (b in Look.entries) {
            if (a != b) assertNotEquals("$a vs $b (dark=$dark)", signature(a.style(dark)), signature(b.style(dark)))
        }
    }

    @Test
    fun theGlossyErasHaveGradientsAndGloss_theFlatOnesDoNot() {
        for (look in listOf(Look.ORIGINAL, Look.SKEUOMORPHIC)) for (dark in listOf(false, true)) {
            val s = look.style(dark)
            assertTrue("$look gradient", s.keyBottom != null && s.bgBottom != null)
            assertTrue("$look gloss", s.gloss)
        }
        for (look in listOf(Look.FLAT, Look.MODERN)) {
            assertEquals(null, look.style(false).keyBottom)
            assertEquals(false, look.style(false).gloss)
        }
        assertTrue(Look.GLASS.style(false).radiusDp > Look.MODERN.style(false).radiusDp)    // glass keys are rounder
        assertTrue(Look.ORIGINAL.style(false).radiusDp < Look.MODERN.style(false).radiusDp)  // the original ones were squarer
    }

    @Test
    fun theEarlyErasDrawTheReturnKeyLikeOtherFunctionKeys_theRestUseTheAccent() {
        for (dark in listOf(false, true)) {
            assertEquals(false, Look.ORIGINAL.style(dark).accentReturn)
            assertEquals(false, Look.SKEUOMORPHIC.style(dark).accentReturn)
            for (look in listOf(Look.FLAT, Look.MODERN, Look.GLASS)) assertEquals(true, look.style(dark).accentReturn)
        }
    }

    @Test
    fun iPhoneOs3KeyboardMatchesTheReferenceDescription() {
        val s = Look.ORIGINAL.style(false)
        // dark slate-blue board
        assertTrue(luminance(s.bg) < 0.1)
        // pale grey letter keys with near-black letters
        assertTrue(luminance(s.key) > 0.8 && luminance(s.keyBottom!!) > 0.5)
        assertTrue(luminance(s.text) < 0.02)
        // function keys clearly darker than letter keys, with white labels
        assertTrue(luminance(s.specialBottom!!) < luminance(s.keyBottom!!) / 3)
        assertEquals(0xFFFFFFFF.toInt(), s.specialText)
    }
}
