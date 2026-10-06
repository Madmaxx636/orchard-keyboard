package app.orchard.keyboard

import android.content.Context

/** Offline edition: there is no system spell checker involved, so every call does nothing. */
object Speller {
    /** The Settings screen only shows the system-checker switch when this is true. */
    const val supported = false

    var onResult: (() -> Unit)? = null

    fun init(context: Context) {}

    fun request(word: String) {}

    fun lookup(word: String): String? = null

    fun shutdown() {}
}
