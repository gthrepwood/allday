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

    /** Outcome of a save (addkey) request: success flag plus an optional error message. */
    data class SaveResult(
        val success: Boolean,
        val error: String? = null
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
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "login failed: HTTP ${response.code} ${text ?: ""}")
                    return@withContext null
                }
                val jsonResponse = runCatching { JSONObject(text ?: "") }.getOrNull() ?: return@withContext null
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
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "Google login failed: HTTP ${response.code} ${text ?: ""}")
                    return@withContext null
                }
                val jsonResponse = runCatching { JSONObject(text ?: "") }.getOrNull() ?: return@withContext null
                val token = jsonResponse.optString("AccesToken").takeIf { it.isNotBlank() } ?: return@withContext null
                val serverVersion = jsonResponse.optString("Version").takeIf { it.isNotBlank() }
                LoginResult(token, serverVersion)
            }
        }

    /** Server-provided settings from GET /settings: web interface URL and Google client ID. */
    data class ServerSettings(val web: String?, val googleClientId: String?)

    /** Returns the `web` URL and `google_client_id` from GET /settings, or null on failure. */
    suspend fun getSettings(base: String, token: String): ServerSettings? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/settings")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                val body = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext null
                runCatching {
                    val json = JSONObject(body)
                    ServerSettings(
                        web = json.optString("web").takeIf { it.isNotBlank() },
                        googleClientId = json.optString("google_client_id").takeIf { it.isNotBlank() }
                    )
                }.getOrNull()
            }
        }

    suspend fun loadTodos(base: String, token: String, key: String): List<Todo> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/getdatastore?datastore=$DATASTORE")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}")
                val body = response.body?.string() ?: throw java.io.IOException("Empty response")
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

    suspend fun saveTodo(base: String, token: String, todo: Todo, key: String): SaveResult =
        withContext(Dispatchers.IO) {
            val value = JSONObject()
                .put("text", todo.text)
                .put("done", todo.done)
                .put("notes", todo.notes)
                .put("emoji", todo.emoji)
                .put("color", todo.color)
                .put("created", todo.created)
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
            client.newCall(request).execute().use { response ->
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "saveTodo failed: HTTP ${response.code} ${text ?: ""}")
                    SaveResult(false, text?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}")
                } else {
                    SaveResult(true)
                }
            }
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

    /** Returns all usernames from GET /users, or null on failure. */
    suspend fun getUsers(base: String, token: String): List<String>? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/users")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "get users failed: HTTP ${response.code} ${text ?: ""}")
                    return@withContext null
                }
                val array = runCatching { JSONObject(text ?: "").optJSONArray("users") }.getOrNull()
                    ?: return@withContext null
                (0 until array.length()).mapNotNull { i -> array.optString(i).takeIf { it.isNotBlank() } }
            }
        }

    /** Grants a user read/write access to a datastore (optionally scoped to a key) via POST /authorize. Returns true on success. */
    suspend fun authorize(base: String, token: String, datastore: String, key: String, user: String, read: Boolean, write: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("datastore", datastore)
                .put("key", key)
                .put("user", user)
                .put("read", read)
                .put("write", write)
                .toString()
            val request = Request.Builder()
                .url("$base/authorize")
                .header("Authorization", "Bearer $token")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "authorize failed: HTTP ${response.code} ${text ?: ""}")
                    return@withContext false
                }
                true
            }
        }

    /** Revokes a user's read/write access to a datastore/key via DELETE /authorize. Returns true on success. */
    suspend fun revokeUser(base: String, token: String, datastore: String, key: String, user: String): Boolean =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("datastore", datastore)
                .put("key", key)
                .put("user", user)
                .toString()
            val request = Request.Builder()
                .url("$base/authorize")
                .header("Authorization", "Bearer $token")
                .delete(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "revoke user failed: HTTP ${response.code} ${response.body?.string() ?: ""}")
                    return@withContext false
                }
                true
            }
        }

    /** Returns all unique keys (lists) in the datastore via GET /keysindatastore, or null on failure. */
    suspend fun fetchLists(base: String, token: String): List<String>? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/keysindatastore?datastore=$DATASTORE")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                val text = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext null
                val array = runCatching { JSONObject(text).optJSONArray("keys") }.getOrNull()
                    ?: return@withContext null
                (0 until array.length()).mapNotNull { i -> array.optString(i).takeIf { it.isNotBlank() } }
            }
        }

    /** Completes a todo via POST /complete. Returns SaveResult. */
    suspend fun completeTodo(base: String, token: String, id: String): SaveResult =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("datastore", DATASTORE).put("id", id).toString()
            val request = Request.Builder()
                .url("$base/complete")
                .header("Authorization", "Bearer $token")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "completeTodo failed: HTTP ${response.code} ${text ?: ""}")
                    SaveResult(false, text?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}")
                } else {
                    SaveResult(true)
                }
            }
        }

    /** Uncompletes a todo via POST /uncomplete. Returns SaveResult. */
    suspend fun uncompleteTodo(base: String, token: String, id: String): SaveResult =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("datastore", DATASTORE).put("id", id).toString()
            val request = Request.Builder()
                .url("$base/uncomplete")
                .header("Authorization", "Bearer $token")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "uncompleteTodo failed: HTTP ${response.code} ${text ?: ""}")
                    SaveResult(false, text?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}")
                } else {
                    SaveResult(true)
                }
        }
    }

    /** Renames a list/key via POST /rename. Returns SaveResult. */
    suspend fun renameList(base: String, token: String, oldKey: String, newKey: String): SaveResult =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("datastore", DATASTORE)
                .put("old_key", oldKey)
                .put("new_key", newKey)
                .toString()
            val request = Request.Builder()
                .url("$base/rename")
                .header("Authorization", "Bearer $token")
                .post(body.toRequestBody(json))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string()
                if (!response.isSuccessful) {
                    android.util.Log.w(TAG, "renameList failed: HTTP ${response.code} ${text ?: ""}")
                    SaveResult(false, text?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}")
                } else {
                    SaveResult(true)
                }
            }
        }

    /** Returns the read and write access lists for a datastore/key via GET /datastore/access, or null on failure. */
    data class AccessLists(val read: List<String>, val write: List<String>)

    suspend fun fetchAccess(base: String, token: String, key: String): AccessLists? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$base/datastore/access?datastore=$DATASTORE&key=$key")
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { response ->
                val text = if (response.isSuccessful) response.body?.string() else null
                    ?: return@withContext null
                val obj = runCatching { JSONObject(text ?: "{}") }.getOrNull()
                    ?: return@withContext null
                val read = runCatching { obj.optJSONArray("read") }.getOrNull()
                    ?.let { (0 until it.length()).mapNotNull { i -> it.optString(i).takeIf { it.isNotBlank() } } }
                    ?: emptyList()
                val write = runCatching { obj.optJSONArray("write") }.getOrNull()
                    ?.let { (0 until it.length()).mapNotNull { i -> it.optString(i).takeIf { it.isNotBlank() } } }
                    ?: emptyList()
                AccessLists(read, write)
            }
        }

    private companion object {
        const val DATASTORE = "todo"
        const val TAG = "ApiClient"
    }
}