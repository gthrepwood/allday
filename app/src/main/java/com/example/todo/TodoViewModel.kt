package com.example.todo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todo.data.Json
import com.example.todo.data.Settings
import com.example.todo.data.SettingsRepository
import com.example.todo.data.Todo
import com.example.todo.data.TodoRepository
import com.example.todo.ws.Action
import com.example.todo.ws.WebSocketClient
import com.example.todo.ws.WsMessage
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
            .onEach { (url, token) -> if (url.isBlank()) ws.disconnect() else ws.connect(url, token) }
            .launchIn(viewModelScope)

        ws.messages.onEach(::applyRemote).launchIn(viewModelScope)
    }

    fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val todo = Todo(UUID.randomUUID().toString(), trimmed)
        viewModelScope.launch {
            repo.upsert(todo)
            ws.send(WsMessage(todo.id, todo.text, todo.done, Action.ADD))
        }
    }

    fun toggle(todo: Todo) {
        val updated = todo.copy(done = !todo.done)
        viewModelScope.launch {
            repo.upsert(updated)
            ws.send(WsMessage(updated.id, updated.text, updated.done, Action.UPDATE))
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            repo.delete(id)
            ws.send(WsMessage(id, "", false, Action.DELETE))
        }
    }

    fun removeCompleted() = viewModelScope.launch { repo.deleteCompleted() }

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

    private fun applyRemote(message: WsMessage) = viewModelScope.launch {
        when (message.action) {
            Action.ADD, Action.UPDATE -> repo.upsert(Todo(message.id, message.text, message.done))
            Action.DELETE -> repo.delete(message.id)
        }
    }
}