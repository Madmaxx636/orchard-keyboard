package app.orchard.keyboard

/** The accent colours offered in Settings, used by the keyboard (return key, highlights) and by the app itself. */
object Accents {
    val colors = intArrayOf(0xFF007AFF.toInt(), 0xFF34C759.toInt(), 0xFFFF9500.toInt(), 0xFFFF2D55.toInt(), 0xFFAF52DE.toInt())
    val names = listOf("Blue", "Green", "Orange", "Pink", "Purple")

    fun color(index: Int) = colors[index.coerceIn(0, colors.size - 1)]
}
