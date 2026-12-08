package com.anydrop.app.data.repository

import com.anydrop.app.data.repository.DeckSessionRepository.Companion.openedLinkKey
import com.anydrop.app.data.repository.DeckSessionRepository.Companion.withOpenedLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class OpenedLinksTest {

    @Test
    fun theKeyIsPerTask_andKeepsNoAddress() {
        val link = "https://example.com/watch?v=1"
        assertEquals(openedLinkKey(7, link), openedLinkKey(7, link))
        assertNotEquals(openedLinkKey(7, link), openedLinkKey(8, link))
        assertNotEquals(openedLinkKey(7, link), openedLinkKey(7, "https://example.com/watch?v=2"))
        assertFalse(openedLinkKey(7, link).contains("example"))
    }

    @Test
    fun aLinkOpenedAgainMovesToTheEnd_andTheOldestGoPastTwenty() {
        assertEquals(listOf("1:b", "1:a"), withOpenedLink(listOf("1:a", "1:b"), "1:a"))
        val full = (1..20).map { "1:$it" }
        val next = withOpenedLink(full, "2:x")
        assertEquals(20, next.size)
        assertEquals("1:2", next.first())
        assertEquals("2:x", next.last())
    }
}
