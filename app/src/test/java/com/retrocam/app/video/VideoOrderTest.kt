package com.retrocam.app.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoOrderTest {

    @Test
    fun `the usual shape follows the way the phone is held`() {
        val order = VideoOrder()
        assertEquals(PixelSize(1080, 1920), order.picture(heldUpright = true))
        assertEquals(PixelSize(1920, 1080), order.picture(heldUpright = false))
        assertEquals("9:16", order.shape.label(heldUpright = true))
        assertEquals("16:9", order.shape.label(heldUpright = false))
    }

    @Test
    fun `the shapes of the cinema lie across in both ways of holding`() {
        val order = VideoOrder(shape = VideoShape.SCOPE)
        assertEquals(PixelSize(1920, 804), order.picture(heldUpright = false))
        val upright = order.picture(heldUpright = true)
        assertEquals(1080, upright.width)
        assertTrue("$upright", upright.width > upright.height)
    }

    @Test
    fun `every shape and size gives even numbers that fit into the camera picture`() {
        for (size in VideoSize.entries) for (shape in VideoShape.entries) for (upright in listOf(true, false)) for (bars in listOf(true, false)) {
            val order = VideoOrder(size = size, shape = shape, bars = bars)
            val picture = order.picture(upright)
            val file = order.file(upright)
            val room = if (upright) PixelSize(size.shortSide, size.longSide) else PixelSize(size.longSide, size.shortSide)
            for (length in listOf(picture.width, picture.height, file.width, file.height)) assertEquals("$order $picture $file", 0, length % 2)
            assertTrue("$order $picture", picture.width <= file.width && picture.height <= file.height)
            assertTrue("$order $file", file.width <= room.width && file.height <= room.height)
            val ratio = maxOf(picture.width, picture.height).toFloat() / minOf(picture.width, picture.height)
            assertEquals("$order $picture", shape.ratio, ratio, 0.01f)
        }
    }

    @Test
    fun `bars keep the file at sixteen to nine`() {
        val order = VideoOrder(shape = VideoShape.SCOPE, bars = true)
        assertEquals(PixelSize(1920, 1080), order.file(heldUpright = false))
        assertEquals(PixelSize(1920, 804), order.picture(heldUpright = false))
    }

    @Test
    fun `more pixels and more pictures need more bits, but less than their number`() {
        val usual = VideoOrder().bitRate(false)
        assertEquals(20_000_000, usual)
        val four = VideoOrder(size = VideoSize.ULTRA_HD).bitRate(false)
        assertTrue("$four", four in 50_000_000..60_000_000)
        val quick = VideoOrder(rate = 60).bitRate(false)
        assertTrue("$quick", quick in 30_000_000..34_000_000)
        assertTrue(VideoOrder(codec = VideoCodec.HEVC).bitRate(false) < usual)
        assertEquals(151, VideoOrder().megabytesAMinute(false))
    }

    @Test
    fun `a fast recording needs room for two files`() {
        assertEquals(VideoOrder().megabytesAMinute(true), VideoOrder().roomAMinute(true))
        val slow = VideoOrder(rate = 240, speed = 0.125f)
        // An eighth of a minute is recorded for a minute of video, but with eight times the pictures.
        assertTrue("${slow.megabytesAMinute(true)} ${slow.roomAMinute(true)}", slow.roomAMinute(true) in slow.megabytesAMinute(true) + 50..slow.megabytesAMinute(true) * 3)
        assertTrue(slow.copy(speed = 1f).roomAMinute(true) > 5 * slow.roomAMinute(true))
    }

    @Test
    fun `slow motion shows every picture longer`() {
        val order = VideoOrder(rate = 120, speed = 0.25f)
        assertTrue(order.isFast)
        assertEquals(30, order.playedRate)
        assertEquals(false, order.hasSound)
        val pace = VideoPace(order)
        val places = (0 until 5).map { pace.place(it * 1_000_000_000L / 120) }
        assertEquals(0L, places[0])
        places.zipWithNext { a, b -> assertEquals(33_333_333.0, (b!! - a!!).toDouble(), 10.0) }
    }

    @Test
    fun `a time lapse leaves out most pictures and stays even`() {
        val pace = VideoPace(VideoOrder(speed = 10f))
        val kept = (0 until 300).mapNotNull { pace.place(it * 33_333_333L) }
        assertTrue("${kept.size}", kept.size in 30..43)
        kept.zipWithNext { a, b -> assertTrue("$a $b", b - a in 20_000_000L..40_000_000L) }
    }

    @Test
    fun `an uneven camera loses no picture at its own speed`() {
        val pace = VideoPace(VideoOrder())
        val times = (0 until 60).map { it * 33_333_333L + if (it % 2 == 0) 4_000_000L else 0L }
        assertEquals(60, times.count { pace.place(it) != null })
    }

    @Test
    fun `a camera that is too fast is thinned out`() {
        val pace = VideoPace(VideoOrder(rate = 24))
        val kept = (0 until 60).count { pace.place(it * 16_666_667L) != null }
        assertEquals(30, kept)
        assertNull(pace.place(59 * 16_666_667L))
    }

    @Test
    fun `slow motion is only offered where enough pictures are left`() {
        assertEquals(listOf(1f, 2f, 4f, 8f, 15f, 30f, 60f), VideoSpeeds.forRate(30))
        assertEquals(listOf(0.4f, 0.5f, 1f, 2f, 4f, 8f, 15f, 30f, 60f), VideoSpeeds.forRate(60))
        assertEquals(listOf(0.1f, 0.125f, 0.2f, 0.25f, 0.4f, 0.5f, 1f), VideoSpeeds.forRate(240))
        assertEquals(0.2f, VideoSpeeds.nearest(120, 0.1f))
        assertEquals(1f, VideoSpeeds.nearest(30, 0.5f))
        assertEquals("Lambat 4x", VideoSpeeds.label(0.25f))
        assertEquals("Lambat 2.5x", VideoSpeeds.label(0.4f))
        assertEquals("Cepat 15x", VideoSpeeds.label(15f))
        assertEquals("Asli", VideoSpeeds.label(1f))
    }

    @Test
    fun `half a turn of the shutter is half the time of a picture`() {
        assertEquals(1_000_000_000L / 48, ShutterAngle.time(180f, 24))
        assertEquals(180f, ShutterAngle.angle(1_000_000_000L / 48, 24), 0.01f)
        assertEquals(360f, ShutterAngle.angle(1_000_000_000L / 60, 60), 0.01f)
    }

    @Test
    fun `an encoder that refuses is asked for less and less`() {
        val order = PictureOrder(PixelSize(3840, 2160), 60, 60_000_000, VideoCodec.HEVC)
        val asked = PictureEncoder.simpler(order)
        assertEquals(order, asked.first())
        assertEquals(VideoCodec.H264, asked[1].codec)
        assertEquals(order.size, asked[1].size)
        assertTrue(asked[1].bitRate > order.bitRate)
        assertEquals(listOf(2160, 1440, 960, 640), asked.drop(1).map { it.size.height })
        for (one in asked) assertTrue("$one", one.size.width % 2 == 0 && one.size.height % 2 == 0)
    }
}
