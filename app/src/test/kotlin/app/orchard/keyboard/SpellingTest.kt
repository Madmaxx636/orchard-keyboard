package app.orchard.keyboard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.BeforeClass
import org.junit.Test

class SpellingTest {
    companion object {
        @BeforeClass @JvmStatic
        fun loadRealLists() {
            val assets = File("src/main/assets")
            val fixes = File(assets, "misspellings.txt").readLines().map { it.split('\t') }.filter { it.size == 2 }.associate { it[0] to it[1] }
            WordLists.setData(
                File(assets, "words.txt").readLines().filter { it.isNotEmpty() },
                File(assets, "dictionary.txt").readBytes(),
                fixes,
                File(assets, "bigrams.txt").readBytes(),
                File(assets, "names.txt").readBytes(),
            )
            Casing.setData(File(assets, "casing.txt").readLines())
        }
    }

    @After
    fun resetSettings() {
        SpellConfig.fixTypos = true
        SpellConfig.knownMisspellings = true
        SpellConfig.shortcuts = true
        SpellConfig.strength = SpellConfig.Strength.BALANCED
        SpellConfig.keepNames = true
        SpellConfig.suggestInBar = true
        SpellConfig.useSystem = true
        SpellConfig.useContext = true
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
    fun namesPlacesAndModernWordsAreKnown() {
        for (w in listOf("reykjavik", "zhang", "ouagadougou", "nguyen", "tbh", "wifi", "youtube", "podcast", "emoji", "ngl")) {
            assertTrue("$w should count as a real word", WordLists.contains(w))
        }
        assertTrue(!WordLists.contains("qqqqzzz"))
    }

    @Test
    fun placeNamesThatAreJustATypoOfACommonWordAreNotTreatedAsKnown() {
        for (w in listOf("alfter", "abong", "alwaye")) {
            assertTrue("$w must not shield a typo", !WordLists.contains(w))
            assertNull("$w must not be capitalised as a name", Casing.fix(w))
        }
    }

    @Test
    fun namesCompleteShortestFirst() {
        val c = WordLists.nameCompletions("ouagad", 2)
        assertTrue(c.toString(), "ouagadougou" in c)
        assertEquals(c.sortedBy { it.length }, c)
        assertEquals(emptyList<String>(), WordLists.nameCompletions("qqqqzzz", 2))
    }

    @Test
    fun capitalisedPlaceNamesAreSuggested_lowercaseOnesAreNot() {
        assertTrue(Suggestions.forWord("Ouagad", "").toString(), Suggestions.forWord("Ouagad", "").any { it.text == "Ouagadougou" })
        assertTrue(Suggestions.forWord("ouagad", "").toString(), Suggestions.forWord("ouagad", "").none { it.text.equals("ouagadougou", ignoreCase = true) })
    }

    @Test
    fun handPickedWordsAreInTheFrequencyList() {
        for (w in listOf("lol", "wifi", "youtube", "podcast")) assertTrue("$w", w in WordLists.frequent)
    }

    @Test
    fun brandsAcronymsAndPlacesGetTheirCapitals() {
        assertEquals("YouTube", Casing.fix("youtube"))
        assertEquals("YouTube", Casing.fix("Youtube"))           // what automatic capitalisation produces
        assertEquals("iPhone", Casing.fix("iphone"))
        assertEquals("USB", Casing.fix("usb"))
        assertEquals("Wi-Fi", Casing.fix("wifi"))
        assertEquals("Monday", Casing.fix("monday"))
        assertEquals("Paris", Casing.fix("paris"))
        assertEquals("Ouagadougou", Casing.fix("ouagadougou"))   // a name that is not an ordinary word
    }

    @Test
    fun commonFirstNamesGetACapital_butNamesThatAreAlsoWordsDoNot() {
        for ((typed, want) in listOf("john" to "John", "maria" to "Maria", "michael" to "Michael", "Sarah".lowercase() to "Sarah", "jose" to "Jose")) {
            assertEquals(want, Casing.fix(typed))
        }
        for (w in listOf("mark", "grace", "rose", "frank", "will", "bill", "jack", "hope", "dawn", "ruby", "grant")) assertNull("$w stays as typed", Casing.fix(w))
        assertTrue(Suggestions.forWord("joh", "").any { it.text == "John" })
    }

    @Test
    fun commonSurnamesGetACapital_butSurnamesThatAreWordsDoNot() {
        for ((typed, want) in listOf("smith" to "Smith", "garcia" to "Garcia", "johnson" to "Johnson", "mcdonald" to "McDonald", "obrien" to "O'Brien", "nguyen" to "Nguyen")) {
            assertEquals(typed, want, Casing.fix(typed))
        }
        for (w in listOf("baker", "cook", "white", "brown", "king", "burns", "butler", "stone", "price", "long")) assertNull("$w stays as typed", Casing.fix(w))
    }

    @Test
    fun capitalsYouChoseAreLeftAlone_andEverydayWordsAreNeverCapitalised() {
        assertNull(Casing.fix("YOUTUBE"))
        assertNull(Casing.fix("YouTube"))
        assertNull(Casing.fix("yOuTube"))
        for (w in listOf("apple", "windows", "march", "ram", "may", "will", "mark", "us", "it", "slack", "chrome", "the")) {
            assertNull("$w must stay as typed", Casing.fix(w))
        }
    }

    @Test
    fun theSuggestionBarShowsProperCapitals() {
        assertTrue(Suggestions.forWord("youtu", "").toString() + Suggestions.forWord("iph", ""), Suggestions.forWord("youtu", "").any { it.text == "YouTube" })
        assertTrue(Suggestions.forWord("iph", "").toString(), Suggestions.forWord("iph", "").any { it.text == "iPhone" })
    }

    @Test
    fun indexedCompletionsMatchAPlainScanOfTheFrequencyList() {
        for (prefix in listOf("a", "th", "pro", "prog", "unfor", "zebr", "qqz", "i", "wh", "x")) {
            val scan = WordLists.frequent.filter { it.length > prefix.length && it.startsWith(prefix) }.take(30)
            assertEquals(prefix, scan, WordLists.completions(prefix, 30))
        }
        assertEquals(emptyList<String>(), WordLists.completions("", 30))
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

    // --- spelling settings -------------------------------------------------------------------

    @Test
    fun defaultsMatchWhatWasTestedOnThePhone() {
        assertEquals(SpellConfig.Strength.BALANCED, SpellConfig.strength)
        assertEquals("occurrence", Spelling.correct("ocurrance", allowCapital = false))   // two edits, 9 letters
        assertEquals("definitely", AutoCorrect.fix("definatly"))
        assertEquals("On my way!", AutoCorrect.fix("omw"))
    }

    @Test
    fun turningOffTypoFixingStopsCorrectionButNotTheBarSuggestion() {
        SpellConfig.fixTypos = false
        assertNull(Spelling.correct("wrold", allowCapital = false))
        assertEquals("world", Spelling.suggest("wrold", allowCapital = false))
    }

    @Test
    fun turningOffTheBarSuggestionKeepsCorrection() {
        SpellConfig.suggestInBar = false
        assertNull(Spelling.suggest("wrold", allowCapital = false))
        assertEquals("world", Spelling.correct("wrold", allowCapital = false))
        // and the suggestion bar really has no fix in its middle slot
        val bar = Suggestions.forWord("wrold", "").map { it.text }
        assertTrue(bar.toString(), "world" !in bar)
    }

    @Test
    fun knownMisspellingsAndShortcutsHaveTheirOwnSwitches() {
        SpellConfig.knownMisspellings = false
        assertNull(AutoCorrect.fix("recieve"))
        assertNull(AutoCorrect.fix("abandonned"))
        assertEquals("On my way!", AutoCorrect.fix("omw"))      // shortcuts are separate

        SpellConfig.knownMisspellings = true
        SpellConfig.shortcuts = false
        assertNull(AutoCorrect.fix("omw"))
        assertEquals("receive", AutoCorrect.fix("recieve"))
    }

    @Test
    fun careful_ignoresShortWordsAndTwoEditTypos() {
        SpellConfig.strength = SpellConfig.Strength.CAREFUL
        assertNull(Spelling.correct("ocurrance", allowCapital = false))   // needs two edits
        assertNull(Spelling.correct("wrold", allowCapital = false))        // only 5 letters
        assertEquals("beautiful", Spelling.correct("beautful", allowCapital = false))   // 8 letters, one edit
    }

    @Test
    fun eager_fixesShorterWordsAndTwoEditsSooner() {
        SpellConfig.strength = SpellConfig.Strength.EAGER
        assertEquals("world", Spelling.correct("wrold", allowCapital = false))
        // a 4-letter word is now eligible (it was left alone at Balanced)
        SpellConfig.strength = SpellConfig.Strength.BALANCED
        assertNull(Spelling.correct("wrld", allowCapital = false))
        SpellConfig.strength = SpellConfig.Strength.EAGER
        assertEquals("world", Spelling.correct("wrld", allowCapital = false))
    }

    @Test
    fun namesRuleCanBeTurnedOff() {
        assertNull(Spelling.correct("Wrold", allowCapital = false))        // capitalised mid-sentence: left alone
        SpellConfig.keepNames = false
        assertEquals("World", Spelling.correct("Wrold", allowCapital = false))
    }

    // --- context ("read what I'm typing") ----------------------------------------------------

    /** Runs words through the same steps the keyboard uses when you finish each one. */
    private fun typeSentence(text: String): String {
        val out = mutableListOf<String>()
        var prev = ""
        for ((i, word) in text.split(' ').withIndex()) {
            val bare = word.trimEnd('.', ',', '!', '?')
            val tail = word.substring(bare.length)
            val sentenceStart = i == 0
            val fixed = AutoCorrect.fix(bare)
                ?: Spelling.contextFix(bare, sentenceStart, prev)
                ?: Spelling.correct(bare, sentenceStart, prev)
                ?: bare
            out += fixed + tail
            prev = if (tail.isEmpty()) fixed.lowercase() else ""
        }
        return out.joinToString(" ")
    }

    @Test
    fun readsTheSentenceToPickTheRightWords() {
        assertEquals("This is a test of how this works.", typeSentence("This ia a teat of how this works."))
    }

    @Test
    fun contextFixesRealButWrongWords() {
        assertEquals("is", Spelling.contextFix("ia", allowCapital = false, prev = "this"))
        assertEquals("test", Spelling.contextFix("teat", allowCapital = false, prev = "a"))
        assertEquals("Test", Spelling.contextFix("Teat", allowCapital = true, prev = "a"))
    }

    @Test
    fun contextLeavesNormalTextAlone() {
        assertNull(Spelling.contextFix("test", allowCapital = false, prev = "a"))      // already right
        assertNull(Spelling.contextFix("teat", allowCapital = false, prev = ""))       // no word before it
        assertNull(Spelling.contextFix("Teat", allowCapital = false, prev = "a"))      // capital mid-sentence: a name
        assertNull(Spelling.contextFix("of", allowCapital = false, prev = "because"))  // fine ("because of")
        assertNull(Spelling.contextFix("they", allowCapital = false, prev = "license")) // common word: never second-guessed
        assertNull(Spelling.contextFix("form", allowCapital = false, prev = "code"))
        assertNull(Spelling.contextFix("owns", allowCapital = false, prev = "or"))      // inflection of a real word
        assertEquals("This is a test", typeSentence("This is a test"))
    }

    @Test
    fun contextCanBeSwitchedOffAndTunedByStrength() {
        SpellConfig.useContext = false
        assertNull(Spelling.contextFix("teat", allowCapital = false, prev = "a"))
        SpellConfig.useContext = true
        SpellConfig.strength = SpellConfig.Strength.CAREFUL
        // "teat" is ~95x rarer than "test" and far down the list, so even Careful still fixes it
        assertEquals("test", Spelling.contextFix("teat", allowCapital = false, prev = "a"))
        // "ia" is rarer than "is" but not rare enough for Careful
        assertNull(Spelling.contextFix("ia", allowCapital = false, prev = "this"))
        SpellConfig.strength = SpellConfig.Strength.BALANCED
        assertEquals("is", Spelling.contextFix("ia", allowCapital = false, prev = "this"))
    }

    @Test
    fun pairTableAnswersPairQuestions() {
        assertTrue(WordLists.pairLevel("this", "is") > 20)
        assertEquals(0, WordLists.pairLevel("this", "ia"))
        assertTrue(WordLists.pairLevel("a", "test") > 0)
        assertEquals(0, WordLists.pairLevel("a", "teat"))
    }

    @Test
    fun keyboardNeighboursDecideBetweenEquallyLikelyWords() {
        assertTrue(keysAreNeighbours('a', 's'))
        assertTrue(keysAreNeighbours('e', 'w'))
        assertTrue(keysAreNeighbours('a', 'q'))     // staggered rows: a sits under q and w
        assertTrue(keysAreNeighbours('z', 's'))
        assertTrue(!keysAreNeighbours('t', 'm'))
        assertTrue(!keysAreNeighbours('a', 'e'))
        assertTrue(!keysAreNeighbours('a', 'a'))
        // "teat" -> "test" is a neighbouring-key slip; "teat" -> "team" is not, even though "a team" is a commoner pair
        assertTrue(typoPlausibility("teat", "test") > 0)
        assertEquals(-1, typoPlausibility("teat", "team"))
        assertTrue(typoPlausibility("hte", "the") > 0)          // swapped letters
        assertEquals(0, typoPlausibility("tst", "test"))        // missing letter in the middle
        assertEquals(-1, typoPlausibility("owns", "own"))       // extra last letter: an inflection, not a slip
        assertEquals(-1, typoPlausibility("then", "the"))
        assertEquals("test", Spelling.contextFix("teat", allowCapital = false, prev = "a"))
    }

    @Test
    fun plainTypoFixerLeavesInflectionsOfRealWordsAlone() {
        // "executables" is not in the dictionary, but it is "executable" + s, so it must not be "fixed".
        assertNull(Spelling.correct("executables", allowCapital = false))
        assertEquals("beautiful", Spelling.correct("beautful", allowCapital = false))
    }

    @Test
    fun aTypoTypedOnceIsNotTreatedAsTaught() {
        // Learner has no storage in unit tests, so its counts can be driven directly.
        Learner.learn("this", "iaqz")
        assertTrue(!Learner.contains("iaqz"))
        Learner.learn("this", "iaqz")
        assertTrue(Learner.contains("iaqz"))
    }

    // --- suggestion bar ----------------------------------------------------------------------

    private fun bar(word: String, prev: String) = Suggestions.forWord(word, prev).map { it.text }

    @Test
    fun barShowsTheSystemCheckersSuggestionsForATypo() {
        Speller.cacheResult("wxqzj", listOf("world", "word", "two words", "wxqzj"))   // junk entries are filtered out
        assertEquals(listOf("wxqzj", "world", "word"), bar("wxqzj", ""))
    }

    @Test
    fun barLeavesOutTheSystemSuggestionsWhenTheirSwitchOrTheBarFixIsOff() {
        Speller.cacheResult("wxqzk", listOf("world", "word"))
        SpellConfig.useSystem = false
        assertEquals(listOf("wxqzk", "", ""), bar("wxqzk", ""))
        SpellConfig.useSystem = true
        SpellConfig.suggestInBar = false
        assertEquals(listOf("wxqzk", "", ""), bar("wxqzk", ""))
    }

    @Test
    fun barShowsTheContextFixFirstSoYouCanSeeWhatWillChange() {
        assertEquals("test", bar("teat", "a")[1])
        assertEquals("is", bar("ia", "this")[1])
        SpellConfig.suggestInBar = false
        assertTrue("test" !in bar("teat", "a"))
    }

    @Test
    fun barLeavesNormalWordsAlone() {
        val b = bar("unfortun", "")
        assertEquals("unfortun", b[0])
        assertTrue(b.toString(), b[1].startsWith("unfortun") && b[1].length > 8)   // ordinary completions, not a "fix"
    }

    @Test
    fun barPutsTheCorrectionTableFirstBecauseThatIsWhatSpaceApplies() {
        Speller.cacheResult("definatly", listOf("defiantly", "definitely"))
        assertEquals(listOf("definatly", "definitely", "defiantly"), bar("definatly", "this"))
        assertEquals("definitely", AutoCorrect.fix("definatly"))
    }

    // --- learned words list --------------------------------------------------------------------

    @Test
    fun learnedWordsListSortsByUseAndRemovesOneWordWithItsPairs() {
        repeat(3) { Learner.learn("zqxfirst", "zqxalpha") }
        Learner.learn("zqxfirst", "zqxbeta")
        Learner.learn("zqxbeta", "zqxgamma")
        val mine = Learner.all().filter { it.word.startsWith("zqx") }
        assertEquals(listOf("zqxalpha", "zqxbeta", "zqxgamma"), mine.map { it.word })
        assertEquals(listOf(3, 1, 1), mine.map { it.count })
        assertTrue("zqxalpha" in Learner.next("zqxfirst", 5))

        Learner.remove("zqxalpha")
        assertEquals(listOf("zqxbeta", "zqxgamma"), Learner.all().filter { it.word.startsWith("zqx") }.map { it.word })
        assertTrue("zqxalpha" !in Learner.next("zqxfirst", 5))       // its pairs went with it
        assertTrue("zqxbeta" in Learner.next("zqxfirst", 5))          // everything else is untouched

        Learner.remove("zqxbeta")
        Learner.remove("zqxgamma")
        assertEquals(emptyList<String>(), Learner.all().filter { it.word.startsWith("zqx") }.map { it.word })
    }
}
