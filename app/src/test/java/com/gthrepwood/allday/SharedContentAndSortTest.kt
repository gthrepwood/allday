package com.gthrepwood.allday

import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.Todo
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

        assertEquals(listOf("2", "1", "3"), sortTodos(todos, SortOrder.EMOJI, ascending = true).map { it.id })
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
    fun sortByName_descending() {
        val todos = listOf(
            Todo("1", text = "b"),
            Todo("2", text = "a"),
            Todo("3", text = "c")
        )

        assertEquals(listOf("3", "1", "2"), sortTodos(todos, SortOrder.NAME, ascending = false).map { it.id })
    }

    @Test
    fun sortByAddedAt_descending() {
        val todos = listOf(
            Todo("1", text = "a", created = 0),
            Todo("2", text = "b", created = 1000),
            Todo("3", text = "c", created = 500)
        )

        assertEquals(listOf("2", "3", "1"), sortTodos(todos, SortOrder.ADDED_AT, ascending = false).map { it.id })
    }

    @Test
    fun shortSharedText_becomesTaskText() {
        assertEquals(SharedTodo("Read this"), sharedTextToTodo("  Read this  "))
    }

    @Test
    fun longSharedText_becomesNoteWithPreviewTitle() {
        val longText = "x".repeat(LONG_SHARED_TEXT_LENGTH + 1)
        val result = sharedTextToTodo(longText)

        assertEquals(longText.take(SHARED_TEXT_PREVIEW_LENGTH), result?.text)
        assertEquals(longText, result?.notes)
    }

    @Test
    fun blankSharedText_isIgnored() {
        assertNull(sharedTextToTodo(" \n\t "))
    }
}
