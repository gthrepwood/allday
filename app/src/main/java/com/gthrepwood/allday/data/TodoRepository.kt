package com.gthrepwood.allday.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** Thin data boundary over the Room DAO. */
class TodoRepository(context: Context) {
    private val dao = AppDatabase.get(context).todoDao()

    val todos: Flow<List<Todo>> = dao.observeAll()

    suspend fun upsert(todo: Todo) = dao.upsert(todo)
    suspend fun delete(id: String) = dao.delete(id)
    suspend fun deleteCompleted() = dao.deleteCompleted()
    suspend fun replaceAll(todos: List<Todo>) {
        dao.clear()
        dao.upsertAll(todos)
    }
}