package com.gthrepwood.allday.ws

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

/** One change event from api_collection's /getDatastoreWS stream. */
data class ApiEvent(
    val action: String,
    val datastore: String,
    val key: String,
    val value: String,
    val id: String
) {
    companion object {
        fun fromJson(raw: String): ApiEvent {
            val o = JSONObject(raw)
            // Handle both standard format {action, datastore, key, value, id}
            // and alternative format {id, key, value, added_at} (datastore/action inferred)
            val action = o.optString("action")
            var datastore = o.optString("datastore")
            val key = o.optString("key")
            val value = o.optString("value")
            val id = o.optString("id")

            // If datastore is missing, try to infer from context or default to "todo"
            if (datastore.isBlank()) {
                datastore = "todo"
            }
            return ApiEvent(
                action = if (action.isBlank()) "add" else action,
                datastore = datastore,
                key = key,
                value = value,
                id = id
            )
        }
    }
}

/** Builds the api_collection WebSocket URL (ws(s)://host/getDatastoreWS?token=...) from a base ws/http URL. */
fun apiCollectionWsUrl(url: String, token: String): String? {
    val u = url.replace(Regex("\\s+"), "").trimEnd('/')
    val base = when {
        u.startsWith("ws://") -> u
        u.startsWith("wss://") -> u
        u.startsWith("http://") -> "ws://" + u.removePrefix("http://")
        u.startsWith("https://") -> "wss://" + u.removePrefix("https://")
        else -> return null
    }
    return "$base/getdatastorews?token=$token"
}

/** Minimal OkHttp WebSocket client for the api_collection change stream. */
class WebSocketClient(private val scope: CoroutineScope) {
    private val client = OkHttpClient()
    private var ws: WebSocket? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** True when the server rejected the connection with HTTP 401 (expired/invalid token). */
    private val _unauthorized = MutableStateFlow(false)
    val unauthorized: StateFlow<Boolean> = _unauthorized

    private val _events = MutableSharedFlow<ApiEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ApiEvent> = _events

    fun connect(url: String) {
        disconnect()
        _error.value = null
        _unauthorized.value = false
        Log.d(TAG, "connecting to $url")
        val request = Request.Builder().url(url).build()
        ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connected.value = true
                _error.value = null
                Log.d(TAG, "connected to $url")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { ApiEvent.fromJson(text) }
                    .onSuccess { event ->
                        Log.d(TAG, "change: action=${event.action} datastore=${event.datastore} key=${event.key} value=${event.value}")
                        scope.launch { _events.emit(event) }
                    }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connected.value = false
                if (response?.code == 401) {
                    _unauthorized.value = true
                    _error.value = "Unauthorized (401)"
                    Log.w(TAG, "connection unauthorized (401) to $url")
                    return
                }
                val msg = "Connection failed: ${t.message}"
                _error.value = msg
                Log.w(TAG, "connection failed to $url: ${t.message}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connected.value = false
                val msg = if (reason.isNotBlank()) "Closed: $code - $reason" else "Closed: $code"
                _error.value = msg
                Log.d(TAG, "closed: $code $reason")
            }
        })
    }

    fun disconnect() {
        ws?.cancel()
        ws = null
        _connected.value = false
        // Keep error until next connect() call
    }

    private companion object {
        const val TAG = "ApiWS"
    }
}