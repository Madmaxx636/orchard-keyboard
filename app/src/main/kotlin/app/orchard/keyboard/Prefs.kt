package app.orchard.keyboard

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private fun sp(c: Context): SharedPreferences = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun haptic(c: Context) = sp(c).getBoolean("haptic", true)
    fun sound(c: Context) = sp(c).getBoolean("sound", true)
    fun popups(c: Context) = sp(c).getBoolean("popups", true)
    fun suggestions(c: Context) = sp(c).getBoolean("suggestions", true)
    fun doubleSpacePeriod(c: Context) = sp(c).getBoolean("double_space", true)
    fun autoCorrect(c: Context) = sp(c).getBoolean("auto_correct", true)
    fun smartPunct(c: Context) = sp(c).getBoolean("smart_punct", true)
    fun learn(c: Context) = sp(c).getBoolean("learn", true)
    fun spellFix(c: Context) = sp(c).getBoolean("spell_fix", true)
    fun fixMisspellings(c: Context) = sp(c).getBoolean("fix_misspellings", true)
    fun shortcuts(c: Context) = sp(c).getBoolean("shortcuts", true)
    fun spellContext(c: Context) = sp(c).getBoolean("spell_context", true)
    fun spellNames(c: Context) = sp(c).getBoolean("spell_names", true)
    fun spellBar(c: Context) = sp(c).getBoolean("spell_bar", true)
    fun spellSystem(c: Context) = sp(c).getBoolean("spell_system", c.resources.getBoolean(R.bool.spell_system_default))
    /** 0 = careful, 1 = balanced, 2 = eager. */
    fun spellStrength(c: Context) = sp(c).getInt("spell_strength", 1)
    fun autoCap(c: Context) = sp(c).getBoolean("auto_cap", true)

    /** 0 = follow system, 1 = light, 2 = dark. */
    fun theme(c: Context) = sp(c).getInt("theme", 0)
        /** 0 = iPhone-style synthesized clicks, 1 = the system's own key click. */
    fun soundStyle(c: Context) = sp(c).getInt("sound_style", 0)
    // Defaults for the iPhone-style clicks, chosen by ear: Soft, full volume, pitched up 29%.
    const val DEFAULT_SOUND_TONE = 1        // 0 Classic, 1 Soft, 2 Crisp, 3 Deep
    const val DEFAULT_SOUND_VOLUME = 100    // 0 to 100
    const val DEFAULT_SOUND_PITCH = 29      // percent, -30 to +30

    /** Which character the clicks have: 0 Classic, 1 Soft, 2 Crisp, 3 Deep. */
    fun soundTone(c: Context) = sp(c).getInt("sound_tone", DEFAULT_SOUND_TONE)
    /** Click volume, 0 to 100. */
    fun soundVolume(c: Context) = sp(c).getInt("sound_volume", DEFAULT_SOUND_VOLUME)
    /** Click pitch shift in percent, -30 to +30. */
    fun soundPitch(c: Context) = sp(c).getInt("sound_pitch", DEFAULT_SOUND_PITCH)
    /** The keyboard's visual era, as an index into [Look]. */
    fun look(c: Context): Int {
        val p = sp(c)
        if (p.contains("look2")) return p.getInt("look2", Look.DEFAULT.ordinal)
        // Versions before 1.6 stored an index into five looks; the first two (Classic, Gradient) were removed, so Flat, Modern and Glass moved up by two.
        val old = p.getInt("look", -1)
        return if (old >= 2) old - 2 else Look.DEFAULT.ordinal
    }
    /** Whether text is set in the bundled Inter font (closest to the iPhone's) or the phone's own. */
    fun useInter(c: Context) = sp(c).getBoolean("use_inter", true)
    /** 0 = compact, 1 = standard, 2 = tall, 3 = extra tall. */
    fun size(c: Context) = sp(c).getInt("size", 1).coerceIn(0, 3)
    /** 0 = off, 1 = keyboard hugs the left edge, 2 = hugs the right edge. */
    fun oneHanded(c: Context) = sp(c).getInt("one_handed", 0)
    fun accent(c: Context) = sp(c).getInt("accent", 0)
    const val DEFAULT_BOTTOM_SPACE = 6      // dp
    const val MAX_BOTTOM_SPACE = 60         // dp
    /** Empty space under the bottom row of keys, in dp (gesture bars and rounded corners can need more). */
    fun bottomSpace(c: Context) = sp(c).getInt("bottom_space", DEFAULT_BOTTOM_SPACE).coerceIn(0, MAX_BOTTOM_SPACE)
    /** Holding a letter or punctuation key shows its accents and alternates. */
    fun holdForAlternates(c: Context) = sp(c).getBoolean("hold_alternates", false)
    /** Swiping down on a letter types its number or symbol. Off by default, so a slipping thumb never types one. */
    fun flickDown(c: Context) = sp(c).getBoolean("flick_down", false)
    /** Holding the 123 key opens a number pad. */
    fun holdForNumpad(c: Context) = sp(c).getBoolean("hold_numpad", true)

    fun recents(c: Context): List<String> =
        sp(c).getString("recents", "").orEmpty().split(' ').filter { it.isNotBlank() }

    fun set(c: Context, key: String, value: Boolean) = sp(c).edit().putBoolean(key, value).apply()
    fun set(c: Context, key: String, value: Int) = sp(c).edit().putInt(key, value).apply()

    fun addRecent(c: Context, emoji: String) {
        val list = (listOf(emoji) + recents(c).filter { it != emoji }).take(28)
        sp(c).edit().putString("recents", list.joinToString(" ")).apply()
    }
}
