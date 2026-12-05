package com.ioskeyboard.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.ioskeyboard.android.model.IosLayouts
import com.ioskeyboard.android.model.KeySpec
import com.ioskeyboard.android.model.KeyType
import com.ioskeyboard.android.model.KeyboardMode
import com.ioskeyboard.android.model.ShiftState
import kotlin.math.abs
import kotlin.math.roundToInt

class IosKeyboardView(context: Context) : View(context) {

    enum class EditAction {
        SELECT_ALL,
        CUT,
        COPY,
        PASTE
    }

    interface Listener {
        fun onCharKey(char: String)
        fun onBackspace()
        fun onSpace()
        fun onReturn()
        fun onShiftToggle()
        fun onEmojiToggle()
        fun onLanguageToggle()
        fun onSuggestionClick(suggestion: String)
        fun onEditAction(action: EditAction)
        fun onCursorMove(deltaSteps: Int)
        fun onKeyFeedback(keyType: KeyType)
    }

    var listener: Listener? = null

    private val density = context.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val popup = IosKeyPopup(this)

    var isDarkMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var keyboardMode: KeyboardMode = KeyboardMode.ALPHA
        set(value) {
            field = value
            rebuildRows()
            invalidate()
        }

    var shiftState: ShiftState = ShiftState.OFF
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var returnLabel: String = "return"
        set(value) {
            if (field != value) {
                field = value
                rebuildRows()
                invalidate()
            }
        }

