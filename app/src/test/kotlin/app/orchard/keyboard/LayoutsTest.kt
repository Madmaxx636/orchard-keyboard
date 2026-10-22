package app.orchard.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutsTest {
    @Test fun numpadHasFourRowsThatFillTheWidth() {
        val rows = Layouts.build(Layer.NUMPAD)
        assertEquals(4, rows.size)
        rows.forEach { row -> assertEquals(10f, row.sumOf { it.weight.toDouble() }.toFloat(), 0.01f) }
    }

    @Test fun numpadHasEveryDigitOnceAndAWayBack() {
        val keys = Layouts.build(Layer.NUMPAD).flatten()
        assertEquals("0123456789", keys.filter { it.type == KeyType.CHAR && it.label[0].isDigit() }.joinToString("") { it.label }.toList().sorted().joinToString(""))
        assertTrue(keys.any { it.type == KeyType.MODE_ABC })
        assertTrue(keys.any { it.type == KeyType.DELETE })
        assertTrue(keys.any { it.type == KeyType.RETURN })
    }
}
