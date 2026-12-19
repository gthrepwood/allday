package com.gthrepwood.allday.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY created ASC")
    fun observeAll(): Flow<List<Todo>>

    @Query("SELECT * FROM todos ORDER BY created ASC")
    suspend fun getAll(): List<Todo>

    @Query("SELECT * FROM todos WHERE done = 1 AND lower(text) = lower(:text) AND notes = :notes AND emoji = :emoji AND color = :color LIMIT 1")
    suspend fun findMatchingCompleted(text: String, notes: String, emoji: String, color: Int): Todo?

    @Query("SELECT * FROM todos WHERE lower(text) = lower(:text) LIMIT 1")
    suspend fun findByText(text: String): Todo?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(todo: Todo)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(todos: List<Todo>)

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM todos WHERE done = 1")
    suspend fun deleteCompleted()

    @Query("DELETE FROM todos")
    suspend fun clear()
}