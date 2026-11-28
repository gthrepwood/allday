package com.gthrepwood.allday.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class SortOrder { NAME, ADDED_AT }

data class Settings(
    val wsUrl: String = "",
    val loginName: String = "",
    val password: String = "",
    val list: String = "list",
    val showCompleted: Boolean = true,
    val sortOrder: SortOrder = SortOrder.ADDED_AT,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val todoCategory: String = ""
)

/** Settings persisted to SharedPreferences and mirrored to a durable JSON file in filesDir. */
class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val file = File(appContext.filesDir, "settings.json")

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings

    private fun seedDefaultsFromAsset() {
        if (prefs.getInt(KEY_SEED_VERSION, 0) == SEED_VERSION) return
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
            theme = runCatching { ThemeMode.valueOf(defaults?.optString("theme", "SYSTEM") ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            todoCategory = defaults?.optString("todoCategory", "") ?: ""
        )
        prefs.edit()
            .putString(KEY_URL, seeded.wsUrl)
            .putString(KEY_LOGIN, seeded.loginName)
            .putString(KEY_PASSWORD, seeded.password)
            .putString(KEY_LIST, seeded.list)
            .putBoolean(KEY_SHOW, seeded.showCompleted)
            .putString(KEY_SORT, seeded.sortOrder.name)
            .putString(KEY_THEME, seeded.theme.name)
            .putString(KEY_TODO_CATEGORY, seeded.todoCategory)
            .putInt(KEY_SEED_VERSION, SEED_VERSION)
            .apply()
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
            .putString(KEY_THEME, updated.theme.name)
            .putString(KEY_TODO_CATEGORY, updated.todoCategory)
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
            loginName = prefs.getString(KEY_LOGIN, "") ?: "",
            password = prefs.getString(KEY_PASSWORD, "") ?: "",
            list = prefs.getString(KEY_LIST, "list") ?: "list",
            showCompleted = prefs.getBoolean(KEY_SHOW, true),
            sortOrder = runCatching { SortOrder.valueOf(prefs.getString(KEY_SORT, null) ?: "ADDED_AT") }
                .getOrDefault(SortOrder.ADDED_AT),
            theme = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            todoCategory = prefs.getString(KEY_TODO_CATEGORY, "") ?: ""
        )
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
            .put("todoCategory", s.todoCategory)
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
            theme = runCatching { ThemeMode.valueOf(o.optString("theme", "SYSTEM")) }
                .getOrDefault(ThemeMode.SYSTEM),
            todoCategory = o.optString("todoCategory", "")
        )
    }.getOrNull()

    companion object {
        private const val KEY_URL = "ws_url"
        private const val KEY_LOGIN = "login_name"
        private const val KEY_PASSWORD = "password"
        private const val KEY_LIST = "list"
        private const val KEY_SHOW = "show_completed"
        private const val KEY_SORT = "sort_order"
        private const val KEY_THEME = "theme"
        private const val KEY_TODO_CATEGORY = "todo_category"
        private const val KEY_SEED_VERSION = "seed_version"
        private const val SEED_VERSION = 6
    }
}