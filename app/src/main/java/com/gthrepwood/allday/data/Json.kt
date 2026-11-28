package com.gthrepwood.allday.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON (de)serialization for WebSocket messages and Save/Restore files. */
object Json {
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
            )
        }
        return array.toString(2)
    }

    fun importTodos(raw: String): List<Todo> {
        val array = JSONArray(raw)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Todo(
                id = o.getString("id"),
                datastore = o.optString("datastore", ""),
                key = o.optString("key", ""),
                text = o.getString("text"),
                done = o.optBoolean("done", false)
            )
        }
    }
}