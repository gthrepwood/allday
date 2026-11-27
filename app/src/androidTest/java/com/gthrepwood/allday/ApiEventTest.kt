package com.gthrepwood.allday

import com.gthrepwood.allday.ws.ApiEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiEventTest {

    @Test
    fun parses_addEvent() {
        val event = ApiEvent.fromJson(
            """{"action":"add","datastore":"todo","key":"1","value":"{\"text\":\"a\",\"done\":false}","id":"x"}"""
        )
        assertEquals("add", event.action)
        assertEquals("todo", event.datastore)
        assertEquals("1", event.key)
        assertEquals("x", event.id)
    }

    @Test
    fun parses_deleteEvent() {
        val event = ApiEvent.fromJson(
            """{"action":"delete","datastore":"todo","key":"1","id":"x"}"""
        )
        assertEquals("delete", event.action)
        assertEquals("1", event.key)
    }
}