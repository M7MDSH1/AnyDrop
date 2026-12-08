package com.anydrop.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WhatsAppStatusesTest {

    private val statuses = "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses"
    private val oldStatuses = "primary:WhatsApp/Media/.Statuses"

    @Test
    fun statusesFolder_takesTheStatusesFolderItself() {
        assertEquals(statuses, WhatsAppStatuses.statusesFolder(statuses) { false })
    }

    @Test
    fun statusesFolder_findsItInsideAPickedWhatsAppFolder() {
        val exists = setOf(statuses, oldStatuses)::contains
        assertEquals(statuses, WhatsAppStatuses.statusesFolder("primary:Android/media/com.whatsapp", exists))
        assertEquals(statuses, WhatsAppStatuses.statusesFolder("primary:Android/media/com.whatsapp/WhatsApp/Media/", exists))
        assertEquals(oldStatuses, WhatsAppStatuses.statusesFolder("primary:WhatsApp", exists))
        // The whole storage (older Android lets it be picked): the newer place first.
        assertEquals(statuses, WhatsAppStatuses.statusesFolder("primary:", exists))
        assertEquals(oldStatuses, WhatsAppStatuses.statusesFolder("primary:", setOf(oldStatuses)::contains))
    }

    @Test
    fun statusesFolder_rejectsOtherFolders() {
        val exists = setOf(statuses)::contains
        assertNull(WhatsAppStatuses.statusesFolder("primary:DCIM", exists))
        assertNull(WhatsAppStatuses.statusesFolder("primary:WhatsApp Business", exists))
        // A WhatsApp folder without statuses in it.
        assertNull(WhatsAppStatuses.statusesFolder("primary:Android/media/com.whatsapp", { false }))
    }

    @Test
    fun isStatusMedia_onlyPhotosAndVideos() {
        assertTrue(WhatsAppStatuses.isStatusMedia("image/jpeg"))
        assertTrue(WhatsAppStatuses.isStatusMedia("video/mp4"))
        assertFalse(WhatsAppStatuses.isStatusMedia("text/plain"))
        assertFalse(WhatsAppStatuses.isStatusMedia("application/octet-stream"))
        assertFalse(WhatsAppStatuses.isStatusMedia(null))
    }

    @Test
    fun savedName_isWhenTheStatusCame() {
        val time = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 8, 7, 30, 5) }.timeInMillis
        assertEquals("WhatsApp status 2026-12-08 07.30.05", WhatsAppStatuses.savedName(time))
    }
}
