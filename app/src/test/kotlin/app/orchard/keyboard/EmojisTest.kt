package app.orchard.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojisTest {
    @Test fun everyTabButTheFirstHasACategory() {
        // The first tab is the recently used emoji, which are not a fixed list.
        assertEquals(Emojis.tabIcons.size - 1, Emojis.categories.size)
    }

    @Test fun everyTabHasAName() {
        assertEquals(Emojis.tabIcons.size, KeyDescriptions.emojiTabs.size)
    }

    @Test fun noCategoryIsEmptyOrBlankOrRepeatsAnEmoji() {
        for ((i, list) in Emojis.categories.withIndex()) {
            assertTrue("category $i is empty", list.isNotEmpty())
            assertTrue("category $i has a blank entry", list.none { it.isBlank() })
            val repeated = list.groupBy { it }.filter { it.value.size > 1 }.keys
            assertTrue("category $i repeats $repeated", repeated.isEmpty())
        }
    }

    @Test fun anEmojiIsOnlyInOneCategory() {
        val all = Emojis.categories.flatten()
        val repeated = all.groupBy { it }.filter { it.value.size > 1 }.keys
        assertTrue("In more than one category: $repeated", repeated.isEmpty())
    }

    @Test fun theFlagsAreInTheLastCategory() {
        assertTrue("🇺🇸" in Emojis.categories.last())   // US flag
        assertTrue(Emojis.categories.last().size >= 30)
    }
}
