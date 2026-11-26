package app.orchard.keyboard

import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LearnerTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var file: File

    @Before fun setUp() {
        Learner.resetForTest()
        file = File(folder.root, "learned.txt")
        Learner.initWith(file)
    }

    @After fun tearDown() = Learner.resetForTest()

    @Test fun aWordTypedOnceIsNotYetTaught() {
        Learner.learn("", "zorblat")
        assertFalse(Learner.contains("zorblat"))
        Learner.learn("", "zorblat")
        assertTrue(Learner.contains("zorblat"))
    }

    @Test fun veryShortAndVeryLongWordsAreIgnored() {
        Learner.learn("", "a")
        Learner.learn("", "x".repeat(25))
        assertEquals(0, Learner.size())
        Learner.learn("", "x".repeat(24))
        assertEquals(1, Learner.size())
    }

    @Test fun aCurlyApostropheIsTheSameAsAStraightOne() {
        Learner.learn("", "don’t")
        Learner.learn("", "don't")
        assertTrue(Learner.contains("don't"))
        assertEquals(1, Learner.size())
    }

    @Test fun completionsStartWithTheWordsYouUseMostAndKeepYourCapitals() {
        repeat(3) { Learner.learn("", "McDonald") }
        Learner.learn("", "mcnugget")
        repeat(2) { Learner.learn("", "mcmuffin") }
        assertEquals(listOf("McDonald", "mcmuffin", "mcnugget"), Learner.completions("mc", 5))
        assertEquals(listOf("McDonald"), Learner.completions("MCD", 5))
        assertEquals(listOf("McDonald", "mcmuffin"), Learner.completions("mc", 2))
        assertTrue(Learner.completions("zz", 5).isEmpty())
        // A word is not a completion of itself.
        assertFalse("McDonald" in Learner.completions("McDonald", 5))
    }

    @Test fun nextWordsAreTheOnesYouTypeAfterTheWordBefore() {
        repeat(3) { Learner.learn("good", "morning") }
        Learner.learn("good", "night")
        repeat(2) { Learner.learn("good", "luck") }
        assertEquals(listOf("morning", "luck", "night"), Learner.next("good", 5))
        assertEquals(listOf("morning"), Learner.next("good", 1))
        assertTrue(Learner.next("bad", 5).isEmpty())
        assertTrue(Learner.next("", 5).isEmpty())
    }

    @Test fun everythingLearnedIsListedMostUsedFirstThenAlphabetically() {
        repeat(3) { Learner.learn("", "banana") }
        Learner.learn("", "cherry")
        Learner.learn("", "apple")
        assertEquals(listOf("banana", "apple", "cherry"), Learner.all().map { it.word })
        assertEquals(3, Learner.all().first().count)
    }

    @Test fun forgettingAWordForgetsItsPairsAndIsSavedAtOnce() {
        repeat(2) { Learner.learn("thank", "you") }
        Learner.learn("you", "later")
        Learner.remove("you")
        assertFalse(Learner.contains("you"))
        assertTrue(Learner.next("thank", 5).isEmpty())
        assertTrue(Learner.next("you", 5).isEmpty())
        // Saved straight away: a fresh start from the file does not bring it back.
        Learner.resetForTest()
        Learner.initWith(file)
        assertEquals(listOf("later"), Learner.all().map { it.word })
    }

    @Test fun whatIsLearnedSurvivesSavingAndLoading() {
        repeat(2) { Learner.learn("see", "McDonald") }
        Learner.learn("", "tiktok")
        Learner.save()
        val before = Learner.all()
        Learner.resetForTest()
        Learner.initWith(file)
        assertEquals(before, Learner.all())
        assertEquals(listOf("McDonald"), Learner.next("see", 3))
        assertTrue(Learner.contains("mcdonald"))
    }

    @Test fun savingWritesNothingWhenNothingChanged() {
        Learner.save()
        assertFalse(file.exists())
    }

    @Test fun aDamagedFileIsReadAsFarAsItMakesSense() {
        file.writeText("u\thello\t3\nnonsense\nu\tbroken\tx\nb\ta\tb\nb\thello\tworld\t2\nu\tworld\t1\n")
        Learner.resetForTest()
        Learner.initWith(file)
        assertEquals(listOf("hello", "world"), Learner.all().map { it.word })
        assertEquals(listOf("world"), Learner.next("hello", 3))
    }

    @Test fun tooManyWordsAreTrimmedKeepingTheMostUsed() {
        repeat(5) { Learner.learn("", "keeper") }
        for (i in 0 until 6100) Learner.learn("", "w" + i.toString(36).padStart(4, 'a'))
        assertTrue(Learner.size() <= 6000)
        assertTrue(Learner.contains("keeper"))
    }
}
