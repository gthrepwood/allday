package com.gthrepwood.allday.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class LocaleMode { DEVICE_DEFAULT, EN, HU, ZH, FR, DE, VI }

enum class SortOrder { NAME, ADDED_AT, EMOJI, COLOR }

enum class ColorTheme { BLACK, PURPLE, BLUE, GREEN, PINK, ORANGE, TEAL, INDIGO, RED }

data class Settings(
    val wsUrl: String = "",
    val loginName: String = "",
    val password: String = "",
    val list: String = "list",
    val showCompleted: Boolean = true,
    val sortOrder: SortOrder = SortOrder.ADDED_AT,
    val sortAscending: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: ColorTheme = ColorTheme.PURPLE,
    val locale: LocaleMode = LocaleMode.DEVICE_DEFAULT,
    val todoCategory: String = "",
    val googleIdToken: String = "",
    val googleClientId: String = ""
)

/** Settings persisted to SharedPreferences and mirrored to a durable JSON file in filesDir. */
class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val file = File(appContext.filesDir, "settings.json")

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings

    /** Exports current settings as JSON string. */
    fun exportSettings(): String = runCatching {
        val s = _settings.value
        JSONObject()
            .put("wsUrl", s.wsUrl)
            .put("loginName", s.loginName)
            .put("password", s.password)
            .put("list", s.list)
            .put("showCompleted", s.showCompleted)
            .put("sortOrder", s.sortOrder.name)
            .put("sortAscending", s.sortAscending)
            .put("theme", s.theme.name)
            .put("colorTheme", s.colorTheme.name)
            .put("locale", s.locale.name)
            .put("todoCategory", s.todoCategory)
            .toString()
    }.getOrDefault("{}")

    /** Imports settings from JSON string. */
    fun importSettings(jsonText: String) = runCatching {
        val o = JSONObject(jsonText)
        val imported = Settings(
            wsUrl = o.optString("wsUrl", ""),
            loginName = o.optString("loginName", ""),
            password = o.optString("password", ""),
            list = o.optString("list", "list"),
            showCompleted = o.optBoolean("showCompleted", true),
            sortOrder = runCatching { SortOrder.valueOf(o.optString("sortOrder", "ADDED_AT")) }
                .getOrDefault(SortOrder.ADDED_AT),
            sortAscending = o.optBoolean("sortAscending", true),
            theme = runCatching { ThemeMode.valueOf(o.optString("theme", "SYSTEM")) }
                .getOrDefault(ThemeMode.SYSTEM),
            colorTheme = runCatching { ColorTheme.valueOf(o.optString("colorTheme", "PURPLE")) }
                .getOrDefault(ColorTheme.PURPLE),
            locale = runCatching { LocaleMode.valueOf(o.optString("locale", "DEVICE_DEFAULT")) }
                .getOrDefault(LocaleMode.DEVICE_DEFAULT),
            todoCategory = o.optString("todoCategory", ""),
            // googleIdToken and googleClientId come from server/assets, not from restore
            googleIdToken = _settings.value.googleIdToken,
            googleClientId = _settings.value.googleClientId
        )
        update { imported }
    }.getOrDefault(Unit)

    private fun seedDefaultsFromAsset() {
        val currentSeedVersion = prefs.getInt(KEY_SEED_VERSION, 0)
        if (currentSeedVersion == SEED_VERSION) return
        val defaults = runCatching {
            val text = appContext.assets.open("settings.json").bufferedReader().use { it.readText() }
            JSONObject(text)
        }.getOrNull()
        val seeded = Settings(
            wsUrl = defaults?.optString("wsUrl", "") ?: "",
            loginName = defaults?.optString("loginName", "") ?: "",
            password = defaults?.optString("password", "") ?: "",
            list = defaults?.optString("list", "list") ?: "list",
            showCompleted = defaults?.optBoolean("showCompleted", true) ?: true,
            sortOrder = runCatching { SortOrder.valueOf(defaults?.optString("sortOrder", "ADDED_AT") ?: "ADDED_AT") }
                .getOrDefault(SortOrder.ADDED_AT),
            sortAscending = defaults?.optBoolean("sortAscending", true) ?: true,
            theme = runCatching { ThemeMode.valueOf(defaults?.optString("theme", "SYSTEM") ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            locale = runCatching { LocaleMode.valueOf(defaults?.optString("locale", "DEVICE_DEFAULT") ?: "DEVICE_DEFAULT") }
                .getOrDefault(LocaleMode.DEVICE_DEFAULT),
            todoCategory = defaults?.optString("todoCategory", "") ?: "",
            googleIdToken = defaults?.optString("googleIdToken", "") ?: "",
            googleClientId = defaults?.optString("googleClientId", "") ?: ""
        )
        val edit = prefs.edit()
        // On version bump, overwrite ALL settings with asset defaults to pick up new keys like googleClientId
        edit.putString(KEY_URL, seeded.wsUrl)
        edit.putString(KEY_LOGIN, seeded.loginName)
        edit.putString(KEY_PASSWORD, seeded.password)
        edit.putString(KEY_LIST, seeded.list)
        edit.putBoolean(KEY_SHOW, seeded.showCompleted)
        edit.putString(KEY_SORT, seeded.sortOrder.name)
        edit.putString(KEY_THEME, seeded.theme.name)
        edit.putString(KEY_COLOR_THEME, seeded.colorTheme.name)
        edit.putString(KEY_LOCALE, seeded.locale.name)
        edit.putString(KEY_TODO_CATEGORY, seeded.todoCategory)
        edit.putString(KEY_GOOGLE_ID_TOKEN, seeded.googleIdToken)
        edit.putString(KEY_GOOGLE_CLIENT_ID, seeded.googleClientId)
        edit.putInt(KEY_SEED_VERSION, SEED_VERSION)
        edit.apply()
        // Overwrite the durable file with fresh asset defaults
        writeFile(seeded)
    }

    fun update(transform: (Settings) -> Settings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_URL, updated.wsUrl)
            .putString(KEY_LOGIN, updated.loginName)
            .putString(KEY_PASSWORD, updated.password)
            .putString(KEY_LIST, updated.list)
        .putBoolean(KEY_SHOW, updated.showCompleted)
        .putString(KEY_SORT, updated.sortOrder.name)
        .putBoolean(KEY_SORT_ASC, updated.sortAscending)
            .putString(KEY_THEME, updated.theme.name)
            .putString(KEY_COLOR_THEME, updated.colorTheme.name)
            .putString(KEY_LOCALE, updated.locale.name)
            .putString(KEY_TODO_CATEGORY, updated.todoCategory)
            .putString(KEY_GOOGLE_ID_TOKEN, updated.googleIdToken)
            .putString(KEY_GOOGLE_CLIENT_ID, updated.googleClientId)
            .apply()
        writeFile(updated)
        _settings.value = updated
    }

private fun load(): Settings {
        seedDefaultsFromAsset()
        // Prefer the durable JSON file when it exists; fall back to SharedPreferences.
        val fromFile = readFile() ?: return Settings(
            wsUrl = prefs.getString(KEY_URL, "") ?: "",
            loginName = prefs.getString(KEY_LOGIN, "") ?: "",
            password = prefs.getString(KEY_PASSWORD, "") ?: "",
            list = prefs.getString(KEY_LIST, "list") ?: "list",
            showCompleted = prefs.getBoolean(KEY_SHOW, true),
            sortOrder = runCatching { SortOrder.valueOf(prefs.getString(KEY_SORT, null) ?: "ADDED_AT") }
                .getOrDefault(SortOrder.ADDED_AT),
            theme = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            colorTheme = runCatching { ColorTheme.valueOf(prefs.getString(KEY_COLOR_THEME, null) ?: "PURPLE") }
                .getOrDefault(ColorTheme.PURPLE),
            locale = runCatching { LocaleMode.valueOf(prefs.getString(KEY_LOCALE, null) ?: "DEVICE_DEFAULT") }
                .getOrDefault(LocaleMode.DEVICE_DEFAULT),
            todoCategory = prefs.getString(KEY_TODO_CATEGORY, "") ?: "",
            googleIdToken = prefs.getString(KEY_GOOGLE_ID_TOKEN, "") ?: "",
            googleClientId = prefs.getString(KEY_GOOGLE_CLIENT_ID, "") ?: ""
        )
        // Read googleClientId from server (asset defaults), not from restore
        return if (fromFile.googleClientId.isBlank()) {
            val defaults = runCatching {
                val text = appContext.assets.open("settings.json").bufferedReader().use { it.readText() }
                JSONObject(text)
            }.getOrNull()
            fromFile.copy(googleClientId = defaults?.optString("googleClientId", "") ?: "")
        } else {
            fromFile
        }
    }

    private fun writeFile(s: Settings) = runCatching {
        val json = JSONObject()
            .put("wsUrl", s.wsUrl)
            .put("loginName", s.loginName)
            .put("password", s.password)
            .put("list", s.list)
            .put("showCompleted", s.showCompleted)
            .put("sortOrder", s.sortOrder.name)
            .put("theme", s.theme.name)
            .put("colorTheme", s.colorTheme.name)
            .put("locale", s.locale.name)
            .put("todoCategory", s.todoCategory)
            .put("googleIdToken", s.googleIdToken)
            .put("googleClientId", s.googleClientId)
        file.writeText(json.toString())
    }.getOrDefault(Unit)

    private fun readFile(): Settings? = runCatching {
        val o = JSONObject(file.readText())
        Settings(
            wsUrl = o.optString("wsUrl", ""),
            loginName = o.optString("loginName", ""),
            password = o.optString("password", ""),
            list = o.optString("list", "list"),
            showCompleted = o.optBoolean("showCompleted", true),
            sortOrder = runCatching { SortOrder.valueOf(o.optString("sortOrder", "ADDED_AT")) }
                .getOrDefault(SortOrder.ADDED_AT),
            sortAscending = o.optBoolean("sortAscending", true),
            theme = runCatching { ThemeMode.valueOf(o.optString("theme", "SYSTEM")) }
                .getOrDefault(ThemeMode.SYSTEM),
            colorTheme = runCatching { ColorTheme.valueOf(o.optString("colorTheme", "PURPLE")) }
                .getOrDefault(ColorTheme.PURPLE),
            locale = runCatching { LocaleMode.valueOf(o.optString("locale", "DEVICE_DEFAULT")) }
                .getOrDefault(LocaleMode.DEVICE_DEFAULT),
            todoCategory = o.optString("todoCategory", ""),
            googleIdToken = o.optString("googleIdToken", ""),
            googleClientId = o.optString("googleClientId", "")
        )
    }.getOrNull()

    companion object {
        private const val KEY_URL = "ws_url"
        private const val KEY_LOGIN = "login_name"
        private const val KEY_PASSWORD = "password"
        private const val KEY_LIST = "list"
        private const val KEY_SHOW = "show_completed"
        private const val KEY_SORT = "sort_order"
        private const val KEY_SORT_ASC = "sort_ascending"
        private const val KEY_THEME = "theme"
        private const val KEY_COLOR_THEME = "color_theme"
        private const val KEY_LOCALE = "locale"
        private const val KEY_TODO_CATEGORY = "todo_category"
        private const val KEY_GOOGLE_ID_TOKEN = "google_id_token"
        private const val KEY_GOOGLE_CLIENT_ID = "google_client_id"
        private const val KEY_SEED_VERSION = "seed_version"
        private const val SEED_VERSION = 14
    }
}
