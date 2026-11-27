package com.gthrepwood.allday

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gthrepwood.allday.data.ApiCollectionClient
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SettingsRepository
import com.gthrepwood.allday.data.Todo
import com.gthrepwood.allday.data.TodoRepository
import com.gthrepwood.allday.ws.ApiEvent
import com.gthrepwood.allday.ws.WebSocketClient
import com.gthrepwood.allday.ws.apiCollectionWsUrl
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
import org.json.JSONObject
import java.util.UUID

data class TodoUiState(
    val todos: List<Todo> = emptyList(),
    val visible: List<Todo> = emptyList(),
    val showCompleted: Boolean = true,
    val connected: Boolean = false
)

fun visibleTodos(todos: List<Todo>, showCompleted: Boolean): List<Todo> =
    if (showCompleted) todos else todos.filter { !it.done }

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = TodoRepository(app)
    private val settingsRepo = SettingsRepository(app)
    private val ws = WebSocketClient(viewModelScope)
    private val api = ApiCollectionClient()

    /** Single source of truth for the UI. `visible` is precomputed so the list never filters during recomposition. */
    val state: StateFlow<TodoUiState> =
        combine(
            repo.todos,
            settingsRepo.settings.map { it.showCompleted },
            ws.connected
        ) { todos, showCompleted, connected ->
            TodoUiState(
                todos = todos,
                visible = visibleTodos(todos, showCompleted),
                showCompleted = showCompleted,
                connected = connected
            )
        }.distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoUiState())

    val settings: StateFlow<Settings> = settingsRepo.settings

    init {
        settingsRepo.settings
            .map { it.wsUrl to it.authToken }
            .distinctUntilChanged()
            .debounce(300) // avoid opening a socket on every keystroke
            .onEach { (url, token) ->
                if (url.isBlank() || token.isBlank()) {
                    ws.disconnect()
                } else {
                    apiCollectionWsUrl(url, token)?.let { ws.connect(it) } ?: ws.disconnect()
                    api.httpBase(url)?.let { base ->
                        viewModelScope.launch {
                            runCatching { api.loadTodos(base, token) }.getOrNull()
                                ?.let { if (it.isNotEmpty()) repo.replaceAll(it) }
                        }
                    }
                }
            }
            .launchIn(viewModelScope)

        ws.events.onEach(::applyEvent).launchIn(viewModelScope)
    }

    /** api_collection credentials derived from the current settings, or null when unusable. */
    private fun apiTarget(): Pair<String, String>? {
        val settings = settingsRepo.settings.value
        val base = api.httpBase(settings.wsUrl) ?: return null
        return if (settings.authToken.isBlank()) null else base to settings.authToken
    }

    fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val todo = Todo(UUID.randomUUID().toString(), trimmed)
        viewModelScope.launch {
            repo.upsert(todo)
            apiTarget()?.let { (base, token) -> runCatching { api.saveTodo(base, token, todo) } }
        }
    }

    fun toggle(todo: Todo) {
        val updated = todo.copy(done = !todo.done)
        viewModelScope.launch {
            repo.upsert(updated)
            apiTarget()?.let { (base, token) -> runCatching { api.saveTodo(base, token, updated) } }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            repo.delete(id)
            apiTarget()?.let { (base, token) -> runCatching { api.deleteTodo(base, token, id) } }
        }
    }

    fun removeCompleted() = viewModelScope.launch {
        val doneIds = state.value.todos.filter { it.done }.map { it.id }
        repo.deleteCompleted()
        apiTarget()?.let { (base, token) ->
            runCatching { doneIds.forEach { api.deleteTodo(base, token, it) } }
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) = settingsRepo.update(transform)

    /** Parses a scanned QR payload (JSON {wsUrl, token}, or a bare URL) into settings. */
    fun applyQr(raw: String) = settingsRepo.update { current ->
        val (url, token) = runCatching {
            val o = JSONObject(raw)
            o.optString("wsUrl") to o.optString("token")
        }.getOrElse { raw.trim() to "" }
        current.copy(wsUrl = url, authToken = token)
    }

    fun replaceAll(todos: List<Todo>) = viewModelScope.launch { repo.replaceAll(todos) }

    fun exportJson(): String = Json.export(state.value.todos)

    private fun applyEvent(event: ApiEvent) = viewModelScope.launch {
        if (event.datastore != DATASTORE) return@launch
        when (event.action) {
            "add" -> {
                var plainText = false
                val todo = runCatching {
                    val value = JSONObject(event.value)
                    Todo(event.key, value.optString("text"), value.optBoolean("done", false))
                }.getOrElse {
                    // Plain-string values (not the {text,done} JSON) are treated as the todo text.
                    plainText = true
                    Todo(event.key, event.value)
                }
                repo.upsert(todo)
                // Normalize plain-text values back to {text,done} JSON on the server.
                if (plainText) {
                    apiTarget()?.let { (base, token) ->
                        runCatching { api.saveTodo(base, token, todo) }
                    }
                }
            }
            "delete" -> repo.delete(event.key)
        }
    }

    private companion object {
        const val DATASTORE = "todo"
    }
}