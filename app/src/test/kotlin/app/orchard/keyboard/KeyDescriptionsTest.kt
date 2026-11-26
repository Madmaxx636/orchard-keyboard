package app.orchard.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyDescriptionsTest {
    private fun say(layer: Layer, shift: Shift = Shift.OFF, returnLabel: String = "return") =
        Layouts.build(layer).flatten().map { KeyDescriptions.forKey(it, shift, layer, returnLabel) }

    @Test fun everyKeyOnEveryLayerHasAWordToSay() {
        for (layer in listOf(Layer.LETTERS, Layer.NUMBERS, Layer.SYMBOLS, Layer.NUMPAD)) {
            val spoken = say(layer)
            assertTrue(layer.name, spoken.all { it.isNotBlank() })
            assertTrue(layer.name, spoken.none { s -> s.length == 1 && !s[0].isLetterOrDigit() })
        }
    }

    @Test fun lettersAreSaidAsLettersAndCapitalsWhenShifted() {
        assertTrue("q" in say(Layer.LETTERS))
        assertTrue("capital Q" in say(Layer.LETTERS, Shift.ON))
        assertTrue("capital Q" in say(Layer.LETTERS, Shift.CAPS))
        // Shift only changes the letters layer.
        assertEquals("1", KeyDescriptions.forCharacter("1", Shift.ON, Layer.NUMBERS))
    }

    @Test fun punctuationIsSaidInWords() {
        assertEquals("period", KeyDescriptions.forCharacter(".", Shift.OFF, Layer.NUMBERS))
        assertEquals("question mark", KeyDescriptions.forCharacter("?", Shift.OFF, Layer.NUMBERS))
        assertEquals("dollar sign", KeyDescriptions.forCharacter("$", Shift.OFF, Layer.NUMBERS))
        assertEquals("left parenthesis", KeyDescriptions.forCharacter("(", Shift.OFF, Layer.NUMBERS))
    }

    @Test fun theSpecialKeysAreNamed() {
        val keys = Layouts.build(Layer.LETTERS).flatten()
        fun said(type: KeyType, shift: Shift = Shift.OFF) = KeyDescriptions.forKey(keys.first { it.type == type }, shift, Layer.LETTERS, "return")
        assertEquals("delete", said(KeyType.DELETE))
        assertEquals("space", said(KeyType.SPACE))
        assertEquals("emoji", said(KeyType.EMOJI))
        assertEquals("numbers", said(KeyType.MODE_NUM))
        assertEquals("shift", said(KeyType.SHIFT))
        assertEquals("shift, on", said(KeyType.SHIFT, Shift.ON))
        assertEquals("caps lock, on", said(KeyType.SHIFT, Shift.CAPS))
        assertEquals("return", said(KeyType.RETURN))
        assertEquals("letters", KeyDescriptions.forKey(Layouts.build(Layer.NUMBERS).flatten().first { it.type == KeyType.MODE_ABC }, Shift.OFF, Layer.NUMBERS, "return"))
        assertEquals("more symbols", KeyDescriptions.forKey(Layouts.build(Layer.NUMBERS).flatten().first { it.type == KeyType.MODE_SYM }, Shift.OFF, Layer.NUMBERS, "return"))
    }

    @Test fun theReturnKeyIsNamedForWhatItDoes() {
        val key = Layouts.build(Layer.LETTERS).flatten().first { it.type == KeyType.RETURN }
        assertEquals("search", KeyDescriptions.forKey(key, Shift.OFF, Layer.LETTERS, "search"))
        assertEquals("previous", KeyDescriptions.forKey(key, Shift.OFF, Layer.LETTERS, "prev"))
    }

    @Test fun theWordAsTypedIsSaidAsAChoice() {
        assertEquals("keep teh as typed", KeyDescriptions.forSuggestion("\"teh\""))
        assertEquals("the", KeyDescriptions.forSuggestion("the"))
        assertEquals("\"", KeyDescriptions.forSuggestion("\""))
    }

    @Test fun everyEmojiTabHasAName() {
        assertEquals(Emojis.tabIcons.size, KeyDescriptions.emojiTabs.size)
        assertTrue(KeyDescriptions.emojiTabs.all { it.isNotBlank() })
    }
}
