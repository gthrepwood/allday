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
import com.gthrepwood.allday.data.TodoItem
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.delay
import java.util.UUID

data class TodoUiState(
    val todos: List<Todo> = emptyList(),
    val visible: List<Todo> = emptyList(),
    val showCompleted: Boolean = true,
    val connected: Boolean = false,
    val refreshing: Boolean = false,
    val wsError: String? = null,
    val pendingCount: Int = 0
)

data class Credentials(
    val url: String,
    val login: String,
    val password: String,
    val googleIdToken: String
)

fun visibleTodos(todos: List<Todo>, showCompleted: Boolean): List<Todo> =
    if (showCompleted) todos else todos.filter { !it.done }

fun sortTodos(todos: List<Todo>, sortOrder: SortOrder, ascending: Boolean = true): List<Todo> {
    val sorted = when (sortOrder) {
        SortOrder.NAME -> todos.sortedBy { it.text.lowercase() }
        SortOrder.ADDED_AT -> todos.sortedBy { it.created }
        SortOrder.EMOJI -> todos.sortedWith(compareBy<Todo> { it.emoji.isBlank() }.thenBy { it.emoji })
        SortOrder.COLOR -> todos.sortedWith(compareBy<Todo> { it.color != 0 }.thenBy { it.color.toUInt().toLong() })
    }
    return if (ascending) sorted else sorted.reversed()
}

