package app.orchard.keyboard

import android.content.Context

/**
 * The bundled word lists, shared by suggestions and spelling correction.
 *
 * - `words.txt`: ~100,000 real words, most frequent first. Drives completions; the top [RANKED] also rank typo fixes.
 * - `misspellings.txt`: ~4,300 known misspellings and their usual fixes (Wikipedia's list of common misspellings).
 * - `bigrams.txt`: ~237,000 common word pairs with how often each occurs, sorted so a word's followers are one run of lines.
 * - `names.txt`: ~53,000 first names, common surnames, cities and countries, sorted. Never flagged as typos, and only offered as
 *   completions when a word is started with a capital letter.
 * - `dictionary.txt`: ~378,000 words, sorted. Decides what counts as a real word. Kept as one byte array and
 *   binary-searched, because a hash set of that many strings would cost tens of megabytes of memory.
 */
object WordLists {
    private const val RANKED = 50_000

    @Volatile var frequent: List<String> = emptyList()
        private set
    @Volatile private var dictionary = ByteArray(0)
    @Volatile private var names = ByteArray(0)
    /** The frequency list in alphabetical order, with each word's place in the frequency list, for finding completions of a prefix. */
    @Volatile private var alpha: Array<String> = emptyArray()
    @Volatile private var alphaRank = IntArray(0)
    @Volatile private var ranks: Map<String, Int> = emptyMap()
    @Volatile private var pools: Array<Pool> = emptyArray()
    @Volatile private var fixes: Map<String, String> = emptyMap()
    @Volatile private var bigrams = ByteArray(0)
    @Volatile private var cachedPrev = ""
    @Volatile private var cachedNext: List<String> = emptyList()

    /** The commonest words starting with one letter, most frequent first, with each word's overall rank. */
    class Pool(val words: Array<String>, val ranks: IntArray)

    val ready get() = dictionary.isNotEmpty() && frequent.isNotEmpty()

    /** Loads both lists once, off the main thread. */
    fun init(context: Context) {
        if (ready) return
        val app = context.applicationContext
        Casing.init(app)
        Thread {
            val list = app.assets.open("words.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
            val fixes = HashMap<String, String>()
            app.assets.open("misspellings.txt").bufferedReader().useLines { lines ->
                lines.forEach { l -> l.split('\t').takeIf { it.size == 2 }?.let { fixes[it[0]] = it[1] } }
            }
            setData(
                list,
                app.assets.open("dictionary.txt").use { it.readBytes() },
                fixes,
                app.assets.open("bigrams.txt").use { it.readBytes() },
                app.assets.open("names.txt").use { it.readBytes() },
            )
        }.start()
    }

    /** Installs the lists. Also used by tests. [dictionary] must be newline-terminated and byte-sorted. */
    internal fun setData(
        list: List<String>,
        dictionary: ByteArray,
        fixes: Map<String, String> = emptyMap(),
        bigrams: ByteArray = ByteArray(0),
        names: ByteArray = ByteArray(0),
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
        this.bigrams = bigrams
        this.names = names
        cachedPrev = ""
        cachedNext = emptyList()
        pools = Array(26) { Pool(words[it].toTypedArray(), wordRanks[it].toIntArray()) }
        val order = list.indices.sortedWith { a, b -> list[a].compareTo(list[b]) }
        alphaRank = IntArray(order.size) { order[it] }
        alpha = Array(order.size) { list[order[it]] }
        this.dictionary = dictionary
        frequent = list   // assigned last: with the dictionary, its being non-empty is the "ready" signal
    }

    /** Common words starting with [letter], most frequent first. */
    fun pool(letter: Char): Pool? = pools.getOrNull(letter - 'a')

    /**
     * The [limit] most frequent words that start with [prefix] (lowercase) and are longer than it, most frequent first.
     * Found by binary search in the alphabetical copy of the list, so the cost depends on how many words share the prefix,
     * not on the size of the whole list.
     */
    fun completions(prefix: String, limit: Int): List<String> {
        val a = alpha
        if (a.isEmpty() || prefix.isEmpty()) return emptyList()
        var lo = 0
        var hi = a.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (a[mid] < prefix) lo = mid + 1 else hi = mid
        }
        var end = lo
        while (end < a.size && a[end].startsWith(prefix)) end++
        val frequentList = frequent
        // A short prefix matches thousands of words, but then the first matches in frequency order are found almost at once.
        if (end - lo > 1500) {
            val out = ArrayList<String>(limit)
            for (w in frequentList) {
                if (w.length > prefix.length && w.startsWith(prefix)) {
                    out += w
                    if (out.size == limit) break
                }
            }
            return out
        }
        val ranks = alphaRank
        // Keep the best [limit] ranks seen so far in a max-heap.
        val heap = java.util.PriorityQueue<Int>(limit + 1, compareByDescending { it })
        for (i in lo until end) {
            if (a[i].length > prefix.length) {
                heap.add(ranks[i])
                if (heap.size > limit) heap.poll()
            }
        }
        return heap.sorted().map { frequentList[it] }
    }

