package com.example.cocktailmanager.ui.theme

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ThemePreferences(
    private val preferences: SharedPreferences
) {
    private val _isDarkMode = MutableStateFlow(
        preferences.getBoolean(KEY_DARK_MODE, DEFAULT_DARK_MODE)
    )
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    fun setDarkMode(enabled: Boolean) {
        if (_isDarkMode.value == enabled) return
        preferences.edit { putBoolean(KEY_DARK_MODE, enabled) }
        _isDarkMode.value = enabled
    }

    fun toggleDarkMode() {
        setDarkMode(!_isDarkMode.value)
    }

    companion object {
        private const val KEY_DARK_MODE = "dark_mode_enabled"
        const val DEFAULT_DARK_MODE = true
    }
}
