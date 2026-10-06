package app.orchard.keyboard

import android.content.Context

/**
 * The bundled word lists, shared by suggestions and spelling correction.
 *
 * - `words.txt`: ~100,000 real words, most frequent first. Drives completions; the top [RANKED] also rank typo fixes.
 * - `misspellings.txt`: ~4,300 known misspellings and their usual fixes (Wikipedia's list of common misspellings).
 * - `bigrams.txt`: for ~15,000 common words, the 8 words that most often follow them.
 * - `dictionary.txt`: ~378,000 words, sorted. Decides what counts as a real word. Kept as one byte array and
 *   binary-searched, because a hash set of that many strings would cost tens of megabytes of memory.
 */
object WordLists {
    private const val RANKED = 50_000

    @Volatile var frequent: List<String> = emptyList()
        private set
    @Volatile private var dictionary = ByteArray(0)
    @Volatile private var ranks: Map<String, Int> = emptyMap()
    @Volatile private var pools: Array<Pool> = emptyArray()
    @Volatile private var fixes: Map<String, String> = emptyMap()
    @Volatile private var nexts: Map<String, List<String>> = emptyMap()

    /** The commonest words starting with one letter, most frequent first, with each word's overall rank. */
    class Pool(val words: Array<String>, val ranks: IntArray)

    val ready get() = dictionary.isNotEmpty() && frequent.isNotEmpty()

    /** Loads both lists once, off the main thread. */
    fun init(context: Context) {
        if (ready) return
        val app = context.applicationContext
        Thread {
            val list = app.assets.open("words.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
            val fixes = HashMap<String, String>()
            app.assets.open("misspellings.txt").bufferedReader().useLines { lines ->
                lines.forEach { l -> l.split('\t').takeIf { it.size == 2 }?.let { fixes[it[0]] = it[1] } }
            }
            val nexts = HashMap<String, List<String>>()
            app.assets.open("bigrams.txt").bufferedReader().useLines { lines ->
                lines.forEach { l -> l.split(' ').takeIf { it.size >= 2 }?.let { nexts[it[0]] = it.drop(1) } }
            }
            setData(list, app.assets.open("dictionary.txt").use { it.readBytes() }, fixes, nexts)
        }.start()
    }

    /** Installs the lists. Also used by tests. [dictionary] must be newline-terminated and byte-sorted. */
    internal fun setData(
        list: List<String>,
        dictionary: ByteArray,
        fixes: Map<String, String> = emptyMap(),
        nexts: Map<String, List<String>> = emptyMap(),
    ) {
        val rankMap = HashMap<String, Int>(RANKED * 2)
        val words = Array(26) { ArrayList<String>() }
        val wordRanks = Array(26) { ArrayList<Int>() }
        list.take(RANKED).forEachIndexed { i, w ->
            rankMap[w] = i
            val letter = w[0] - 'a'
            if (letter in 0..25) {
                words[letter].add(w)
                wordRanks[letter].add(i)
            }
        }
        ranks = rankMap
        this.fixes = fixes
        this.nexts = nexts
        pools = Array(26) { Pool(words[it].toTypedArray(), wordRanks[it].toIntArray()) }
        this.dictionary = dictionary
        frequent = list   // assigned last: with the dictionary, its being non-empty is the "ready" signal
    }

    /** Common words starting with [letter], most frequent first. */
    fun pool(letter: Char): Pool? = pools.getOrNull(letter - 'a')

    /** Dictionary words starting with [prefix] (any word, however rare), shortest first. */
    fun dictionaryCompletions(prefix: String, limit: Int): List<String> {
        val d = dictionary
        if (d.isEmpty() || prefix.isEmpty()) return emptyList()
        var i = lowerBound(d, prefix)
        val found = ArrayList<String>()
        while (i < d.size && found.size < 300) {
            var e = i
            while (d[e] != '\n'.code.toByte()) e++
            val line = String(d, i, e - i, Charsets.US_ASCII)
            if (!line.startsWith(prefix)) break
            if (line.length > prefix.length) found += line
            i = e + 1
        }
        return found.sortedBy { it.length }.take(limit)
    }

    /** The usual correction for a known misspelling (from Wikipedia's list), or null. */
    fun misspelling(lowerWord: String): String? = fixes[lowerWord]

    /** Words that most often follow [prev] in ordinary text, most common first. */
    fun nextWords(prev: String): List<String> = nexts[prev].orEmpty()

    /** Frequency rank of [word] (0 = most common) if it is among the commonest words, else null. */
    fun rank(word: String): Int? = ranks[word]

    fun contains(lowerWord: String): Boolean = containsSorted(dictionary, lowerWord)
}

/** Whether [word] is one of the newline-terminated, byte-sorted lines of [data]. */
internal fun containsSorted(data: ByteArray, word: String): Boolean {
    if (data.isEmpty() || word.isEmpty()) return false
    val key = word.toByteArray(Charsets.US_ASCII)
    // lo and hi always sit on line starts (or at the end of the data), so every probe lands inside a whole line.
    var lo = 0
    var hi = data.size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        var start = mid
        while (start > lo && data[start - 1] != '\n'.code.toByte()) start--
        var end = start
        while (end < data.size && data[end] != '\n'.code.toByte()) end++
        val cmp = compareLine(data, start, end, key)
        when {
            cmp == 0 -> return true
            cmp < 0 -> lo = end + 1
            else -> hi = start
        }
    }
    return false
}

/** Start offset of the first line in [data] that is >= [prefix] (or data.size if there is none). */
internal fun lowerBound(data: ByteArray, prefix: String): Int {
    val key = prefix.toByteArray(Charsets.US_ASCII)
    var lo = 0
    var hi = data.size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        var start = mid
        while (start > lo && data[start - 1] != '\n'.code.toByte()) start--
        var end = start
        while (end < data.size && data[end] != '\n'.code.toByte()) end++
        if (compareLine(data, start, end, key) < 0) lo = end + 1 else hi = start
    }
    return lo
}

private fun compareLine(data: ByteArray, start: Int, end: Int, key: ByteArray): Int {
    val len = end - start
    for (i in 0 until minOf(len, key.size)) {
        val d = data[start + i].toInt() and 0xFF
        val k = key[i].toInt() and 0xFF
        if (d != k) return d - k
    }
    return len - key.size
}
