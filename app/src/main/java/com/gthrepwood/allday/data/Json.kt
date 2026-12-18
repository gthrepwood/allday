package com.gthrepwood.allday.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class TodoCategory(
    val name: String,
    val items: List<String>
)

/** JSON (de)serialization for WebSocket messages and Save/Restore files. */
object Json {
    private val knownKeys = setOf("id", "datastore", "key", "text", "done", "notes", "emoji", "color", "created")

    fun export(todos: List<Todo>): String {
        val array = JSONArray()
        todos.forEach { t ->
            array.put(
                JSONObject()
                    .put("id", t.id)
                    .put("datastore", t.datastore)
                    .put("key", t.key)
                    .put("text", t.text)
                    .put("done", t.done)
                    .put("notes", t.notes)
                    .put("emoji", t.emoji)
                    .put("color", t.color)
                    .put("created", t.created)
            )
        }
        return array.toString(2)
    }

    fun importTodos(raw: String): List<Todo> {
        val array = JSONArray(raw)
        val unknownTags = mutableSetOf<String>()
        val result = mutableListOf<Todo>()

        for (i in 0 until array.length()) {
            val element = array.get(i)
            val todo = when (element) {
                is JSONObject -> parseJsonObject(element, unknownTags)
                is String -> parseString(element)
                else -> parseString(element.toString())
            }
            result.add(todo)
        }

        unknownTags.forEach { tag ->
            result.add(Todo(UUID.randomUUID().toString(), text = "unknown tag: $tag"))
        }

        return result
    }

    private fun parseJsonObject(o: JSONObject, unknownTags: MutableSet<String>): Todo {
        val keys = mutableSetOf<String>()
        val iterator = o.keys()
        while (iterator.hasNext()) {
            keys.add(iterator.next())
        }

        keys.filter { it !in knownKeys }.forEach { unknownTags.add(it) }

        val id = o.optString("id").ifBlank { UUID.randomUUID().toString() }
        return Todo(
            id = id,
            datastore = o.optString("datastore", ""),
            key = o.optString("key", ""),
            text = o.optString("text", ""),
            done = o.optBoolean("done", false),
            created = o.optLong("created", System.currentTimeMillis()),
            notes = o.optString("notes", ""),
            emoji = o.optString("emoji", ""),
            color = o.optInt("color", 0)
        )
    }

    private fun parseString(text: String): Todo {
        return Todo(
            id = UUID.randomUUID().toString(),
            text = text
        )
    }

    private fun parseCategories(jsonText: String, locale: String): List<TodoCategory> {
        val lang = locale.lowercase().take(2)
        return runCatching {
            val json = JSONObject(jsonText)
            val langJson = json.getJSONObject(lang)
            val array = langJson.getJSONArray("todo_categories")
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                val name = o.getString("name")
                val itemsArray = o.getJSONArray("items")
                val items = (0 until itemsArray.length()).map { itemsArray.getString(it) }
                TodoCategory(name, items)
            }
        }.getOrDefault(emptyList())
    }

    fun loadCategories(context: Context, locale: String = "en"): List<TodoCategory> {
        return runCatching {
            val text = context.assets.open("common.json").bufferedReader().use { it.readText() }
            parseCategories(text, locale)
        }.getOrDefault(emptyList())
    }

    suspend fun loadCategoriesFromApi(api: ApiCollectionClient, base: String, token: String, locale: String = "en"): List<TodoCategory> {
        return withContext(Dispatchers.IO) {
            val raw = api.getDefaults(base, "todo")
            raw?.let {
                parseCategories(it, locale)
            } ?: emptyList()
        }
    }
}