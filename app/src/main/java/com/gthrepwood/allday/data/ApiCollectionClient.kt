package com.gthrepwood.allday.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Minimal client for the api_collection HTTP datastore API.
 * Each todo is stored as key = todo.id, value = {"text":...,"done":...} in a datastore.
 */
class ApiCollectionClient {
    private val client = OkHttpClient()
    private val json = "application/json; charset=utf-8".toMediaType()

    /** Derives the HTTP base URL from a ws://, wss://, http:// or https:// URL. */
    fun httpBase(url: String): String? {
        val u = url.replace(Regex("\\s+"), "")
        return when {
            u.startsWith("ws://") -> "http://" + u.removePrefix("ws://")
            u.startsWith("wss://") -> "https://" + u.removePrefix("wss://")
            u.startsWith("http://") || u.startsWith("https://") -> u
            else -> null
        }
    }

    suspend fun loadTodos(base: String, token: String, datastore: String = "todo"): List<Todo> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/getDatastore?datastore=$datastore")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                val body = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext emptyList()
                val array = JSONObject(body).optJSONArray("records") ?: return@withContext emptyList()
                (0 until array.length()).mapNotNull { i ->
                    val record = array.getJSONObject(i)
                    runCatching {
                        val value = JSONObject(record.optString("value"))
                        Todo(record.optString("key"), value.optString("text"), value.optBoolean("done", false))
                    }.getOrNull()
                }
            }
        }

    suspend fun saveTodo(base: String, token: String, todo: Todo, datastore: String = "todo") =
        withContext(Dispatchers.IO) {
            val value = JSONObject().put("text", todo.text).put("done", todo.done).toString()
            val body = JSONObject()
                .put("datastore", datastore).put("key", todo.id).put("value", value)
                .toString()
            val request = Request.Builder()
                .url("$base/addkey")
                .header("Authorization", "Bearer $token")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { it.body?.string() }
        }

    suspend fun deleteTodo(base: String, token: String, id: String, datastore: String = "todo") =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("datastore", datastore).put("key", id).toString()
            val request = Request.Builder()
                .url("$base/delete")
                .header("Authorization", "Bearer $token")
                .delete(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { it.body?.string() }
        }
}