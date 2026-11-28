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

    /**
     * Exchanges credentials for a barrier (bearer) token via POST /login.
     * The token is returned in the `AccesToken` field (note the spelling), or null on failure.
     */
    suspend fun login(base: String, loginName: String, password: String): String? =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("loginname", loginName)
                .put("password", password)
                .toString()
            val request = Request.Builder()
                .url("$base/login")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { response ->
                val text = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext null
                runCatching { JSONObject(text).optString("AccesToken") }
                    .getOrNull()?.takeIf { it.isNotBlank() }
            }
        }

    suspend fun loadTodos(base: String, token: String, key: String): List<Todo> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/getDatastore?datastore=$DATASTORE")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                val body = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext emptyList()
                val array = JSONObject(body).optJSONArray("records") ?: return@withContext emptyList()
                (0 until array.length()).mapNotNull { i ->
                    val record = array.getJSONObject(i)
                    if (record.optString("key") != key) return@mapNotNull null
                    runCatching {
                        val value = JSONObject(record.optString("value"))
                        val id = record.optString("id").ifBlank { value.optString("id") }
                        val recKey = record.optString("key")
                        Todo(id, DATASTORE, recKey, value.optString("text"), value.optBoolean("done", false))
                    }.getOrNull()
                }
            }
        }

    suspend fun saveTodo(base: String, token: String, todo: Todo, key: String) =
        withContext(Dispatchers.IO) {
            val value = JSONObject().put("text", todo.text).put("done", todo.done).toString()
            val body = JSONObject()
                .put("datastore", DATASTORE)
                .put("id", todo.id)
                .put("key", key)
                .put("value", value)
                .toString()
            val request = Request.Builder()
                .url("$base/addkey")
                .header("Authorization", "Bearer $token")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { it.body?.string() }
        }

    suspend fun deleteTodo(base: String, token: String, id: String) =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("datastore", DATASTORE).put("id", id).toString()
            val request = Request.Builder()
                .url("$base/delete")
                .header("Authorization", "Bearer $token")
                .delete(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { it.body?.string() }
        }

    suspend fun getDefaults(base: String, topic: String): String? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/getdefaults?topic=$topic")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        }

    private companion object {
        const val DATASTORE = "todo"
    }
}