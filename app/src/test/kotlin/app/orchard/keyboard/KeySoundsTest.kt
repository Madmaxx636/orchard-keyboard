package app.orchard.keyboard

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeySoundsTest {
    private fun rms(a: ShortArray, from: Int, to: Int): Double =
        sqrt((from until to).sumOf { (a[it].toDouble() * a[it]) } / (to - from))

    private fun ms(m: Double) = (KeySounds.SAMPLE_RATE * m / 1000).toInt()

    private fun zeroCrossings(a: ShortArray, to: Int) = (1 until to).count { (a[it - 1] < 0) != (a[it] < 0) }

    @Test
    fun everyClickIsShortAndAtASaneVolume() {
        for (kind in KeySounds.Kind.entries) {
            val s = KeySounds.synth(kind)
            assertEquals(kind.name, ms(45.0), s.size)                       // 45 ms: a click, not a beep
            val peak = s.maxOf { abs(it.toInt()) } / 32767.0
            assertTrue("$kind peak $peak", peak in 0.5..0.6)                 // loud enough, never clipping
        }
    }

    @Test
    fun clicksStartCleanlyHitAtOnceAndDieAway() {
        for (kind in KeySounds.Kind.entries) {
            val s = KeySounds.synth(kind)
            assertTrue("$kind starts at zero", abs(s[0].toInt()) < 2000)     // no pop at the start
            val peakAt = s.indices.maxByOrNull { abs(s[it].toInt()) }!!
            assertTrue("$kind peaks within 4 ms (was ${peakAt * 1000 / KeySounds.SAMPLE_RATE} ms)", peakAt < ms(4.0))
            assertTrue("$kind decays", rms(s, s.size - ms(10.0), s.size) < 0.05 * rms(s, 0, ms(10.0)))
            assertTrue("$kind ends at zero", abs(s.last().toInt()) < 50)      // no click at the end
        }
    }

    @Test
    fun threeVoicesGetLowerInTheOrderLettersDeleteModifier() {
        val letter = zeroCrossings(KeySounds.synth(KeySounds.Kind.LETTER), ms(15.0))
        val delete = zeroCrossings(KeySounds.synth(KeySounds.Kind.DELETE), ms(15.0))
        val modifier = zeroCrossings(KeySounds.synth(KeySounds.Kind.MODIFIER), ms(15.0))
        assertTrue("letter $letter > delete $delete", letter > delete)
        assertTrue("delete $delete > modifier $modifier", delete > modifier)
    }

    @Test
    fun theSoundsAreTheSameEveryTime() {
        for (kind in KeySounds.Kind.entries) assertArrayEquals(KeySounds.synth(kind), KeySounds.synth(kind))
    }

    @Test
    fun wavFileIsAValidMonoSixteenBitFile() {
        val samples = KeySounds.synth(KeySounds.Kind.LETTER)
        val wav = KeySounds.wav(samples)
        assertEquals(44 + samples.size * 2, wav.size)
        val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals(1, b.getShort(20).toInt())                              // PCM
        assertEquals(1, b.getShort(22).toInt())                              // mono
        assertEquals(KeySounds.SAMPLE_RATE, b.getInt(24))
        assertEquals(16, b.getShort(34).toInt())
        assertEquals(samples.size * 2, b.getInt(40))
        assertEquals(samples[100], b.getShort(44 + 200))                     // the audio is where the header says
    }

    @Test
    fun everyToneIsStillACleanClickInAllThreeVoices() {
        for (tone in KeySounds.Tone.entries) for (kind in KeySounds.Kind.entries) {
            val s = KeySounds.synth(kind, tone)
            val name = "$tone/$kind"
            assertEquals(name, KeySounds.length(tone), s.size)
            assertTrue("$name peak", s.maxOf { abs(it.toInt()) } / 32767.0 in 0.5..0.6)
            assertTrue("$name starts at zero", abs(s[0].toInt()) < 2000)
            assertTrue("$name decays", rms(s, s.size - ms(10.0), s.size) < 0.05 * rms(s, 0, ms(10.0)))
            assertTrue("$name ends at zero", abs(s.last().toInt()) < 50)
        }
    }

    @Test
    fun tonesDifferInPitchFromDeepUpToCrisp() {
        fun pitch(t: KeySounds.Tone) = zeroCrossings(KeySounds.synth(KeySounds.Kind.LETTER, t), ms(15.0))
        val deep = pitch(KeySounds.Tone.DEEP)
        val soft = pitch(KeySounds.Tone.SOFT)
        val classic = pitch(KeySounds.Tone.CLASSIC)
        val crisp = pitch(KeySounds.Tone.CRISP)
        assertTrue("deep $deep < soft $soft", deep < soft)
        assertTrue("soft $soft < classic $classic", soft < classic)
        assertTrue("classic $classic < crisp $crisp", classic < crisp)
    }

    @Test
    fun theDefaultToneIsExactlyWhatShippedBefore() {
        assertArrayEquals(KeySounds.synth(KeySounds.Kind.LETTER), KeySounds.synth(KeySounds.Kind.LETTER, KeySounds.Tone.CLASSIC))
        assertEquals(KeySounds.Tone.CLASSIC, KeySounds.Tone.entries[0])
    }

    @Test
    fun shippedDefaultsAreSoftFullVolumePlus29() {
        assertEquals(KeySounds.Tone.SOFT, KeySounds.Tone.entries[Prefs.DEFAULT_SOUND_TONE])
        assertEquals(100, Prefs.DEFAULT_SOUND_VOLUME)
        assertEquals(29, Prefs.DEFAULT_SOUND_PITCH)
        assertTrue(Prefs.DEFAULT_SOUND_PITCH in -30..30)                      // inside the slider's range
        assertTrue(1f + Prefs.DEFAULT_SOUND_PITCH / 100f in 0.5f..2f)         // and a legal playback rate
    }
}