/** Thin ViewModel orchestrator: holds UI state and delegates auth/sync to managers. */
class TodoViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = TodoRepository(app)
    private val settingsRepo = SettingsRepository(app)
    private val ws = WebSocketClient(viewModelScope)
    private val api = ApiCollectionClient()

    val auth = AuthManager(settingsRepo, ws, api, app, viewModelScope)
    val sync = SyncManager(repo, auth, api, app, viewModelScope)

    /** Single source of truth for the UI. `visible` is precomputed so the list never filters during recomposition. */
    val state: StateFlow<TodoUiState> =
        combine(
            repo.todos,
            settingsRepo.settings.map { it.showCompleted to it.sortOrder to it.sortAscending },
            ws.connected,
            ws.error,
            sync.refreshing
        ) { todos, sortShowCompletedAsc, connected, wsError, isRefreshing ->
            val (showCompletedAsc, ascending) = sortShowCompletedAsc
            val (showCompleted, sortOrder) = showCompletedAsc
            // Always show exactly ONE list: the current settings.list key. This also
            // guards against stale Room rows from a previous list that weren't cleared.
            val currentList = auth.datastore()
            val listTodos = todos.filter { it.key == currentList }
            TodoUiState(
                todos = listTodos,
                visible = sortTodos(visibleTodos(listTodos, showCompleted), sortOrder, ascending),
                showCompleted = showCompleted,
                connected = connected,
                refreshing = isRefreshing,
                wsError = wsError,
                pendingCount = listTodos.count { it.pending }
            )
        }.distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoUiState())

    val settings: StateFlow<Settings> = settingsRepo.settings
    val isLoggedIn: StateFlow<Boolean?> = auth.isLoggedIn
    val isAuthorized: StateFlow<Boolean> = auth.isAuthorized
    val serverVersion: StateFlow<String?> = auth.serverVersion
    val webUrl: StateFlow<String?> = auth.webUrl
    val wsErrorFlow: StateFlow<String?> = auth.wsError

    /** Retry counter for WebSocket reconnection attempts. */
    private val _retryCount = MutableStateFlow(0)
    val retryCount: StateFlow<Int> = _retryCount

    /** Connection status message shown at the bottom of the screen. */
    private val _connectionStatus = MutableStateFlow<String?>(null)
    val connectionStatus: StateFlow<String?> = _connectionStatus

    /** Time (ms) when the current connection attempt started, or null if none. */
    private val _connectionStartTime = MutableStateFlow<Long?>(null)
    val connectionStartTime: StateFlow<Long?> = _connectionStartTime

    /** Time (ms) when the current WebSocket connection was established, or null if disconnected. */
    private val _connectedSince = MutableStateFlow<Long?>(null)
    val connectedSince: StateFlow<Long?> = _connectedSince

    /** Hostname of the currently connected server. */
    private val _connectedHost = MutableStateFlow<String?>(null)
    val connectedHost: StateFlow<String?> = _connectedHost

    /** IP version of the current WebSocket connection. */
    private val _connectedIpVersion = MutableStateFlow<String?>(null)
    val connectedIpVersion: StateFlow<String?> = _connectedIpVersion

    /** WebSocket connect timeout in ms. */
    private val CONNECT_TIMEOUT_MS = 15_000L

    /** Max number of reconnection attempts before giving up. */
    private val MAX_RETRIES = 5

    /** Delay between reconnection attempts in ms. */
    private val RETRY_DELAY_MS = 5_000L

    private val _categories = MutableStateFlow<List<TodoCategory>>(emptyList())
    val categories: StateFlow<List<TodoCategory>> = _categories

    /** Emitted when adding an item fails on the server; the UI shows a popup. */
    private val _addError = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val addError: SharedFlow<String> = _addError

    /** Emitted when refresh is attempted while not authorized; the UI shows a popup. */
    private val _notAuthorized = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val notAuthorized: SharedFlow<Unit> = _notAuthorized

    /** All replay failures from the last sync, emitted as ONE list (empty when none). */
    val syncErrors: SharedFlow<List<FailedChange>> = sync.syncErrors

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
        // When switching server, user, or connect method, do NOT copy the old list items/lists
        // over to the new account — start with a clean local cache.
        var lastCreds = Credentials("", "", "", "")
        settingsRepo.settings
            .map { Credentials(it.wsUrl, it.loginName, it.password, it.googleIdToken) }
            .distinctUntilChanged()
            .onEach { creds ->
                viewModelScope.launch {
                    val changedServerOrUser = creds.url != lastCreds.url
                        || creds.login != lastCreds.login
                        || (creds.googleIdToken.isNotBlank()) != (lastCreds.googleIdToken.isNotBlank())
                    if (changedServerOrUser) {
                        Log.d(TAG, "credentials changed (server/user/method), clearing local list")
                        repo.replaceAll(emptyList())
                    }
                    lastCreds = creds
                    auth.authenticate(creds)
                }
            }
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

        // WebSocket connection status + retry logic
        ws.error.onEach { error ->
            if (error != null && _retryCount.value < MAX_RETRIES) {
                val next = _retryCount.value + 1
                _retryCount.value = next
                _connectionStatus.value = "retry $next: $error"
                Log.w(TAG, "WebSocket error (retry $next): $error")
                // Auto-clear status after 10 seconds
                val currentStatus = _connectionStatus.value
                viewModelScope.launch {
                    kotlinx.coroutines.delay(20000)
                    if (_connectionStatus.value == currentStatus) _connectionStatus.value = null
                }
                // Auto-retry after 5 seconds
                viewModelScope.launch {
                    kotlinx.coroutines.delay(RETRY_DELAY_MS)
                    val settings = settingsRepo.settings.value
                    if (settings.wsUrl.isNotBlank() && auth.barrierToken.value.isNotBlank() && !ws.connected.value) {
                        val url = apiCollectionWsUrl(settings.wsUrl, auth.barrierToken.value)
                        url?.let { startConnecting(it) }
                    }
                }
            } else if (error != null) {
                _connectionStatus.value = "connection failed after $MAX_RETRIES retries"
                Log.w(TAG, "WebSocket connection failed after $MAX_RETRIES retries: $error")
                viewModelScope.launch {
                    kotlinx.coroutines.delay(20000)
                    if (_connectionStatus.value?.startsWith("connection failed") == true) _connectionStatus.value = null
                }
            }
        }.launchIn(viewModelScope)

        // Sync hostname from WebSocket client
        ws.connectedHost.onEach { host ->
            _connectedHost.value = host
        }.launchIn(viewModelScope)

        ws.connected.onEach { connected ->
            if (connected) {
                _retryCount.value = 0
                _connectionStartTime.value = null
                _connectedSince.value = System.currentTimeMillis()
                val host = _connectedHost.value
                val ip = ws.connectedIpVersion.value
                _connectionStatus.value = if (host != null) "Connected! ($host, $ip)" else "connected ($ip)"
                // Auto-replay pending local writes when the socket (re)connects and we're authorized.
                if (auth.isAuthorized.value) sync.refresh()
                // Clear status after 20 seconds
                viewModelScope.launch {
                    kotlinx.coroutines.delay(20000)
                    if (_connectionStatus.value?.startsWith("Connected!") == true || _connectionStatus.value?.startsWith("connected (") == true) _connectionStatus.value = null
                }
            } else if (_connectionStatus.value == null) {
                _connectedSince.value = null
                _connectionStartTime.value = System.currentTimeMillis()
                val ip = ws.connectedIpVersion.value
                _connectionStatus.value = if (ip != null) "connecting... 0.0s / ${CONNECT_TIMEOUT_MS / 1000}s ($ip)" else "connecting... 0.0s / ${CONNECT_TIMEOUT_MS / 1000}s"
                // Update elapsed time every 500ms while connecting
                viewModelScope.launch {
                    while (_connectionStatus.value?.startsWith("connecting...") == true && !ws.connected.value) {
                        kotlinx.coroutines.delay(500)
                        val start = _connectionStartTime.value ?: return@launch
                        val elapsed = (System.currentTimeMillis() - start) / 1000.0
                        val ip = ws.connectedIpVersion.value
                        if (_connectionStatus.value?.startsWith("connecting...") == true) {
                            _connectionStatus.value = if (ip != null) "connecting... ${"%.1f".format(elapsed)}s / ${CONNECT_TIMEOUT_MS / 1000}s ($ip)" else "connecting... ${"%.1f".format(elapsed)}s / ${CONNECT_TIMEOUT_MS / 1000}s"
                        }
                    }
                }
                // Clear "connecting..." after timeout
                viewModelScope.launch {
                    kotlinx.coroutines.delay(CONNECT_TIMEOUT_MS)
                    if (_connectionStatus.value?.startsWith("connecting...") == true) {
                        _connectionStatus.value = "connecting timed out (${CONNECT_TIMEOUT_MS / 1000}s)"
                        viewModelScope.launch {
                            kotlinx.coroutines.delay(20000)
                            if (_connectionStatus.value?.startsWith("connecting timed out") == true) _connectionStatus.value = null
                        }
                    }
                }
            }
        }.launchIn(viewModelScope)

        // Track IP version used for the connection
        ws.connectedIpVersion.onEach { ipVersion ->
            if (ipVersion != null) {
                Log.d(TAG, "Connection using $ipVersion")
            }
        }.launchIn(viewModelScope)

        // Reconnect WebSocket when app returns to foreground if connection was lost
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!ws.connected.value) {
                    val settings = settingsRepo.settings.value
                    if (settings.wsUrl.isNotBlank() && auth.barrierToken.value.isNotBlank()) {
                        val url = apiCollectionWsUrl(settings.wsUrl, auth.barrierToken.value)
                        url?.let { startConnecting(it) }
                    }
                }
            }
        })

        // Auto-connect when authorization becomes available (e.g., after auto-login on startup)
        auth.isAuthorized.onEach { authorized ->
            if (authorized && !ws.connected.value) {
                val settings = settingsRepo.settings.value
                if (settings.wsUrl.isNotBlank() && auth.barrierToken.value.isNotBlank()) {
                    val url = apiCollectionWsUrl(settings.wsUrl, auth.barrierToken.value)
                    url?.let { startConnecting(it) }
                }
            }
        }.launchIn(viewModelScope)

        // Check immediately on startup in case already authorized
        viewModelScope.launch {
            if (auth.isAuthorized.value && !ws.connected.value) {
                val settings = settingsRepo.settings.value
                if (settings.wsUrl.isNotBlank() && auth.barrierToken.value.isNotBlank()) {
                    val url = apiCollectionWsUrl(settings.wsUrl, auth.barrierToken.value)
                    url?.let { startConnecting(it) }
                }
            }
        }
    }

    /** Reloads the full todo list from the server (pull-to-refresh).
     *  Keeps the WebSocket connection if already connected — only replays pending
     *  writes and pulls fresh data, without tearing down the socket. */
    fun refresh() {
        val settings = settingsRepo.settings.value
        if (settings.wsUrl.isNotBlank() && auth.barrierToken.value.isNotBlank()) {
            val url = apiCollectionWsUrl(settings.wsUrl, auth.barrierToken.value)
            if (url != null && !ws.connected.value) {
                startConnecting(url)
            }
        }
        sync.refresh()
    }

    /** Switches the active list and reloads its items instead of showing the previous list's cache. */
    fun switchList(list: String) {
        val targetList = list.trim()
        if (targetList.isBlank() || settingsRepo.settings.value.list == targetList) return
        viewModelScope.launch {
            repo.replaceAll(emptyList())
            updateSettings { it.copy(list = targetList) }
            refresh()
        }
    }

    suspend fun todoExists(text: String): Boolean = repo.findByText(text) != null

    fun add(text: String, notes: String = "", emoji: String = "", color: Int = 0) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existing = repo.findMatchingCompleted(trimmed, notes, emoji, color)
            if (existing != null) {
                toggle(existing)
                return@launch
            }
            val todo = Todo(UUID.randomUUID().toString(), "todo", auth.datastore(), trimmed, false, System.currentTimeMillis(), notes, emoji, color, pending = true)
            Log.d(TAG, "Adding todo: $todo")
            repo.upsert(todo)
            auth.apiTarget()?.let { (base, token) ->
                val result = runCatching { api.saveTodo(base, token, todo, auth.datastoreKey()) }
                    .getOrElse { ApiCollectionClient.SaveResult(false, it.message) }
                if (result.success) {
                    repo.upsert(todo.copy(pending = false))
                } else {
                    Log.w(TAG, "add failed: ${result.error}")
                    // Stays pending=true; queued for next replay. No immediate per-item popup.
                }
            }
        }
    }

    fun toggle(todo: Todo) {
        val updated = todo.copy(done = !todo.done, pending = true)
        viewModelScope.launch {
            repo.upsert(updated)
            auth.apiTarget()?.let { (base, token) ->
                val result = runCatching {
                    if (updated.done) api.completeTodo(base, token, updated.id)
                    else api.uncompleteTodo(base, token, updated.id)
                }.getOrElse { ApiCollectionClient.SaveResult(false, it.message) }
                if (result.success) {
                    repo.upsert(updated.copy(pending = false))
                }
                // Stays pending=true on failure; queued for next replay. No immediate popup.
            }
        }
    }

    fun edit(todo: Todo, text: String, notes: String = "", emoji: String = "", color: Int = 0) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val updated = todo.copy(text = trimmed, notes = notes, emoji = emoji, color = color, pending = true)
        viewModelScope.launch {
            repo.upsert(updated)
            auth.apiTarget()?.let { (base, token) ->
                val result = runCatching { api.saveTodo(base, token, updated, auth.datastoreKey()) }
                    .getOrElse { ApiCollectionClient.SaveResult(false, it.message) }
                if (result.success) {
                    repo.upsert(updated.copy(pending = false))
                }
                // Stays pending=true on failure; queued for next replay. No immediate popup.
            }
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
        LocaleMode.FR -> "fr"
        LocaleMode.DE -> "de"
        LocaleMode.VI -> "vi"
        LocaleMode.DEVICE_DEFAULT -> app.resources.configuration.locales.get(0).language
    }

    /** Starts a WebSocket connection attempt, resetting the connection timer and status. */
    private fun startConnecting(url: String) {
        _connectedHost.value = hostFromUrl(url)
        _connectionStartTime.value = System.currentTimeMillis()
        val ip = wsPreferredIpVersion(hostFromUrl(url))
        _connectionStatus.value = if (ip != null) "connecting... 0.0s / ${CONNECT_TIMEOUT_MS / 1000}s ($ip)" else "connecting... 0.0s / ${CONNECT_TIMEOUT_MS / 1000}s"
        ws.connect(url)
    }

    /** Determines preferred IP version for a host. */
    private fun wsPreferredIpVersion(host: String?): String? {
        return host?.let { h ->
            try {
                java.net.InetAddress.getAllByName(h).firstOrNull()?.let { addr ->
                    if (addr.address.size == 4) "IPv4" else "IPv6"
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    /** Extracts hostname from a ws(s):// URL. */
    private fun hostFromUrl(url: String): String? {
        return try {
            val withoutScheme = url.replace(Regex("^ws[s]?://"), "")
            val hostPort = withoutScheme.substringBefore("/")
            hostPort.substringBefore(":")
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val TAG = "TodoVM"
    }
}
