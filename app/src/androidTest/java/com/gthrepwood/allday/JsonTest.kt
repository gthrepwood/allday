package com.gthrepwood.allday

import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.Todo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonTest {

    @Test
    fun export_then_import_roundTrips() {
        val todos = listOf(
            Todo("1", text = "open", done = false),
            Todo("2", text = "done", done = true)
        )
        val restored = Json.importTodos(Json.export(todos))
        assertEquals(listOf("1", "2"), restored.map { it.id })
        assertEquals(listOf("open", "done"), restored.map { it.text })
        assertEquals(listOf(false, true), restored.map { it.done })
    }

    @Test
    fun import_emptyArray_returnsEmpty() {
        assertTrue(Json.importTodos("[]").isEmpty())
    }

    @Test
    fun export_then_import_roundTripsAllFields() {
        val todos = listOf(
            Todo("1", notes = "jegy", emoji = "😀", color = 0xFFE57373.toInt(), done = true),
            Todo("2", text = "open", emoji = "😎", color = 0xFF80CBC4.toInt())
        )
        val restored = Json.importTodos(Json.export(todos))
        assertEquals(listOf("1", "2"), restored.map { it.id })
        assertEquals(listOf("jegy", ""), restored.map { it.notes })
        assertEquals(listOf("😀", "😎"), restored.map { it.emoji })
        assertEquals(listOf(0xFFE57373.toInt(), 0xFF80CBC4.toInt()), restored.map { it.color })
        assertEquals(listOf(true, false), restored.map { it.done })
    }
}