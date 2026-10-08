package app.orchard.keyboard

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiThemeTest {
    private fun channel(c: Int, shift: Int) = ((c shr shift) and 0xFF) / 255.0
    private fun alpha(c: Int) = ((c shr 24) and 0xFF) / 255.0

    private fun over(top: Int, under: Int): Int {
        val a = alpha(top)
        fun mix(shift: Int) = (channel(top, shift) * a + channel(under, shift) * (1 - a)) * 255
        return (0xFF shl 24) or (mix(16).toInt() shl 16) or (mix(8).toInt() shl 8) or mix(0).toInt()
    }

    private fun mid(a: Int, b: Int): Int {
        fun m(shift: Int) = (((a shr shift) and 0xFF) + ((b shr shift) and 0xFF)) / 2
        return (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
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

    private val all = Look.entries.flatMap { look -> listOf(false, true).map { dark -> Triple(look, dark, UiTheme(dark, Accents.color(0), look)) } }

    private fun page(t: UiTheme) = mid(t.pageTop, t.pageBottom)
    private fun cardFill(t: UiTheme) = over(t.card, page(t))

    @Test
    fun rowTextIsReadableOnCardsInEveryLook() {
        for ((look, dark, t) in all) {
            val ratio = contrast(t.label, cardFill(t))
            assertTrue("$look dark=$dark row text ${"%.1f".format(ratio)}:1", ratio >= 4.5)
            val value = contrast(t.secondary, cardFill(t))
            assertTrue("$look dark=$dark value text ${"%.1f".format(value)}:1", value >= 3.0)
        }
    }

    @Test
    fun headersAndFootersAreReadableOnThePageInEveryLook() {
        for ((look, dark, t) in all) {
            val footer = contrast(t.secondary, page(t))
            assertTrue("$look dark=$dark footer ${"%.1f".format(footer)}:1", footer >= 3.0)
            val header = contrast(t.headerColor, page(t))
            assertTrue("$look dark=$dark header ${"%.1f".format(header)}:1", header >= 3.0)
            if (t.pinstripe) assertTrue("$look stripe is only a faint line", contrast(t.pageTop, t.pinstripeLine) < 1.3)
        }
    }

    @Test
    fun titleBarTextIsReadableAndSheetsAreOpaque() {
        for ((look, dark, t) in all) {
            if (t.titleBar) {
                val ratio = contrast(t.barText, mid(t.barTop, t.barBottom))
                assertTrue("$look dark=$dark title bar ${"%.1f".format(ratio)}:1", ratio >= 3.0)
            }
            assertEquals("$look dark=$dark pickers and alerts must be opaque", 0xFF, (t.sheet shr 24) and 0xFF)
            val sheetText = contrast(t.label, t.sheet)
            assertTrue("$look dark=$dark picker text ${"%.1f".format(sheetText)}:1", sheetText >= 4.5)
        }
    }

    @Test
    fun theDefaultLookKeepsTheAppExactlyAsShippedBefore() {
        val light = UiTheme(false, Accents.color(0))
        assertEquals(Look.MODERN, light.look)
        assertEquals(0xFFF2F2F7.toInt(), light.pageTop)
        assertEquals(0xFFFFFFFF.toInt(), light.card)
        assertEquals(10f, light.cardRadiusDp, 0f)
        assertEquals(16f, light.groupMarginDp, 0f)
        assertEquals(false, light.titleBar)
        assertEquals(SwitchStyle.MODERN, light.switchStyle)
        val dark = UiTheme(true, Accents.color(0))
        assertEquals(0xFF000000.toInt(), dark.pageTop)
        assertEquals(0xFF1C1C1E.toInt(), dark.card)
    }

    @Test
    fun eachLooksAppIsDressedDifferently() {
        fun signature(t: UiTheme) = listOf(t.pageTop, t.pageBottom, t.pinstripe, t.card, t.cardRadiusDp, t.groupMarginDp, t.titleBar, t.switchStyle, t.rowBold, t.barTop, t.barBottom)
        for (dark in listOf(false, true)) for (a in Look.entries) for (b in Look.entries) {
            if (a != b) assertNotEquals("$a vs $b (dark=$dark)", signature(UiTheme(dark, 0, a)), signature(UiTheme(dark, 0, b)))
        }
        assertEquals(SwitchStyle.CLASSIC, UiTheme(false, 0, Look.ORIGINAL).switchStyle)
        assertEquals(SwitchStyle.CLASSIC, UiTheme(false, 0, Look.SKEUOMORPHIC).switchStyle)
        assertEquals(SwitchStyle.GLASS, UiTheme(false, 0, Look.GLASS).switchStyle)
        assertTrue(UiTheme(false, 0, Look.GLASS).cardRadiusDp > UiTheme(false, 0, Look.MODERN).cardRadiusDp)
        assertEquals(0f, UiTheme(false, 0, Look.FLAT).cardRadiusDp, 0f)           // iOS 7 to 12 rows run edge to edge
    }
}
