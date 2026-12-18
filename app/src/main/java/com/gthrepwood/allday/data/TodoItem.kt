package com.gthrepwood.allday.data

/** Item-related operations for Todo: comparison, updates, and done-state. All item logic in one place. */
class TodoItem(private val todo: Todo) {

    /** True when all content attributes match the other Todo (id excluded). */
    fun isSameContentAs(other: Todo): Boolean =
        todo.text.equals(other.text, ignoreCase = true) &&
        todo.notes == other.notes &&
        todo.emoji == other.emoji &&
        todo.color == other.color &&
        todo.done == other.done

    /** True when this item is completed. */
    val isDone: Boolean get() = todo.done

    /** Returns a copy with done toggled. */
    fun toggle(): Todo = todo.copy(done = !todo.done)

    /** Returns a copy with updated content attributes. */
    fun update(text: String = todo.text, notes: String = todo.notes, emoji: String = todo.emoji, color: Int = todo.color): Todo =
        todo.copy(text = text, notes = notes, emoji = emoji, color = color)

    companion object {
        /** Finds a completed item matching all content attributes of the given fields. */
        fun findMatchingCompleted(
            todos: List<Todo>,
            text: String,
            notes: String,
            emoji: String,
            color: Int
        ): Todo? =
            todos.firstOrNull {
                it.done &&
                it.text.trim().equals(text.trim(), ignoreCase = true) &&
                it.notes == notes &&
                it.emoji == emoji &&
                it.color == color
            }
    }
}
