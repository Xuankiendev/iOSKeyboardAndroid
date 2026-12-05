package com.ioskeyboard.android.service

import android.content.ClipboardManager
import android.content.Context
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import com.ioskeyboard.android.audio.IosSoundEngine
import com.ioskeyboard.android.engine.SuggestionEngine
import com.ioskeyboard.android.engine.TelexEngine
import com.ioskeyboard.android.model.KeyType
import com.ioskeyboard.android.model.KeyboardMode
import com.ioskeyboard.android.model.ShiftState
import com.ioskeyboard.android.prefs.KeyboardPrefs
import com.ioskeyboard.android.ui.IosEmojiView
import com.ioskeyboard.android.ui.IosKeyboardView

class IosKeyboardService : InputMethodService() {

    private lateinit var prefs: KeyboardPrefs
    private lateinit var soundEngine: IosSoundEngine
    private lateinit var container: FrameLayout
    private lateinit var keyboardView: IosKeyboardView
    private lateinit var emojiView: IosEmojiView

    private var lastShiftTapTime = 0L
    private var lastSpaceTapTime = 0L
    private var isShowingEmoji = false

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
        soundEngine = IosSoundEngine()
    }

    override fun onCreateInputView(): View {
        container = FrameLayout(this)

        keyboardView = IosKeyboardView(this).apply {
            listener = object : IosKeyboardView.Listener {
                override fun onCharKey(char: String) = handleCharInput(char)
                override fun onBackspace() = handleBackspace()
                override fun onSpace() = handleSpace()
                override fun onReturn() = handleReturn()
                override fun onShiftToggle() = handleShiftToggle()
                override fun onEmojiToggle() = showEmojiPanel(true)
                override fun onLanguageToggle() = toggleVietnameseMode()
                override fun onSuggestionClick(suggestion: String) = applySuggestion(suggestion)
                override fun onEditAction(action: IosKeyboardView.EditAction) = handleEditAction(action)
                override fun onCursorMove(deltaSteps: Int) = moveCursor(deltaSteps)
                override fun onKeyFeedback(keyType: KeyType) = playKeySound(keyType)
            }
        }

        emojiView = IosEmojiView(this).apply {
            visibility = View.GONE
            listener = object : IosEmojiView.Listener {
                override fun onEmojiSelected(emoji: String) {
                    if (prefs.soundEnabled) soundEngine.play(IosSoundEngine.ClickType.LETTER)
                    currentInputConnection?.commitText(emoji, 1)
                }

                override fun onBackspace() {
                    if (prefs.soundEnabled) soundEngine.play(IosSoundEngine.ClickType.MODIFIER)
                    handleBackspace()
                }

                override fun onReturnToAlpha() {
                    if (prefs.soundEnabled) soundEngine.play(IosSoundEngine.ClickType.MODIFIER)
                    showEmojiPanel(false)
                }
            }
        }

        container.addView(keyboardView)
        container.addView(emojiView)
        syncPrefsToViews()
        return container
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        syncPrefsToViews()
        showEmojiPanel(false)
        keyboardView.keyboardMode = KeyboardMode.ALPHA
        configureReturnKey(info)
        updateAutoCaps(info)
        updateSuggestions()
    }

    private fun syncPrefsToViews() {
        if (!::keyboardView.isInitialized) return
        val dark = prefs.isDarkMode(this)
        keyboardView.isDarkMode = dark
        keyboardView.popupEnabled = prefs.keyPopupEnabled
        keyboardView.hapticEnabled = prefs.hapticEnabled
        keyboardView.showSuggestions = prefs.suggestionsEnabled
        keyboardView.vietnameseMode = prefs.vietnameseTelexEnabled
        emojiView.applyTheme(dark)
    }

    private fun showEmojiPanel(show: Boolean) {
        isShowingEmoji = show
        if (show) {
            emojiView.refreshRecentIfSelected()
        }
        keyboardView.visibility = if (show) View.GONE else View.VISIBLE
        emojiView.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun toggleVietnameseMode() {
        val next = !prefs.vietnameseTelexEnabled
        prefs.vietnameseTelexEnabled = next
        keyboardView.vietnameseMode = next
        updateSuggestions()
    }

    private fun playKeySound(keyType: KeyType) {
        if (!prefs.soundEnabled) return
        val clickType = when (keyType) {
            KeyType.CHAR -> IosSoundEngine.ClickType.LETTER
            KeyType.SPACE -> IosSoundEngine.ClickType.SPACE
            else -> IosSoundEngine.ClickType.MODIFIER
        }
        soundEngine.play(clickType)
    }

    private fun handleCharInput(char: String) {
        val ic = currentInputConnection ?: return

        if (prefs.vietnameseTelexEnabled && char.length == 1 && char[0].isLetter()) {
            val currentWord = extractCurrentWord()
            val transform = TelexEngine.processChar(currentWord, char[0])
            if (transform != null) {
                ic.deleteSurroundingText(transform.deleteCount, 0)
                ic.commitText(transform.replacement, 1)
                consumeSingleShift()
                updateSuggestions()
                return
            }
        }

        ic.commitText(char, 1)
        consumeSingleShift()
        updateAutoCaps(currentInputEditorInfo)
        updateSuggestions()
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(2, 0)
            if (!before.isNullOrEmpty()) {
                // Handle surrogate pairs (e.g., emojis) cleanly
                val lastChar = before[before.length - 1]
                val delLen = if (Character.isLowSurrogate(lastChar) && before.length >= 2) 2 else 1
                ic.deleteSurroundingText(delLen, 0)
            } else {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            }
        }
        updateAutoCaps(currentInputEditorInfo)
        updateSuggestions()
    }

    private fun handleSpace() {
        val ic = currentInputConnection ?: return
        val now = System.currentTimeMillis()
        if (prefs.doubleSpacePeriod && (now - lastSpaceTapTime) < 350L) {
            val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            if (before.endsWith(" ") && before.length >= 2 && before[before.length - 2] != ' ' && before[before.length - 2] != '.') {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceTapTime = 0L
                updateAutoCaps(currentInputEditorInfo)
                updateSuggestions()
                return
            }
        }
        lastSpaceTapTime = now
        ic.commitText(" ", 1)
        if (keyboardView.keyboardMode != KeyboardMode.ALPHA) {
            keyboardView.keyboardMode = KeyboardMode.ALPHA
        }
        updateAutoCaps(currentInputEditorInfo)
        updateSuggestions()
    }

    private fun handleReturn() {
        val ic = currentInputConnection ?: return
        val editorInfo = currentInputEditorInfo
        val action = editorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val isMultiLine = (editorInfo?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0

        if (!isMultiLine && action in listOf(
                EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_GO,
                EditorInfo.IME_ACTION_SEND,
                EditorInfo.IME_ACTION_NEXT,
                EditorInfo.IME_ACTION_DONE
            )
        ) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
        updateAutoCaps(editorInfo)
        updateSuggestions()
    }

    private fun handleShiftToggle() {
        val now = System.currentTimeMillis()
        keyboardView.shiftState = when (keyboardView.shiftState) {
            ShiftState.OFF -> {
                lastShiftTapTime = now
                ShiftState.SINGLE
            }
            ShiftState.SINGLE -> {
                if (now - lastShiftTapTime < 350L) {
                    ShiftState.CAPS_LOCK
                } else {
                    ShiftState.OFF
                }
            }
            ShiftState.CAPS_LOCK -> ShiftState.OFF
        }
    }

    private fun consumeSingleShift() {
        if (keyboardView.shiftState == ShiftState.SINGLE) {
            keyboardView.shiftState = ShiftState.OFF
        }
    }

    private fun applySuggestion(rawSuggestion: String) {
        val ic = currentInputConnection ?: return
        val clean = rawSuggestion.removeSurrounding("\"")
        if (clean.isEmpty()) return

        val currentWord = extractCurrentWord()
        if (currentWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentWord.length, 0)
        }
        ic.commitText("$clean ", 1)
        updateAutoCaps(currentInputEditorInfo)
        updateSuggestions()
    }

    private fun handleEditAction(action: IosKeyboardView.EditAction) {
        val ic = currentInputConnection ?: return
        when (action) {
            IosKeyboardView.EditAction.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
            IosKeyboardView.EditAction.CUT -> ic.performContextMenuAction(android.R.id.cut)
            IosKeyboardView.EditAction.COPY -> ic.performContextMenuAction(android.R.id.copy)
            IosKeyboardView.EditAction.PASTE -> {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = cm?.primaryClip
                val text = if (clip != null && clip.itemCount > 0) {
                    clip.getItemAt(0).coerceToText(this)?.toString()
                } else {
                    null
                }
                if (!text.isNullOrEmpty()) {
                    ic.commitText(text, 1)
                } else {
                    ic.performContextMenuAction(android.R.id.paste)
                }
            }
        }
        updateSuggestions()
    }

    private fun moveCursor(deltaSteps: Int) {
        val ic = currentInputConnection ?: return
        val keyCode = if (deltaSteps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        val count = kotlin.math.abs(deltaSteps).coerceAtMost(5)
        repeat(count) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    private fun configureReturnKey(info: EditorInfo?) {
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val (label, blue) = when (action) {
            EditorInfo.IME_ACTION_SEARCH -> "search" to true
            EditorInfo.IME_ACTION_GO -> "go" to true
            EditorInfo.IME_ACTION_SEND -> "send" to true
            EditorInfo.IME_ACTION_DONE -> "done" to true
            EditorInfo.IME_ACTION_NEXT -> "next" to false
            else -> "return" to false
        }
        keyboardView.returnLabel = label
        keyboardView.isReturnBlue = blue
    }

    private fun updateAutoCaps(info: EditorInfo?) {
        if (!prefs.autoCapsEnabled) return
        if (keyboardView.shiftState == ShiftState.CAPS_LOCK) return

        val ic = currentInputConnection ?: return
        val capsMode = info?.inputType?.let { ic.getCursorCapsMode(it) } ?: 0
        val before = ic.getTextBeforeCursor(20, 0)?.toString().orEmpty()
        val atSentenceStart = before.isEmpty() || before.endsWith("\n") ||
            before.endsWith(". ") || before.endsWith("! ") || before.endsWith("? ")

        keyboardView.shiftState = if (capsMode != 0 || atSentenceStart) {
            ShiftState.SINGLE
        } else {
            ShiftState.OFF
        }
    }

    private fun extractCurrentWord(): String {
        val ic = currentInputConnection ?: return ""
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return ""
        val sb = StringBuilder()
        for (i in before.length - 1 downTo 0) {
            val ch = before[i]
            if (ch.isLetter()) {
                sb.append(ch)
            } else {
                break
            }
        }
        return sb.reverse().toString()
    }

    private fun updateSuggestions() {
        if (!prefs.suggestionsEnabled) return
        val word = extractCurrentWord()
        keyboardView.suggestions = SuggestionEngine.suggest(word, prefs.vietnameseTelexEnabled)
    }
}
