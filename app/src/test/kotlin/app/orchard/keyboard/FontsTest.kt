package app.orchard.keyboard

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FontsTest {
    private val dir = File("src/main/assets/fonts")

    /** Table name -> (offset, length) from a TrueType file's table directory. */
    private fun tables(d: ByteArray): Map<String, Pair<Int, Int>> {
        val b = ByteBuffer.wrap(d)
        val n = b.getShort(4).toInt() and 0xFFFF
        return (0 until n).associate { i ->
            val at = 12 + 16 * i
            String(d, at, 4) to (b.getInt(at + 8) to b.getInt(at + 12))
        }
    }

    @Test
    fun bundledInterIsAVariableTrueTypeFontWithWeightAndOpticalSize() {
        val d = File(dir, "Inter.ttf").readBytes()
        assertEquals(0x00010000, ByteBuffer.wrap(d).getInt(0))               // TrueType
        assertTrue("file is the size that was downloaded", d.size == 876_576)
        val t = tables(d)
        assertTrue("variable font tables", "fvar" in t && "gvar" in t)
        val b = ByteBuffer.wrap(d)
        val fvar = t.getValue("fvar").first
        val axesAt = fvar + (b.getShort(fvar + 4).toInt() and 0xFFFF)
        val count = b.getShort(fvar + 8).toInt() and 0xFFFF
        val size = b.getShort(fvar + 10).toInt() and 0xFFFF
        val axes = (0 until count).associate { i ->
            val at = axesAt + i * size
            String(d, at, 4) to (b.getInt(at + 4) / 65536 to b.getInt(at + 12) / 65536)
        }
        assertEquals(100 to 900, axes["wght"])
        assertEquals(14 to 32, axes["opsz"])
    }

    @Test
    fun theFontsLicenseTravelsWithIt() {
        val text = File(dir, "Inter-OFL.txt").readText()
        assertTrue(text.contains("The Inter Project Authors"))
        assertTrue(text.contains("SIL OPEN FONT LICENSE Version 1.1"))
        assertTrue("NOTICE credits the font", File("../NOTICE.md").readText().contains("Inter"))
    }

    @Test
    fun looksMapToTheRightWeights() {
        assertEquals(300, Fonts.weightFor("sans-serif-light"))
        assertEquals(400, Fonts.weightFor("sans-serif"))
        assertEquals(500, Fonts.weightFor("sans-serif-medium"))
        assertEquals(400, Fonts.weightFor("anything else"))
        for (look in Look.entries) for (dark in listOf(false, true)) {
            assertTrue("${look.label} weight", Fonts.weightFor(look.style(dark).fontFamily) in 300..500)
        }
    }

    @Test
    fun opticalSizeStaysInsideTheFontsRange() {
        assertEquals(14f, Fonts.clampOpsz(9f), 0f)
        assertEquals(17f, Fonts.clampOpsz(17f), 0f)
        assertEquals(32f, Fonts.clampOpsz(48f), 0f)
    }

    @Test
    fun theFontPreviewSampleShowsTheGlyphsThatDifferBetweenTheFonts() {
        val sample = Fonts.PREVIEW_SAMPLE
        for (ch in "gQRa1") assertTrue("sample shows '$ch'", ch in sample)    // g, Q, R, a and 1 are drawn differently
        assertTrue("sample has lowercase and digits to compare", sample.any { it.isLowerCase() } && sample.any { it.isDigit() })
        assertTrue("short enough to fit two lines on a phone", sample.length < 80)
    }
}
