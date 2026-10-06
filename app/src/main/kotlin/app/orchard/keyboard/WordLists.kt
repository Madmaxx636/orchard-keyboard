package app.orchard.keyboard

import android.content.Context

/**
 * The bundled word lists, shared by suggestions and spelling correction.
 *
 * - `words.txt`: ~100,000 real words, most frequent first. Drives completions; the top [RANKED] also rank typo fixes.
 * - `dictionary.txt`: ~378,000 words, sorted. Decides what counts as a real word. Kept as one byte array and
 *   binary-searched, because a hash set of that many strings would cost tens of megabytes of memory.
 */
object WordLists {
    private const val RANKED = 50_000

    @Volatile var frequent: List<String> = emptyList()
        private set
    @Volatile private var dictionary = ByteArray(0)
    @Volatile private var ranks: Map<String, Int> = emptyMap()

    val ready get() = dictionary.isNotEmpty() && frequent.isNotEmpty()

    /** Loads both lists once, off the main thread. */
    fun init(context: Context) {
        if (ready) return
        val app = context.applicationContext
        Thread {
            val list = app.assets.open("words.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
            val rankMap = HashMap<String, Int>(RANKED * 2)
            list.take(RANKED).forEachIndexed { i, w -> rankMap[w] = i }
            ranks = rankMap
            val dict = app.assets.open("dictionary.txt").use { it.readBytes() }
            frequent = list
            dictionary = dict   // assigned last: with `frequent`, its being non-empty is the "ready" signal
        }.start()
    }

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

private fun compareLine(data: ByteArray, start: Int, end: Int, key: ByteArray): Int {
    val len = end - start
    for (i in 0 until minOf(len, key.size)) {
        val d = data[start + i].toInt() and 0xFF
        val k = key[i].toInt() and 0xFF
        if (d != k) return d - k
    }
    return len - key.size
}
