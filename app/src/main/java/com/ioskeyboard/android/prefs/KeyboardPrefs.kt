package com.ioskeyboard.android.prefs

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration

class KeyboardPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = ThemeMode.fromValue(prefs.getInt(KEY_THEME_MODE, ThemeMode.AUTO.value))
        set(value) = prefs.edit().putInt(KEY_THEME_MODE, value.value).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var hapticEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, value).apply()

    var keyPopupEnabled: Boolean
        get() = prefs.getBoolean(KEY_POPUP_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_POPUP_ENABLED, value).apply()

    var autoCapsEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CAPS, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CAPS, value).apply()

    var doubleSpacePeriod: Boolean
        get() = prefs.getBoolean(KEY_DOUBLE_SPACE_PERIOD, true)
        set(value) = prefs.edit().putBoolean(KEY_DOUBLE_SPACE_PERIOD, value).apply()

    var suggestionsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SUGGESTIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SUGGESTIONS_ENABLED, value).apply()

    var vietnameseTelexEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIETNAMESE_TELEX, false)
        set(value) = prefs.edit().putBoolean(KEY_VIETNAMESE_TELEX, value).apply()

    fun getRecentEmojis(): List<String> {
        val raw = prefs.getString(KEY_RECENT_EMOJIS, "") ?: ""
        return if (raw.isEmpty()) emptyList() else raw.split("\u0001").filter { it.isNotEmpty() }
    }

    fun addRecentEmoji(emoji: String) {
        val list = getRecentEmojis().toMutableList()
        list.remove(emoji)
        list.add(0, emoji)
        val trimmed = list.take(24)
        prefs.edit().putString(KEY_RECENT_EMOJIS, trimmed.joinToString("\u0001")).apply()
    }

    fun isDarkMode(context: Context): Boolean {
        return when (themeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.AUTO -> {
                val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightMask == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    enum class ThemeMode(val value: Int) {
        AUTO(0),
        LIGHT(1),
        DARK(2);

        companion object {
            fun fromValue(value: Int): ThemeMode = entries.firstOrNull { it.value == value } ?: AUTO
        }
    }

    companion object {
        private const val PREFS_NAME = "ios_keyboard_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val KEY_POPUP_ENABLED = "popup_enabled"
        private const val KEY_AUTO_CAPS = "auto_caps"
        private const val KEY_DOUBLE_SPACE_PERIOD = "double_space_period"
        private const val KEY_SUGGESTIONS_ENABLED = "suggestions_enabled"
        private const val KEY_VIETNAMESE_TELEX = "vietnamese_telex"
        private const val KEY_RECENT_EMOJIS = "recent_emojis"
    }
}
