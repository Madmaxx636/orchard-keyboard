package app.orchard.keyboard

import android.content.Context
import java.io.File

/**
 * Remembers the words you type and which word tends to follow which, so they rank first in completions and
 * next-word predictions. Everything stays in one file in the app's private storage; nothing leaves the phone.
 */
object Learner {
    private class Entry(var form: String, var count: Int)

    private const val MAX_WORDS = 6000
    private const val KEEP_WORDS = 5000
    private const val MAX_PAIRS = 8000
    private const val SAVE_EVERY = 30
    private const val TAUGHT = 2

    private val words = HashMap<String, Entry>()
    private val pairs = HashMap<String, HashMap<String, Int>>()
    private var file: File? = null
    private var pending = 0

    @Synchronized
    fun init(context: Context) = initWith(File(context.applicationContext.filesDir, "learned.txt"))

    /** Starts from [f], which is read if it exists and written to from then on. Does nothing if already started. */
    @Synchronized
    internal fun initWith(f: File) {
        if (file != null) return
        file = f
        if (!f.exists()) return
        f.forEachLine { line ->
            val p = line.split('\t')
            val n = p.lastOrNull()?.toIntOrNull() ?: return@forEachLine
            when {
                p[0] == "u" && p.size == 3 -> words[p[1].lowercase()] = Entry(p[1], n)
                p[0] == "b" && p.size == 4 -> pairs.getOrPut(p[1]) { HashMap() }[p[2]] = n
            }
        }
    }

    /** Counts [word] (and that it followed [prev], when known). [word] keeps the casing it should be suggested in. */
    @Synchronized
    fun learn(prev: String, word: String) {
        val w = word.replace('’', '\'')
        if (w.length !in 2..24) return
        val key = w.lowercase()
        val e = words.getOrPut(key) { Entry(w, 0) }
        e.count++
        e.form = w
        if (prev.isNotEmpty()) {
            val m = pairs.getOrPut(prev) { HashMap() }
            m[key] = (m[key] ?: 0) + 1
        }
        if (++pending >= SAVE_EVERY) {
            prune()
            saveLocked()
        }
    }

    /**
     * Whether the user has clearly taught the keyboard this word: they have typed it at least [TAUGHT] times.
     * One slip must not make a typo permanent, so a single occurrence does not count. (Completions still use it.)
     */
    @Synchronized
    fun contains(lowerWord: String) = (words[lowerWord]?.count ?: 0) >= TAUGHT

    /** Learned words starting with [prefix], most used first. */
    @Synchronized
    fun completions(prefix: String, limit: Int): List<String> =
        words.values
            .filter { it.form.length > prefix.length && it.form.startsWith(prefix, ignoreCase = true) }
            .sortedByDescending { it.count }
            .take(limit)
            .map { it.form }

    /** How many words have been learned, without listing them. */
    @Synchronized
    fun size() = words.size

    /** Forgets everything in memory and lets [initWith] start again. Tests only. */
    @Synchronized
    internal fun resetForTest() {
        words.clear()
        pairs.clear()
        pending = 0
        file = null
    }

    /** A word the keyboard has learned, and how many times you have typed it. */
    data class LearnedWord(val word: String, val count: Int)

    /** Everything learned, most used first (ties alphabetical). */
    @Synchronized
    fun all(): List<LearnedWord> =
        words.values.map { LearnedWord(it.form, it.count) }.sortedWith(compareBy({ -it.count }, { it.word.lowercase() }))

    /** Forgets one word, and every pair it appears in. Saved straight away. */
    @Synchronized
    fun remove(lowerWord: String) {
        words.remove(lowerWord)
        pairs.remove(lowerWord)
        pairs.values.forEach { it.remove(lowerWord) }
        pairs.entries.removeAll { it.value.isEmpty() }
        pending++
        saveLocked()
    }

    /** Words you usually type after [prev], most used first. */
    @Synchronized
    fun next(prev: String, limit: Int): List<String> {
        if (prev.isEmpty()) return emptyList()
        return pairs[prev].orEmpty().entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { words[it.key]?.form ?: it.key }
    }

    @Synchronized
    fun save() {
        if (pending > 0) saveLocked()
    }

    @Synchronized
    fun clear(context: Context) {
        init(context)
        words.clear()
        pairs.clear()
        pending = 0
        file?.delete()
    }

    private fun prune() {
        if (words.size > MAX_WORDS) {
            val drop = words.entries.sortedBy { it.value.count }.take(words.size - KEEP_WORDS).map { it.key }
            drop.forEach { words.remove(it) }
        }
        if (pairs.values.sumOf { it.size } > MAX_PAIRS) {
            pairs.values.forEach { m -> m.entries.removeAll { it.value <= 1 } }
            pairs.entries.removeAll { it.value.isEmpty() }
        }
    }

    private fun saveLocked() {
        val f = file ?: return
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.bufferedWriter().use { out ->
            words.values.forEach { out.write("u\t${it.form}\t${it.count}\n") }
            pairs.forEach { (prev, m) -> m.forEach { (next, n) -> out.write("b\t$prev\t$next\t$n\n") } }
        }
        tmp.renameTo(f)
        pending = 0
    }
}
