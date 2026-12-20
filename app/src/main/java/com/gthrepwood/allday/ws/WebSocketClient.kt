package com.gthrepwood.allday.ws

import android.util.Log
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.Dns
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
    val encodedToken = URLEncoder.encode(token, "UTF-8").replace("+", "%20")
    return "$base/getdatastorews?token=$encodedToken"
}

/** Minimal OkHttp WebSocket client for the api_collection change stream. */
class WebSocketClient(private val scope: CoroutineScope) {
    /** DNS resolver that prefers IPv4 addresses to avoid IPv6 connection aborts on some networks. */
    private val ipv4PreferredDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return try {
                Dns.SYSTEM.lookup(hostname).sortedBy { if (it.address.size == 4) 0 else 1 }
            } catch (e: UnknownHostException) {
                emptyList()
            }
        }
    }

    private val client = OkHttpClient.Builder()
        .dns(ipv4PreferredDns)
        .build()
    private var ws: WebSocket? = null

    /** Incremented on every connect(); callbacks from older sockets are ignored. */
    @Volatile private var generation = 0

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    /** URL of the currently connected WebSocket, or null if disconnected. */
    private val _connectedUrl = MutableStateFlow<String?>(null)
    val connectedUrl: StateFlow<String?> = _connectedUrl

    /** IP version used for the current connection ("IPv4" or "IPv6"), or null if disconnected. */
    private val _connectedIpVersion = MutableStateFlow<String?>(null)
    val connectedIpVersion: StateFlow<String?> = _connectedIpVersion

    /** Hostname of the currently connected WebSocket, or null if disconnected. */
    private val _connectedHost = MutableStateFlow<String?>(null)
    val connectedHost: StateFlow<String?> = _connectedHost

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** True when the server rejected the connection with HTTP 401 (expired/invalid token). */
    private val _unauthorized = MutableStateFlow(false)
    val unauthorized: StateFlow<Boolean> = _unauthorized

    private val _events = MutableSharedFlow<ApiEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ApiEvent> = _events

    fun connect(url: String) {
        disconnect()
        _connectedUrl.value = null
        _connectedIpVersion.value = null
        _error.value = null
        _unauthorized.value = false
        Log.d(TAG, "connecting to $url")
        // Resolve DNS to determine which IP version will be used
        val host = hostFromUrl(url)
        val ipVer = host?.let { preferredIpVersion(it) }
        _connectedIpVersion.value = ipVer
        val request = Request.Builder().url(url).build()
        val myGeneration = ++generation
        ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (myGeneration != generation) return
                _connectedHost.value = host
                _connected.value = true
                _connectedUrl.value = url
                if (_connectedIpVersion.value == null) {
                    _connectedIpVersion.value = ipVersionFor(host)
                }
                _error.value = null
                Log.d(TAG, "connected to $url (${_connectedIpVersion.value})")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (myGeneration != generation) return
                runCatching { ApiEvent.fromJson(text) }
                    .onSuccess { event ->
                        Log.d(TAG, "change: action=${event.action} datastore=${event.datastore} key=${event.key} value=${event.value}")
                        scope.launch { _events.emit(event) }
                    }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (myGeneration != generation) return
                _connected.value = false
                if (response?.code == 401) {
                    _unauthorized.value = true
                    _error.value = "Unauthorized (401)"
                    Log.w(TAG, "connection unauthorized (401) to $url")
                    return
                }
                val msg = "Connection failed: ${t.message ?: t.javaClass.simpleName}"
                _error.value = msg
                Log.w(TAG, "connection failed to $url: $msg")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (myGeneration != generation) return
                _connected.value = false
                _connectedHost.value = null
                _connectedUrl.value = null
                val msg = if (reason.isNotBlank()) "Closed: $code - $reason" else "Closed: $code"
                _error.value = msg
                Log.d(TAG, "closed: $code $reason")
            }
        })
    }

    fun disconnect() {
        generation++
        ws?.cancel()
        ws = null
        _connected.value = false
        _connectedHost.value = null
        // Keep error until next connect() call
    }

    /** Returns "IPv4" or "IPv6" based on the address that would be used for the given host. */
    private fun preferredIpVersion(host: String): String? {
        return try {
            Dns.SYSTEM.lookup(host).firstOrNull()?.let { addr ->
                if (addr.address.size == 4) "IPv4" else "IPv6"
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun ipVersionFor(host: String?): String? = host?.let { preferredIpVersion(it) }

    /** Extracts hostname from a ws(s):// URL without relying on java.net.URL. */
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
        const val TAG = "ApiWS"
    }
}
