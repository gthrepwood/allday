package com.gthrepwood.allday

import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.Todo
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedContentAndSortTest {
    @Test
    fun sortByEmoji_putsUnlabeledItemsFirstThenEmoji() {
        val todos = listOf(
            Todo("1", text = "z", emoji = "🍎"),
            Todo("2", text = "a"),
            Todo("3", text = "b", emoji = "😀")
        )

        assertEquals(listOf("2", "1", "3"), sortTodos(todos, SortOrder.EMOJI).map { it.id })
    }

    @Test
    fun sortByColor_ordersByColorValue() {
        val todos = listOf(
            Todo("1", text = "red", color = 0xFFFF0000.toInt()),
            Todo("2", text = "none", color = 0),
            Todo("3", text = "green", color = 0xFF00FF00.toInt())
        )

        assertEquals(listOf("2", "3", "1"), sortTodos(todos, SortOrder.COLOR).map { it.id })
    }

    @Test
    fun shortSharedText_becomesTaskText() {
        assertEquals(SharedTodo("Read this"), sharedTextToTodo("  Read this  "))
    }

    @Test
    fun longSharedText_becomesNoteWithDatedItemTitle() {
        val longText = "x".repeat(LONG_SHARED_TEXT_LENGTH + 1)
        val result = sharedTextToTodo(longText, Date(0), Locale.US)

        assertEquals("item (01/01/1970)", result?.text)
        assertEquals(longText, result?.notes)
    }

    @Test
    fun blankSharedText_isIgnored() {
        assertNull(sharedTextToTodo(" \n\t "))
    }
}
