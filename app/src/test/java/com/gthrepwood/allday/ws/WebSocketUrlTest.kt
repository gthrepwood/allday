package com.gthrepwood.allday.ws

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebSocketUrlTest {
    @Test
    fun convertsHttpUrlAndEncodesToken() {
        assertEquals(
            "ws://example.test/api/getdatastorews?token=a%2Bb%2Fc%3D%3F",
            apiCollectionWsUrl("http://example.test/api/", "a+b/c=?")
        )
    }

    @Test
    fun removesWhitespaceAndPreservesSecureScheme() {
        assertEquals(
            "wss://example.test/getdatastorews?token=token%20with%20space",
            apiCollectionWsUrl("  https://example.test/  ", "token with space")
        )
    }

    @Test
    fun rejectsUnsupportedScheme() {
        assertNull(apiCollectionWsUrl("ftp://example.test", "token"))
    }
}
