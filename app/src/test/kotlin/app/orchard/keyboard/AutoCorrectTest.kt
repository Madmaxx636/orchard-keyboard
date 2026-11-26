package app.orchard.keyboard

import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCorrectTest {
    @After fun restoreSettings() {
        SpellConfig.knownMisspellings = true
        SpellConfig.shortcuts = true
    }

    @Test fun missingApostrophesAreFixed() {
        assertEquals("don't", AutoCorrect.fix("dont"))
        assertEquals("can't", AutoCorrect.fix("cant"))
        assertEquals("I'm", AutoCorrect.fix("im"))
        assertEquals("I've", AutoCorrect.fix("ive"))
        assertEquals("they're", AutoCorrect.fix("theyre"))
    }

    @Test fun aLoneLowercaseIBecomesCapital() {
        assertEquals("I", AutoCorrect.fix("i"))
        assertEquals("I'll", AutoCorrect.fix("i'll"))
    }

    @Test fun commonMisspellingsAreFixed() {
        assertEquals("the", AutoCorrect.fix("teh"))
        assertEquals("definitely", AutoCorrect.fix("definately"))
        assertEquals("receive", AutoCorrect.fix("recieve"))
        assertEquals("a lot", AutoCorrect.fix("alot"))
        assertEquals("until", AutoCorrect.fix("untill"))
    }

    @Test fun theCapitalsOfWhatWasTypedAreKept() {
        assertEquals("Don't", AutoCorrect.fix("Dont"))
        assertEquals("DON'T", AutoCorrect.fix("DONT"))
        assertEquals("The", AutoCorrect.fix("Teh"))
        // A fix with a space does not shout, even when it was typed in capitals.
        assertEquals("A lot", AutoCorrect.fix("Alot"))
        assertEquals("a lot", AutoCorrect.fix("alot"))
    }

    @Test fun aCurlyApostropheIsTreatedAsAStraightOne() {
        assertNull(AutoCorrect.fix("don’t"))
        assertEquals("I'm", AutoCorrect.fix("i’m"))
    }

    @Test fun rightWordsAreLeftAlone() {
        for (w in listOf("hello", "the", "don't", "I'm", "I", "receive", "definitely", "")) assertNull(w, AutoCorrect.fix(w))
    }

    @Test fun omwExpandsOnlyWhenShortcutsAreOn() {
        assertEquals("On my way!", AutoCorrect.fix("omw"))
        SpellConfig.shortcuts = false
        assertNull(AutoCorrect.fix("omw"))
        assertEquals("don't", AutoCorrect.fix("dont"))
    }

    @Test fun misspellingFixesCanBeTurnedOffWithoutTurningOffShortcuts() {
        SpellConfig.knownMisspellings = false
        assertNull(AutoCorrect.fix("dont"))
        assertNull(AutoCorrect.fix("teh"))
        assertEquals("On my way!", AutoCorrect.fix("omw"))
    }

    @Test fun theTableHasNoRepeatedWordsAndOnlyLowercaseKeys() {
        val source = File("src/main/kotlin/app/orchard/keyboard/AutoCorrect.kt").readText()
        val keys = Regex("\"([^\"]+)\" to \"").findAll(source).map { it.groupValues[1] }.toList()
        assertTrue(keys.size > 150)
        assertEquals("Repeated: " + keys.groupBy { it }.filter { it.value.size > 1 }.keys, keys.size, keys.toSet().size)
        assertEquals(emptyList<String>(), keys.filter { it != it.lowercase() })
    }
}
