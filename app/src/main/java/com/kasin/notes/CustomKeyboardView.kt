package com.kasin.notes

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Selection
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout

class CustomKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    interface OnEnterListener {
        fun onEnter()
    }

    private var targetEditText: NoImeEditText? = null
    private var enterListener: OnEnterListener? = null
    private var shiftActive = false
    private var isSymbols = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var keyRects: List<Pair<KeyDef, RectF>> = emptyList()
    private var currentRows: List<List<KeyDef>> = emptyList()
    private var longPressRunnable: Runnable? = null
    private var pressedKey: KeyDef? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private var deleteRepeatRunnable: Runnable? = null
    private var isDeleting = false

    private data class KeyDef(
        val label: String,
        val code: Int,
        val widthFactor: Float = 1f,
        val isSpecial: Boolean = false,
        val isDelete: Boolean = false,
        val isShift: Boolean = false,
        val isSpace: Boolean = false,
        val isEnter: Boolean = false,
        val isNewline: Boolean = false,
        val isSymbols: Boolean = false,
        val isBack: Boolean = false
    )

    private val qwertyRows = listOf(
        listOf(
            KeyDef("q", K.Q), KeyDef("w", K.W), KeyDef("e", K.E),
            KeyDef("r", K.R), KeyDef("t", K.T), KeyDef("y", K.Y),
            KeyDef("u", K.U), KeyDef("i", K.I), KeyDef("o", K.O),
            KeyDef("p", K.P)
        ),
        listOf(
            KeyDef("a", K.A), KeyDef("s", K.S), KeyDef("d", K.D),
            KeyDef("f", K.F), KeyDef("g", K.G), KeyDef("h", K.H),
            KeyDef("j", K.J), KeyDef("k", K.K), KeyDef("l", K.L)
        ),
        listOf(
            KeyDef("⇧", K.SHIFT, 1.4f, isSpecial = true, isShift = true),
            KeyDef("z", K.Z), KeyDef("x", K.X), KeyDef("c", K.C),
            KeyDef("v", K.V), KeyDef("b", K.B), KeyDef("n", K.N),
            KeyDef("m", K.M),
            KeyDef("⌫", K.DELETE, 1.4f, isSpecial = true, isDelete = true)
        ),
        listOf(
            KeyDef("?123", K.SYMBOLS, 1.2f, isSpecial = true, isSymbols = true),
            KeyDef(",", K.COMMA),
            KeyDef("↵", K.NEWLINE, 1f, isSpecial = true, isNewline = true),
            KeyDef("space", K.SPACE, 3.6f, isSpecial = true, isSpace = true),
            KeyDef(".", K.PERIOD),
            KeyDef("✓", K.ENTER, 1.2f, isSpecial = true, isEnter = true)
        )
    )

    private val symbolRows = listOf(
        listOf(
            KeyDef("1", K.NUM1), KeyDef("2", K.NUM2),
            KeyDef("3", K.NUM3), KeyDef("4", K.NUM4),
            KeyDef("5", K.NUM5), KeyDef("6", K.NUM6),
            KeyDef("7", K.NUM7), KeyDef("8", K.NUM8),
            KeyDef("9", K.NUM9), KeyDef("0", K.NUM0)
        ),
        listOf(
            KeyDef("@", K.AT), KeyDef("#", K.HASH),
            KeyDef("$", K.DOLLAR), KeyDef("_", K.UNDERSCORE),
            KeyDef("&", K.AMP), KeyDef("-", K.MINUS),
            KeyDef("+", K.PLUS), KeyDef("(", K.LPAREN),
            KeyDef(")", K.RPAREN), KeyDef("/", K.SLASH)
        ),
        listOf(
            KeyDef("ABC", K.SYMBOLS, 1.4f, isSpecial = true, isBack = true),
            KeyDef("*", K.STAR), KeyDef("\"", K.QUOTE),
            KeyDef("'", K.APOS), KeyDef(":", K.COLON),
            KeyDef(";", K.SEMI), KeyDef("!", K.BANG),
            KeyDef("?", K.QUESTION),
            KeyDef("⌫", K.DELETE, 1.4f, isSpecial = true, isDelete = true)
        ),
        listOf(
            KeyDef("ABC", K.SYMBOLS, 1.2f, isSpecial = true, isBack = true),
            KeyDef(",", K.COMMA),
            KeyDef("↵", K.NEWLINE, 1f, isSpecial = true, isNewline = true),
            KeyDef("space", K.SPACE, 3.6f, isSpecial = true, isSpace = true),
            KeyDef(".", K.PERIOD),
            KeyDef("✓", K.ENTER, 1.2f, isSpecial = true, isEnter = true)
        )
    )

    private object K {
        const val Q = 0; const val W = 1; const val E = 2; const val R = 3
        const val T = 4; const val Y = 5; const val U = 6; const val I = 7
        const val O = 8; const val P = 9; const val A = 10; const val S = 11
        const val D = 12; const val F = 13; const val G = 14; const val H = 15
        const val J = 16; const val K = 17; const val L = 18; const val Z = 19
        const val X = 20; const val C = 21; const val V = 22; const val B = 23
        const val N = 24; const val M = 25
        const val SHIFT = 100; const val DELETE = 101; const val SPACE = 102
        const val ENTER = 103; const val SYMBOLS = 104; const val COMMA = 105
        const val PERIOD = 106; const val NEWLINE = 107
        const val NUM0 = 200; const val NUM1 = 201; const val NUM2 = 202
        const val NUM3 = 203; const val NUM4 = 204; const val NUM5 = 205
        const val NUM6 = 206; const val NUM7 = 207; const val NUM8 = 208
        const val NUM9 = 209
        const val AT = 301; const val HASH = 302; const val DOLLAR = 303
        const val UNDERSCORE = 304; const val AMP = 305; const val MINUS = 306
        const val PLUS = 307; const val LPAREN = 308; const val RPAREN = 309
        const val SLASH = 310; const val STAR = 311; const val QUOTE = 312
        const val APOS = 313; const val COLON = 314; const val SEMI = 315
        const val BANG = 316; const val QUESTION = 317
    }

    private val codeToChar = mapOf(
        K.Q to 'q', K.W to 'w', K.E to 'e', K.R to 'r',
        K.T to 't', K.Y to 'y', K.U to 'u', K.I to 'i',
        K.O to 'o', K.P to 'p', K.A to 'a', K.S to 's',
        K.D to 'd', K.F to 'f', K.G to 'g', K.H to 'h',
        K.J to 'j', K.K to 'k', K.L to 'l', K.Z to 'z',
        K.X to 'x', K.C to 'c', K.V to 'v', K.B to 'b',
        K.N to 'n', K.M to 'm',
        K.NUM0 to '0', K.NUM1 to '1', K.NUM2 to '2',
        K.NUM3 to '3', K.NUM4 to '4', K.NUM5 to '5',
        K.NUM6 to '6', K.NUM7 to '7', K.NUM8 to '8',
        K.NUM9 to '9',
        K.AT to '@', K.HASH to '#', K.DOLLAR to '$',
        K.UNDERSCORE to '_', K.AMP to '&', K.MINUS to '-',
        K.PLUS to '+', K.LPAREN to '(', K.RPAREN to ')',
        K.SLASH to '/', K.STAR to '*', K.QUOTE to '"',
        K.APOS to '\'', K.COLON to ':', K.SEMI to ';',
        K.BANG to '!', K.QUESTION to '?',
        K.COMMA to ',', K.PERIOD to '.'
    )

    init {
        setBackgroundColor(Color.parseColor("#1E1E32"))
        setPadding(4.dp, 8.dp, 4.dp, 8.dp)
        isClickable = true
        isFocusable = true
        currentRows = qwertyRows
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    fun setTargetEditText(editText: NoImeEditText) {
        targetEditText = editText
    }

    fun setOnEnterListener(listener: OnEnterListener) {
        enterListener = listener
    }

    fun show() {
        visibility = VISIBLE
        requestLayout()
        invalidate()
    }

    fun hide() {
        visibility = GONE
    }

    fun isVisible(): Boolean = visibility == VISIBLE

    fun toggle() {
        if (isVisible()) hide() else show()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = (220 * resources.displayMetrics.density).toInt()
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        keyRects = mutableListOf()

        val pL = paddingLeft
        val pR = paddingRight
        val pT = paddingTop
        val pB = paddingBottom
        val w = (width - pL - pR).toFloat()
        val rowH = (height - pT - pB).toFloat() / currentRows.size
        val gap = 3f * resources.displayMetrics.density
        val density = resources.displayMetrics.density

        for ((rowIdx, row) in currentRows.withIndex()) {
            val totalWeight = row.sumOf { it.widthFactor.toDouble() }.toFloat()
            val unitW = w / totalWeight
            var x = pL.toFloat()
            val y = pT + rowIdx * rowH

            for (key in row) {
                val kw = key.widthFactor * unitW - gap
                val rect = RectF(x, y, x + kw, y + rowH - gap)
                (keyRects as MutableList).add(key to rect)

                val bg = when {
                    key.isEnter -> Color.parseColor("#4CAF50")
                    key.isDelete -> Color.parseColor("#E94560")
                    key.isSpecial -> Color.parseColor("#2A2A44")
                    else -> Color.parseColor("#3A3A5E")
                }
                paint.color = bg
                canvas.drawRoundRect(rect, 6f * density, 6f * density, paint)

                paint.color = Color.WHITE
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = when {
                    key.isSpace -> 14f * density
                    key.isSpecial -> 16f * density
                    else -> 18f * density
                }

                if (key.isShift && shiftActive) {
                    paint.typeface = Typeface.DEFAULT_BOLD
                } else {
                    paint.typeface = Typeface.DEFAULT
                }

                val displayLabel = when {
                    key.isEnter -> "✓"
                    key.isNewline -> "↵"
                    key.isShift -> if (shiftActive) "⇪" else "⇧"
                    shiftActive && codeToChar.containsKey(key.code) -> codeToChar[key.code]!!.uppercaseChar().toString()
                    else -> key.label
                }

                val textY = rect.centerY() - (paint.descent() + paint.ascent()) / 2f
                canvas.drawText(displayLabel, rect.centerX(), textY, paint)
                paint.typeface = Typeface.DEFAULT

                x += key.widthFactor * unitW
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val key = findKeyAt(event.x, event.y)
                if (key != null) {
                    pressedKey = key
                    if (key.isDelete) {
                        isDeleting = false
                        handleKeyPress(key)
                        isDeleting = true
                        deleteRepeatRunnable = object : Runnable {
                            override fun run() {
                                if (isDeleting) {
                                    handleKeyPress(key)
                                    handler.postDelayed(this, 50)
                                }
                            }
                        }
                        handler.postDelayed(deleteRepeatRunnable!!, 400)
                    } else {
                        longPressRunnable = null
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                stopRepeating()
                val key = findKeyAt(event.x, event.y)
                if (key != null && pressedKey != null && key.code == pressedKey!!.code && !pressedKey!!.isDelete) {
                    handleKeyPress(key)
                }
                pressedKey = null
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                stopRepeating()
                pressedKey = null
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun stopRepeating() {
        isDeleting = false
        deleteRepeatRunnable?.let { handler.removeCallbacks(it) }
        deleteRepeatRunnable = null
        longPressRunnable?.let { handler.removeCallbacks(it) }
        longPressRunnable = null
    }

    private fun findKeyAt(x: Float, y: Float): KeyDef? {
        for ((key, rect) in keyRects) {
            if (rect.contains(x, y)) return key
        }
        return null
    }

    private fun handleKeyPress(key: KeyDef) {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        val et = targetEditText ?: return

        when {
            key.isShift -> {
                shiftActive = !shiftActive
                invalidate()
                return
            }
            key.isDelete -> {
                val text = et.text ?: return
                val start = et.selectionStart
                val end = et.selectionEnd
                if (start != end) {
                    text.delete(start, end)
                    Selection.setSelection(text, start)
                } else if (start > 0) {
                    text.delete(start - 1, start)
                    Selection.setSelection(text, start - 1)
                }
                return
            }
            key.isEnter -> {
                enterListener?.onEnter()
                return
            }
            key.isNewline -> {
                val text = et.text ?: return
                val start = et.selectionStart
                text.insert(start, "\n")
                Selection.setSelection(text, start + 1)
                if (shiftActive) { shiftActive = false; invalidate() }
                return
            }
            key.isSymbols || key.isBack -> {
                isSymbols = !isSymbols
                currentRows = if (isSymbols) symbolRows else qwertyRows
                invalidate()
                return
            }
            key.isSpace -> {
                val text = et.text ?: return
                val start = et.selectionStart
                text.insert(start, " ")
                Selection.setSelection(text, start + 1)
            }
            else -> {
                val text = et.text ?: return
                val c = codeToChar[key.code] ?: return
                val ch = if (shiftActive) c.uppercaseChar() else c
                val start = et.selectionStart
                text.insert(start, ch.toString())
                Selection.setSelection(text, start + 1)
                if (shiftActive) { shiftActive = false; invalidate() }
            }
        }
    }
}