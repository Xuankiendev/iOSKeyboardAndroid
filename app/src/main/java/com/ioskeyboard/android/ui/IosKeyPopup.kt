package com.ioskeyboard.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import kotlin.math.roundToInt

/**
 * Renders the iconic iOS key-press callout bubble and long-press accent selector pill
 * in a non-focusable PopupWindow so it can float cleanly above the keyboard bounds.
 */
class IosKeyPopup(private val anchor: View) {

    private val context: Context = anchor.context
    private val density = context.resources.displayMetrics.density

    private var popupWindow: PopupWindow? = null
    private val popupView = PopupCanvasView(context)

    private var isDark = false
    private var singleChar: String? = null
    private var accents: List<String> = emptyList()
    private var selectedAccentIndex = 0

    // Anchor key rect in window coordinates
    private var keyCenterX = 0f
    private var keyTopY = 0f
    private var keyWidth = 0f
    private var keyHeight = 0f

    // Layout metrics for accent pill
    private var pillLeftInPopup = 0f
    private var cellWidthPx = 0f

    fun showSingleChar(
        char: String,
        keyRect: RectF,
        dark: Boolean
    ) {
        isDark = dark
        singleChar = char
        accents = emptyList()
        showAtKey(keyRect, isAccentMode = false)
    }

    fun showAccents(
        accentList: List<String>,
        keyRect: RectF,
        dark: Boolean
    ) {
        if (accentList.isEmpty()) return
        isDark = dark
        singleChar = null
        accents = accentList
        selectedAccentIndex = 0
        showAtKey(keyRect, isAccentMode = true)
    }

    fun updateAccentSelection(rawTouchXOnAnchor: Float): String? {
        if (accents.isEmpty()) return null
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val touchXInWindow = loc[0] + rawTouchXOnAnchor
        val popupX = (keyCenterX - popupView.measuredPopupWidth / 2f)
            .coerceIn(dp(4f), (anchor.width - popupView.measuredPopupWidth - dp(4f)).coerceAtLeast(dp(4f)))
        val relX = touchXInWindow - popupX - dp(6f)
        val idx = (relX / cellWidthPx).toInt().coerceIn(0, accents.lastIndex)
        if (idx != selectedAccentIndex) {
            selectedAccentIndex = idx
            popupView.invalidate()
        }
        return accents[selectedAccentIndex]
    }

    fun getSelectedAccent(): String? {
        return accents.getOrNull(selectedAccentIndex)
    }

    fun dismiss() {
        popupWindow?.dismiss()
        popupWindow = null
        singleChar = null
        accents = emptyList()
    }

    private fun showAtKey(keyRect: RectF, isAccentMode: Boolean) {
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)

        keyWidth = keyRect.width()
        keyHeight = keyRect.height()
        keyCenterX = loc[0] + keyRect.centerX()
        keyTopY = loc[1] + keyRect.top

        val popupW: Int
        val popupH: Int

        if (!isAccentMode) {
            popupW = (keyWidth * 1.55f).roundToInt().coerceAtLeast(dp(52f).roundToInt())
            popupH = (keyHeight * 1.45f).roundToInt().coerceAtLeast(dp(60f).roundToInt())
        } else {
            cellWidthPx = dp(36f)
            val totalCellsW = cellWidthPx * accents.size + dp(12f)
            popupW = totalCellsW.roundToInt()
            popupH = (keyHeight * 1.25f).roundToInt().coerceAtLeast(dp(52f).roundToInt())
        }

        popupView.measuredPopupWidth = popupW
        popupView.measuredPopupHeight = popupH
        popupView.isAccentMode = isAccentMode

        val x = (keyCenterX - popupW / 2f)
            .coerceIn(dp(4f), (anchor.width - popupW - dp(4f)).coerceAtLeast(dp(4f)))
            .roundToInt()
        val y = (keyTopY - popupH + dp(4f)).roundToInt()

        if (popupWindow == null) {
            popupWindow = PopupWindow(
                popupView,
                popupW,
                popupH,
                false
            ).apply {
                isTouchable = false
                isClippingEnabled = false
                animationStyle = 0
            }
        } else {
            popupWindow?.update(x, y, popupW, popupH)
        }

        if (popupWindow?.isShowing == false) {
            popupWindow?.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
        }
        popupView.invalidate()
    }

    private fun dp(v: Float): Float = v * density

    private inner class PopupCanvasView(context: Context) : View(context) {
        var measuredPopupWidth = 0
        var measuredPopupHeight = 0
        var isAccentMode = false

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(0.8f)
        }
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#007AFF")
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        private val rect = RectF()
        private val path = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            bgPaint.color = if (isDark) Color.parseColor("#636366") else Color.WHITE
            borderPaint.color = if (isDark) Color.parseColor("#48484A") else Color.parseColor("#C6C6C8")
            shadowPaint.color = Color.argb(if (isDark) 90 else 45, 0, 0, 0)

            if (!isAccentMode) {
                val ch = singleChar ?: return
                val pad = dp(3f)
                rect.set(pad, pad, w - pad, h - pad)
                val r = dp(9f)
                // Subtle shadow
                canvas.drawRoundRect(
                    rect.left, rect.top + dp(2f),
                    rect.right, rect.bottom + dp(2f),
                    r, r, shadowPaint
                )
                canvas.drawRoundRect(rect, r, r, bgPaint)
                canvas.drawRoundRect(rect, r, r, borderPaint)

                textPaint.color = if (isDark) Color.WHITE else Color.BLACK
                textPaint.textSize = dp(32f)
                val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(ch, rect.centerX(), baseline, textPaint)
            } else {
                if (accents.isEmpty()) return
                val pad = dp(3f)
                rect.set(pad, pad, w - pad, h - pad)
                val r = dp(10f)
                canvas.drawRoundRect(
                    rect.left, rect.top + dp(2f),
                    rect.right, rect.bottom + dp(2f),
                    r, r, shadowPaint
                )
                canvas.drawRoundRect(rect, r, r, bgPaint)
                canvas.drawRoundRect(rect, r, r, borderPaint)

                val innerPad = dp(6f)
                val cellH = rect.height() - dp(10f)
                val cellTop = rect.top + dp(5f)
                textPaint.textSize = dp(22f)

                accents.forEachIndexed { idx, acc ->
                    val cellLeft = innerPad + idx * cellWidthPx
                    val cellRect = RectF(cellLeft, cellTop, cellLeft + cellWidthPx, cellTop + cellH)
                    if (idx == selectedAccentIndex) {
                        highlightPaint.color = if (isDark) Color.parseColor("#0A84FF") else Color.parseColor("#007AFF")
                        canvas.drawRoundRect(cellRect, dp(7f), dp(7f), highlightPaint)
                        textPaint.color = Color.WHITE
                    } else {
                        textPaint.color = if (isDark) Color.WHITE else Color.BLACK
                    }
                    val baseline = cellRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                    canvas.drawText(acc, cellRect.centerX(), baseline, textPaint)
                }
            }
        }
    }
}
