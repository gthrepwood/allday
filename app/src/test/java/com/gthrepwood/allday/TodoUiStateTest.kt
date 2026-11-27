package com.gthrepwood.allday

import com.gthrepwood.allday.data.Todo
import org.junit.Assert.assertEquals
import org.junit.Test

class TodoUiStateTest {

    private val items = listOf(
        Todo("1", "open", done = false),
        Todo("2", "done", done = true)
    )

    @Test
    fun visibleTodos_withShowCompleted_returnsAll() {
        assertEquals(2, visibleTodos(items, showCompleted = true).size)
    }

    @Test
    fun visibleTodos_withoutShowCompleted_hidesDone() {
        val visible = visibleTodos(items, showCompleted = false)
        assertEquals(1, visible.size)
        assertEquals("1", visible.single().id)
    }
}