    var isReturnBlue: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var spaceLabel: String = "space"
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var showSuggestions: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
                invalidate()
            }
        }

    var suggestions: List<String> = listOf("I", "The", "Hey")
        set(value) {
            field = value
            invalidate()
        }

    var popupEnabled: Boolean = true
    var hapticEnabled: Boolean = true
    var vietnameseMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                spaceLabel = if (value) "Tiếng Việt" else "space"
                invalidate()
            }
        }

    private data class KeyBox(
        val spec: KeySpec,
        val rect: RectF
    )

    private var rows: List<List<KeySpec>> = IosLayouts.alphaRows(returnLabel)
    private val keyBoxes = mutableListOf<KeyBox>()
    private val suggestionRects = Array(3) { RectF() }
    private val editActionRects = Array(5) { RectF() } // All, Cut, Copy, Paste, Close
    private val clipBadgeRect = RectF()
    private val langBadgeRect = RectF()
    private var isEditBarOpen = false

    // Touch state
    private var activeKey: KeyBox? = null
    private var isShowingAccents = false
    private var isSpaceTrackpadMode = false
    private var trackpadLastX = 0f
    private var trackpadAccumX = 0f
    private var pressedSuggestionIdx = -1

    // Timers
    private var longPressRunnable: Runnable? = null
    private var backspaceRepeatRunnable: Runnable? = null

    // Paints
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val modTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val suggestionTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = dp(0.8f)
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val iconPath = Path()

    private fun rebuildRows() {
        rows = when (keyboardMode) {
            KeyboardMode.ALPHA -> IosLayouts.alphaRows(returnLabel)
            KeyboardMode.SYMBOLS_1 -> IosLayouts.symbols1Rows(returnLabel)
            KeyboardMode.SYMBOLS_2 -> IosLayouts.symbols2Rows(returnLabel)
        }
        layoutKeys(width, height)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val suggestionH = if (showSuggestions) dp(40f) else 0f
        val keysAreaH = dp(244f) // 4 rows * ~43dp + gaps + top/bottom iOS chin padding
        val totalH = (suggestionH + keysAreaH).roundToInt()
        setMeasuredDimension(w, totalH)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys(w, h)
    }

    private fun layoutKeys(w: Int, h: Int) {
        keyBoxes.clear()
        if (w <= 0 || h <= 0) return

        val suggestionH = if (showSuggestions) dp(40f) else 0f
        if (showSuggestions) {
            val langW = dp(34f)
            val clipW = dp(34f)
            val rightMargin = dp(6f)
            val gap = dp(4f)
            val usableW = w - langW - clipW - rightMargin - gap * 2
            val colW = usableW / 3f
            for (i in 0 until 3) {
                suggestionRects[i].set(i * colW, 0f, (i + 1) * colW, suggestionH)
            }
            clipBadgeRect.set(usableW + gap, dp(7f), usableW + gap + clipW, suggestionH - dp(7f))
            langBadgeRect.set(clipBadgeRect.right + gap, dp(7f), w - rightMargin, suggestionH - dp(7f))

            val closeW = dp(40f)
            val actionW = (w - closeW) / 4f
            for (i in 0 until 4) {
                editActionRects[i].set(i * actionW, 0f, (i + 1) * actionW, suggestionH)
            }
            editActionRects[4].set(4 * actionW, 0f, w.toFloat(), suggestionH)
        }

        val topPad = suggestionH + dp(7f)
        val bottomPad = dp(32f)
        val sidePad = dp(3.5f)
        val rowGap = dp(10.5f)
        val keyGap = dp(5.5f)

        val availH = h - topPad - bottomPad - rowGap * 3
        val rowH = (availH / 4f).coerceAtLeast(dp(34f))

        rows.forEachIndexed { rowIdx, row ->
            val y = topPad + rowIdx * (rowH + rowGap)
            // Row 2 in Alpha mode has iOS half-key side inset (9 keys centered)
            val extraInset = if (keyboardMode == KeyboardMode.ALPHA && rowIdx == 1) {
                (w - sidePad * 2) * 0.05f
            } else {
                0f
            }

            val rowLeft = sidePad + extraInset
            val rowRight = w - sidePad - extraInset
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            val totalGap = keyGap * (row.size - 1)
            val unitWidth = (rowRight - rowLeft - totalGap) / totalWeight

            var curX = rowLeft
            row.forEach { spec ->
                val kw = unitWidth * spec.weight
                keyBoxes.add(KeyBox(spec, RectF(curX, y, curX + kw, y + rowH)))
                curX += kw + keyGap
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()

        // iOS Keyboard Background
        bgPaint.color = if (isDarkMode) Color.parseColor("#1C1C1E") else Color.parseColor("#D1D3D9")
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 1. Suggestion Bar
        if (showSuggestions) {
            drawSuggestionBar(canvas, w)
        }

        // 2. Keys
        val cornerRadius = dp(5.5f)
        val shadowOffset = dp(1.2f)

        for (box in keyBoxes) {
            val isPressed = (activeKey === box && !isSpaceTrackpadMode)
            drawKey(canvas, box, isPressed, cornerRadius, shadowOffset)
        }
    }

    private fun drawSuggestionBar(canvas: Canvas, w: Float) {
        val barH = dp(40f)
        // Subtle top separator
        dividerPaint.color = if (isDarkMode) Color.parseColor("#38383A") else Color.parseColor("#BFC3CA")
        canvas.drawLine(0f, 0.5f, w, 0.5f, dividerPaint)

        suggestionTextPaint.textSize = dp(15.5f)
        val highlightBg = if (isDarkMode) Color.parseColor("#2C2C2E") else Color.parseColor("#C2C5CC")

        if (isEditBarOpen) {
            val labels = listOf("All", "Cut", "Copy", "Paste", "✕")
            suggestionTextPaint.textSize = dp(14.5f)
            for (i in 0 until 5) {
                val r = editActionRects[i]
                if (pressedSuggestionIdx == i) {
                    bgPaint.color = highlightBg
                    canvas.drawRect(r, bgPaint)
                }
                suggestionTextPaint.color = if (i == 3) {
                    if (isDarkMode) Color.parseColor("#0A84FF") else Color.parseColor("#007AFF")
                } else {
                    if (isDarkMode) Color.WHITE else Color.parseColor("#1C1C1E")
                }
                val baseline = r.centerY() - (suggestionTextPaint.descent() + suggestionTextPaint.ascent()) / 2f
                canvas.drawText(labels[i], r.centerX(), baseline, suggestionTextPaint)
                if (i < 4) {
                    canvas.drawLine(r.right, dp(10f), r.right, barH - dp(10f), dividerPaint)
                }
            }
            return
        }

        for (i in 0 until 3) {
            val r = suggestionRects[i]
            if (pressedSuggestionIdx == i) {
                bgPaint.color = highlightBg
                canvas.drawRect(r, bgPaint)
            }
            val text = suggestions.getOrNull(i).orEmpty()
            if (text.isNotEmpty()) {
                suggestionTextPaint.color = if (isDarkMode) Color.WHITE else Color.parseColor("#1C1C1E")
                val baseline = r.centerY() - (suggestionTextPaint.descent() + suggestionTextPaint.ascent()) / 2f
                canvas.drawText(text, r.centerX(), baseline, suggestionTextPaint)
            }
            if (i < 2) {
                val divX = r.right
                canvas.drawLine(divX, dp(10f), divX, barH - dp(10f), dividerPaint)
            }
        }

        // Clipboard / Edit pill
        badgePaint.color = if (isDarkMode) Color.parseColor("#3A3A3C") else Color.parseColor("#B8BCC4")
        canvas.drawRoundRect(clipBadgeRect, dp(6f), dp(6f), badgePaint)
        badgeTextPaint.color = if (isDarkMode) Color.WHITE else Color.parseColor("#1C1C1E")
        badgeTextPaint.textSize = dp(12.5f)
        val clipBaseline = clipBadgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
        canvas.drawText("📋", clipBadgeRect.centerX(), clipBaseline, badgeTextPaint)

        // EN / VI quick toggle pill on the far right
        badgePaint.color = if (vietnameseMode) {
            if (isDarkMode) Color.parseColor("#0A84FF") else Color.parseColor("#007AFF")
        } else {
            if (isDarkMode) Color.parseColor("#3A3A3C") else Color.parseColor("#B8BCC4")
        }
        canvas.drawRoundRect(langBadgeRect, dp(6f), dp(6f), badgePaint)
        badgeTextPaint.color = if (vietnameseMode || isDarkMode) Color.WHITE else Color.parseColor("#1C1C1E")
        badgeTextPaint.textSize = dp(11.5f)
        val badgeBaseline = langBadgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
        canvas.drawText(if (vietnameseMode) "VI" else "EN", langBadgeRect.centerX(), badgeBaseline, badgeTextPaint)
    }

    private fun drawKey(
        canvas: Canvas,
        box: KeyBox,
        isPressed: Boolean,
        cornerRadius: Float,
        shadowOffset: Float
    ) {
        val r = box.rect
        val spec = box.spec
        val isSpecial = spec.type != KeyType.CHAR && spec.type != KeyType.SPACE

        // Determine key background color (exact iOS Light / Dark palette)
        val keyColor = when {
            spec.type == KeyType.RETURN && isReturnBlue -> {
                if (isPressed) {
                    if (isDarkMode) Color.parseColor("#0060DF") else Color.parseColor("#0056B3")
                } else {
                    if (isDarkMode) Color.parseColor("#0A84FF") else Color.parseColor("#007AFF")
                }
            }
            spec.type == KeyType.SHIFT && shiftState != ShiftState.OFF -> {
                if (isDarkMode) Color.parseColor("#D1D1D6") else Color.WHITE
            }
            isSpecial -> {
                if (isPressed) {
                    if (isDarkMode) Color.parseColor("#636366") else Color.WHITE
                } else {
                    if (isDarkMode) Color.parseColor("#3A3A3C") else Color.parseColor("#ABB0BA")
                }
            }
            else -> {
                if (isPressed) {
                    if (isDarkMode) Color.parseColor("#8E8E93") else Color.parseColor("#E5E7EB")
                } else {
                    if (isDarkMode) Color.parseColor("#636366") else Color.WHITE
                }
            }
        }

        // Bottom 1dp iOS shadow
        keyShadowPaint.color = if (isDarkMode) Color.parseColor("#141416") else Color.parseColor("#898A8D")
        canvas.drawRoundRect(
            r.left, r.top + shadowOffset,
            r.right, r.bottom + shadowOffset,
            cornerRadius, cornerRadius, keyShadowPaint
        )

        // Key body
        keyBgPaint.color = keyColor
        canvas.drawRoundRect(r, cornerRadius, cornerRadius, keyBgPaint)

        // In spacebar trackpad mode, hide key labels just like iOS
        if (isSpaceTrackpadMode && spec.type != KeyType.SPACE) return

        val fgColor = when {
            spec.type == KeyType.RETURN && isReturnBlue -> Color.WHITE
            spec.type == KeyType.SHIFT && shiftState != ShiftState.OFF -> Color.BLACK
            isDarkMode -> Color.WHITE
            else -> Color.BLACK
        }

        when (spec.type) {
            KeyType.CHAR -> {
                val display = if (keyboardMode == KeyboardMode.ALPHA && shiftState != ShiftState.OFF) {
                    spec.label.uppercase()
                } else {
                    spec.label
                }
                val isUpper = display.length == 1 && display[0].isUpperCase()
                keyTextPaint.color = fgColor
                keyTextPaint.textSize = if (isUpper) dp(21f) else dp(23f)
                val baseline = r.centerY() - (keyTextPaint.descent() + keyTextPaint.ascent()) / 2f - dp(1f)
                canvas.drawText(display, r.centerX(), baseline, keyTextPaint)
            }
            KeyType.SHIFT -> drawShiftIcon(canvas, r, fgColor)
            KeyType.BACKSPACE -> drawBackspaceIcon(canvas, r, fgColor)
            KeyType.EMOJI_OR_GLOBE -> drawSmileyIcon(canvas, r, fgColor)
            KeyType.SPACE -> {
                modTextPaint.color = if (isSpaceTrackpadMode) Color.TRANSPARENT else fgColor
                modTextPaint.textSize = dp(15.5f)
                val baseline = r.centerY() - (modTextPaint.descent() + modTextPaint.ascent()) / 2f
                canvas.drawText(spaceLabel, r.centerX(), baseline, modTextPaint)
            }
            KeyType.MODE_SYMBOLS, KeyType.MODE_ALPHA, KeyType.MODE_SYMBOLS_2, KeyType.RETURN -> {
                modTextPaint.color = fgColor
                modTextPaint.textSize = dp(15.5f)
                val baseline = r.centerY() - (modTextPaint.descent() + modTextPaint.ascent()) / 2f
                canvas.drawText(spec.label, r.centerX(), baseline, modTextPaint)
            }
        }
    }

    private fun drawShiftIcon(canvas: Canvas, r: RectF, color: Int) {
        val cx = r.centerX()
        val cy = r.centerY()
        val s = dp(8.5f)

        iconPath.reset()
        iconPath.moveTo(cx, cy - s)
        iconPath.lineTo(cx + s, cy + dp(0.5f))
        iconPath.lineTo(cx + s * 0.45f, cy + dp(0.5f))
        iconPath.lineTo(cx + s * 0.45f, cy + s * 0.8f)
        iconPath.lineTo(cx - s * 0.45f, cy + s * 0.8f)
        iconPath.lineTo(cx - s * 0.45f, cy + dp(0.5f))
        iconPath.lineTo(cx - s, cy + dp(0.5f))
        iconPath.close()

        iconPaint.color = color
        if (shiftState == ShiftState.OFF) {
            iconPaint.style = Paint.Style.STROKE
            iconPaint.strokeWidth = dp(1.7f)
            canvas.drawPath(iconPath, iconPaint)
        } else {
            iconPaint.style = Paint.Style.FILL
            canvas.drawPath(iconPath, iconPaint)
            if (shiftState == ShiftState.CAPS_LOCK) {
                iconPaint.strokeWidth = dp(2f)
                canvas.drawLine(
                    cx - s * 0.45f, cy + s * 1.15f,
                    cx + s * 0.45f, cy + s * 1.15f,
                    iconPaint
                )
            }
        }
    }

    private fun drawBackspaceIcon(canvas: Canvas, r: RectF, color: Int) {
        val cx = r.centerX()
        val cy = r.centerY()
        val w = dp(10.5f)
        val h = dp(7.5f)

        iconPath.reset()
        iconPath.moveTo(cx - w, cy)
        iconPath.lineTo(cx - w * 0.4f, cy - h)
        iconPath.lineTo(cx + w, cy - h)
        iconPath.lineTo(cx + w, cy + h)
        iconPath.lineTo(cx - w * 0.4f, cy + h)
        iconPath.close()

        iconPaint.color = color
        iconPaint.style = Paint.Style.STROKE
        iconPaint.strokeWidth = dp(1.7f)
        canvas.drawPath(iconPath, iconPaint)

        // Draw '×' inside
        val xOff = cx + dp(2.2f)
        val xs = dp(3.3f)
        canvas.drawLine(xOff - xs, cy - xs, xOff + xs, cy + xs, iconPaint)
        canvas.drawLine(xOff + xs, cy - xs, xOff - xs, cy + xs, iconPaint)
    }

    private fun drawSmileyIcon(canvas: Canvas, r: RectF, color: Int) {
        val cx = r.centerX()
        val cy = r.centerY()
        val radius = dp(9.5f)

        iconPaint.color = color
        iconPaint.style = Paint.Style.STROKE
        iconPaint.strokeWidth = dp(1.6f)
        canvas.drawCircle(cx, cy, radius, iconPaint)

        // Eyes
        iconPaint.style = Paint.Style.FILL
        canvas.drawCircle(cx - dp(3.2f), cy - dp(2.2f), dp(1.2f), iconPaint)
        canvas.drawCircle(cx + dp(3.2f), cy - dp(2.2f), dp(1.2f), iconPaint)

        // Smile arc
        iconPaint.style = Paint.Style.STROKE
        val smileRect = RectF(cx - dp(4.5f), cy - dp(3f), cx + dp(4.5f), cy + dp(4.8f))
        canvas.drawArc(smileRect, 15f, 150f, false, iconPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Check suggestion bar, clipboard & lang badge first
                if (showSuggestions && y <= dp(40f)) {
                    if (isEditBarOpen) {
                        for (i in 0 until 5) {
                            if (editActionRects[i].contains(x, y)) {
                                pressedSuggestionIdx = i
                                invalidate()
                                return true
                            }
                        }
                        return true
                    }
                    if (clipBadgeRect.contains(x, y)) {
                        triggerHaptic()
                        isEditBarOpen = true
                        invalidate()
                        return true
                    }
                    if (langBadgeRect.contains(x, y)) {
                        triggerHaptic()
                        listener?.onLanguageToggle()
                        return true
                    }
                    for (i in 0 until 3) {
                        if (suggestionRects[i].contains(x, y)) {
                            pressedSuggestionIdx = i
                            invalidate()
                            return true
                        }
                    }
                    return true
                }

                val hit = findKeyAt(x, y) ?: return true
                activeKey = hit
                isShowingAccents = false
                isSpaceTrackpadMode = false

                triggerHaptic()
                listener?.onKeyFeedback(hit.spec.type)

                when (hit.spec.type) {
                    KeyType.CHAR -> {
                        if (popupEnabled) {
                            val display = if (keyboardMode == KeyboardMode.ALPHA && shiftState != ShiftState.OFF) {
                                hit.spec.label.uppercase()
                            } else {
                                hit.spec.label
                            }
                            popup.showSingleChar(display, hit.rect, isDarkMode)
                        }
                        scheduleAccentLongPress(hit)
                    }
                    KeyType.BACKSPACE -> {
                        listener?.onBackspace()
                        scheduleBackspaceRepeat()
                    }
                    KeyType.SPACE -> {
                        trackpadLastX = x
                        trackpadAccumX = 0f
                        scheduleSpaceTrackpad(hit)
                    }
                    else -> Unit
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (isSpaceTrackpadMode) {
                    val dx = x - trackpadLastX
                    trackpadLastX = x
                    trackpadAccumX += dx
                    val stepThreshold = dp(10f)
                    if (abs(trackpadAccumX) >= stepThreshold) {
                        val steps = (trackpadAccumX / stepThreshold).toInt()
                        trackpadAccumX -= steps * stepThreshold
                        listener?.onCursorMove(steps)
                    }
                    return true
                }

                if (isShowingAccents) {
                    popup.updateAccentSelection(x)
                    return true
                }

                val current = activeKey ?: return true
                if (!current.rect.contains(x, y)) {
                    // Allow sliding across char keys smoothly if not in long-press
                    val newHit = findKeyAt(x, y)
                    if (newHit != null && newHit.spec.type == KeyType.CHAR && current.spec.type == KeyType.CHAR) {
                        cancelTimers()
                        activeKey = newHit
                        if (popupEnabled) {
                            val display = if (keyboardMode == KeyboardMode.ALPHA && shiftState != ShiftState.OFF) {
                                newHit.spec.label.uppercase()
                            } else {
                                newHit.spec.label
                            }
                            popup.showSingleChar(display, newHit.rect, isDarkMode)
                        }
                        scheduleAccentLongPress(newHit)
                        invalidate()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                cancelTimers()

                if (pressedSuggestionIdx != -1) {
                    val idx = pressedSuggestionIdx
                    pressedSuggestionIdx = -1
                    invalidate()
                    if (isEditBarOpen) {
                        triggerHaptic()
                        when (idx) {
                            0 -> listener?.onEditAction(EditAction.SELECT_ALL)
                            1 -> listener?.onEditAction(EditAction.CUT)
                            2 -> listener?.onEditAction(EditAction.COPY)
                            3 -> listener?.onEditAction(EditAction.PASTE)
                            4 -> {
                                isEditBarOpen = false
                                invalidate()
                            }
                        }
                    } else {
                        val text = suggestions.getOrNull(idx).orEmpty()
                        if (text.isNotEmpty()) {
                            triggerHaptic()
                            listener?.onSuggestionClick(text)
                        }
                    }
                    return true
                }

                if (isSpaceTrackpadMode) {
                    isSpaceTrackpadMode = false
                    activeKey = null
                    invalidate()
                    return true
                }

                if (isShowingAccents) {
                    val selected = popup.getSelectedAccent()
                    popup.dismiss()
                    isShowingAccents = false
                    activeKey = null
                    invalidate()
                    if (selected != null) {
                        val output = if (keyboardMode == KeyboardMode.ALPHA && shiftState != ShiftState.OFF) {
                            selected.uppercase()
                        } else {
                            selected
                        }
                        listener?.onCharKey(output)
                    }
                    return true
                }

                popup.dismiss()
                val key = activeKey
                activeKey = null
                invalidate()

                if (key != null) {
                    handleKeyRelease(key.spec)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                cancelTimers()
                popup.dismiss()
                pressedSuggestionIdx = -1
                isShowingAccents = false
                isSpaceTrackpadMode = false
                activeKey = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleKeyRelease(spec: KeySpec) {
        when (spec.type) {
            KeyType.CHAR -> {
                val out = if (keyboardMode == KeyboardMode.ALPHA && shiftState != ShiftState.OFF) {
                    spec.output.uppercase()
                } else {
                    spec.output
                }
                listener?.onCharKey(out)
            }
            KeyType.SHIFT -> listener?.onShiftToggle()
            KeyType.BACKSPACE -> Unit // Already handled on ACTION_DOWN + repeat
            KeyType.MODE_SYMBOLS -> keyboardMode = KeyboardMode.SYMBOLS_1
            KeyType.MODE_SYMBOLS_2 -> keyboardMode = KeyboardMode.SYMBOLS_2
            KeyType.MODE_ALPHA -> keyboardMode = KeyboardMode.ALPHA
            KeyType.EMOJI_OR_GLOBE -> listener?.onEmojiToggle()
            KeyType.SPACE -> listener?.onSpace()
            KeyType.RETURN -> listener?.onReturn()
        }
    }

    private fun scheduleAccentLongPress(hit: KeyBox) {
        if (hit.spec.accents.isEmpty()) return
        longPressRunnable = Runnable {
            if (activeKey === hit) {
                isShowingAccents = true
                triggerHaptic()
                val list = if (keyboardMode == KeyboardMode.ALPHA && shiftState != ShiftState.OFF) {
                    hit.spec.accents.map { it.uppercase() }
                } else {
                    hit.spec.accents
                }
                popup.showAccents(list, hit.rect, isDarkMode)
            }
        }.also { handler.postDelayed(it, 360L) }
    }

    private fun scheduleBackspaceRepeat() {
        var interval = 95L
        backspaceRepeatRunnable = object : Runnable {
            override fun run() {
                if (activeKey?.spec?.type == KeyType.BACKSPACE) {
                    listener?.onBackspace()
                    interval = (interval * 0.88f).toLong().coerceAtLeast(38L)
                    handler.postDelayed(this, interval)
                }
            }
        }.also { handler.postDelayed(it, 380L) }
    }

    private fun scheduleSpaceTrackpad(hit: KeyBox) {
        longPressRunnable = Runnable {
            if (activeKey === hit) {
                isSpaceTrackpadMode = true
                triggerHaptic()
                invalidate()
            }
        }.also { handler.postDelayed(it, 340L) }
    }

    private fun cancelTimers() {
        longPressRunnable?.let { handler.removeCallbacks(it) }
        longPressRunnable = null
        backspaceRepeatRunnable?.let { handler.removeCallbacks(it) }
        backspaceRepeatRunnable = null
    }

    private fun findKeyAt(x: Float, y: Float): KeyBox? {
        // Exact match first
        for (box in keyBoxes) {
            if (box.rect.contains(x, y)) return box
        }
        // Nearest key fallback within small margin
        var best: KeyBox? = null
        var bestDist = Float.MAX_VALUE
        for (box in keyBoxes) {
            val dx = (box.rect.centerX() - x)
            val dy = (box.rect.centerY() - y)
            val d = dx * dx + dy * dy
            if (d < bestDist) {
                bestDist = d
                best = box
            }
        }
        return if (bestDist < dp(48f) * dp(48f)) best else null
    }

    private fun triggerHaptic() {
        if (hapticEnabled) {
            performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            )
        }
    }

    private fun dp(v: Float): Float = v * density
}
