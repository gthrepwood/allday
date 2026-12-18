package com.gthrepwood.allday.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoItemTest {

    private fun todo(
        id: String = "1",
        text: String = "Buy milk",
        done: Boolean = false,
        notes: String = "",
        emoji: String = "",
        color: Int = 0
    ) = Todo(id, text = text, done = done, notes = notes, emoji = emoji, color = color)

    @Test
    fun isSameContentAs_sameAttributes_returnsTrue() {
        val a = todo(text = "Buy milk", notes = "jegy", emoji = "🛒", color = 0xFFE57373.toInt())
        val b = Todo("2", text = "Buy milk", done = false, notes = "jegy", emoji = "🛒", color = 0xFFE57373.toInt())
        assertTrue(TodoItem(a).isSameContentAs(b))
    }

    @Test
    fun isSameContentAs_differentText_returnsFalse() {
        val a = todo(text = "Buy milk")
        val b = Todo("2", text = "Buy bread")
        assertFalse(TodoItem(a).isSameContentAs(b))
    }

    @Test
    fun isSameContentAs_differentNotes_returnsFalse() {
        val a = todo(notes = "jegy")
        val b = Todo("2", notes = "")
        assertFalse(TodoItem(a).isSameContentAs(b))
    }

    @Test
    fun isSameContentAs_differentEmoji_returnsFalse() {
        val a = todo(emoji = "🛒")
        val b = Todo("2", emoji = "🍎")
        assertFalse(TodoItem(a).isSameContentAs(b))
    }

    @Test
    fun isSameContentAs_differentColor_returnsFalse() {
        val a = todo(color = 0xFFE57373.toInt())
        val b = Todo("2", color = 0xFF80CBC4.toInt())
        assertFalse(TodoItem(a).isSameContentAs(b))
    }

    @Test
    fun isSameContentAs_differentDone_returnsFalse() {
        val a = todo(done = false)
        val b = Todo("2", done = true)
        assertFalse(TodoItem(a).isSameContentAs(b))
    }

    @Test
    fun isSameContentAs_idIgnored() {
        val a = todo(id = "1", text = "Buy milk")
        val b = Todo("2", text = "Buy milk")
        assertTrue(TodoItem(a).isSameContentAs(b))
    }

    @Test
    fun isDone_completedItem_returnsTrue() {
        assertTrue(TodoItem(todo(done = true)).isDone)
    }

    @Test
    fun isDone_openItem_returnsFalse() {
        assertFalse(TodoItem(todo(done = false)).isDone)
    }

    @Test
    fun toggle_returnsInvertedDone() {
        val open = todo(done = false)
        val toggled = TodoItem(open).toggle()
        assertEquals(true, toggled.done)
        assertEquals("1", toggled.id)
        assertEquals("Buy milk", toggled.text)

        val done = todo(done = true)
        val toggledBack = TodoItem(done).toggle()
        assertEquals(false, toggledBack.done)
    }

    @Test
    fun update_returnsCopyWithNewAttributes() {
        val original = todo(text = "Buy milk", notes = "", emoji = "", color = 0)
        val updated = TodoItem(original).update(
            text = "Buy bread",
            notes = "jegy",
            emoji = "🍎",
            color = 0xFFE57373.toInt()
        )
        assertEquals("Buy bread", updated.text)
        assertEquals("jegy", updated.notes)
        assertEquals("🍎", updated.emoji)
        assertEquals(0xFFE57373.toInt(), updated.color)
        assertEquals("1", updated.id)
        assertEquals(false, updated.done)
    }

    @Test
    fun findMatchingCompleted_matchingCompletedItem_returnsIt() {
        val completed = Todo("1", text = "Buy milk", done = true, notes = "jegy", emoji = "🛒", color = 0xFFE57373.toInt())
        val open = Todo("2", text = "Buy milk", done = false, notes = "jegy", emoji = "🛒", color = 0xFFE57373.toInt())
        val list = listOf(completed, open)

        val found = TodoItem.findMatchingCompleted(list, "Buy milk", "jegy", "🛒", 0xFFE57373.toInt())
        assertNotNull(found)
        assertEquals("1", found?.id)
    }

    @Test
    fun findMatchingCompleted_openItemWithSameAttributes_returnsNull() {
        val open = Todo("1", text = "Buy milk", done = false, notes = "jegy", emoji = "🛒", color = 0xFFE57373.toInt())
        val list = listOf(open)

        val found = TodoItem.findMatchingCompleted(list, "Buy milk", "jegy", "🛒", 0xFFE57373.toInt())
        assertNull(found)
    }

    @Test
    fun findMatchingCompleted_differentText_returnsNull() {
        val completed = Todo("1", text = "Buy milk", done = true)
        val list = listOf(completed)

        val found = TodoItem.findMatchingCompleted(list, "Buy bread", "", "", 0)
        assertNull(found)
    }

    @Test
    fun findMatchingCompleted_emptyList_returnsNull() {
        val found = TodoItem.findMatchingCompleted(emptyList(), "Buy milk", "", "", 0)
        assertNull(found)
    }
}
