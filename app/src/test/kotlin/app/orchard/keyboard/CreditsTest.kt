package app.orchard.keyboard

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class CreditsTest {
    private val assets = File("src/main/assets")

    @Test
    fun theInAppCreditsNameEverySourceAndLicense() {
        val credits = File(assets, "licenses/credits.txt").readText()
        for (needed in listOf("Apple Inc.", "dwyl", "Unlicense", "wamerican", "SCOWL", "Kevin Atkinson", "Norvig", "Wikipedia", "CC BY-SA".let { "Attribution-ShareAlike 4.0" }, "Inter", "SIL Open Font License", "synthesized", "GeoNames", "Attribution 4.0", "Census")) {
            assertTrue("credits mention '$needed'", credits.contains(needed))
        }
        assertTrue("says what was changed in the Wikipedia list", credits.contains("Changes made"))
    }

    @Test
    fun theLicenseTextsThatMustTravelWithTheAppAreBundled() {
        assertTrue(File(assets, "licenses/SCOWL-copyright.txt").readText().contains("Kevin Atkinson"))
        assertTrue(File(assets, "licenses/SCOWL-copyright.txt").readText().contains("Permission to use, copy, modify, distribute and sell"))
        assertTrue(File(assets, "fonts/Inter-OFL.txt").readText().contains("SIL OPEN FONT LICENSE Version 1.1"))
    }

    @Test
    fun theRepositoryNoticeAndTheInAppCreditsAgreeOnTheSources() {
        val notice = File("../NOTICE.md").readText()
        for (source in listOf("words_alpha", "wamerican", "count_1w", "count_2w", "Wikipedia", "Inter", "GeoNames", "Census")) {
            assertTrue("NOTICE.md mentions $source", notice.contains(source))
        }
    }
}
