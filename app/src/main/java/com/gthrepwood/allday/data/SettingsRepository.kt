package com.gthrepwood.allday.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val wsUrl: String = "",
    val authToken: String = "",
    val showCompleted: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM
)

/** Settings persisted to SharedPreferences and mirrored to a durable JSON file in filesDir. */
class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val file = File(appContext.filesDir, "settings.json")

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings

    /** On first run, or when the bundled defaults change, seed from assets/settings.json. */
    private fun seedDefaultsFromAsset() {
        if (prefs.getInt(KEY_SEED_VERSION, 0) == SEED_VERSION) return
        val defaults = runCatching {
            val text = appContext.assets.open("settings.json").bufferedReader().use { it.readText() }
            JSONObject(text)
        }.getOrNull()
        val seeded = Settings(
            wsUrl = defaults?.optString("wsUrl", "") ?: "",
            authToken = defaults?.optString("authToken", "") ?: "",
            showCompleted = defaults?.optBoolean("showCompleted", true) ?: true,
            theme = runCatching { ThemeMode.valueOf(defaults?.optString("theme", "SYSTEM") ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM)
        )
        prefs.edit()
            .putString(KEY_URL, seeded.wsUrl)
            .putString(KEY_TOKEN, seeded.authToken)
            .putBoolean(KEY_SHOW, seeded.showCompleted)
            .putString(KEY_THEME, seeded.theme.name)
            .putInt(KEY_SEED_VERSION, SEED_VERSION)
            .apply()
        writeFile(seeded)
    }

    fun update(transform: (Settings) -> Settings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_URL, updated.wsUrl)
            .putString(KEY_TOKEN, updated.authToken)
            .putBoolean(KEY_SHOW, updated.showCompleted)
            .putString(KEY_THEME, updated.theme.name)
            .apply()
        writeFile(updated)
        _settings.value = updated
    }

    private fun load(): Settings {
        seedDefaultsFromAsset()
        // Prefer the durable JSON file when it exists; fall back to SharedPreferences.
        readFile()?.let { return it }
        return Settings(
            wsUrl = prefs.getString(KEY_URL, "") ?: "",
            authToken = prefs.getString(KEY_TOKEN, "") ?: "",
            showCompleted = prefs.getBoolean(KEY_SHOW, true),
            theme = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM)
        )
    }

    private fun writeFile(s: Settings) = runCatching {
        val json = JSONObject()
            .put("wsUrl", s.wsUrl)
            .put("authToken", s.authToken)
            .put("showCompleted", s.showCompleted)
            .put("theme", s.theme.name)
        file.writeText(json.toString())
    }.getOrDefault(Unit)

    private fun readFile(): Settings? = runCatching {
        val o = JSONObject(file.readText())
        Settings(
            wsUrl = o.optString("wsUrl", ""),
            authToken = o.optString("authToken", ""),
            showCompleted = o.optBoolean("showCompleted", true),
            theme = runCatching { ThemeMode.valueOf(o.optString("theme", "SYSTEM")) }
                .getOrDefault(ThemeMode.SYSTEM)
        )
    }.getOrNull()

    companion object {
        private const val KEY_URL = "ws_url"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_SHOW = "show_completed"
        private const val KEY_THEME = "theme"
        private const val KEY_SEED_VERSION = "seed_version"
        private const val SEED_VERSION = 2
    }
}