package com.gthrepwood.allday.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "todos")
data class Todo(
    @PrimaryKey val id: String,
    val datastore: String = "",
    val key: String = "",
    val text: String = "",
    val done: Boolean = false,
    val created: Long = System.currentTimeMillis(),
    val notes: String = "",
    val emoji: String = "",
    val color: Int = 0,
    val pending: Boolean = false
)