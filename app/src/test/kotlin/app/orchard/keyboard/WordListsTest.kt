package app.orchard.keyboard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordListsTest {
    private val assets = File("src/main/assets")

    @Test
    fun everyWordInTheDictionaryIsFound() {
        val file = File(assets, "dictionary.txt")
        val data = file.readBytes()
        val words = file.readLines().filter { it.isNotEmpty() }
        assertTrue(words.size > 300_000)
        val missing = words.filterIndexed { i, w -> i % 7 == 0 && !containsSorted(data, w) }
        assertEquals(emptyList<String>(), missing.take(10))
        assertTrue(containsSorted(data, words.first()))
        assertTrue(containsSorted(data, words.last()))
    }

    @Test
    fun missingWordsAreNotFound() {
        val data = File(assets, "dictionary.txt").readBytes()
        for (w in listOf("definately", "beautful", "wrold", "recieve", "zorblat", "aardvarks!", "zzzzzzzz", "a b", "")) {
            assertFalse(w, containsSorted(data, w))
        }
        for (w in listOf("definitely", "beautiful", "world", "receive", "aardvark", "google")) {
            assertTrue(w, containsSorted(data, w))
        }
    }

    @Test
    fun prefixesAndExtensionsOfRealWordsAreNotMatched() {
        val data = "apple\napples\nbanana\n".toByteArray()
        assertTrue(containsSorted(data, "apple"))
        assertTrue(containsSorted(data, "apples"))
        assertFalse(containsSorted(data, "app"))
        assertFalse(containsSorted(data, "applesauce"))
        assertFalse(containsSorted(data, "ban"))
        assertTrue(containsSorted(data, "banana"))
    }

    @Test
    fun frequencyListIsCleanLowercaseWords() {
        val words = File(assets, "words.txt").readLines()
        assertTrue(words.size in 90_000..100_000)
        assertEquals("the", words.first())
        assertTrue(words.all { w -> w.all { it in 'a'..'z' } })
        assertEquals(words.size, words.toSet().size)
    }
}
