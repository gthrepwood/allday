package com.gthrepwood.allday

sealed interface SharedContent {
    data class Text(val value: String) : SharedContent
    data class Unsupported(val mimeType: String?) : SharedContent
}

data class SharedTodo(val text: String, val notes: String = "")

const val LONG_SHARED_TEXT_LENGTH = 120
const val SHARED_TEXT_PREVIEW_LENGTH = 25

fun sharedTextToTodo(value: String): SharedTodo? {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.length <= LONG_SHARED_TEXT_LENGTH) return SharedTodo(text = trimmed)
    return SharedTodo(text = trimmed.take(SHARED_TEXT_PREVIEW_LENGTH), notes = trimmed)
}
