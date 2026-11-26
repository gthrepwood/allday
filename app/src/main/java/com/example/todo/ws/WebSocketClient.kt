package com.example.todo.ws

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

enum class Action { ADD, UPDATE, DELETE }

data class WsMessage(val id: String, val text: String, val done: Boolean, val action: Action) {
    fun toJson(): String = JSONObject()
        .put("id", id).put("text", text).put("done", done)
        .put("action", action.name.lowercase())
        .toString()

    companion object {
        fun fromJson(raw: String): WsMessage {
            val o = JSONObject(raw)
            return WsMessage(
                id = o.getString("id"),
                text = o.optString("text"),
                done = o.optBoolean("done", false),
                action = Action.valueOf(o.getString("action").uppercase())
            )
        }
    }
}

/** Minimal OkHttp WebSocket client: exposes connection state and incoming messages. */
class WebSocketClient(private val scope: CoroutineScope) {
    private val client = OkHttpClient()
    private var ws: WebSocket? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _messages = MutableSharedFlow<WsMessage>(extraBufferCapacity = 32)
    val messages: SharedFlow<WsMessage> = _messages

    fun connect(url: String, token: String = "") {
        val cleaned = url.replace(Regex("\\s+"), "").let {
            when {
                it.startsWith("http://") -> "ws://" + it.removePrefix("http://")
                it.startsWith("https://") -> "wss://" + it.removePrefix("https://")
                else -> it
            }
        }
        if (cleaned.isBlank()) return
        disconnect()
        val request = runCatching {
            Request.Builder().url(cleaned)
                .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                .build()
        }.getOrNull() ?: run { _connected.value = false; return }
        ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connected.value = true
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { WsMessage.fromJson(text) }
                    .onSuccess { msg -> scope.launch { _messages.emit(msg) } }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connected.value = false
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connected.value = false
            }
        })
    }

    fun send(message: WsMessage) {
        ws?.send(message.toJson())
    }

    fun disconnect() {
        ws?.cancel()
        ws = null
        _connected.value = false
    }
}