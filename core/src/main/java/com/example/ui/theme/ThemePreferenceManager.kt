package com.example.ui.theme

import android.content.Context
import com.example.ui.viewmodel.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local persistent storage manager for user theme preference.
 * Uses SharedPreferences ("balasore_app_preferences") for synchronous zero-flash startup reads
 * and immediate local persistence across app restarts.
 */
object ThemePreferenceManager {

    const val PREFS_NAME = "balasore_app_preferences"
    const val KEY_THEME_MODE = "theme_mode"

    private val _themeModeFlow = MutableStateFlow(ThemeMode.SYSTEM)
    val themeModeFlow: StateFlow<ThemeMode> = _themeModeFlow.asStateFlow()

    /**
     * Reads the persisted [ThemeMode] synchronously from local storage.
     * Safe to call in Activity.onCreate() before setContent {} to prevent light/dark startup flash.
     */
    fun readSavedThemeMode(context: Context): ThemeMode {
        val appCtx = context.applicationContext ?: context
        val raw = runCatching {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_THEME_MODE, null)
        }.getOrNull()
        val parsed = parseThemeMode(raw)
        _themeModeFlow.value = parsed
        return parsed
    }

    /**
     * Persists [mode] synchronously/atomically to local storage and updates [themeModeFlow].
     */
    fun saveThemeMode(context: Context, mode: ThemeMode): Boolean {
        _themeModeFlow.value = mode
        val appCtx = context.applicationContext ?: context
        return runCatching {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_MODE, mode.name)
                .apply()
            true
        }.getOrDefault(false)
    }

    fun parseThemeMode(raw: String?): ThemeMode {
        if (raw.isNullOrBlank()) return ThemeMode.SYSTEM
        return runCatching { ThemeMode.valueOf(raw.trim()) }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun resolveIsDark(mode: ThemeMode, isSystemDark: Boolean): Boolean {
        return when (mode) {
            ThemeMode.SYSTEM -> isSystemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.HIGH_CONTRAST_DARK -> true
        }
    }

    fun nextToggleMode(current: ThemeMode, isSystemDark: Boolean): ThemeMode {
        return if (resolveIsDark(current, isSystemDark)) ThemeMode.LIGHT else ThemeMode.DARK
    }

    fun nextCycleMode(current: ThemeMode): ThemeMode {
        return when (current) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.HIGH_CONTRAST_DARK
            ThemeMode.HIGH_CONTRAST_DARK -> ThemeMode.SYSTEM
        }
    }
}
