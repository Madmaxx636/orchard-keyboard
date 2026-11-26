package app.orchard.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager

/**
 * Asks Android's system spell checker about the word being typed. Only used when the "system spell checker" switch
 * is on (default: on in the Google edition, off in the Offline edition); when it is off, no session is ever opened.
 *
 * The answer arrives asynchronously, so each word is requested while it is being typed and the result cached;
 * by the time the word is finished, [lookup] can answer straight away. If the system has no spell checker
 * enabled, nothing is ever cached and the keyboard falls back to its own lists.
 */
object Speller {
    var onResult: (() -> Unit)? = null

    private val main by lazy { Handler(Looper.getMainLooper()) }
    private var session: SpellCheckerSession? = null
    private val cache = HashMap<String, List<String>>()     // lowercase word -> suggestions (empty = looks fine)
    private val pending = HashMap<Int, String>()            // request cookie -> lowercase word
    private var nextCookie = 1

    private val listener = object : SpellCheckerSession.SpellCheckerSessionListener {
        override fun onGetSuggestions(results: Array<SuggestionsInfo>?) {}

        // The caches are only touched on the main thread, whichever thread the system calls us on.
        override fun onGetSentenceSuggestions(results: Array<SentenceSuggestionsInfo>?) {
            main.post { handleResults(results) }
        }

        private fun handleResults(results: Array<SentenceSuggestionsInfo>?) {
            var changed = false
            for (sentence in results.orEmpty()) {
                for (i in 0 until sentence.suggestionsCount) {
                    val info = sentence.getSuggestionsInfoAt(i)
                    val word = pending.remove(info.cookie) ?: pending.values.singleOrNull() ?: continue
                    val typo = info.suggestionsAttributes and SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO != 0
                    cacheResult(word, if (typo) (0 until info.suggestionsCount).map { info.getSuggestionAt(it) } else emptyList())
                    changed = true
                }
            }
            if (changed) onResult?.invoke()
        }
    }

    fun init(context: Context) {
        if (session != null) return
        val tsm = context.getSystemService(TextServicesManager::class.java) ?: return
        session = tsm.newSpellCheckerSession(null, null, listener, true)
        android.util.Log.i("OrchardSpell", "system spell checker session opened: ${session != null}")
    }

    fun request(word: String) {
        val s = session ?: return
        val lower = word.lowercase()
        if (cache.containsKey(lower) || pending.containsValue(lower)) return
        if (cache.size > 500) cache.clear()
        val cookie = nextCookie++
        pending[cookie] = lower
        @Suppress("DEPRECATION")
        s.getSentenceSuggestions(arrayOf(TextInfo(word, cookie, 0)), 3)
    }

    /** Remembers the checker's answer for a word (also used by tests). */
    internal fun cacheResult(lowerWord: String, suggestions: List<String>) {
        cache[lowerWord] = suggestions
    }

    /** The system checker's top suggestion for [word], if it flagged it as a typo and we have already asked. */
    fun lookup(word: String): String? = cache[word.lowercase()]?.firstOrNull()

    /** All the suggestions the checker gave for [word] (best first), or empty if it did not flag it or we have not asked. */
    fun suggestions(word: String): List<String> = cache[word.lowercase()].orEmpty()

    fun shutdown() {
        if (session != null) android.util.Log.i("OrchardSpell", "system spell checker session closed")
        session?.close()
        session = null
        pending.clear()
        cache.clear()
    }
}
