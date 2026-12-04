package com.gthrepwood.allday

import android.app.Application
import android.util.Log
import com.gthrepwood.allday.data.ApiCollectionClient
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.Todo
import com.gthrepwood.allday.data.TodoRepository
import com.gthrepwood.allday.ws.ApiEvent
import com.gthrepwood.allday.ws.WebSocketClient
import com.gthrepwood.allday.ws.apiCollectionWsUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Handles two-way sync, deletions, removals, and WebSocket event application. */
class SyncManager(
    private val repo: TodoRepository,
    private val auth: AuthManager,
    private val api: ApiCollectionClient,
    private val ws: WebSocketClient,
    private val app: Application,
    private val scope: CoroutineScope
) {
    /** Refresh in-flight flag. */
    val refreshing = MutableStateFlow(false)

    /** Pending deletions: map of id -> Todo, with undo timer. */
    private val _pendingDeletions = MutableStateFlow<Map<String, Todo>>(emptyMap())
    val pendingDeletions: StateFlow<Map<String, Todo>> = _pendingDeletions

    private var undoJob: kotlinx.coroutines.Job? = null

    /** Emitted when adding an item fails on the server; the UI shows a popup. */
    private val _addError = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val addError: SharedFlow<String> = _addError

    /** Emitted when refresh is attempted while not authorized; the UI shows a popup. */
    private val _notAuthorized = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val notAuthorized: SharedFlow<Unit> = _notAuthorized

    /** Syncs the todo list with the server: pushes local changes, pulls fresh items, merges them in. */
    fun refresh() = scope.launch {
        refreshing.value = true
        try {
            val settings = auth.settings.value
            if (!ws.connected.value) {
                apiCollectionWsUrl(settings.wsUrl, auth.barrierToken.value)?.let { ws.connect(it) }
            }
            val (base, token) = auth.apiTarget() ?: run {
                _notAuthorized.tryEmit(Unit)
                return@launch
            }

            // Send pending deletions to the server first.
            commitDeletions()

            // Pull fresh items from the server first.
            val received = runCatching { api.loadTodos(base, token, auth.datastore()) }.getOrNull().orEmpty()
            Log.d(TAG, "refresh: received ${received.size} items from server")
            val remoteIds = received.map { it.id }.toSet()

            // Push only local items that do not exist on the server.
            repo.todos.first().filter { it.id !in remoteIds }.forEach { todo ->
                runCatching { api.saveTodo(base, token, todo, auth.datastoreKey()) }
            }

            val localBefore = repo.todos.first().map { it.id }.toSet()

            // Merge server state into local cache.
            repo.merge(received)

            // Remove local items no longer present on the server.
            repo.todos.first().filter { it.id !in remoteIds }.forEach { repo.delete(it.id) }

            // Also refresh categories.
            val locale = localeFor(settings.locale)
            val loaded = Json.loadCategoriesFromApi(api, base, token, locale)
            if (loaded.isNotEmpty()) {
                // categories refreshed via callback to TodoViewModel
            }
        } finally {
            refreshing.value = false
        }
    }

    /** Sends pending deletions to the server and clears the local pending map. */
    private suspend fun commitDeletions() {
        val toDelete = _pendingDeletions.value
        if (toDelete.isEmpty()) return
        toDelete.keys.forEach { id ->
            repo.delete(id)
            auth.apiTarget()?.let { (base, token) -> runCatching { api.deleteTodo(base, token, id) } }
        }
        _pendingDeletions.value = emptyMap()
    }

    /** Removes all completed items locally and on the server. */
    fun removeCompleted() = scope.launch {
        val doneIds = repo.todos.first().filter { it.done }.map { it.id }
        repo.deleteCompleted()
        auth.apiTarget()?.let { (base, token) ->
            runCatching { doneIds.forEach { api.deleteTodo(base, token, it) } }
        }
    }

    /** Marks a todo for deletion with a 4s undo window. */
    suspend fun delete(id: String) {
        val todo = repo.todos.first().find { it.id == id } ?: return
        val current = _pendingDeletions.value
        _pendingDeletions.value = current + (id to todo)

        undoJob?.cancel()
        undoJob = scope.launch {
            delay(4000)
            commitDeletions()
        }
    }

    /** Restores pending deletions and cancels the undo timer. */
    fun undoDelete() {
        undoJob?.cancel()
        val current = _pendingDeletions.value
        if (current.isNotEmpty()) {
            val toRestore = current.values.toList()
            scope.launch { toRestore.forEach { repo.upsert(it) } }
            _pendingDeletions.value = emptyMap()
        }
    }

    /** Applies an incoming WebSocket change event to the local cache. */
    fun applyEvent(event: ApiEvent) = scope.launch {
        val ds = auth.datastoreKey()
        if (event.datastore != "todo") return@launch
        when (event.action) {
            "add" -> {
                var plainText = false
                // Strip owner prefix from event.key for local storage (matches loadTodos plain-key filter)
                val localKey = if (event.key.contains("/")) event.key.substringAfter("/") else event.key
                val todo = runCatching {
                    val value = JSONObject(event.value)
                    val id = event.id.ifBlank { event.key }
                    Todo(
                        id = id,
                        datastore = event.datastore,
                        key = localKey,
                        text = value.optString("text"),
                        done = value.optBoolean("done", false),
                        created = value.optLong("created", System.currentTimeMillis()),
                        notes = value.optString("notes", ""),
                        emoji = value.optString("emoji", ""),
                        color = value.optInt("color", 0)
                    )
                }.getOrElse {
                    plainText = true
                    Todo(event.id.ifBlank { event.key }, event.datastore, localKey, event.value)
                }
                repo.upsert(todo)
                if (plainText) {
                    auth.apiTarget()?.let { (base, token) ->
                        runCatching { api.saveTodo(base, token, todo, ds) }
                    }
                }
            }
            "delete" -> repo.delete(event.id)
        }
    }

    private fun localeFor(mode: com.gthrepwood.allday.data.LocaleMode): String = when (mode) {
        com.gthrepwood.allday.data.LocaleMode.EN -> "en"
        com.gthrepwood.allday.data.LocaleMode.HU -> "hu"
        com.gthrepwood.allday.data.LocaleMode.ZH -> "zh"
        com.gthrepwood.allday.data.LocaleMode.DEVICE_DEFAULT -> app.resources.configuration.locales.get(0).language
    }

    private companion object {
        const val TAG = "SyncManager"
    }
}
