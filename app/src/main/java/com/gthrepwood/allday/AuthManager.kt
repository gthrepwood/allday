package com.gthrepwood.allday

import android.app.Application
import android.util.Base64
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.gthrepwood.allday.data.ApiCollectionClient
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SettingsRepository
import com.gthrepwood.allday.data.TodoRepository
import com.gthrepwood.allday.ws.WebSocketClient
import com.gthrepwood.allday.ws.apiCollectionWsUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.nio.charset.Charset
import kotlin.text.Charsets

/** Handles authentication, token management, and server connectivity. */
class AuthManager(
    private val settingsRepo: SettingsRepository,
    private val ws: WebSocketClient,
    private val api: ApiCollectionClient,
    private val app: Application,
    private val scope: CoroutineScope
) {
    /** Barrier (bearer) token obtained from /login, or empty when not authenticated. */
    val barrierToken = MutableStateFlow("")

    /** Real authentication state: true = authenticated, false = not, null = not yet determined. */
    private val _loggedIn = MutableStateFlow<Boolean?>(null)
    val isLoggedIn: StateFlow<Boolean?> = _loggedIn

    /** True when a barrier token is present (authorized to sync/authorize/change lists). */
    val isAuthorized: StateFlow<Boolean> =
        barrierToken.map { it.isNotBlank() }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), false)

    /** Server version from /login response, if available. */
    private val _serverVersion = MutableStateFlow<String?>(null)
    val serverVersion: StateFlow<String?> = _serverVersion

    /** Web interface URL from GET /settings, if available. */
    private val _webUrl = MutableStateFlow<String?>(null)
    val webUrl: StateFlow<String?> = _webUrl

    /** WebSocket error message, if any. */
    val wsError: StateFlow<String?> = ws.error

    /** Current settings (exposed for sync/CRUD use). */
    val settings: StateFlow<Settings> = settingsRepo.settings

    /** Logs in (Google or username/password), stores the barrier token, and (re)connects the WebSocket. */
    suspend fun authenticate(creds: Credentials): Boolean {
        val hasCredentials = (creds.login.isNotBlank() && creds.password.isNotBlank()) || creds.googleIdToken.isNotBlank()
        if (creds.url.isBlank() || !hasCredentials) {
            Log.d(TAG, "skip login: urlBlank=${creds.url.isBlank()} loginBlank=${creds.login.isBlank()} passwordBlank=${creds.password.isBlank()} googleBlank=${creds.googleIdToken.isBlank()}")
            _loggedIn.value = false
            barrierToken.value = ""
            _serverVersion.value = null
            _webUrl.value = null
            ws.disconnect()
            return false
        }
        val base = api.httpBase(creds.url)
        val loginResult: ApiCollectionClient.LoginResult? = if (creds.googleIdToken.isNotBlank()) {
            if (googleTokenExpired(creds.googleIdToken)) {
                Log.w(TAG, "Google ID token expired or invalid, clearing it")
                settingsRepo.update { it.copy(googleIdToken = "") }
                _loggedIn.value = false
                barrierToken.value = ""
                _serverVersion.value = null
                _webUrl.value = null
                ws.disconnect()
                return false
            }
            Log.d(TAG, "POST $base/login/google with Google ID token")
            base?.let { b ->
                runCatching { api.loginWithGoogle(b, creds.googleIdToken) }
                    .onFailure { Log.w(TAG, "Google login request error at $b: ${it.message}") }
                    .getOrNull()
            }?.also { Log.d(TAG, "Google login ok") }
        } else {
            Log.d(TAG, "POST $base/login as '${creds.login}'")
            base?.let { b ->
                runCatching { api.login(b, creds.login, creds.password) }
                    .onFailure { Log.w(TAG, "login request error at $b: ${it.message}") }
                    .getOrNull()
            }?.also { Log.d(TAG, "login ok for '${creds.login}'") }
        }
        if (loginResult == null) {
            Log.w(TAG, "login failed at $base (user not found or invalid credentials)")
            _loggedIn.value = false
            barrierToken.value = ""
            _serverVersion.value = null
            _webUrl.value = null
            ws.disconnect()
            return false
        }
        _loggedIn.value = true
        barrierToken.value = loginResult.token
        _serverVersion.value = loginResult.serverVersion
        apiCollectionWsUrl(creds.url, loginResult.token)?.let { ws.connect(it) } ?: ws.disconnect()
        base?.let { b ->
            scope.launch {
                runCatching { api.getSettings(b, loginResult.token) }.getOrNull()?.let { server ->
                    _webUrl.value = server.web
                    server.googleClientId?.let { id ->
                        if (settingsRepo.settings.value.googleClientId != id) {
                            settingsRepo.update { it.copy(googleClientId = id) }
                        }
                    }
                }
            }
        }
        return true
    }

    /** True when the Google ID token is malformed or its `exp` claim is in the past. */
    fun googleTokenExpired(token: String): Boolean {
        val parts = token.split(".")
        if (parts.size < 2) return true
        val payload = runCatching {
            val bytes = Base64.decode(
                parts[1],
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
            JSONObject(String(bytes, Charsets.UTF_8))
        }.getOrNull() ?: return true
        val exp = payload.optLong("exp", 0L)
        return exp <= System.currentTimeMillis() / 1000
    }

    /** api_collection credentials derived from the current settings, or null when unusable. */
    fun apiTarget(): Pair<String, String>? {
        val settings = settingsRepo.settings.value
        val base = api.httpBase(settings.wsUrl) ?: return null
        val token = barrierToken.value
        return if (token.isBlank()) null else base to token
    }

    /** Datastore (list) name from the current settings. For shared lists (owner/key) returns the original list name so items are stored under the list's owner with the original key. */
    fun datastore(): String {
        val list = settingsRepo.settings.value.list
        return if (list.contains("/")) list.substringAfter("/") else list
    }

    /** Owner-prefixed datastore key for server write requests.
     *  - Own lists (plain key in settings): returns plain key to avoid self-grant gap (server would store under prefixed key).
     *  - Shared lists (already "owner/key" in settings): returns settings.list as-is.
     */
    fun datastoreKey(): String {
        val s = settingsRepo.settings.value
        val list = s.list
        return if (list.contains("/")) list else datastore()
    }

    /** Logs out: clears credentials, token, server version/web URL, disconnects WebSocket. */
    fun logout() {
        settingsRepo.update { it.copy(googleIdToken = "", loginName = "", password = "") }
        barrierToken.value = ""
        _serverVersion.value = null
        _webUrl.value = null
        ws.disconnect()
    }

    /** Fetches all usernames from the server (GET /users), or null when not authenticated/unreachable. */
    suspend fun fetchUsers(): List<String>? = apiTarget()?.let { (base, token) -> api.getUsers(base, token) }

    /** Grants a user read/write access to the current list via POST /authorize. Returns true on success. */
    suspend fun authorizeUser(user: String, read: Boolean, write: Boolean): Boolean =
        apiTarget()?.let { (base, token) ->
            val ok = api.authorize(base, token, DATASTORE, datastore(), user, read, write)
            Log.d(TAG, "authorize user='$user' read=$read write=$write key='${datastore()}' ok=$ok")
            ok
        } ?: false

    /** Revokes a user's access to the current list via DELETE /authorize. Returns true on success. */
    suspend fun revokeUser(user: String): Boolean =
        apiTarget()?.let { (base, token) ->
            val ok = api.revokeUser(base, token, DATASTORE, datastore(), user)
            Log.d(TAG, "revoke user='$user' list='${datastore()}' ok=$ok")
            ok
        } ?: false

    /** Fetches all available lists (keys) in the datastore via GET /keysindatastore, or null on failure. */
    suspend fun fetchLists(): List<String>? = apiTarget()?.let { (base, token) -> api.fetchLists(base, token) }

    /** Returns the read/write access lists for the current datastore/list via GET /datastore/access, or null on failure. */
    suspend fun fetchAccess(): ApiCollectionClient.AccessLists? =
        apiTarget()?.let { (base, token) -> api.fetchAccess(base, token, datastore()) }

    private companion object {
        const val TAG = "AuthManager"
        const val DATASTORE = "todo"
    }
}
