package com.uep.classhub.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** App-wide settings that survive restarts. */
class SettingsPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(prefs.getInt(KEY_THEME, THEME_SYSTEM))
    val themeMode: StateFlow<Int> = _themeMode

    private val _customSoundPath = MutableStateFlow(prefs.getString(KEY_SOUND, "").orEmpty())
    val customSoundPath: StateFlow<String> = _customSoundPath

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled

    fun setThemeMode(mode: Int) {
        prefs.edit { putInt(KEY_THEME, mode) }
        _themeMode.value = mode
    }

    fun setCustomSoundPath(path: String) {
        prefs.edit { putString(KEY_SOUND, path) }
        _customSoundPath.value = path
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_NOTIFICATIONS, enabled) }
        _notificationsEnabled.value = enabled
    }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2

        private const val PREFS_NAME = "classhub_settings"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_SOUND = "custom_sound_path"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
    }
}
