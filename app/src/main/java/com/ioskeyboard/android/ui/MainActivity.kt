package com.ioskeyboard.android.ui

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.ioskeyboard.android.prefs.KeyboardPrefs

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: KeyboardPrefs
    private lateinit var step1Status: TextView
    private lateinit var step2Status: TextView
    private val themeButtons = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = KeyboardPrefs(this)
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        refreshImeStatus()
    }

    private fun isSystemDark(): Boolean {
        val mask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mask == Configuration.UI_MODE_NIGHT_YES
    }

    private fun buildUi(): View {
        val dark = isSystemDark()
        val bgColor = if (dark) Color.BLACK else Color.parseColor("#F2F2F7")
        val cardColor = if (dark) Color.parseColor("#1C1C1E") else Color.WHITE
        val textColor = if (dark) Color.WHITE else Color.BLACK
        val subTextColor = if (dark) Color.parseColor("#8E8E93") else Color.parseColor("#6C6C70")
        val dividerColor = if (dark) Color.parseColor("#38383A") else Color.parseColor("#E5E5EA")
        val iosBlue = if (dark) Color.parseColor("#0A84FF") else Color.parseColor("#007AFF")

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgColor)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(36))
        }
        scroll.addView(root)

        // Large iOS Navigation Title
        root.addView(TextView(this).apply {
            text = "iPhone Keyboard"
            textSize = 32f
            typeface = Typeface.create("sans-serif-bold", Typeface.BOLD)
            setTextColor(textColor)
        })
        root.addView(TextView(this).apply {
            text = "iOS 18 style keyboard with Telex & QuickType"
            textSize = 14f
            setTextColor(subTextColor)
            setPadding(0, dp(4), 0, dp(20))
        })

        // Section: Setup
        root.addView(sectionHeader("SETUP", subTextColor))
        val setupCard = createCard(cardColor)

        val (row1, status1) = createActionRow(
            title = "1. Enable Keyboard",
            subtitle = "Turn on iPhone Keyboard in System Settings",
            textColor = textColor,
            subTextColor = subTextColor,
            accentColor = iosBlue
        ) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        step1Status = status1
        setupCard.addView(row1)
        setupCard.addView(createDivider(dividerColor))

        val (row2, status2) = createActionRow(
            title = "2. Select Keyboard",
            subtitle = "Switch input method to iPhone Keyboard",
            textColor = textColor,
            subTextColor = subTextColor,
            accentColor = iosBlue
        ) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        step2Status = status2
        setupCard.addView(row2)
        root.addView(setupCard)

        // Section: Try it out
        root.addView(sectionHeader("TEST KEYBOARD", subTextColor))
        val testCard = createCard(cardColor)
        val testInput = EditText(this).apply {
            hint = "Tap here to test iPhone Keyboard..."
            setHintTextColor(subTextColor)
            setTextColor(textColor)
            textSize = 16f
            background = null
            setPadding(dp(16), dp(14), dp(16), dp(14))
            minLines = 2
        }
        testCard.addView(testInput)
        root.addView(testCard)

        // Section: Appearance
        root.addView(sectionHeader("APPEARANCE", subTextColor))
        val themeCard = createCard(cardColor)
        val segmented = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        themeButtons.clear()
        val modes = listOf(
            KeyboardPrefs.ThemeMode.AUTO to "Auto",
            KeyboardPrefs.ThemeMode.LIGHT to "Light",
            KeyboardPrefs.ThemeMode.DARK to "Dark"
        )
        modes.forEach { (mode, label) ->
            val btn = TextView(this).apply {
                text = label
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding(0, dp(9), 0, dp(9))
                setOnClickListener {
                    prefs.themeMode = mode
                    updateThemeSegmented(dark, textColor, iosBlue)
                }
            }
            themeButtons.add(btn)
            segmented.addView(btn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        themeCard.addView(segmented)
        root.addView(themeCard)
        updateThemeSegmented(dark, textColor, iosBlue)

        // Section: Keyboard Settings
        root.addView(sectionHeader("KEYBOARD SETTINGS", subTextColor))
        val settingsCard = createCard(cardColor)

        val toggles = listOf(
            ToggleItem("Vietnamese Telex", "Type Vietnamese with Telex (aw, aa, s, f, r, x, j)", prefs.vietnameseTelexEnabled) {
                prefs.vietnameseTelexEnabled = it
            },
            ToggleItem("Key Click Sound", "Play iPhone keyboard tap sound", prefs.soundEnabled) {
                prefs.soundEnabled = it
            },
            ToggleItem("Haptic Feedback", "Subtle vibration on key press", prefs.hapticEnabled) {
                prefs.hapticEnabled = it
            },
            ToggleItem("Character Preview", "Show iOS pop-up bubble on key press", prefs.keyPopupEnabled) {
                prefs.keyPopupEnabled = it
            },
            ToggleItem("Auto-Capitalization", "Capitalize first letter of sentences", prefs.autoCapsEnabled) {
                prefs.autoCapsEnabled = it
            },
            ToggleItem("\".\" Shortcut", "Double-tap spacebar inserts period", prefs.doubleSpacePeriod) {
                prefs.doubleSpacePeriod = it
            },
            ToggleItem("Predictive Text", "Show QuickType suggestion bar", prefs.suggestionsEnabled) {
                prefs.suggestionsEnabled = it
            }
        )

        toggles.forEachIndexed { idx, item ->
            settingsCard.addView(createToggleRow(item, textColor, subTextColor, iosBlue))
            if (idx < toggles.lastIndex) {
                settingsCard.addView(createDivider(dividerColor))
            }
        }
        root.addView(settingsCard)

        return scroll
    }

    private fun refreshImeStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val pkg = packageName
        val isEnabled = imm.enabledInputMethodList.any { it.packageName == pkg }
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val isSelected = defaultIme.contains(pkg)

        step1Status.text = if (isEnabled) "Enabled ✓" else "Tap to Enable"
        step1Status.setTextColor(if (isEnabled) Color.parseColor("#34C759") else Color.parseColor("#FF9500"))

        step2Status.text = if (isSelected) "Active ✓" else "Tap to Select"
        step2Status.setTextColor(if (isSelected) Color.parseColor("#34C759") else Color.parseColor("#007AFF"))
    }

    private fun updateThemeSegmented(dark: Boolean, textColor: Int, iosBlue: Int) {
        val selectedIdx = prefs.themeMode.value
        themeButtons.forEachIndexed { idx, btn ->
            if (idx == selectedIdx) {
                btn.background = GradientDrawable().apply {
                    setColor(iosBlue)
                    cornerRadius = dp(8).toFloat()
                }
                btn.setTextColor(Color.WHITE)
            } else {
                btn.background = null
                btn.setTextColor(textColor)
            }
        }
    }

    private data class ToggleItem(
        val title: String,
        val subtitle: String,
        val initial: Boolean,
        val onChanged: (Boolean) -> Unit
    )

    private fun createToggleRow(
        item: ToggleItem,
        textColor: Int,
        subTextColor: Int,
        accentColor: Int
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        textCol.addView(TextView(this).apply {
            text = item.title
            textSize = 16f
            setTextColor(textColor)
        })
        textCol.addView(TextView(this).apply {
            text = item.subtitle
            textSize = 12.5f
            setTextColor(subTextColor)
        })
        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val sw = Switch(this).apply {
            isChecked = item.initial
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Color.parseColor("#34C759"), Color.parseColor("#8E8E93"))
            )
            setOnCheckedChangeListener { _, checked -> item.onChanged(checked) }
        }
        row.addView(sw)
        return row
    }

    private fun createActionRow(
        title: String,
        subtitle: String,
        textColor: Int,
        subTextColor: Int,
        accentColor: Int,
        onClick: () -> Unit
    ): Pair<View, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { onClick() }
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        textCol.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(textColor)
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 12.5f
            setTextColor(subTextColor)
        })
        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val statusTv = TextView(this).apply {
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(accentColor)
        }
        row.addView(statusTv)
        return row to statusTv
    }

    private fun sectionHeader(title: String, color: Int): TextView = TextView(this).apply {
        text = title
        textSize = 12.5f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(color)
        setPadding(dp(12), dp(18), dp(12), dp(6))
    }

    private fun createCard(bgColor: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = dp(12).toFloat()
        }
    }

    private fun createDivider(color: Int): View = View(this).apply {
        setBackgroundColor(color)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
            leftMargin = dp(16)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
