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

/** Result of replaying one pending local write against the server. */
data class FailedChange(
    val id: String,
    val text: String,
    val op: String,
    val error: String
)

/** Handles two-way sync, deletions, removals, and WebSocket event application. */
class SyncManager(
    private val repo: TodoRepository,
    private val auth: AuthManager,
    private val api: ApiCollectionClient,
    private val app: Application,
    private val scope: CoroutineScope
) {
    /** Refresh in-flight flag. */
    val refreshing = MutableStateFlow(false)

    /** IDs successfully synced in the most recent refresh.
     *  Protected from a subsequent stale merge (e.g. a WS-reconnect-triggered refresh
     *  that pulls the same pre-replay snapshot and would clobber just-synced state). */
    private val lastSyncedIds = mutableSetOf<String>()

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

    /** One event listing every failed replay (empty when none). Replayed to new collectors. */
    private val _syncErrors = MutableSharedFlow<List<FailedChange>>(replay = 1, extraBufferCapacity = 1)
    val syncErrors: SharedFlow<List<FailedChange>> = _syncErrors

    /** Number of locally-written todos still awaiting successful server replay. */
    val pendingWrites: kotlinx.coroutines.flow.Flow<Int> = repo.pendingCount

    /** Syncs the todo list with the server: replays pending local writes, pulls server state, merges non-pending items. */
    fun refresh() = scope.launch {
        refreshing.value = true
        try {
            val settings = auth.settings.value
            val (base, token) = auth.apiTarget() ?: run {
                _notAuthorized.tryEmit(Unit)
                return@launch
            }

            // Send pending deletions to the server first.
            commitDeletions()

            // Pull fresh items from the server. If it fails, keep local data and return early —
            // never overwrite pending local changes with nothing.
            val received = runCatching { api.loadTodos(base, token, auth.datastore()) }
                .onFailure { Log.w(TAG, "refresh: pull failed, keeping local data: ${it.message}") }
                .getOrNull() ?: return@launch
            Log.d(TAG, "refresh: received ${received.size} items from server")

            val remoteMap = received.associateBy { it.id }
            val datastoreKey = auth.datastoreKey()

            // Replay every pending local write against server state; collect failures.
            val local = repo.todos.first()
            val pending = local.filter { it.pending }
            val pendingIds = pending.map { it.id }.toSet()
            val failures = mutableListOf<FailedChange>()
            val syncedIds = mutableSetOf<String>()

            for (todo in pending) {
                val remote = remoteMap[todo.id]
                val result = when {
                    remote == null -> {
                        // Brand-new local item not yet on the server -> addkey.
                        api.saveTodo(base, token, todo, datastoreKey)
                    }
                    remote.done != todo.done -> {
                        // Local done differs from server -> toggle via complete/uncomplete.
                        if (todo.done) api.completeTodo(base, token, todo.id)
                        else api.uncompleteTodo(base, token, todo.id)
                    }
                    else -> {
                        // Fields match except a local edit -> saveTodo (last-write-wins).
                        api.saveTodo(base, token, todo, datastoreKey)
                    }
                }
                if (result.success) {
                    repo.upsert(todo.copy(pending = false))
                    syncedIds.add(todo.id)
                } else {
                    failures.add(FailedChange(todo.id, todo.text, opFor(todo, remote), result.error ?: "Failed"))
                }
            }

            // Emit all failures as ONE event (empty when none).
            _syncErrors.tryEmit(failures)

            // Merge server items ONLY for ids that were NOT pending at refresh start
            // and NOT just synced (including ids synced in a previous refresh call that
            // this stale `received` snapshot would clobber, e.g. a WS-reconnect-triggered
            // refresh pulling the same pre-replay data). Also exclude ids pending deletion
            // so items removed via delete-completed don't reappear from stale server data.
            val protectedIds = pendingIds + syncedIds + lastSyncedIds + _pendingDeletions.value.keys
            val toMerge = received.filter { it.id !in protectedIds }
            repo.merge(toMerge)

            // Remember ids synced this call so a subsequent refresh (e.g. WS reconnect)
            // doesn't clobber them with this same stale snapshot.
            lastSyncedIds.clear()
            lastSyncedIds.addAll(syncedIds)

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

    /** Derives a short replay-op label for a failed change (used in the failure popup). */
    private fun opFor(todo: Todo, remote: Todo?): String =
        if (remote == null) "add"
        else if (remote.done != todo.done) if (todo.done) "complete" else "uncomplete"
        else "edit"

    /** Sends pending deletions to the server and clears the local pending map.
     *  Items whose server delete fails stay in the map for retry on next refresh. */
    private suspend fun commitDeletions() {
        val toDelete = _pendingDeletions.value
        if (toDelete.isEmpty()) return
        val stillPending = mutableMapOf<String, Todo>()
        toDelete.keys.forEach { id ->
            repo.delete(id)
            val deleted = auth.apiTarget()?.let { (base, token) ->
                runCatching { api.deleteTodo(base, token, id) }.isSuccess
            } ?: false
            if (!deleted) {
                stillPending[id] = toDelete[id]!!
            }
        }
        _pendingDeletions.value = stillPending
    }

    /** Removes all completed items locally and on the server. */
    fun removeCompleted() = scope.launch {
        val doneItems = repo.todos.first().filter { it.done }
        val doneIds = doneItems.map { it.id }.toSet()
        repo.deleteCompleted()
        // Track deletions so they're retried on server when back online.
        val current = _pendingDeletions.value
        _pendingDeletions.value = current + doneItems.associate { it.id to it }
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

    /** Applies an incoming WebSocket change event to the local cache, skipping items with pending local writes. */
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
                // Don't clobber a locally pending write with a remote change.
                if (repo.todos.first().find { it.id == todo.id }?.pending == true) return@launch
                repo.upsert(todo)
                if (plainText) {
                    auth.apiTarget()?.let { (base, token) ->
                        runCatching { api.saveTodo(base, token, todo, ds) }
                    }
                }
            }
            "delete" -> repo.delete(event.id.ifBlank { event.key })
        }
    }

    private fun localeFor(mode: com.gthrepwood.allday.data.LocaleMode): String = when (mode) {
        com.gthrepwood.allday.data.LocaleMode.EN -> "en"
        com.gthrepwood.allday.data.LocaleMode.HU -> "hu"
        com.gthrepwood.allday.data.LocaleMode.ZH -> "zh"
        com.gthrepwood.allday.data.LocaleMode.FR -> "fr"
        com.gthrepwood.allday.data.LocaleMode.DE -> "de"
        com.gthrepwood.allday.data.LocaleMode.VI -> "vi"
        com.gthrepwood.allday.data.LocaleMode.DEVICE_DEFAULT -> app.resources.configuration.locales.get(0).language
    }

    private companion object {
        const val TAG = "SyncManager"
    }
}
