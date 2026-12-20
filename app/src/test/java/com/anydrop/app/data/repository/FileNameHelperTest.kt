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
        // The limit is in bytes: 120 Japanese letters would be 360.
        assertEquals("山".repeat(63), FileNameHelper.cleanName("山".repeat(120)))
    }

    // A file name holds 255 bytes of UTF-8: a Japanese letter is 3 of them, an emoji 4 (and 2 chars).

    @Test
    fun takeWhole_neverCutsAnEmojiInHalf() {
        assertEquals("abc", FileNameHelper.takeWhole("abc", 5))
        assertEquals("ab", FileNameHelper.takeWhole("ab😀cd", 3))
        assertEquals("ab😀", FileNameHelper.takeWhole("ab😀cd", 4))
        assertEquals("", FileNameHelper.takeWhole("😀", 1))
    }

    @Test
    fun fitBytes_cutsByBytesBetweenCharacters() {
        // What fits comes back as it is.
        assertEquals("x".repeat(190), FileNameHelper.fitBytes("x".repeat(190)))
        assertEquals("山".repeat(63), FileNameHelper.fitBytes("山".repeat(100)))
        assertEquals("😀".repeat(47), FileNameHelper.fitBytes("😀".repeat(60)))
        assertEquals("a".repeat(188), FileNameHelper.fitBytes("a".repeat(188) + "😀"))
        assertEquals("a".repeat(189), FileNameHelper.fitBytes("a".repeat(189) + " b"))
    }

    @Test
    fun titleForFile_keepsATitleThatFitsAsItWas() {
        assertEquals("My Video", FileNameHelper.titleForFile("  My   Video "))
        assertEquals("ab c", FileNameHelper.titleForFile("a/b: c?"))
        assertEquals("x".repeat(100), FileNameHelper.titleForFile("x".repeat(300)))
        // 100 Arabic characters (the old cut) are under 190 bytes: files saved before still match.
        val arabic = "رحلة جميلة ".repeat(10)
        assertEquals(arabic.take(100), FileNameHelper.titleForFile(arabic))
    }

    @Test
    fun titleForFile_cutsALongTitleByBytes() {
        // 100 Japanese letters passed the old cut at 300 bytes, and no file could be made.
        val title = FileNameHelper.titleForFile("a" + "山".repeat(120))
        assertEquals("a" + "山".repeat(63), title)
        // Room is left for the longest things a download puts around the title.
        val clip = "$title [2160p60clip1h02m03to1h05m10]_12.mp4"
        listOf(
            "$clip.part", "$clip.meta.json", ".pending-1234567890-$clip",
            "$title [1080p60]_12.fhls-1234.mp4.part-Frag1234.part"
        ).forEach { assertTrue(it, it.toByteArray().size <= 255) }
    }

    @Test
    fun titleForFile_leavesNoHalfEmoji() {
        // The 100-character cut would land inside the emoji.
        assertEquals("x".repeat(99), FileNameHelper.titleForFile("x".repeat(99) + "😀 and more"))
        assertEquals("a" + "😀".repeat(47), FileNameHelper.titleForFile("a" + "😀".repeat(60)))
        // A half that came with the title (a page's own cut) is dropped: yt-dlp would write "?" for it.
        assertEquals("ab", FileNameHelper.titleForFile("a\uD83Db"))
        assertEquals("ab", FileNameHelper.titleForFile("a\uDE00b"))
        assertEquals("a😀b", FileNameHelper.titleForFile("a😀b"))
    }

    @Test
    fun creatable_shortensANameAndroidCannotCreate() {
        assertEquals("My Video [720p]_2.mp4", FileNameHelper.creatable("My Video [720p]_2.mp4"))
        // Saved by 2.6.0 or older: 90 Japanese letters and "…" passed the 100-character cut at 273 bytes.
        val old = "山".repeat(90) + "… [720p]"
        assertEquals("山".repeat(63) + " [720p].mp4", FileNameHelper.creatable("$old.mp4"))
        assertEquals("山".repeat(63) + " [720p]_2.mp4", FileNameHelper.creatable("${old}_2.mp4"))
        // Long, yet Android could create it: left alone, its unfinished file may be waiting.
        val fine = "山".repeat(75) + " [720p].mp4"
        assertEquals(fine, FileNameHelper.creatable(fine))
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
