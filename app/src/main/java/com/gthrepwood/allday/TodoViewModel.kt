package com.gthrepwood.allday

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.gthrepwood.allday.data.ApiCollectionClient
import com.gthrepwood.allday.data.ApiCollectionClient.LoginResult
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.SettingsRepository
import com.gthrepwood.allday.data.Todo
import com.gthrepwood.allday.data.LocaleMode
import com.gthrepwood.allday.data.TodoCategory
import com.gthrepwood.allday.data.TodoRepository
import com.gthrepwood.allday.ws.ApiEvent
import com.gthrepwood.allday.ws.WebSocketClient
import com.gthrepwood.allday.ws.apiCollectionWsUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

data class TodoUiState(
    val todos: List<Todo> = emptyList(),
    val visible: List<Todo> = emptyList(),
    val showCompleted: Boolean = true,
    val connected: Boolean = false,
    val refreshing: Boolean = false,
    val wsError: String? = null
)

data class Credentials(
    val url: String,
    val login: String,
    val password: String,
    val googleIdToken: String
)

fun visibleTodos(todos: List<Todo>, showCompleted: Boolean): List<Todo> =
    if (showCompleted) todos else todos.filter { !it.done }

fun sortTodos(todos: List<Todo>, sortOrder: SortOrder): List<Todo> = when (sortOrder) {
    SortOrder.NAME -> todos.sortedBy { it.text.lowercase() }
    SortOrder.ADDED_AT -> todos.sortedBy { it.created }
}

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = TodoRepository(app)
    private val settingsRepo = SettingsRepository(app)
    private val ws = WebSocketClient(viewModelScope)
    private val api = ApiCollectionClient()

    private val refreshing = MutableStateFlow(false)

    /** Barrier (bearer) token obtained from /login, or empty when not authenticated. */
    private val barrierToken = MutableStateFlow("")

    /** Loaded todo categories from API or local assets. */
    private val _categories = MutableStateFlow<List<TodoCategory>>(emptyList())
    val categories: StateFlow<List<TodoCategory>> = _categories

    /** Server version from /login response, if available. */
    private val _serverVersion = MutableStateFlow<String?>(null)
    val serverVersion: StateFlow<String?> = _serverVersion

    /** Web interface URL from GET /settings, if available. */
    private val _webUrl = MutableStateFlow<String?>(null)
    val webUrl: StateFlow<String?> = _webUrl

    /** Pending deletions: map of id -> Todo, with undo timer. */
    private val _pendingDeletions = MutableStateFlow<Map<String, Todo>>(emptyMap())
    val pendingDeletions: StateFlow<Map<String, Todo>> = _pendingDeletions
    private var undoJob: Job? = null

    /** Single source of truth for the UI. `visible` is precomputed so the list never filters during recomposition. */
    val state: StateFlow<TodoUiState> =
        combine(
            repo.todos,
            settingsRepo.settings.map { it.showCompleted to it.sortOrder },
            ws.connected,
            ws.error,
            refreshing
        ) { todos, (showCompleted, sortOrder), connected, wsError, isRefreshing ->
            TodoUiState(
                todos = todos,
                visible = sortTodos(visibleTodos(todos, showCompleted), sortOrder),
                showCompleted = showCompleted,
                connected = connected,
                refreshing = isRefreshing,
                wsError = wsError
            )
        }.distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoUiState())

    val settings: StateFlow<Settings> = settingsRepo.settings

    /** True when credentials (username+password or Google ID token) are configured. */
    val isLoggedIn: StateFlow<Boolean> = settings.map { s ->
        (s.loginName.isNotBlank() && s.password.isNotBlank()) || s.googleIdToken.isNotBlank()
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Incoming WebSocket change events, surfaced so the UI can show a popup. */
    val wsEvents: SharedFlow<ApiEvent> = ws.events

    /** WebSocket error message, if any. */
    val wsError: StateFlow<String?> = ws.error

    init {
        fun langFor(mode: LocaleMode): String = when (mode) {
            LocaleMode.EN -> "en"
            LocaleMode.HU -> "hu"
            LocaleMode.ZH -> "zh"
            LocaleMode.DEVICE_DEFAULT -> Locale.getDefault().language
        }

        // Load categories (local + API) whenever the selected language changes.
        settingsRepo.settings
            .map { it.locale }
            .distinctUntilChanged()
            .onEach { mode ->
                val locale = langFor(mode)
                val local = Json.loadCategories(app, locale)
                if (local.isNotEmpty()) _categories.value = local
                apiTarget()?.let { (base, token) ->
                    viewModelScope.launch {
                        val loaded = Json.loadCategoriesFromApi(api, base, token, locale)
                        if (loaded.isNotEmpty()) _categories.value = loaded
                    }
                }
            }
            .launchIn(viewModelScope)

        settingsRepo.settings
            .map { Credentials(it.wsUrl, it.loginName, it.password, it.googleIdToken) }
            .distinctUntilChanged()
            .onEach { creds ->
                val hasCredentials = (creds.login.isNotBlank() && creds.password.isNotBlank()) || creds.googleIdToken.isNotBlank()
                if (creds.url.isBlank() || !hasCredentials) {
                android.util.Log.d(TAG, "skip login: url=${creds.url.isBlank()} login=${creds.login.isBlank()} password=${creds.password.isBlank()} google=${creds.googleIdToken.isBlank()}")
                barrierToken.value = ""
                _serverVersion.value = null
                _webUrl.value = null
                ws.disconnect()
                return@onEach
            }
            val base = api.httpBase(creds.url)
            var loginResult: LoginResult? = null
            if (creds.googleIdToken.isNotBlank()) {
                // Use Google Sign-In
                android.util.Log.d(TAG, "POST $base/login/google with Google ID token")
                loginResult = base?.let { runCatching { api.loginWithGoogle(it, creds.googleIdToken) }.getOrNull() }
                if (loginResult == null) {
                    android.util.Log.w(TAG, "Google login failed at $base")
                    barrierToken.value = ""
                    _serverVersion.value = null
                    _webUrl.value = null
                    ws.disconnect()
                    return@onEach
                }
                android.util.Log.d(TAG, "Google login ok")
            } else {
                // Use username/password
                android.util.Log.d(TAG, "POST $base/login as '${creds.login}'")
                loginResult = base?.let { runCatching { api.login(it, creds.login, creds.password) }.getOrNull() }
                if (loginResult == null) {
                    android.util.Log.w(TAG, "login failed for '${creds.login}' at $base")
                    barrierToken.value = ""
                    _serverVersion.value = null
                    _webUrl.value = null
                    ws.disconnect()
                    return@onEach
                }
                android.util.Log.d(TAG, "login ok for '${creds.login}'")
            }
            barrierToken.value = loginResult.token
            _serverVersion.value = loginResult.serverVersion
            apiCollectionWsUrl(creds.url, loginResult.token)?.let { ws.connect(it) } ?: ws.disconnect()
                base?.let { b ->
                    viewModelScope.launch {
                        _webUrl.value = runCatching { api.getWebUrl(b, loginResult.token) }.getOrNull()
                    }
                }
                base?.let { b ->
                    viewModelScope.launch {
                        runCatching { api.loadTodos(b, loginResult.token, settingsRepo.settings.value.list) }.getOrNull()
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { repo.replaceAll(it) }
                    }
                }
                // Load categories from API
                base?.let { b ->
                    viewModelScope.launch {
                        val loaded = Json.loadCategoriesFromApi(api, b, loginResult.token, when (settingsRepo.settings.value.locale) {
                            LocaleMode.EN -> "en"
                            LocaleMode.HU -> "hu"
                            LocaleMode.ZH -> "zh"
                            LocaleMode.DEVICE_DEFAULT -> Locale.getDefault().language
                        })
                        if (loaded.isNotEmpty()) _categories.value = loaded
                    }
                }
            }
            .launchIn(viewModelScope)

        ws.events.onEach(::applyEvent).launchIn(viewModelScope)

        // Reconnect WebSocket when app returns to foreground if connection was lost
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!ws.connected.value) {
                    val settings = settingsRepo.settings.value
                    if (settings.wsUrl.isNotBlank() && barrierToken.value.isNotBlank()) {
                        apiCollectionWsUrl(settings.wsUrl, barrierToken.value)?.let { ws.connect(it) }
                    }
                }
            }
        })
    }

    /** api_collection credentials derived from the current settings, or null when unusable. */
    private fun apiTarget(): Pair<String, String>? {
        val settings = settingsRepo.settings.value
        val base = api.httpBase(settings.wsUrl) ?: return null
        val token = barrierToken.value
        return if (token.isBlank()) null else base to token
    }

    /** Datastore (list) name from the current settings. */
    private fun datastore(): String = settingsRepo.settings.value.list

    /** Reloads the full todo list from the server (pull-to-refresh). */
    fun refresh() = viewModelScope.launch {
        refreshing.value = true
        try {
            val settings = settingsRepo.settings.value
            if (!ws.connected.value) {
                apiCollectionWsUrl(settings.wsUrl, barrierToken.value)?.let { ws.connect(it) }
            }
            apiTarget()?.let { (base, token) ->
                runCatching { api.loadTodos(base, token, datastore()) }.getOrNull()?.let { repo.replaceAll(it) }
                // Also refresh categories
                val locale = when (settingsRepo.settings.value.locale) {
                    LocaleMode.EN -> "en"
                    LocaleMode.HU -> "hu"
                    LocaleMode.ZH -> "zh"
                    LocaleMode.DEVICE_DEFAULT -> Locale.getDefault().language
                }
                val loaded = Json.loadCategoriesFromApi(api, base, token, locale)
                if (loaded.isNotEmpty()) _categories.value = loaded
            }
        } finally {
            refreshing.value = false
        }
    }

    fun add(text: String, notes: String = "", emoji: String = "", color: Int = 0) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val todo = Todo(UUID.randomUUID().toString(), "todo", datastore(), trimmed, false, System.currentTimeMillis(), notes, emoji, color)
        viewModelScope.launch {
            android.util.Log.d("TodoVM", "Adding todo: $todo")
            repo.upsert(todo)
            apiTarget()?.let { (base, token) -> runCatching { api.saveTodo(base, token, todo, datastore()) } }
        }
    }

    fun toggle(todo: Todo) {
        val updated = todo.copy(done = !todo.done)
        viewModelScope.launch {
            repo.upsert(updated)
            // /addkey is an upsert keyed by todo.id, so sending all data updates the original record.
            apiTarget()?.let { (base, token) -> runCatching { api.saveTodo(base, token, updated, datastore()) } }
        }
    }

    fun edit(todo: Todo, text: String, notes: String = "", emoji: String = "", color: Int = 0) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val updated = todo.copy(text = trimmed, notes = notes, emoji = emoji, color = color)
        viewModelScope.launch {
            repo.upsert(updated)
            // /addkey is an upsert keyed by todo.id, so sending all data updates the original record.
            apiTarget()?.let { (base, token) -> runCatching { api.saveTodo(base, token, updated, datastore()) } }
        }
    }

    fun delete(id: String) {
        val todo = state.value.todos.find { it.id == id } ?: return
        val current = _pendingDeletions.value
        _pendingDeletions.value = current + (id to todo)

        undoJob?.cancel()
        undoJob = viewModelScope.launch {
            delay(4000)
            commitDeletions()
        }
    }

    fun undoDelete() {
        undoJob?.cancel()
        val current = _pendingDeletions.value
        if (current.isNotEmpty()) {
            val toRestore = current.values.toList()
            viewModelScope.launch { toRestore.forEach { repo.upsert(it) } }
            _pendingDeletions.value = emptyMap()
        }
    }

    private fun commitDeletions() {
        val toDelete = _pendingDeletions.value
        if (toDelete.isEmpty()) return
        viewModelScope.launch {
            toDelete.keys.forEach { id ->
                repo.delete(id)
                apiTarget()?.let { (base, token) -> runCatching { api.deleteTodo(base, token, id) } }
            }
        }
        _pendingDeletions.value = emptyMap()
    }

    fun removeCompleted() = viewModelScope.launch {
        val doneIds = state.value.todos.filter { it.done }.map { it.id }
        repo.deleteCompleted()
        apiTarget()?.let { (base, token) ->
            runCatching { doneIds.forEach { api.deleteTodo(base, token, it) } }
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) = settingsRepo.update(transform)

    /** Parses a scanned QR payload (JSON {wsUrl, loginName, password}, or a bare URL) into settings. */
    fun applyQr(raw: String) = settingsRepo.update { current ->
        val parsed = runCatching { JSONObject(raw) }.getOrNull()
        if (parsed == null) {
            current.copy(wsUrl = raw.trim())
        } else {
            current.copy(
                wsUrl = parsed.optString("wsUrl").ifBlank { current.wsUrl },
                loginName = parsed.optString("loginName").ifBlank { current.loginName },
                password = parsed.optString("password").ifBlank { current.password }
            )
        }
    }

    fun replaceAll(todos: List<Todo>) = viewModelScope.launch { repo.replaceAll(todos) }

    fun exportJson(): String = Json.export(state.value.todos)

    fun exportSettings(): String = settingsRepo.exportSettings()

    fun importSettings(jsonText: String) = settingsRepo.importSettings(jsonText)

    private fun applyEvent(event: ApiEvent) = viewModelScope.launch {
        val ds = datastore()
        if (event.datastore != "todo") return@launch
        when (event.action) {
            "add" -> {
                var plainText = false
                val todo = runCatching {
                    val value = JSONObject(event.value)
                    val id = event.id.ifBlank { event.key }
                    Todo(
                        id = id,
                        datastore = event.datastore,
                        key = event.key,
                        text = value.optString("text"),
                        done = value.optBoolean("done", false),
                        created = value.optLong("created", System.currentTimeMillis()),
                        notes = value.optString("notes", ""),
                        emoji = value.optString("emoji", ""),
                        color = value.optInt("color", 0)
                    )
                }.getOrElse {
                    plainText = true
                    Todo(event.id.ifBlank { event.key }, event.datastore, event.key, event.value)
                }
                repo.upsert(todo)
                if (plainText) {
                    apiTarget()?.let { (base, token) ->
                        runCatching { api.saveTodo(base, token, todo, ds) }
                    }
                }
            }
            "delete" -> repo.delete(event.id)
        }
    }

    private companion object {
        const val TAG = "TodoVM"
    }
}