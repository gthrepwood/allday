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

    data class LoginResult(
        val token: String,
        val serverVersion: String? = null
    )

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
     * Also extracts server version from the `version` field if present.
     */
    suspend fun login(base: String, loginName: String, password: String): LoginResult? =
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
                val jsonResponse = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext null
                val token = jsonResponse.optString("AccesToken").takeIf { it.isNotBlank() } ?: return@withContext null
                val serverVersion = jsonResponse.optString("Version").takeIf { it.isNotBlank() }
                LoginResult(token, serverVersion)
            }
        }

    /**
     * Exchanges a Google ID token for a barrier (bearer) token via POST /login/google.
     * The token is returned in the `AccesToken` field, or null on failure.
     * Also extracts server version from the `version` field if present.
     */
    suspend fun loginWithGoogle(base: String, idToken: String): LoginResult? =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("id_token", idToken)
                .toString()
            val request = Request.Builder()
                .url("$base/login/google")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { response ->
                val text = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext null
                val jsonResponse = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext null
                val token = jsonResponse.optString("AccesToken").takeIf { it.isNotBlank() } ?: return@withContext null
                val serverVersion = jsonResponse.optString("Version").takeIf { it.isNotBlank() }
                LoginResult(token, serverVersion)
            }
        }

    /** Returns the `web` URL from GET /settings (link to the web interface), or null. */
    suspend fun getWebUrl(base: String, token: String): String? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/settings")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                val body = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext null
                runCatching { JSONObject(body).optString("web") }
                    .getOrNull()?.takeIf { it.isNotBlank() }
            }
        }

    suspend fun loadTodos(base: String, token: String, key: String): List<Todo> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/getdatastore?datastore=$DATASTORE")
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
                        Todo(id, DATASTORE, recKey, value.optString("text"), value.optBoolean("done", false), value.optLong("created", System.currentTimeMillis()), value.optString("notes", ""), value.optString("emoji", ""), value.optInt("color", 0))
                    }.getOrNull()
                }
            }
        }

    suspend fun saveTodo(base: String, token: String, todo: Todo, key: String) =
        withContext(Dispatchers.IO) {
            val value = JSONObject()
                .put("text", todo.text)
                .put("done", todo.done)
                .put("notes", todo.notes)
                .put("emoji", todo.emoji)
                .put("color", todo.color)
                .toString()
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