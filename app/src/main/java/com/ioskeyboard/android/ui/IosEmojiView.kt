package com.ioskeyboard.android.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.ioskeyboard.android.emoji.EmojiData
import com.ioskeyboard.android.prefs.KeyboardPrefs

class IosEmojiView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onEmojiSelected(emoji: String)
        fun onBackspace()
        fun onReturnToAlpha()
    }

    var listener: Listener? = null

    private val density = context.resources.displayMetrics.density
    private val prefs = KeyboardPrefs(context)
    private var isDark = false
    private var selectedTabIdx = 1 // Default to Smileys & People (index 0 is Recent)

    private val categoryTitleView = TextView(context)
    private val emojiGrid = GridLayout(context)
    private val scrollView = ScrollView(context)
    private val bottomBar = LinearLayout(context)
    private val categoryButtons = mutableListOf<TextView>()

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(284).toInt())

        categoryTitleView.apply {
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12).toInt(), dp(8).toInt(), dp(12).toInt(), dp(4).toInt())
        }
        addView(categoryTitleView)

        emojiGrid.columnCount = 8
        emojiGrid.setPadding(dp(6).toInt(), dp(2).toInt(), dp(6).toInt(), dp(6).toInt())
        scrollView.addView(
            emojiGrid,
            FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        )
        addView(scrollView, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        bottomBar.orientation = HORIZONTAL
        bottomBar.gravity = Gravity.CENTER_VERTICAL
        bottomBar.setPadding(dp(8).toInt(), dp(4).toInt(), dp(8).toInt(), dp(22).toInt())
        addView(bottomBar, LayoutParams(LayoutParams.MATCH_PARENT, dp(62).toInt()))

        buildBottomBar()
        val hasRecent = prefs.getRecentEmojis().isNotEmpty()
        loadTab(if (hasRecent) 0 else 1)
        applyTheme(false)
    }

    fun refreshRecentIfSelected() {
        if (selectedTabIdx == 0) {
            loadTab(0)
        }
    }

    fun applyTheme(dark: Boolean) {
        isDark = dark
        setBackgroundColor(if (dark) Color.parseColor("#1C1C1E") else Color.parseColor("#D1D3D9"))
        categoryTitleView.setTextColor(
            if (dark) Color.parseColor("#8E8E93") else Color.parseColor("#6C6C70")
        )
        bottomBar.setBackgroundColor(
            if (dark) Color.parseColor("#2C2C2E") else Color.parseColor("#C7CAD1")
        )
        updateBottomBarSelection()
    }

    private fun buildBottomBar() {
        bottomBar.removeAllViews()
        categoryButtons.clear()

        // ABC button
        val abcBtn = TextView(context).apply {
            text = "ABC"
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(dp(10).toInt(), dp(6).toInt(), dp(10).toInt(), dp(6).toInt())
            setOnClickListener { listener?.onReturnToAlpha() }
        }
        bottomBar.addView(abcBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))

        // Tab 0: Frequently Used
        val recentBtn = TextView(context).apply {
            text = "🕒"
            textSize = 17f
            gravity = Gravity.CENTER
            setOnClickListener { loadTab(0) }
        }
        categoryButtons.add(recentBtn)
        bottomBar.addView(recentBtn, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        // Category tabs 1..N
        EmojiData.categories.forEachIndexed { idx, cat ->
            val tabIdx = idx + 1
            val btn = TextView(context).apply {
                text = cat.icon
                textSize = 17f
                gravity = Gravity.CENTER
                setOnClickListener { loadTab(tabIdx) }
            }
            categoryButtons.add(btn)
            bottomBar.addView(btn, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }

        // Backspace button
        val delBtn = TextView(context).apply {
            text = "⌫"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dp(10).toInt(), dp(6).toInt(), dp(10).toInt(), dp(6).toInt())
            setOnClickListener { listener?.onBackspace() }
        }
        bottomBar.addView(delBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    private fun loadTab(tabIdx: Int) {
        selectedTabIdx = tabIdx
        val (title, emojis) = if (tabIdx == 0) {
            val recent = prefs.getRecentEmojis()
            "FREQUENTLY USED" to (recent.ifEmpty { listOf("😀", "😂", "❤️", "👍", "🔥", "😭", "🙏", "✨") })
        } else {
            val cat = EmojiData.categories[tabIdx - 1]
            cat.name.uppercase() to cat.emojis
        }

        categoryTitleView.text = title
        emojiGrid.removeAllViews()

        val colWidth = (resources.displayMetrics.widthPixels - dp(12).toInt()) / 8
        for (emoji in emojis) {
            val tv = TextView(context).apply {
                text = emoji
                textSize = 24f
                gravity = Gravity.CENTER
                setPadding(0, dp(6).toInt(), 0, dp(6).toInt())
                setOnClickListener {
                    prefs.addRecentEmoji(emoji)
                    listener?.onEmojiSelected(emoji)
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = colWidth
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
            emojiGrid.addView(tv, lp)
        }
        scrollView.scrollTo(0, 0)
        updateBottomBarSelection()
    }

    private fun updateBottomBarSelection() {
        val textColor = if (isDark) Color.WHITE else Color.BLACK
        if (bottomBar.childCount > 0) {
            (bottomBar.getChildAt(0) as? TextView)?.setTextColor(textColor)
            (bottomBar.getChildAt(bottomBar.childCount - 1) as? TextView)?.setTextColor(textColor)
        }
        categoryButtons.forEachIndexed { idx, btn ->
            btn.alpha = if (idx == selectedTabIdx) 1.0f else 0.4f
        }
    }

    private fun dp(v: Int): Float = v * density
}
