package com.retrocam.app.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSetupTest {

    private val second = 1_000_000_000L

    @Test
    fun `a setup comes back the way it was kept`() {
        val setup = VideoSetup(VideoOrder(size = VideoSize.ULTRA_HD, rate = 25, shape = VideoShape.SCOPE, bars = true, codec = VideoCodec.HEVC), SoundSettings(gain = 6, lowCut = true), angle = 90f)
        assertEquals(setup, VideoSetup.decode(setup.encode()))
        assertEquals(VideoSetup.PRO, VideoSetup.decode(VideoSetup.PRO.encode()))
    }

    @Test
    fun `what a later version has written does no harm`() {
        assertNull(VideoSetup.decode(null))
        assertNull(VideoSetup.decode("rusak"))
        val strange = VideoSetup.decode("""{"order":{"size":"8000","rate":60,"baru":1},"sound":{"gain":3},"lain":true}""")
        assertEquals(VideoSetup(VideoOrder(rate = 60), SoundSettings(gain = 3)), strange)
    }

    @Test
    fun `the counter reads like the one of a camera`() {
        assertEquals("0:00", VideoWords.clock(-5))
        assertEquals("0:07", VideoWords.clock(7 * second + 999_999_999))
        assertEquals("12:30", VideoWords.clock(750 * second))
        assertEquals("1:02:09", VideoWords.clock(3729 * second))
    }

    @Test
    fun `the free room is told in minutes and hours`() {
        val minute = 150_000_000L
        assertEquals("42 menit", VideoWords.room(42 * minute + 1, 150))
        assertEquals("5 jam", VideoWords.room(300 * minute, 150))
        assertEquals("kurang dari 1 menit", VideoWords.room(minute / 2, 150))
        assertNull("nobody has to think about it", VideoWords.room(900 * minute, 150))
    }

    @Test
    fun `the message after a recording names what went differently`() {
        val order = VideoOrder()
        assertEquals("Video tersimpan", VideoWords.saved(order, 10 * second, missed = 4, lostSound = false, smaller = null))
        assertTrue(VideoWords.saved(order, 10 * second, missed = 20, lostSound = false, smaller = null).contains("melewatkan"))
        assertEquals("a few in a long video are nothing", "Video tersimpan", VideoWords.saved(order, 600 * second, missed = 20, lostSound = false, smaller = null))
        assertTrue(VideoWords.saved(order, 10 * second, missed = 0, lostSound = true, smaller = null).startsWith("Video tersimpan tanpa suara"))
        assertTrue(VideoWords.saved(order, 10 * second, missed = 0, lostSound = false, smaller = PixelSize(1280, 720)).contains("1280 x 720"))
    }

    @Test
    fun `the darkroom says how far it is`() {
        assertEquals("Mengembangkan video 42%", VideoWords.developing(0.429f, waiting = 0))
        assertEquals("Mengembangkan video 0%, 2 lagi menunggu", VideoWords.developing(0f, waiting = 2))
        assertTrue(VideoWords.refused(VideoSize.FULL_HD, 240, 60).run { contains("240 FPS 1080p") && contains("60 FPS") })
    }
}
