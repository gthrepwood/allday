package com.example.todo

import com.example.todo.ws.Action
import com.example.todo.ws.WsMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class WsMessageTest {

    @Test
    fun toJson_then_fromJson_roundTrips() {
        val message = WsMessage("id1", "hello", done = true, Action.UPDATE)
        assertEquals(message, WsMessage.fromJson(message.toJson()))
    }

    @Test
    fun parses_lowercase_action() {
        val message = WsMessage.fromJson(
            """{"id":"x","text":"t","done":false,"action":"delete"}"""
        )
        assertEquals(Action.DELETE, message.action)
        assertEquals("x", message.id)
    }
}