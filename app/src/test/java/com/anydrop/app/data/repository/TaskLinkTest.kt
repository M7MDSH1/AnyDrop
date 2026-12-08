package com.anydrop.app.data.repository

import com.anydrop.app.data.repository.DeckSessionRepository.Companion.taskLinkKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TaskLinkTest {

    @Test
    fun theKeyIsPerTaskAndLink_andKeepsNoAddress() {
        val link = "https://example.com/watch?v=1"
        assertEquals(taskLinkKey(7, link), taskLinkKey(7, link))
        assertNotEquals(taskLinkKey(7, link), taskLinkKey(8, link))
        assertNotEquals(taskLinkKey(7, link), taskLinkKey(7, "https://example.com/watch?v=2"))
        assertFalse(taskLinkKey(7, link).contains("example"))
    }
}
