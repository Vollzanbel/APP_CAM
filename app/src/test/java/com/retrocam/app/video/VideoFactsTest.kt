package com.retrocam.app.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFactsTest {

    private val second = 1_000_000L

    @Test
    fun `a video that stands stays upright`() {
        val facts = VideoFacts(PixelSize(1920, 1080), rotation = 90, lengthUs = 5 * second, rate = 30, hasSound = true)
        assertEquals(PixelSize(1080, 1920), facts.shown)
        assertTrue(facts.isUpright)
        assertEquals(VideoOrder(size = VideoSize.FULL_HD, rate = 30, shape = VideoShape.WIDE, steady = false), facts.order)
        assertEquals("nothing is cut off", facts.shown, facts.order.picture(facts.isUpright))
    }

    @Test
    fun `the shape of a video is recognised`() {
        fun shape(width: Int, height: Int) = VideoFacts(PixelSize(width, height)).order.shape
        assertEquals(VideoShape.WIDE, shape(3840, 2160))
        assertEquals(VideoShape.SCOPE, shape(1920, 804))
        assertEquals(VideoShape.SERIES, shape(1920, 960))
        assertEquals(VideoShape.CLASSIC, shape(1440, 1080))
        assertEquals(VideoShape.FEED, shape(1080, 1350))
        assertEquals(VideoShape.SQUARE, shape(1080, 1080))
        assertEquals("the cinema lies across, so a slim video that stands is no match for it", VideoShape.WIDE, shape(886, 1920))
    }

    @Test
    fun `nothing becomes larger than it was`() {
        fun sizes(width: Int, height: Int) = VideoFacts(PixelSize(width, height)).abilities.sizes
        assertEquals(VideoSize.entries, sizes(3840, 2160))
        assertEquals(listOf(VideoSize.HD, VideoSize.FULL_HD), sizes(1920, 1080))
        assertEquals("a cinema shape has as many columns", listOf(VideoSize.HD, VideoSize.FULL_HD), sizes(1920, 804))
        assertEquals("some encoders cut off a few rows", listOf(VideoSize.HD, VideoSize.FULL_HD), sizes(1072, 1904))
        assertEquals("the smallest size is always there", listOf(VideoSize.HD), sizes(640, 480))
    }

    @Test
    fun `the pace of a finished video is given`() {
        val odd = VideoFacts(PixelSize(1280, 720), rate = 27).abilities
        assertEquals(listOf(27), odd.rates)
        assertEquals(27, odd.allowed(VideoOrder(rate = 24)).rate)
        assertEquals("too few pictures to slow it down", 1f, odd.allowed(VideoOrder(rate = 24, speed = 0.5f)).speed)
        assertEquals(8f, odd.allowed(VideoOrder(speed = 8f)).speed)
        assertFalse(odd.needsOwnLight(27))
    }

    @Test
    fun `a video with many pictures can still become a slow motion`() {
        val quick = VideoFacts(PixelSize(1920, 1080), rate = 240)
        assertEquals(listOf(240), quick.abilities.rates)
        assertEquals(0.1f, quick.abilities.allowed(quick.order.copy(speed = 0.1f)).speed)
        assertEquals(240, quick.order.rate)
        assertEquals(1f, quick.order.speed)
    }

    @Test
    fun `the ends of a part never meet`() {
        val whole = 10 * second
        val part = ClipPart(0L, whole)
        assertEquals(ClipPart(2 * second, whole), part.startingAt(2 * second))
        assertEquals(ClipPart(whole - ClipPart.LEAST, whole), part.startingAt(12 * second))
        assertEquals(ClipPart(0L, ClipPart.LEAST), part.endingAt(0L, whole))
        assertEquals(part, part.startingAt(-second).endingAt(20 * second, whole))
        assertEquals(6 * second, part.startingAt(2 * second).endingAt(8 * second, whole).length)
        val short = ClipPart(0L, 300_000L)
        assertEquals("too short to be cut", short, short.startingAt(200_000L).endingAt(100_000L, 300_000L))
    }

    @Test
    fun `the result of an edit is told before it is made`() {
        val order = VideoOrder()
        assertEquals("Hasil 0:10, sekitar 26 MB", VideoWords.result(ClipPart(second, 11 * second), order, heldUpright = false))
        assertEquals("slowed down it lasts four times as long", "Hasil 0:40", VideoWords.result(ClipPart(0L, 10 * second), order.copy(rate = 120, speed = 0.25f), heldUpright = false).substringBefore(','))
        assertEquals("0:02,4", VideoWords.place(2_450_000L))
        assertEquals("0:00,0", VideoWords.place(-1L))
        assertEquals("1080p, 24 FPS, 2.39:1", VideoWords.kind(VideoOrder(rate = 24, shape = VideoShape.SCOPE)))
        assertEquals("1080p, 30 FPS, 16:9, Lambat 4x", VideoWords.kind(VideoOrder(rate = 120, speed = 0.25f)))
    }
}
