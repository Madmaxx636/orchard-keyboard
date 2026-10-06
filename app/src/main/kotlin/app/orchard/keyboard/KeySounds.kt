package app.orchard.keyboard

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Key clicks in the style of the iPhone keyboard: a short, soft, wooden "tock", in three voices like iOS has
 * (letters, delete, and the lower one used for space, shift, return and mode keys).
 *
 * These are synthesised, not recordings: a few damped sine partials plus a tiny noise transient for the attack.
 * The constants in [Voice] are the knobs to turn if they should sound different.
 */
object KeySounds {
    enum class Kind { LETTER, DELETE, MODIFIER }

    /**
     * The character of the clicks. Each tone scales the base voices below: pitch multiplies every frequency, decay
     * multiplies how long each partial rings (longer = rounder), noise scales the attack transient (more = crisper).
     */
    enum class Tone(val label: String, val pitch: Double, val decay: Double, val noise: Double) {
        CLASSIC("Classic", 1.0, 1.0, 1.0),
        SOFT("Soft", 0.8, 1.3, 0.5),
        CRISP("Crisp", 1.25, 0.7, 1.4),
        DEEP("Deep", 0.62, 1.5, 0.6),
    }

    /** One click: damped sine partials as (frequency Hz, level, decay time constant seconds), plus a noise transient. */
    class Voice(val partials: List<Triple<Double, Double, Double>>, val noise: Double, val noiseDecay: Double)

    val voices = mapOf(
        Kind.LETTER to Voice(listOf(Triple(2100.0, 1.0, 0.0050), Triple(3400.0, 0.5, 0.0035), Triple(1350.0, 0.35, 0.0070)), 0.25, 0.0008),
        Kind.DELETE to Voice(listOf(Triple(1500.0, 1.0, 0.0060), Triple(2300.0, 0.5, 0.0040), Triple(950.0, 0.35, 0.0090)), 0.20, 0.0008),
        Kind.MODIFIER to Voice(listOf(Triple(1050.0, 1.0, 0.0080), Triple(1700.0, 0.5, 0.0050), Triple(700.0, 0.35, 0.0110)), 0.20, 0.0008),
    )

    const val SAMPLE_RATE = 44_100
    private const val DURATION_SECONDS = 0.045
    private const val PEAK = 0.55

    /** How many samples a click of this tone has: 45 ms, longer for tones that ring longer. */
    internal fun length(tone: Tone) = (SAMPLE_RATE * DURATION_SECONDS * maxOf(1.0, tone.decay)).toInt()

    /** The click as 16-bit samples. Deterministic: the noise transient uses a fixed seed. */
    internal fun synth(kind: Kind, tone: Tone = Tone.CLASSIC): ShortArray {
        val voice = voices.getValue(kind)
        val n = length(tone)
        val rnd = Random(kind.ordinal + 1)
        val raw = DoubleArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var v = 0.0
            for ((freq, level, tau) in voice.partials) {
                v += level * sin(2 * PI * freq * tone.pitch * t) * exp(-t / (tau * tone.decay))
            }
            v += voice.noise * tone.noise * (rnd.nextDouble() * 2 - 1) * exp(-t / voice.noiseDecay)
            val attack = if (t < 0.0003) t / 0.0003 else 1.0     // 0.3 ms ramp so it starts without a pop
            val release = if (i > n - 100) (n - i) / 100.0 else 1.0
            raw[i] = v * attack * release
        }
        val max = raw.maxOf { abs(it) }.coerceAtLeast(1e-9)
        return ShortArray(n) { (raw[it] / max * PEAK * Short.MAX_VALUE).toInt().toShort() }
    }

    /** A mono 16-bit PCM WAV file around [samples]. */
    internal fun wav(samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray()).putInt(36 + dataSize).put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2).putShort(2).putShort(16)
        buf.put("data".toByteArray()).putInt(dataSize)
        samples.forEach { buf.putShort(it) }
        return buf.array()
    }

    private var pool: SoundPool? = null
    private val ids = HashMap<Pair<Tone, Kind>, Int>()
    private val loaded = HashSet<Int>()
    private val main by lazy { Handler(Looper.getMainLooper()) }

    /** Builds the player, and loads the three clicks of [tone] if they are not loaded yet. Cheap to call on every key. */
    private fun ensure(context: Context, tone: Tone) {
        val p = pool ?: SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
            .also { np ->
                np.setOnLoadCompleteListener { _, id, status ->
                    android.util.Log.i("OrchardSound", "click $id loaded, status=$status")
                    if (status == 0) synchronized(loaded) { loaded += id }
                }
                pool = np
            }
        val dir = File(context.applicationContext.cacheDir, "keysounds").apply { mkdirs() }
        for (kind in Kind.entries) {
            if (ids.containsKey(tone to kind)) continue
            val f = File(dir, "${tone.name.lowercase()}_${kind.name.lowercase()}.wav")
            f.writeBytes(wav(synth(kind, tone)))
            ids[tone to kind] = p.load(f.path, 1)
        }
    }

    private fun tone(context: Context) = Tone.entries[Prefs.soundTone(context).coerceIn(0, Tone.entries.size - 1)]

    /** Warms the sounds up so the first key press is not silent. */
    fun prepare(context: Context) = ensure(context, tone(context))

    fun play(context: Context, kind: Kind) {
        val tone = tone(context)
        ensure(context, tone)
        val id = ids[tone to kind] ?: return
        if (synchronized(loaded) { id !in loaded }) return        // still loading: skip rather than block typing
        val volume = (Prefs.soundVolume(context) / 100f).coerceIn(0f, 1f)
        val rate = (1f + Prefs.soundPitch(context) / 100f).coerceIn(0.5f, 2f)
        val stream = pool?.play(id, volume, volume, 1, 0, rate) ?: 0
        if (stream == 0) android.util.Log.w("OrchardSound", "click $kind did not start")
    }

    /** Plays a letter, delete and space click in turn with the current settings, so a change can be heard. */
    fun preview(context: Context) {
        val app = context.applicationContext
        ensure(app, tone(app))
        listOf(Kind.LETTER to 150L, Kind.DELETE to 400L, Kind.MODIFIER to 650L).forEach { (kind, delay) ->
            main.postDelayed({ play(app, kind) }, delay)
        }
    }

    fun release() {
        pool?.release()
        pool = null
        ids.clear()
        synchronized(loaded) { loaded.clear() }
    }
}
