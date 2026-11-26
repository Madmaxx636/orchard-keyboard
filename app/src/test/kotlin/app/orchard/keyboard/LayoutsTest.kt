package app.orchard.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutsTest {
    @Test fun everyKindOfPasswordFieldIsRecognised() {
        val text = android.text.InputType.TYPE_CLASS_TEXT
        for (v in listOf(android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD, android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) {
            assertTrue(isPasswordField(text or v))
        }
        assertTrue(isPasswordField(android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertEquals(false, isPasswordField(text or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        assertEquals(false, isPasswordField(text))
        assertEquals(false, isPasswordField(android.text.InputType.TYPE_CLASS_NUMBER))
    }

    @Test fun touchesInTheEmptySpaceAboveAndBelowTheKeysHitNoRow() {
        val top = 100f; val keyH = 50f; val gap = 10f
        // rows span 100-150, 160-210, 220-270, 280-330
        assertEquals(0, KeyGrid.rowAt(125f, top, keyH, gap, 4))
        assertEquals(1, KeyGrid.rowAt(185f, top, keyH, gap, 4))
        assertEquals(3, KeyGrid.rowAt(329f, top, keyH, gap, 4))
        assertEquals(3, KeyGrid.rowAt(334f, top, keyH, gap, 4))           // a little below the last key still counts
        assertEquals(1, KeyGrid.rowAt(156f, top, keyH, gap, 4))           // in the gap between rows: the nearer row
        assertEquals(null, KeyGrid.rowAt(336f, top, keyH, gap, 4))        // the Bottom Spacing: no key
        assertEquals(null, KeyGrid.rowAt(400f, top, keyH, gap, 4))
        assertEquals(null, KeyGrid.rowAt(90f, top, keyH, gap, 4))         // above the first row
    }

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
