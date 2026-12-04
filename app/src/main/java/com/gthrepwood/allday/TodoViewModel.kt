package com.gthrepwood.allday

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.gthrepwood.allday.data.ApiCollectionClient
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.LocaleMode
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SettingsRepository
import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.Todo
import com.gthrepwood.allday.data.TodoCategory
import com.gthrepwood.allday.data.TodoRepository
import com.gthrepwood.allday.ws.ApiEvent
import com.gthrepwood.allday.ws.WebSocketClient
import com.gthrepwood.allday.ws.apiCollectionWsUrl
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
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

/** Thin ViewModel orchestrator: holds UI state and delegates auth/sync to managers. */
class TodoViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = TodoRepository(app)
    private val settingsRepo = SettingsRepository(app)
    private val ws = WebSocketClient(viewModelScope)
    private val api = ApiCollectionClient()

    val auth = AuthManager(settingsRepo, ws, api, app, viewModelScope)
    val sync = SyncManager(repo, auth, api, ws, app, viewModelScope)

    /** Single source of truth for the UI. `visible` is precomputed so the list never filters during recomposition. */
    val state: StateFlow<TodoUiState> =
        combine(
            repo.todos,
            settingsRepo.settings.map { it.showCompleted to it.sortOrder },
            ws.connected,
            ws.error,
            sync.refreshing
        ) { todos, sortShowCompleted, connected, wsError, isRefreshing ->
            val (showCompleted, sortOrder) = sortShowCompleted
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
    val isLoggedIn: StateFlow<Boolean?> = auth.isLoggedIn
    val isAuthorized: StateFlow<Boolean> = auth.isAuthorized
    val serverVersion: StateFlow<String?> = auth.serverVersion
    val webUrl: StateFlow<String?> = auth.webUrl
    val wsErrorFlow: StateFlow<String?> = auth.wsError
    private val _categories = MutableStateFlow<List<TodoCategory>>(emptyList())
    val categories: StateFlow<List<TodoCategory>> = _categories

    /** Emitted when adding an item fails on the server; the UI shows a popup. */
    private val _addError = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val addError: SharedFlow<String> = _addError

    /** Emitted when refresh is attempted while not authorized; the UI shows a popup. */
    private val _notAuthorized = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val notAuthorized: SharedFlow<Unit> = _notAuthorized

    /** Incoming WebSocket change events, surfaced so the UI can show a popup. */
    val wsEvents: SharedFlow<ApiEvent> = ws.events

    init {
        // Load categories whenever the selected language changes.
        settingsRepo.settings
            .map { it.locale }
            .distinctUntilChanged()
            .onEach { mode ->
                val locale = localeFor(mode)
                val local = Json.loadCategories(app, locale)
                if (local.isNotEmpty()) _categories.value = local
                auth.apiTarget()?.let { (base, token) ->
                    viewModelScope.launch {
                        val loaded = Json.loadCategoriesFromApi(api, base, token, locale)
                        if (loaded.isNotEmpty()) _categories.value = loaded
                    }
                }
            }
            .launchIn(viewModelScope)

        // Re-authenticate whenever settings (credentials) change.
        settingsRepo.settings
            .map { Credentials(it.wsUrl, it.loginName, it.password, it.googleIdToken) }
            .distinctUntilChanged()
            .onEach { creds -> viewModelScope.launch { auth.authenticate(creds) } }
            .launchIn(viewModelScope)

        // When the WebSocket is rejected as unauthorized, re-authenticate and reconnect.
        ws.unauthorized.onEach { unauthorized ->
            if (unauthorized) {
                val s = settingsRepo.settings.value
                Log.w(TAG, "WS unauthorized, re-authenticating")
                viewModelScope.launch { auth.authenticate(Credentials(s.wsUrl, s.loginName, s.password, s.googleIdToken)) }
            }
        }.launchIn(viewModelScope)

        ws.events.onEach { sync.applyEvent(it) }.launchIn(viewModelScope)

        // Reconnect WebSocket when app returns to foreground if connection was lost
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!ws.connected.value) {
                    val settings = settingsRepo.settings.value
                    if (settings.wsUrl.isNotBlank() && auth.barrierToken.value.isNotBlank()) {
                        apiCollectionWsUrl(settings.wsUrl, auth.barrierToken.value)?.let { ws.connect(it) }
                    }
                }
            }
        })
    }

    /** Reloads the full todo list from the server (pull-to-refresh). */
    fun refresh() = sync.refresh()

    fun add(text: String, notes: String = "", emoji: String = "", color: Int = 0) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val todo = Todo(UUID.randomUUID().toString(), "todo", auth.datastore(), trimmed, false, System.currentTimeMillis(), notes, emoji, color)
        viewModelScope.launch {
            Log.d(TAG, "Adding todo: $todo")
            val target = auth.apiTarget()
            if (target != null) {
                val (base, token) = target
                val result = runCatching { api.saveTodo(base, token, todo, auth.datastoreKey()) }
                    .getOrElse { ApiCollectionClient.SaveResult(false, it.message) }
                if (!result.success) {
                    Log.w(TAG, "add failed: ${result.error}")
                    _addError.emit(result.error ?: "Failed to add item")
                    return@launch
                }
            }
            repo.upsert(todo)
        }
    }

    fun toggle(todo: Todo) {
        val updated = todo.copy(done = !todo.done)
        viewModelScope.launch {
            repo.upsert(updated)
            auth.apiTarget()?.let { (base, token) -> runCatching { api.saveTodo(base, token, updated, auth.datastoreKey()) } }
        }
    }

    fun edit(todo: Todo, text: String, notes: String = "", emoji: String = "", color: Int = 0) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val updated = todo.copy(text = trimmed, notes = notes, emoji = emoji, color = color)
        viewModelScope.launch {
            repo.upsert(updated)
            auth.apiTarget()?.let { (base, token) -> runCatching { api.saveTodo(base, token, updated, auth.datastoreKey()) } }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { sync.delete(id) }
    }

    fun undoDelete() = sync.undoDelete()

    fun removeCompleted() = sync.removeCompleted()

    fun renameList(oldKey: String, newKey: String) = viewModelScope.launch {
        auth.apiTarget()?.let { (base, token) ->
            val result = runCatching { api.renameList(base, token, oldKey, newKey) }
                .getOrElse { ApiCollectionClient.SaveResult(false, it.message) }
            if (result.success) {
                updateSettings { it.copy(list = newKey) }
                refresh()
            } else {
                _addError.emit(result.error ?: "Failed to rename list")
            }
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) = settingsRepo.update(transform)

    /** Logs out: clears credentials, token, server version/web URL, disconnects WebSocket. */
    fun logout() = auth.logout()

    /** Parses a scanned QR payload (JSON {wsUrl, loginName, password}, or a bare URL) into settings. */
    fun applyQr(raw: String) = settingsRepo.update { current ->
        val parsed = runCatching { org.json.JSONObject(raw) }.getOrNull()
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

    private fun localeFor(mode: LocaleMode): String = when (mode) {
        LocaleMode.EN -> "en"
        LocaleMode.HU -> "hu"
        LocaleMode.ZH -> "zh"
        LocaleMode.DEVICE_DEFAULT -> app.resources.configuration.locales.get(0).language
    }

    private companion object {
        const val TAG = "TodoVM"
    }
}
