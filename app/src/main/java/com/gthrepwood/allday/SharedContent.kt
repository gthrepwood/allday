package com.gthrepwood.allday

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface SharedContent {
    data class Text(val value: String) : SharedContent
    data class Unsupported(val mimeType: String?) : SharedContent
}

data class SharedTodo(val text: String, val notes: String = "")

const val LONG_SHARED_TEXT_LENGTH = 120

fun sharedTextToTodo(value: String, now: Date = Date(), locale: Locale = Locale.getDefault()): SharedTodo? {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.length <= LONG_SHARED_TEXT_LENGTH) return SharedTodo(text = trimmed)

    val date = SimpleDateFormat("MM/dd/yyyy", locale).format(now)
    return SharedTodo(text = "item ($date)", notes = trimmed)
}
