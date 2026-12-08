package com.anydrop.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNameHelperTest {

    @Test
    fun matchesCopyBase_matchesBaseAndNumberedCopies() {
        val base = "My Video [1080p60]"
        assertTrue(FileNameHelper.matchesCopyBase(base, base))
        assertTrue(FileNameHelper.matchesCopyBase("${base}_1", base))
        assertTrue(FileNameHelper.matchesCopyBase("${base}_10", base))
        assertTrue(FileNameHelper.matchesCopyBase("${base}_123", base))
    }

    @Test
    fun matchesCopyBase_rejectsNonCopies() {
        val base = "My Video [1080p60]"
        assertFalse(FileNameHelper.matchesCopyBase("Other Video [1080p60]", base))
        assertFalse(FileNameHelper.matchesCopyBase("${base}_", base))
        assertFalse(FileNameHelper.matchesCopyBase("${base}_x", base))
        assertFalse(FileNameHelper.matchesCopyBase("${base}_1x", base))
        assertFalse(FileNameHelper.matchesCopyBase("My Video [1080p60]_a", base))
        assertFalse(FileNameHelper.matchesCopyBase("", base))
    }

    @Test
    fun nextFreeBase_returnsBaseWhenFree() {
        assertEquals("My Video [720p]", FileNameHelper.nextFreeBase("My Video [720p]", listOf("Other")))
        assertEquals("base", FileNameHelper.nextFreeBase("base", emptyList()))
    }

    @Test
    fun nextFreeBase_countsUpSequentially() {
        val base = "base"
        assertEquals("base_1", FileNameHelper.nextFreeBase(base, listOf(base)))
        assertEquals("base_2", FileNameHelper.nextFreeBase(base, listOf(base, "${base}_1")))
        assertEquals("base_3", FileNameHelper.nextFreeBase(base, listOf(base, "${base}_1", "${base}_2")))
    }

    @Test
    fun nextFreeBase_reusesGaps() {
        val base = "base"
        // _1 was deleted; base is still used.
        assertEquals("base_1", FileNameHelper.nextFreeBase(base, listOf(base, "${base}_2")))
        assertEquals("base_2", FileNameHelper.nextFreeBase(base, listOf(base, "${base}_1", "${base}_3")))
    }

    @Test
    fun nextFreeBase_ignoresUnrelatedNames() {
        val base = "base"
        assertEquals(base, FileNameHelper.nextFreeBase(base, listOf("base_1x", "base_x", "other_1")))
    }

    @Test
    fun cleanName_makesATypedNameSafe() {
        assertEquals("Family trip", FileNameHelper.cleanName("  Family   trip "))
        assertEquals("ab c", FileNameHelper.cleanName("a/b: c?"))
        // The extension the file already has isn't doubled.
        assertEquals("Song", FileNameHelper.cleanName("Song.mp3", "mp3"))
        assertEquals("Song.mp3", FileNameHelper.cleanName("Song.mp3", "m4a"))
        assertEquals("رحلة العائلة", FileNameHelper.cleanName("رحلة العائلة"))
        assertEquals(null, FileNameHelper.cleanName("   "))
        assertEquals(null, FileNameHelper.cleanName("..."))
        assertEquals(120, FileNameHelper.cleanName("x".repeat(300))!!.length)
    }

    @Test
    fun galleryCopies_withAndWithoutAndroidsNumber() {
        assertEquals("Song [48kbps].m4a", FileNameHelper.withoutCopyNumber("Song [48kbps] (1).m4a"))
        assertEquals("Song [48kbps]", FileNameHelper.withoutCopyNumber("Song [48kbps] (12)"))
        assertEquals("Movie (2010) [720p].mp4", FileNameHelper.withoutCopyNumber("Movie (2010) [720p].mp4"))
        assertTrue(FileNameHelper.isGalleryCopyOf("Song [48kbps].m4a", "Song [48kbps].m4a"))
        assertTrue(FileNameHelper.isGalleryCopyOf("Song [48kbps] (1).m4a", "Song [48kbps].m4a"))
        assertTrue(FileNameHelper.isGalleryCopyOf("Song [48kbps] (2).m4a", "Song [48kbps].m4a"))
        assertFalse(FileNameHelper.isGalleryCopyOf("Song [48kbps]_1.m4a", "Song [48kbps].m4a"))
        assertFalse(FileNameHelper.isGalleryCopyOf("Song [48kbps] (1).mp4", "Song [48kbps].m4a"))
        assertFalse(FileNameHelper.isGalleryCopyOf("Song [48kbps] extra (1).m4a", "Song [48kbps].m4a"))
        assertFalse(FileNameHelper.isGalleryCopyOf("Song [48kbps].m4a", "Song [48kbps] (1).m4a"))
    }

    @Test
    fun songTitle_dropsTheVideoNamesExtras() {
        assertEquals("Agent 327", FileNameHelper.songTitle("Agent 327 [480p].mp4"))
        assertEquals("Agent 327", FileNameHelper.songTitle("Agent 327 [480p]_2.mp4"))
        assertEquals("Agent 327", FileNameHelper.songTitle("Agent 327 [480p] (1).mp4"))
        assertEquals("Demo", FileNameHelper.songTitle("Demo [540p].WEBM"))
        // A dot in the title is not an extension; a name with no tag keeps its brackets inside.
        assertEquals("Mr. Brightside", FileNameHelper.songTitle("Mr. Brightside [720p]"))
        assertEquals("Live [Berlin] encore", FileNameHelper.songTitle("Live [Berlin] encore.mp4"))
        assertEquals("[1080p]", FileNameHelper.songTitle("[1080p].mp4"))
        assertEquals("clip", FileNameHelper.songTitle("clip.mov"))
    }
}
