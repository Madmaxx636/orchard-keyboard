package app.orchard.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import kotlin.math.abs
import kotlin.math.max

/** Draws and handles touches for the whole keyboard: suggestion bar, keys, key pop-ups, emoji panel. */
class KeyboardView(context: Context) : View(context) {

    interface Listener {
        fun onText(text: String)
        fun onDelete()
        fun onDeleteWord()
        fun onReturn()
        fun onShift()
        fun onSpace()
        fun onGlobeLong()
        fun onSuggestion(index: Int)
        fun onCursorMove(steps: Int)
        fun onMic()
    }

    init {
        contentDescription = "Orchard Keyboard"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    var listener: Listener? = null

    var layer = Layer.LETTERS
        set(value) {
            if (field == value) return
            field = value
            if (value == Layer.EMOJI) buildEmoji()
            rebuild()
        }

    var shift = Shift.OFF
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            announceChange()
        }

    var suggestions: List<String> = emptyList()
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            announceChange()
        }

    var showMic = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private var returnLabel = "return"

    fun setReturnKey(label: String) {
        returnLabel = label
        invalidate()
    }

    // --- preferences that affect layout / look ---------------------------------------------

    private var oneHanded = 0
    private var sizeScale = 1f
    private var themePref = 0
    private var look = Look.DEFAULT
    private var accent = 0xFF007AFF.toInt()
    // Read once per settings change instead of on every frame.
    private var showPopups = true
    /** True in password fields: no pop-up bubble over the key, so nobody watching sees what is being typed. */
    var secretField = false
    private var interOn = true

    fun applyPrefs() {
        oneHanded = Prefs.oneHanded(context)
        sizeScale = when (Prefs.size(context)) { 0 -> 0.9f; 2 -> 1.12f; 3 -> 1.25f; else -> 1f }
        themePref = Prefs.theme(context)
        look = Look.fromIndex(Prefs.look(context))
        accent = Accents.color(Prefs.accent(context))
        showPopups = Prefs.popups(context)
        interOn = Prefs.useInter(context)
        faces.clear()
        gradients.clear()
        padBottom = dp(Prefs.bottomSpace(context).toFloat())
        requestLayout()
        rebuild()
    }

    // --- geometry --------------------------------------------------------------------------

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density
    private fun sp(v: Float) = v * resources.displayMetrics.scaledDensity

    private val padSide = dp(2f)
    private val gapH = dp(4.5f)
    private val padTop = dp(10f)
    private var padBottom = dp(Prefs.DEFAULT_BOTTOM_SPACE.toFloat())
    private var keyH = dp(46f)
    private var gapV = dp(11f)
    private var sugH = dp(44f)
    private val OPAQUE = 0xFF000000.toInt()
    private var radius = dp(5.5f)          // follows the look; set at the start of each draw
    private val vacant = RectF()
    private var barLeft = 0f
    private var barRight = 0f

    private var rows: List<List<Key>> = Layouts.build(Layer.LETTERS)

    private fun updateMetrics() {
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        keyH = dp(if (land) 36f else 50f) * sizeScale
        gapV = dp(if (land) 7f else 11f)
        sugH = dp(if (land) 36f else 44f)
    }

    // Held in a field because SharedPreferences only keeps a weak reference to its listeners.
    private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> applyPrefs() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyPrefs()
        context.getSharedPreferences("prefs", Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        updateMetrics()
        val h = sugH + padTop + 4 * keyH + 3 * gapV + padBottom
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), h.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layoutKeys()
    }

    private fun rebuild() {
        rows = Layouts.build(if (layer == Layer.EMOJI) Layer.LETTERS else layer)
        layoutKeys()
        invalidate()
        announceChange()
    }

    private fun layoutKeys() {
        if (width == 0) return
        val full = width.toFloat()
        val w = if (oneHanded != 0) full * 0.82f else full
        val xOff = if (oneHanded == 2) full - w else 0f
        vacant.setEmpty()
        // The empty side takes the full height, and the suggestion bar and mic stay in the keyboard's column,
        // so everything is within thumb reach.
        if (oneHanded == 1) vacant.set(w, 0f, full, height.toFloat())
        if (oneHanded == 2) vacant.set(0f, 0f, xOff, height.toFloat())
        barLeft = xOff
        barRight = xOff + w

        val usable = w - 2 * padSide
        val unit = (usable - 9 * gapH) / 10f
        rows.forEachIndexed { ri, row ->
            val widths = row.map { it.weight * unit + (it.weight - 1) * gapH }
            val total = widths.sum() + gapH * (row.size - 1)
            var x = xOff + padSide + (usable - total) / 2
            val top = sugH + padTop + ri * (keyH + gapV)
            row.forEachIndexed { i, k ->
                k.rect.set(x, top, x + widths[i], top + keyH)
                x += widths[i] + gapH
            }
        }
    }

    // --- theme -----------------------------------------------------------------------------

    private fun colors(): KeyStyle {
        val dark = when (themePref) {
            1 -> false
            2 -> true
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        return look.style(dark)
    }

    /** Fills [r] with a flat colour, or a top-to-bottom gradient when [bottom] is given. */
    private fun shade(c: Canvas, r: RectF, top: Int, bottom: Int?, radius: Float) {
        if (bottom != null) {
            fill.color = OPAQUE        // the gradient carries its own (possibly translucent) colours
            fill.shader = gradient(r.top, r.bottom, top, bottom)
        } else {
            fill.shader = null
            fill.color = top
        }
        c.drawRoundRect(r, radius, radius, fill)
        fill.shader = null
    }

    private fun lighter(c: Int): Int {
        fun ch(shift: Int) = (((c shr shift) and 0xFF) + (255 - ((c shr shift) and 0xFF)) * 0.35f).toInt()
        return (c and 0xFF000000.toInt()) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun darker(c: Int): Int {
        val f = 0.78f
        return (c and 0xFF000000.toInt()) or
            ((((c shr 16) and 0xFF) * f).toInt() shl 16) or
            ((((c shr 8) and 0xFF) * f).toInt() shl 8) or
            ((c and 0xFF) * f).toInt()
    }

    // --- touch state -----------------------------------------------------------------------

    private val handler = Handler(Looper.getMainLooper())
    private var activeId = -1
    private var pressed: Key? = null
    private var sugDown = -1
    private var micDown = false
    private var flick = false
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f

    private var accentKey: Key? = null
    private var accentList: List<String> = emptyList()
    private var accentIndex = 0
    private var menuMode = false
    private val accentRect = RectF()

    private var trackpad = false
    /** Set when holding 123 has already switched to the number pad, so letting go does not also press a key. */
    private var switchedLayer = false
    private var trackAnchor = 0f

    private var deleteCount = 0
    private val longPress = Runnable { onLongPress() }
    private val repeatDelete = object : Runnable {
        override fun run() {
            deleteCount++
            // After about a second of holding, iOS switches from characters to whole words.
            if (deleteCount > 14) listener?.onDeleteWord() else listener?.onDelete()
            handler.postDelayed(this, if (deleteCount > 14) 120 else 55)
        }
    }

    private fun startDeleteRepeat() {
        deleteCount = 0
        handler.postDelayed(repeatDelete, 420)
    }

    // The keys are not clickable children, so there is no click for performClick to report: screen readers press them
    // through the node provider (see targets()), which is what the lint check is after.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (layer == Layer.EMOJI) return emojiTouch(e)
        if (e.actionMasked == MotionEvent.ACTION_DOWN && !vacant.isEmpty && vacant.contains(e.x, e.y)) {
            // The chevron beside a one-handed keyboard expands it back to full width.
            Prefs.set(context, "one_handed", 0)
            applyPrefs()
            return true
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // Fast typists overlap taps: finish the held key as soon as the next finger lands.
                if (activeId != -1) finishTouch(fire = true)
                val i = e.actionIndex
                activeId = e.getPointerId(i)
                touchDown(e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(activeId)
                if (i >= 0) touchMove(e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (e.getPointerId(e.actionIndex) == activeId) {
                    touchMove(e.getX(e.actionIndex), e.getY(e.actionIndex))
                    finishTouch(fire = true)
                }
            }
            MotionEvent.ACTION_CANCEL -> finishTouch(fire = false)
        }
        return true
    }

    private fun touchDown(x: Float, y: Float) {
        lastX = x
        lastY = y
        downX = x
        downY = y
        if (y < sugH) {
            if (showMic && x >= barRight - micW) micDown = true else sugDown = slotAt(x)
            return
        }
        val k = keyAt(x, y) ?: return
        pressed = k
        feedback(k)
        when (k.type) {
            KeyType.DELETE -> {
                listener?.onDelete()
                startDeleteRepeat()
            }
            KeyType.CHAR -> if (layer != Layer.NUMPAD && Prefs.holdForAlternates(context) && Layouts.accents.containsKey(k.label)) handler.postDelayed(longPress, 380)
            KeyType.MODE_NUM -> if (Prefs.holdForNumpad(context)) handler.postDelayed(longPress, 380)
            KeyType.SPACE, KeyType.EMOJI -> handler.postDelayed(longPress, 420)
            else -> {}
        }
        invalidate()
    }

    private fun touchMove(x: Float, y: Float) {
        lastX = x
        lastY = y
        if (sugDown >= 0 || micDown || switchedLayer) return
        if (trackpad) {
            val step = dp(9f)
            val steps = ((x - trackAnchor) / step).toInt()
            if (steps != 0) {
                listener?.onCursorMove(steps)
                trackAnchor += steps * step
            }
            return
        }
        if (accentKey != null) {
            val cell = accentRect.width() / accentList.size
            val idx = ((x - accentRect.left) / cell).toInt().coerceIn(0, accentList.size - 1)
            if (idx != accentIndex) {
                accentIndex = idx
                invalidate()
            }
            return
        }
        val held = pressed
        if (layer == Layer.LETTERS && Prefs.flickDown(context) && held != null && Layouts.flicks.containsKey(held.label) && y - downY > dp(30f) && kotlin.math.abs(x - downX) < (y - downY) * 0.5f) {
            // Swiping down on a letter types its number or symbol instead.
            if (!flick) {
                flick = true
                handler.removeCallbacks(longPress)
                invalidate()
            }
            return
        }
        if (flick) {
            flick = false
            invalidate()
        }
        val k = keyAt(x, y)
        if (k !== pressed) {
            handler.removeCallbacks(longPress)
            if (pressed?.type == KeyType.DELETE) handler.removeCallbacks(repeatDelete)
            pressed = k
            if (k != null && k.type == KeyType.CHAR) feedback(k)
            invalidate()
        }
    }

    private fun finishTouch(fire: Boolean) {
        handler.removeCallbacks(longPress)
        handler.removeCallbacks(repeatDelete)
        val k = pressed
        when {
            sugDown >= 0 -> {
                if (fire && slotAt(lastX) == sugDown && lastY < sugH) listener?.onSuggestion(sugDown)
            }
            micDown -> if (fire && lastY < sugH && lastX >= barRight - micW) listener?.onMic()
            trackpad || switchedLayer -> {}
            fire && flick && k != null -> listener?.onText(Layouts.flicks.getValue(k.label))
            accentKey != null -> if (fire) {
                if (menuMode) runMenu(accentIndex) else listener?.onText(accentList[accentIndex])
            }
            fire && k != null && k.type != KeyType.DELETE -> perform(k)
        }
        sugDown = -1
        micDown = false
        flick = false
        pressed = null
        accentKey = null
        menuMode = false
        trackpad = false
        switchedLayer = false
        activeId = -1
        invalidate()
    }

    private fun onLongPress() {
        val k = pressed ?: return
        when (k.type) {
            KeyType.CHAR -> {
                val list = Layouts.accents[k.label] ?: return
                accentList = list.map { if (shift != Shift.OFF && layer == Layer.LETTERS) it.uppercase() else it }
                accentKey = k
                val cell = max(k.rect.width(), dp(38f))
                val total = cell * accentList.size
                val left = (k.rect.centerX() - cell / 2).coerceIn(dp(2f), width - total - dp(2f))
                val h = k.rect.height() * 1.15f
                accentRect.set(left, k.rect.top - h - dp(6f), left + total, k.rect.top - dp(6f))
                accentIndex = ((k.rect.centerX() - left) / cell).toInt().coerceIn(0, accentList.size - 1)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            KeyType.MODE_NUM -> {
                switchedLayer = true
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                layer = Layer.NUMPAD
            }
            KeyType.SPACE -> {
                trackpad = true
                trackAnchor = lastX
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            KeyType.EMOJI -> {
                // Same idea as the iOS menu: pick the keyboard, or shrink it toward one hand.
                accentList = listOf("Left hand", "Keyboards", "Right hand")
                menuMode = true
                accentKey = k
                val cell = dp(92f)
                val total = cell * accentList.size
                val left = k.rect.left.coerceIn(dp(2f), width - total - dp(2f))
                accentRect.set(left, k.rect.top - k.rect.height() - dp(6f), left + total, k.rect.top - dp(6f))
                accentIndex = 1
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            else -> {}
        }
        invalidate()
    }

    private fun runMenu(index: Int) {
        when (index) {
            0 -> { Prefs.set(context, "one_handed", 1); applyPrefs() }
            1 -> listener?.onGlobeLong()
            2 -> { Prefs.set(context, "one_handed", 2); applyPrefs() }
        }
    }

    private fun perform(k: Key) {
        when (k.type) {
            KeyType.CHAR -> listener?.onText(display(k))
            KeyType.SHIFT -> listener?.onShift()
            KeyType.MODE_NUM -> layer = Layer.NUMBERS
            KeyType.MODE_SYM -> layer = Layer.SYMBOLS
            KeyType.MODE_ABC -> layer = Layer.LETTERS
            KeyType.EMOJI -> layer = Layer.EMOJI
            KeyType.SPACE -> {
                listener?.onSpace()
                if (layer == Layer.NUMBERS || layer == Layer.SYMBOLS) layer = Layer.LETTERS
            }
            KeyType.RETURN -> listener?.onReturn()
            KeyType.DELETE -> {}
        }
    }

    private fun feedback(k: Key?) {
        val c = context
        if (Prefs.haptic(c)) {
            @Suppress("DEPRECATION")
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
        }
        if (Prefs.sound(c)) {
            if (Prefs.soundStyle(c) == 0) {
                KeySounds.play(
                    c,
                    when (k?.type) {
                        KeyType.DELETE -> KeySounds.Kind.DELETE
                        KeyType.SPACE, KeyType.RETURN, KeyType.SHIFT, KeyType.MODE_NUM, KeyType.MODE_SYM, KeyType.MODE_ABC,
                        KeyType.EMOJI -> KeySounds.Kind.MODIFIER
                        else -> KeySounds.Kind.LETTER
                    },
                )
            } else {
                val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.playSoundEffect(
                    when (k?.type) {
                        KeyType.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                        KeyType.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                        KeyType.RETURN -> AudioManager.FX_KEYPRESS_RETURN
                        else -> AudioManager.FX_KEYPRESS_STANDARD
                    },
                )
            }
        }
    }

    private val micW get() = dp(52f)
    private fun barWidth() = (barRight - barLeft) - (if (showMic) micW else 0f)
    private fun slotAt(x: Float) = ((x - barLeft) / (barWidth() / 3f)).toInt().coerceIn(0, 2)

    /** Nearest key to a touch, so taps that land in the gaps still resolve like they do on iOS. */
    private fun keyAt(x: Float, y: Float): Key? {
        val ri = KeyGrid.rowAt(y, sugH + padTop, keyH, gapV, rows.size) ?: return null
        var best: Key? = null
        var bestDist = Float.MAX_VALUE
        for (k in rows[ri]) {
            val d = when {
                x < k.rect.left -> k.rect.left - x
                x > k.rect.right -> x - k.rect.right
                else -> 0f
            }
            if (d < bestDist) {
                bestDist = d
                best = k
            }
        }
        return best
    }

    private fun display(k: Key): String =
        if (k.type == KeyType.CHAR && layer == Layer.LETTERS && shift != Shift.OFF) k.label.uppercase() else k.label

    // --- emoji panel -----------------------------------------------------------------------

    private var emojiItems: List<String?> = emptyList()
    private var catStartCol = IntArray(Emojis.tabIcons.size + 1)
    private var emojiScroll = 0f
    private var eDownX = 0f
    private var eDownY = 0f
    private var eStartScroll = 0f
    private var eDragged = false
    private var eDelDown = false

    private val barH get() = keyH + dp(10f)
    private val gridH get() = height - barH - padBottom
    private val cellH get() = gridH / 4f
    private val cellW get() = width / 7f
    private val tabSlot get() = width / (Emojis.tabIcons.size + 2).toFloat()

    private fun buildEmoji() {
        // A phone that is too old for an emoji would draw an empty box, so those are left out.
        val lists = (listOf(Prefs.recents(context)) + Emojis.categories).map { list -> list.filter(::canDraw) }
        val items = mutableListOf<String?>()
        catStartCol = IntArray(lists.size + 1)
        lists.forEachIndexed { i, l ->
            catStartCol[i] = items.size / 4
            items += l
            while (items.size % 4 != 0) items += null
        }
        catStartCol[lists.size] = items.size / 4
        emojiItems = items
        emojiScroll = (catStartCol[1] * cellW).coerceAtMost(maxScroll())
        if (lists[0].isEmpty()) emojiScroll = 0f
    }

    private val glyphPaint = Paint()
    private val glyphs = HashMap<String, Boolean>()
    private fun canDraw(emoji: String) = glyphs.getOrPut(emoji) { glyphPaint.hasGlyph(emoji) }

    private fun maxScroll() = max(0f, (emojiItems.size / 4) * cellW - width)

    private fun emojiTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                eDownX = e.x
                eDownY = e.y
                eStartScroll = emojiScroll
                eDragged = false
                if (e.y >= height - barH && !inBottomSpace(e.y) && (e.x / tabSlot).toInt() == Emojis.tabIcons.size + 1) {
                    eDelDown = true
                    feedback(Key(KeyType.DELETE))
                    listener?.onDelete()
                    startDeleteRepeat()
                    invalidate()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (eDelDown) return true
                val dx = e.x - eDownX
                if (abs(dx) > dp(8f)) eDragged = true
                if (eDragged && eDownY < height - barH) {
                    emojiScroll = (eStartScroll - dx).coerceIn(0f, maxScroll())
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(repeatDelete)
                if (eDelDown) {
                    eDelDown = false
                    invalidate()
                } else if (!eDragged) {
                    emojiTap(e.x, e.y)
                } else {
                    announceChange()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(repeatDelete)
                eDelDown = false
            }
        }
        return true
    }

    /** The Bottom Spacing strip under the keys: touches there do nothing. */
    private fun inBottomSpace(y: Float) = y > height - padBottom

    private fun emojiTap(x: Float, y: Float) {
        if (y >= height - barH) {
            if (inBottomSpace(y)) return
            val slot = (x / tabSlot).toInt()
            when {
                slot == 0 -> layer = Layer.LETTERS
                slot in 1..Emojis.tabIcons.size -> {
                    emojiScroll = (catStartCol[slot - 1] * cellW).coerceAtMost(maxScroll())
                    invalidate()
                }
            }
            return
        }
        val col = ((x + emojiScroll) / cellW).toInt()
        val row = (y / cellH).toInt().coerceIn(0, 3)
        val emoji = emojiItems.getOrNull(col * 4 + row) ?: return
        feedback(null)
        listener?.onText(emoji)
        Prefs.addRecent(context, emoji)
    }

    private fun drawEmoji(c: Canvas, col: KeyStyle) {
        val barTop = height - barH
        c.save()
        c.clipRect(0f, 0f, width.toFloat(), barTop)
        val first = (emojiScroll / cellW).toInt()
        val last = ((emojiScroll + width) / cellW).toInt() + 1
        for (ci in first..last) for (r in 0 until 4) {
            val s = emojiItems.getOrNull(ci * 4 + r) ?: continue
            drawCentered(c, s, ci * cellW - emojiScroll + cellW / 2, r * cellH + cellH / 2, sp(30f), col.text)
        }
        c.restore()

        fill.color = col.divider
        c.drawRect(0f, barTop, width.toFloat(), barTop + 1f, fill)

        var active = 1
        for (i in 0 until Emojis.tabIcons.size) {
            val nonEmpty = catStartCol[i + 1] > catStartCol[i]
            if (nonEmpty && catStartCol[i] * cellW <= emojiScroll + cellW / 2) active = i + 1
        }
        val cy = barTop + (height - barTop - padBottom) / 2
        drawCentered(c, "ABC", tabSlot / 2, cy, sp(16f), col.onBg)
        Emojis.tabIcons.forEachIndexed { i, icon ->
            val cx = tabSlot * (i + 1) + tabSlot / 2
            if (i + 1 == active) {
                fill.color = col.divider
                c.drawRoundRect(cx - tabSlot * 0.42f, cy - dp(17f), cx + tabSlot * 0.42f, cy + dp(17f), dp(9f), dp(9f), fill)
            }
            drawCentered(c, icon, cx, cy, sp(20f), col.onBg)
        }
        drawDeleteIcon(c, tabSlot * (Emojis.tabIcons.size + 1) + tabSlot / 2, cy, col.onBg, eDelDown, col)
    }

    // --- accessibility ---------------------------------------------------------------------

    /** Something a screen reader can find and press. The keys are drawn on the canvas, so the view describes them itself. */
    private class Target(val id: Int, val label: String, val rect: RectF, val onClick: () -> Unit)

    private val accessibilityManager by lazy { context.getSystemService(AccessibilityManager::class.java) }

    /** Tells a screen reader that the keys or the suggestions changed, so it reads the new ones. Costs nothing when none is on. */
    private fun announceChange() {
        if (accessibilityManager?.isEnabled == true) {
            parent?.notifySubtreeAccessibilityStateChanged(this, this, android.view.accessibility.AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE)
        }
    }

    private fun targets(): List<Target> {
        val out = ArrayList<Target>()
        if (layer == Layer.EMOJI) {
            val barTop = height - barH
            val bottom = height - padBottom
            out += Target(EMOJI_BAR_ID, "letters", RectF(0f, barTop, tabSlot, bottom)) { emojiTap(tabSlot / 2, barTop + 1f) }
            for (i in Emojis.tabIcons.indices) {
                val left = tabSlot * (i + 1)
                out += Target(EMOJI_BAR_ID + 1 + i, KeyDescriptions.emojiTabs.getOrElse(i) { "Emoji" }, RectF(left, barTop, left + tabSlot, bottom)) {
                    emojiTap(left + tabSlot / 2, barTop + 1f)
                }
            }
            val deleteLeft = tabSlot * (Emojis.tabIcons.size + 1)
            out += Target(EMOJI_BAR_ID + 100, "delete", RectF(deleteLeft, barTop, deleteLeft + tabSlot, bottom)) { listener?.onDelete() }
            // Only the emoji that are on screen: there are hundreds, and the rest are a swipe away.
            val first = (emojiScroll / cellW).toInt()
            val last = ((emojiScroll + width) / cellW).toInt()
            for (col in first..last) for (row in 0 until 4) {
                val emoji = emojiItems.getOrNull(col * 4 + row) ?: continue
                val left = col * cellW - emojiScroll
                if (left + cellW <= 0f || left >= width) continue
                val rect = RectF(left, row * cellH, left + cellW, (row + 1) * cellH)
                out += Target(EMOJI_CELL_ID + col * 4 + row, emoji, rect) { emojiTap(rect.centerX(), rect.centerY()) }
            }
            return out
        }
        rows.flatten().forEachIndexed { i, k ->
            out += Target(i, KeyDescriptions.forKey(k, shift, layer, returnLabel), k.rect) {
                if (k.type == KeyType.DELETE) listener?.onDelete() else perform(k)
            }
        }
        val slotWidth = barWidth() / 3f
        suggestions.forEachIndexed { slot, text ->
            if (text.isNotEmpty()) {
                val left = barLeft + slot * slotWidth
                out += Target(SUGGESTION_ID + slot, KeyDescriptions.forSuggestion(text), RectF(left, 0f, left + slotWidth, sugH)) { listener?.onSuggestion(slot) }
            }
        }
        if (showMic) out += Target(MIC_ID, "voice typing", RectF(barRight - micW, 0f, barRight, sugH)) { listener?.onMic() }
        return out
    }

    private val nodeProvider = object : AccessibilityNodeProvider() {
        @Suppress("DEPRECATION")
        override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
            if (virtualViewId == NO_ID) {
                val host = AccessibilityNodeInfo.obtain(this@KeyboardView)
                onInitializeAccessibilityNodeInfo(host)
                targets().forEach { host.addChild(this@KeyboardView, it.id) }
                return host
            }
            val target = targets().firstOrNull { it.id == virtualViewId } ?: return null
            val info = AccessibilityNodeInfo.obtain()
            info.setSource(this@KeyboardView, target.id)
            info.setParent(this@KeyboardView)
            info.packageName = context.packageName
            info.className = "android.widget.Button"
            info.contentDescription = target.label
            info.isEnabled = true
            info.isClickable = true
            info.isVisibleToUser = true
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            val inParent = Rect()
            target.rect.roundOut(inParent)
            info.setBoundsInParent(inParent)
            val origin = IntArray(2)
            getLocationOnScreen(origin)
            info.setBoundsInScreen(Rect(inParent).apply { offset(origin[0], origin[1]) })
            return info
        }

        override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
            if (action != AccessibilityNodeInfo.ACTION_CLICK) return false
            val target = targets().firstOrNull { it.id == virtualViewId } ?: return false
            target.onClick()
            return true
        }
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = nodeProvider

    // --- drawing ---------------------------------------------------------------------------

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    /** Typefaces already looked up, by weight and optical size, so drawing does not search for one every time. */
    private val faces = HashMap<Int, Typeface>()
    private fun face(weight: Int, opsz: Float): Typeface {
        val key = weight * 100 + Fonts.clampOpsz(opsz).toInt()
        return faces.getOrPut(key) { Fonts.get(context, weight, opsz) }
    }

    private class GradientKey(val top: Int, val bottom: Int, val y1: Float, val y2: Float) {
        override fun equals(other: Any?) = other is GradientKey && top == other.top && bottom == other.bottom && y1 == other.y1 && y2 == other.y2
        override fun hashCode() = ((top * 31 + bottom) * 31 + y1.hashCode()) * 31 + y2.hashCode()
    }
    /** Gradients already built, by colours and position; a keyboard repeats the same few on every frame. */
    private val gradients = HashMap<GradientKey, LinearGradient>()
    private fun gradient(y1: Float, y2: Float, top: Int, bottom: Int): LinearGradient {
        if (gradients.size > 96) gradients.clear()
        return gradients.getOrPut(GradientKey(top, bottom, y1, y2)) { LinearGradient(0f, y1, 0f, y2, top, bottom, Shader.TileMode.CLAMP) }
    }

    /** [family] is a look's lettering ("sans-serif-light" and so on); null means ordinary text, bold if [bold]. */
    private fun drawCentered(c: Canvas, text: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean = false, family: String? = null) {
        val weight = if (family != null) Fonts.weightFor(family) else if (bold) 600 else 400
        textPaint.typeface = face(weight, size / resources.displayMetrics.scaledDensity)
        textPaint.textSize = size
        textPaint.color = color
        textPaint.isFakeBoldText = bold && !interOn       // Inter has a real bold; the system font needs faking
        val y = cy - (textPaint.ascent() + textPaint.descent()) / 2
        c.drawText(text, cx, y, textPaint)
    }

    override fun onDraw(c: Canvas) {
        val col = colors()
        radius = dp(col.radiusDp)
        if (col.bgBottom != null) {
            fill.color = OPAQUE        // a shader is multiplied by the paint's alpha, so the paint itself must be opaque
            fill.shader = gradient(0f, height.toFloat(), col.bg, col.bgBottom)
            c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
            fill.shader = null
        } else {
            c.drawColor(col.bg)
        }
        if (layer == Layer.EMOJI) {
            drawEmoji(c, col)
            return
        }
        drawSuggestions(c, col)
        drawVacant(c, col)
        for (row in rows) for (k in row) drawKey(c, k, col)
        val k = pressed
        if (k != null && accentKey == null && !trackpad && k.type == KeyType.CHAR && showPopups && !secretField) {
            drawPreview(c, k, col)
        }
        if (accentKey != null) drawAccents(c, col)
    }

    private fun drawVacant(c: Canvas, col: KeyStyle) {
        if (vacant.isEmpty) return
        val cx = vacant.centerX()
        val cy = vacant.centerY()
        val u = dp(1f)
        val dir = if (oneHanded == 1) 1f else -1f   // points toward the side the keyboard will grow into
        stroke.color = col.onBg
        stroke.strokeWidth = 2.2f * u
        val p = Path().apply {
            moveTo(cx - dir * 4 * u, cy - 9 * u)
            lineTo(cx + dir * 4 * u, cy)
            lineTo(cx - dir * 4 * u, cy + 9 * u)
        }
        c.drawPath(p, stroke)
    }

    /** [text] cut short with an ellipsis so it fits [maxWidth] at the suggestion bar's text size. */
    private fun fitToWidth(text: String, maxWidth: Float): String {
        textPaint.typeface = face(400, 17f)
        textPaint.textSize = sp(17f)
        if (textPaint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && textPaint.measureText(text, 0, end) + textPaint.measureText("…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }

    private fun drawSuggestions(c: Canvas, col: KeyStyle) {
        if (showMic) drawMicIcon(c, barRight - micW / 2, sugH / 2, col.onBg)
        if (suggestions.isEmpty()) return
        val slot = barWidth() / 3f
        suggestions.forEachIndexed { i, s ->
            if (s.isNotEmpty()) {
                drawCentered(c, fitToWidth(s, slot - dp(16f)), barLeft + slot * i + slot / 2, sugH / 2, sp(17f), col.onBg, bold = i == 1 && suggestions[0].startsWith("\""))
            }
            if (i > 0) {
                fill.color = col.divider
                c.drawRect(barLeft + slot * i - 0.5f, sugH * 0.2f, barLeft + slot * i + 0.5f, sugH * 0.8f, fill)
            }
        }
    }

    private fun drawKey(c: Canvas, k: Key, col: KeyStyle) {
        val r = k.rect
        val isPressed = k === pressed && accentKey == null && !trackpad
        if (isPressed && k.type == KeyType.CHAR && showPopups && !secretField) return  // pop-up draws it

        val shiftLit = k.type == KeyType.SHIFT && shift != Shift.OFF
        // The return key always takes the accent colour.
        val isReturnBlue = k.type == KeyType.RETURN
        val glossy = col.keyBottom != null
        // Which of the three fills this key uses: letter, function, or the accent-coloured return key.
        var useSpecial = k.special || k.type == KeyType.RETURN
        if (shiftLit) useSpecial = false
        if (trackpad) useSpecial = true
        if (isPressed && !isReturnBlue) useSpecial = !useSpecial
        val top: Int
        val bottom: Int?
        when {
            isReturnBlue && !trackpad -> {
                val base = if (isPressed) darker(accent) else accent
                top = if (glossy) lighter(base) else base
                bottom = if (glossy) base else null
            }
            useSpecial -> { top = col.special; bottom = col.specialBottom }
            else -> { top = col.key; bottom = col.keyBottom }
        }
        val fg = when {
            isReturnBlue -> 0xFFFFFFFF.toInt()
            useSpecial && k.special -> col.specialText
            else -> col.text
        }

        fill.color = col.shadow
        c.drawRoundRect(r.left, r.top + dp(col.shadowDyDp), r.right, r.bottom + dp(col.shadowDyDp), radius, radius, fill)
        shade(c, r, top, bottom, radius)
        if (col.borderWidthDp > 0f) {
            val w = dp(col.borderWidthDp)
            stroke.color = col.border
            stroke.strokeWidth = w
            c.drawRoundRect(r.left + w / 2, r.top + w / 2, r.right - w / 2, r.bottom - w / 2, radius, radius, stroke)
        }

        if (trackpad) return
        val cx = r.centerX()
        val cy = r.centerY()
        when (k.type) {
            KeyType.CHAR -> {
                drawCentered(c, display(k), cx, cy, sp(col.letterSp), fg, family = col.fontFamily)
                val hint = if (layer == Layer.LETTERS && Prefs.flickDown(context)) Layouts.flicks[k.label] else null
                if (hint != null) drawCentered(c, hint, r.right - dp(7f), r.top + dp(10f), sp(10f), (fg and 0x00FFFFFF) or 0x80000000.toInt())
            }
            KeyType.MODE_NUM, KeyType.MODE_SYM, KeyType.MODE_ABC -> drawCentered(c, k.label, cx, cy, sp(16f), fg)
            KeyType.SPACE -> drawCentered(c, "space", cx, cy, sp(16f), fg)
            KeyType.RETURN -> drawCentered(c, returnLabel, cx, cy, sp(16f), fg)
            KeyType.SHIFT -> drawShiftIcon(c, cx, cy, fg)
            KeyType.DELETE -> drawDeleteIcon(c, cx, cy, fg, isPressed, col)
            KeyType.EMOJI -> drawSmileyIcon(c, cx, cy, fg)
        }
    }

    private fun drawShiftIcon(c: Canvas, cx: Float, cy: Float, color: Int) {
        val u = dp(1f)
        val p = Path().apply {
            moveTo(cx, cy - 9 * u)
            lineTo(cx + 10 * u, cy + 0.5f * u)
            lineTo(cx + 4.5f * u, cy + 0.5f * u)
            lineTo(cx + 4.5f * u, cy + 8 * u)
            lineTo(cx - 4.5f * u, cy + 8 * u)
            lineTo(cx - 4.5f * u, cy + 0.5f * u)
            lineTo(cx - 10 * u, cy + 0.5f * u)
            close()
        }
        stroke.color = color
        stroke.strokeWidth = 1.8f * u
        if (shift != Shift.OFF) {
            fill.color = color
            c.drawPath(p, fill)
        }
        c.drawPath(p, stroke)
        if (shift == Shift.CAPS) {
            fill.color = color
            c.drawRect(cx - 4.5f * u, cy + 10.5f * u, cx + 4.5f * u, cy + 12.5f * u, fill)
        }
    }

    private fun drawDeleteIcon(c: Canvas, cx: Float, cy: Float, color: Int, filled: Boolean, col: KeyStyle) {
        val u = dp(1f)
        val p = Path().apply {
            moveTo(cx - 12 * u, cy)
            lineTo(cx - 5.5f * u, cy - 8 * u)
            lineTo(cx + 11 * u, cy - 8 * u)
            lineTo(cx + 11 * u, cy + 8 * u)
            lineTo(cx - 5.5f * u, cy + 8 * u)
            close()
        }
        stroke.color = color
        stroke.strokeWidth = 1.7f * u
        c.drawPath(p, stroke)
        // The cross is cut out of the glyph when the key is held, as on iOS.
        stroke.color = if (filled) col.special else color
        stroke.strokeWidth = 1.7f * u
        c.drawLine(cx - 1.5f * u, cy - 3.5f * u, cx + 6 * u, cy + 3.5f * u, stroke)
        c.drawLine(cx + 6 * u, cy - 3.5f * u, cx - 1.5f * u, cy + 3.5f * u, stroke)
    }

    private fun drawMicIcon(c: Canvas, cx: Float, cy: Float, color: Int) {
        val u = dp(1f)
        stroke.color = color
        stroke.strokeWidth = 1.6f * u
        c.drawRoundRect(cx - 3.5f * u, cy - 9 * u, cx + 3.5f * u, cy + 2.5f * u, 3.5f * u, 3.5f * u, stroke)
        c.drawArc(cx - 7 * u, cy - 6 * u, cx + 7 * u, cy + 6.5f * u, 0f, 180f, false, stroke)
        c.drawLine(cx, cy + 6.5f * u, cx, cy + 10 * u, stroke)
        c.drawLine(cx - 3 * u, cy + 10 * u, cx + 3 * u, cy + 10 * u, stroke)
    }

    private fun drawSmileyIcon(c: Canvas, cx: Float, cy: Float, color: Int) {
        val u = dp(1f)
        stroke.color = color
        stroke.strokeWidth = 1.5f * u
        c.drawCircle(cx, cy, 9.5f * u, stroke)
        fill.color = color
        c.drawCircle(cx - 3.3f * u, cy - 2.5f * u, 1.3f * u, fill)
        c.drawCircle(cx + 3.3f * u, cy - 2.5f * u, 1.3f * u, fill)
        c.drawArc(cx - 5.5f * u, cy - 4.5f * u, cx + 5.5f * u, cy + 6.5f * u, 25f, 130f, false, stroke)
    }

    /** The balloon that rises above a held key, joined to it by a neck, like on iOS. */
    private fun drawPreview(c: Canvas, k: Key, col: KeyStyle) {
        val r = k.rect
        val bw = r.width() * 1.5f
        val bh = r.height() * 1.2f
        val left = (r.centerX() - bw / 2).coerceIn(dp(2f), width - bw - dp(2f))
        val balloon = RectF(left, r.top - bh + dp(6f), left + bw, r.top + dp(6f))
        val rad = radius * 1.8f
        val path = Path().apply { addRoundRect(balloon, rad, rad, Path.Direction.CW) }
        val neck = Path().apply { addRect(r.left, balloon.bottom - rad * 2, r.right, r.top + radius * 2, Path.Direction.CW) }
        val keyPath = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }
        path.op(neck, Path.Op.UNION)
        path.op(keyPath, Path.Op.UNION)

        fill.color = col.shadow
        c.save()
        c.translate(0f, dp(maxOf(1.5f, col.shadowDyDp)))
        c.drawPath(path, fill)
        c.restore()
        val bounds = RectF()
        path.computeBounds(bounds, true)
        if (col.keyBottom != null) {
            fill.color = OPAQUE
            fill.shader = LinearGradient(0f, bounds.top, 0f, bounds.bottom, col.key, col.keyBottom, Shader.TileMode.CLAMP)
        } else {
            fill.shader = null
            fill.color = col.key
        }
        c.drawPath(path, fill)
        fill.shader = null
        if (col.borderWidthDp > 0f) {
            stroke.color = col.border
            stroke.strokeWidth = dp(col.borderWidthDp)
            c.drawPath(path, stroke)
        }
        drawCentered(c, if (flick) Layouts.flicks[k.label] ?: display(k) else display(k), balloon.centerX(), balloon.centerY() - dp(1f), sp(36f), col.text)
    }

    private fun drawAccents(c: Canvas, col: KeyStyle) {
        val rad = radius * 1.8f
        fill.color = col.shadow
        c.drawRoundRect(accentRect.left, accentRect.top + dp(1.5f), accentRect.right, accentRect.bottom + dp(1.5f), rad, rad, fill)
        fill.color = col.key
        c.drawRoundRect(accentRect, rad, rad, fill)
        val cell = accentRect.width() / accentList.size
        accentList.forEachIndexed { i, s ->
            val left = accentRect.left + i * cell
            if (i == accentIndex) {
                fill.color = accent
                c.drawRoundRect(left + dp(2f), accentRect.top + dp(2f), left + cell - dp(2f), accentRect.bottom - dp(2f), radius * 1.4f, radius * 1.4f, fill)
            }
            drawCentered(
                c, s, left + cell / 2, accentRect.centerY(), if (menuMode) sp(15f) else sp(26f),
                if (i == accentIndex) 0xFFFFFFFF.toInt() else col.text,
            )
        }
    }

    companion object {
        private const val SUGGESTION_ID = 1000
        private const val MIC_ID = 2000
        private const val EMOJI_BAR_ID = 3000
        private const val EMOJI_CELL_ID = 10000
    }

    override fun onDetachedFromWindow() {
        context.getSharedPreferences("prefs", Context.MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(prefListener)
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }
}
