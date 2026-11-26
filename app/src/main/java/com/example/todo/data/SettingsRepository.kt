package com.example.todo.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val wsUrl: String = "",
    val authToken: String = "",
    val showCompleted: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM
)

/** SharedPreferences-backed settings, exposed as a single StateFlow. */
class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings

    fun update(transform: (Settings) -> Settings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_URL, updated.wsUrl)
            .putString(KEY_TOKEN, updated.authToken)
            .putBoolean(KEY_SHOW, updated.showCompleted)
            .putString(KEY_THEME, updated.theme.name)
            .apply()
        _settings.value = updated
    }

    private fun load() = Settings(
        wsUrl = prefs.getString(KEY_URL, "") ?: "",
        authToken = prefs.getString(KEY_TOKEN, "") ?: "",
        showCompleted = prefs.getBoolean(KEY_SHOW, true),
        theme = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM)
    )

    companion object {
        private const val KEY_URL = "ws_url"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_SHOW = "show_completed"
        private const val KEY_THEME = "theme"
    }
}