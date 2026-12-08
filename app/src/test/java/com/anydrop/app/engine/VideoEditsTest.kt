package com.anydrop.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditsTest {

    private val landscape720 = VideoInfo(1280, 720, 30_000, hasSound = true)

    @Test
    fun cropSize_cutsFromTheMiddleToTheShape() {
        assertEquals(1280f to 720f, VideoEdits.cropSize(1280f, 720f, null))
        assertEquals(720f to 720f, VideoEdits.cropSize(1280f, 720f, 1f))
        assertEquals(720f to 1280f, VideoEdits.cropSize(720f, 1280f, 9f / 16f))
        assertEquals(1280f to 720f, VideoEdits.cropSize(1280f, 720f, 16f / 9f))
    }

    @Test
    fun outputSize_turnsThenCutsThenShrinks() {
        assertEquals(1280 to 720, VideoEdits.outputSize(1280, 720, VideoEdit()))
        assertEquals(720 to 1280, VideoEdits.outputSize(1280, 720, VideoEdit(rotation = 270)))
        assertEquals(360 to 360, VideoEdits.outputSize(640, 360, VideoEdit(rotation = 90, aspect = 1f)))
        assertEquals(854 to 480, VideoEdits.outputSize(1280, 720, VideoEdit(shortSide = 480)))
    }

    @Test
    fun outputSize_neverGrowsAndStaysEven() {
        assertEquals(1280 to 720, VideoEdits.outputSize(1280, 720, VideoEdit(shortSide = 1080)))
        assertEquals(406 to 720, VideoEdits.outputSize(1280, 720, VideoEdit(aspect = 9f / 16f)))
    }

    @Test
    fun compressPlan_splitsTheBudget() {
        assertEquals(VideoEdits.Plan(3_797_333, 128_000, 720), VideoEdits.compressPlan(16_000_000, landscape720))
        assertEquals(VideoEdits.Plan(2_325_333, 128_000, 720), VideoEdits.compressPlan(10_000_000, landscape720))
        // No sound: all of it goes to the picture.
        assertEquals(
            VideoEdits.Plan(2_453_333, 0, 720),
            VideoEdits.compressPlan(10_000_000, landscape720.copy(hasSound = false))
        )
    }

    @Test
    fun compressPlan_longVideosGetASmallerPictureOrNone() {
        val fiveMinutes1080 = VideoInfo(1920, 1080, 300_000, hasSound = true)
        assertEquals(VideoEdits.Plan(328_533, 64_000, 360), VideoEdits.compressPlan(16_000_000, fiveMinutes1080))
        assertNull(VideoEdits.compressPlan(16_000_000, fiveMinutes1080.copy(durationMs = 600_000)))
        assertNull(VideoEdits.compressPlan(16_000_000, fiveMinutes1080.copy(durationMs = 0)))
    }

    @Test
    fun compressPlan_keepsTheVideosOwnSizeWhenThereIsRoom() {
        val tiktok = VideoInfo(576, 1024, 30_000, hasSound = true)
        assertEquals(576, VideoEdits.compressPlan(10_000_000, tiktok)?.shortSide)
        assertEquals(480, VideoEdits.compressPlan(10_000_000, tiktok.copy(durationMs = 60_000))?.shortSide)
        assertEquals(1080, VideoEdits.compressPlan(16_000_000, VideoInfo(2560, 1440, 30_000, true))?.shortSide)
        assertEquals(200, VideoEdits.compressPlan(10_000_000, VideoInfo(356, 200, 30_000, true))?.shortSide)
    }

    @Test
    fun lowered_asksLessAndOneSizeSmaller() {
        val again = VideoEdits.lowered(VideoEdits.Plan(2_325_333, 128_000, 720), 10_000_000, 11_354_429)
        assertTrue(again.videoBitrate in 1_880_000..1_890_000)
        assertEquals(480, again.shortSide)
        assertEquals(128_000, again.audioBitrate)
        assertEquals(480, VideoEdits.lowered(VideoEdits.Plan(1_000_000, 64_000, 576), 1, 2).shortSide)
        assertEquals(240, VideoEdits.lowered(VideoEdits.Plan(200_000, 64_000, 240), 1, 2).shortSide)
    }
}
