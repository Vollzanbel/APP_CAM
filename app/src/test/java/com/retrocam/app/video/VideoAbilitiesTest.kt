package com.retrocam.app.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoAbilitiesTest {

    private val simple = VideoAbilities()
    private val phone = VideoAbilities(
        fastest = mapOf(VideoSize.HD to 60, VideoSize.FULL_HD to 60, VideoSize.QUAD_HD to 30, VideoSize.ULTRA_HD to 30),
        held = setOf(30, 60),
        ownPace = true,
        fast = mapOf(VideoSize.HD to setOf(120, 240), VideoSize.FULL_HD to setOf(120, 240)),
        steady = true,
    )

    @Test
    fun `only what the camera can do is offered`() {
        assertEquals(listOf(30), simple.rates)
        assertEquals(listOf(VideoSize.HD, VideoSize.FULL_HD), simple.sizes)
        assertEquals(VideoOrder.RATES, phone.rates)
        assertEquals(listOf(24, 25, 30), phone.rates(VideoSize.ULTRA_HD))
        assertEquals(VideoSize.entries, phone.sizes)
    }

    @Test
    fun `the app looks after the light where the camera would slow down`() {
        assertTrue(phone.needsOwnLight(24))
        assertTrue(phone.needsOwnLight(50))
        assertFalse(phone.needsOwnLight(30))
        assertFalse("a fast session has a program of its own", phone.needsOwnLight(240))
        val fixed = phone.copy(ownPace = false)
        assertEquals("without its own exposure the app cannot hold a pace", listOf(30, 60, 120, 240), fixed.rates)
    }

    @Test
    fun `another size keeps the closest pace`() {
        val slow = VideoOrder(size = VideoSize.FULL_HD, rate = 240, speed = 0.125f)
        val large = phone.withSize(slow, VideoSize.ULTRA_HD)
        assertEquals(VideoSize.ULTRA_HD, large.size)
        assertEquals(30, large.rate)
        assertEquals("slow motion needs more pictures than that", 1f, large.speed)
        assertEquals(24, phone.withSize(VideoOrder(rate = 24), VideoSize.ULTRA_HD).rate)
        assertEquals("a size the camera does not have changes nothing", slow, simple.withSize(slow, VideoSize.ULTRA_HD))
    }

    @Test
    fun `another pace keeps the largest size that is fast enough`() {
        val large = VideoOrder(size = VideoSize.ULTRA_HD, rate = 24)
        assertEquals(VideoSize.FULL_HD, phone.withRate(large, 240).size)
        assertEquals(VideoSize.ULTRA_HD, phone.withRate(large, 30).size)
        assertEquals(VideoSize.HD, phone.withRate(large.copy(size = VideoSize.HD), 60).size)
        assertEquals(large, simple.withRate(large, 240))
    }

    @Test
    fun `a wish that nobody can fulfil becomes the closest thing`() {
        val wish = VideoOrder(size = VideoSize.ULTRA_HD, rate = 240, speed = 0.1f)
        assertEquals(VideoOrder(size = VideoSize.FULL_HD, rate = 240, speed = 0.1f), phone.allowed(wish))
        assertEquals(VideoOrder(size = VideoSize.FULL_HD, rate = 30, speed = 1f), simple.allowed(wish))
        assertEquals(VideoOrder(), phone.allowed(VideoOrder()))
        val nothing = VideoAbilities(fastest = emptyMap(), held = emptySet())
        assertEquals(wish, nothing.allowed(wish))
    }

    @Test
    fun `a pace the camera has refused is not offered again`() {
        val less = phone.without(VideoSize.FULL_HD, 240)
        assertEquals(listOf(24, 25, 30, 50, 60, 120), less.rates(VideoSize.FULL_HD))
        assertTrue("a smaller size may still work", less.supports(VideoSize.HD, 240))
        assertEquals(VideoSize.HD, less.allowed(VideoOrder(rate = 240, speed = 0.125f)).size)
        val none = phone.without(VideoSize.HD, 120)
        assertEquals(listOf(24, 25, 30, 50, 60), none.rates)
        assertTrue(none.fast.isEmpty())
    }
}
