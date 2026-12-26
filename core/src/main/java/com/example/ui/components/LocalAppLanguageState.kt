package com.example.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.data.model.AppLanguage

/**
 * Persistent & reactive state manager for application language (English / ଓଡ଼ିଆ).
 * Stores selection in SharedPreferences ("balasore_app_preferences" -> "app_language")
 * and broadcasts updates via a StateFlow so the entire UI updates dynamically without restart.
 */
object AppLanguagePreferencesManager {
    const val PREFS_NAME = "balasore_app_preferences"
    const val KEY_APP_LANGUAGE = "app_language"

    private val _languageFlow = kotlinx.coroutines.flow.MutableStateFlow(AppLanguage.ENGLISH)
    val languageFlow: kotlinx.coroutines.flow.StateFlow<AppLanguage> = _languageFlow

    val currentLanguage: AppLanguage
        get() = _languageFlow.value

    fun getSavedLanguage(context: Context?): AppLanguage {
        if (context == null) return _languageFlow.value
        return try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedName = prefs.getString(KEY_APP_LANGUAGE, null)
            val resolved = if (savedName != null) {
                AppLanguage.entries.firstOrNull {
                    it.name.equals(savedName, ignoreCase = true) ||
                        it.code.equals(savedName, ignoreCase = true) ||
                        it.isoCode.equals(savedName, ignoreCase = true)
                } ?: AppLanguage.ENGLISH
            } else {
                _languageFlow.value
            }
            _languageFlow.value = resolved
            resolved
        } catch (_: Throwable) {
            _languageFlow.value
        }
    }

    fun saveLanguage(context: Context?, language: AppLanguage) {
        _languageFlow.value = language
        if (context == null) return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_APP_LANGUAGE, language.name).apply()
        } catch (_: Throwable) {}
    }

    fun toggleLanguage(context: Context? = null): AppLanguage {
        val next = if (_languageFlow.value == AppLanguage.ODIA) AppLanguage.ENGLISH else AppLanguage.ODIA
        saveLanguage(context, next)
        return next
    }
}

/**
 * State-managed language context exposed through [LocalAppLanguage] across the Compose hierarchy.
 */
data class AppLanguageState(
    val currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    val isOdia: Boolean = currentLanguage == AppLanguage.ODIA,
    val onLanguageChange: (AppLanguage) -> Unit = {},
    val onToggleLanguage: () -> Unit = {}
) {
    fun tr(english: String, odia: String): String =
        if (isOdia && odia.isNotBlank()) odia else english
}

val LocalAppLanguage = androidx.compose.runtime.compositionLocalOf {
    AppLanguageState()
}

@Composable
fun ProvideAppLanguage(
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit = {},
    content: @Composable () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val dispatchLanguageChange: (AppLanguage) -> Unit = remember(context, onLanguageChange) {
        { newLang: AppLanguage ->
            AppLanguagePreferencesManager.saveLanguage(context, newLang)
            onLanguageChange(newLang)
        }
    }
    val languageState = remember(currentLanguage, dispatchLanguageChange) {
        AppLanguageState(
            currentLanguage = currentLanguage,
            isOdia = currentLanguage == AppLanguage.ODIA,
            onLanguageChange = dispatchLanguageChange,
            onToggleLanguage = {
                val next = if (currentLanguage == AppLanguage.ODIA) AppLanguage.ENGLISH else AppLanguage.ODIA
                dispatchLanguageChange(next)
            }
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppLanguage provides languageState
    ) {
        content()
    }
}
