package com.gthrepwood.allday.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Thin data boundary over the Room DAO. */
class TodoRepository(context: Context) {
    private val dao = AppDatabase.get(context).todoDao()

    val todos: Flow<List<Todo>> = dao.observeAll()

    /** Number of locally-written todos still awaiting successful server replay. */
    val pendingCount: Flow<Int> = todos.map { it.count { it.pending } }

    suspend fun upsert(todo: Todo) = dao.upsert(todo)

    /** Finds a completed item matching all content attributes, or null. */
    suspend fun findMatchingCompleted(text: String, notes: String, emoji: String, color: Int): Todo? =
        dao.findMatchingCompleted(text, notes, emoji, color)
    /** Finds any existing todo by text (case-insensitive), or null. */
    suspend fun findByText(text: String): Todo? = dao.findByText(text)
    suspend fun delete(id: String) = dao.delete(id)
    suspend fun deleteCompleted() = dao.deleteCompleted()
    suspend fun replaceAll(todos: List<Todo>) {
        dao.clear()
        dao.upsertAll(todos)
    }

    /** Merges server items into the local cache without clearing local-only entries. */
    suspend fun merge(todos: List<Todo>) {
        dao.upsertAll(todos)
    }
}