    /** Dictionary words starting with [prefix] (any word, however rare), shortest first. */
    fun dictionaryCompletions(prefix: String, limit: Int): List<String> = completionsIn(dictionary, prefix, limit)

    /** Names and places starting with [prefix] (lowercase), shortest first. Callers capitalise them. */
    fun nameCompletions(prefix: String, limit: Int): List<String> = completionsIn(names, prefix, limit)

    private fun completionsIn(d: ByteArray, prefix: String, limit: Int): List<String> {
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

    /**
     * Words that most often follow [prev] in ordinary text, most common first (up to 8).
     * The pair table is sorted, so the words after [prev] are one contiguous run of lines.
     */
    fun nextWords(prev: String): List<String> {
        if (prev.isEmpty()) return emptyList()
        if (prev == cachedPrev) return cachedNext
        val d = bigrams
        val found = ArrayList<Pair<String, Int>>()
        val prefix = "$prev "
        var i = lowerBound(d, prefix)
        while (i < d.size) {
            var e = i
            while (d[e] != '\n'.code.toByte()) e++
            val line = String(d, i, e - i, Charsets.US_ASCII)
            if (!line.startsWith(prefix)) break
            val parts = line.split(' ')
            if (parts.size == 3) found += parts[1] to (parts[2].toIntOrNull() ?: 0)
            i = e + 1
        }
        val result = found.sortedByDescending { it.second }.take(8).map { it.first }
        cachedPrev = prev
        cachedNext = result
        return result
    }

    /**
     * How common the pair "[prev] [word]" is: 0 if it never appears in the pair table, otherwise 1 plus the base-2
     * logarithm of its count (so bigger means likelier).
     */
    fun pairLevel(prev: String, word: String): Int {
        val d = bigrams
        if (d.isEmpty()) return 0
        val prefix = "$prev $word "
        val i = lowerBound(d, prefix)
        if (i >= d.size) return 0
        var e = i
        while (d[e] != '\n'.code.toByte()) e++
        val line = String(d, i, e - i, Charsets.US_ASCII)
        if (!line.startsWith(prefix)) return 0
        return (line.substring(prefix.length).toIntOrNull() ?: 0) + 1
    }

    /** Frequency rank of [word] (0 = most common) if it is among the commonest words, else null. */
    fun rank(word: String): Int? = ranks[word]

    /** A name or place that is not an ordinary word, so it can safely be capitalised wherever it appears. */
    fun isNameOnly(lowerWord: String): Boolean = containsSorted(names, lowerWord) && !containsSorted(dictionary, lowerWord)

    fun contains(lowerWord: String): Boolean = containsSorted(dictionary, lowerWord) || containsSorted(names, lowerWord)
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
