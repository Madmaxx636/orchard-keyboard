package app.orchard.keyboard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

class SpellingTest {
    companion object {
        @BeforeClass @JvmStatic
        fun loadRealLists() {
            val assets = File("src/main/assets")
            val fixes = File(assets, "misspellings.txt").readLines().map { it.split('\t') }.filter { it.size == 2 }.associate { it[0] to it[1] }
            val nexts = File(assets, "bigrams.txt").readLines().map { it.split(' ') }.filter { it.size >= 2 }.associate { it[0] to it.drop(1) }
            WordLists.setData(
                File(assets, "words.txt").readLines().filter { it.isNotEmpty() },
                File(assets, "dictionary.txt").readBytes(),
                fixes,
                nexts,
            )
        }
    }

    @Test
    fun editDistanceCountsSwapsInsertsDeletesAndReplaces() {
        assertEquals(0, editDistance("world", "world", 2))
        assertEquals(1, editDistance("wrold", "world", 2))        // neighbouring swap
        assertEquals(1, editDistance("beautful", "beautiful", 2)) // missing letter
        assertEquals(1, editDistance("wordl", "word", 2))         // extra letter
        assertEquals(1, editDistance("wirld", "world", 2))        // wrong letter
        assertEquals(2, editDistance("definatly", "definitely", 2))
        assertEquals(3, editDistance("abc", "xyz", 2))            // reported as max + 1
        assertEquals(3, editDistance("short", "muchlongerword", 2))
    }

    @Test
    fun lowerBoundFindsTheFirstLineAtOrAfterThePrefix() {
        val data = "apple\napples\nbanana\ncherry\n".toByteArray()
        assertEquals(0, lowerBound(data, "a"))
        assertEquals(0, lowerBound(data, "apple"))
        assertEquals("apple\napples\n".length, lowerBound(data, "b"))
        assertEquals(data.size, lowerBound(data, "z"))
    }

    @Test
    fun dictionaryCompletesRareWordsShortestFirst() {
        val c = WordLists.dictionaryCompletions("aardv", 2)
        assertTrue(c.toString(), "aardvark" in c)
        assertTrue(c.all { it.startsWith("aardv") && it.length > 5 })
        assertEquals(c.sortedBy { it.length }, c)
        assertEquals(emptyList<String>(), WordLists.dictionaryCompletions("qqqqzzz", 2))
    }

    @Test
    fun fixesOneEditTypos() {
        assertEquals("Beautiful", Spelling.correct("Beautful", allowCapital = true))
        assertEquals("world", Spelling.correct("wrold", allowCapital = false))
    }

    @Test
    fun leavesRealWordsNamesAndShortWordsAlone() {
        assertNull(Spelling.correct("aardvark", allowCapital = false))   // real, but rare
        assertNull(Spelling.correct("Beautful", allowCapital = false))   // capital mid-sentence: probably a name
        assertNull(Spelling.correct("BEAUTFUL", allowCapital = true))    // all caps
        assertNull(Spelling.correct("yeet", allowCapital = false))       // under 5 letters
        assertNull(Spelling.correct("zorblat", allowCapital = false))    // nothing close enough
    }

    @Test
    fun twoEditFixesNeedALongerWord() {
        // "definatly" is two edits from "definitely"; the one-edit neighbour "defiantly" is rarer, so either is allowed,
        // but the result must always be a real common word.
        val fix = Spelling.correct("definatly", allowCapital = false)
        assertNotNull(fix)
        assertTrue(fix!!, fix in setOf("defiantly", "definitely"))
        // a short word never gets a two-edit fix
        assertNull(Spelling.correct("wxqzy", allowCapital = false))
    }

    @Test
    fun knownMisspellingsAreFixedFromTheBigList() {
        assertEquals("abandoned", AutoCorrect.fix("abandonned"))      // only in the Wikipedia list, not the hand table
        assertEquals("Abandoned", AutoCorrect.fix("Abandonned"))      // keeps a leading capital
        assertEquals("definitely", AutoCorrect.fix("definatly"))
    }

    @Test
    fun realWordsInTheMisspellingListAreNeverChanged() {
        // These appear in Wikipedia's list but are real words, so the bundled file leaves them out.
        for (w in listOf("loosing", "payed", "planed", "thru", "toke", "heros", "knifes")) assertNull(w, AutoCorrect.fix(w))
    }

    @Test
    fun predictsTheNextWordFromTheCorpus() {
        assertTrue("you" in WordLists.nextWords("thank"))
        assertEquals("you", Suggestions.forWord("", "thank").first().text)
        // with nothing before it, the usual sentence starters appear
        assertEquals(listOf("I", "The", "I'm"), Suggestions.forWord("", "").map { it.text })
        assertEquals(emptyList<String>(), WordLists.nextWords("zorblat"))
    }

    @Test
    fun completionsPreferWordsThatOftenFollowThePreviousWord() {
        // after "I", "am" is a far likelier continuation of "a" than the generally commoner "a"-words
        val after = Suggestions.forWord("a", "i").map { it.text }
        assertTrue(after.toString(), "am" in after)
    }
}
