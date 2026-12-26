package com.retrocam.app.effects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameWatchTest {

    private val gap = 1_000_000_000L / 60

    @Test
    fun `an even stream misses nothing`() {
        val watch = FrameWatch(60)
        for (i in 0 until 200) watch.arrived(i * gap + (i % 3) * 2_000_000L)
        assertEquals(0, watch.missed)
        assertFalse(watch.isBehind)
    }

    @Test
    fun `gaps are counted, and the screen rests until things run well again`() {
        val watch = FrameWatch(60)
        watch.arrived(0L)
        watch.arrived(gap * 3)
        assertEquals(2, watch.missed)
        assertTrue(watch.isBehind)
        for (i in 4 until 300) watch.arrived(gap * i)
        assertEquals(2, watch.missed)
        assertFalse(watch.isBehind)
    }

    @Test
    fun `a long rest of the camera is no fault of the phone`() {
        val watch = FrameWatch(60)
        watch.arrived(0L)
        watch.arrived(gap * 200)
        assertEquals(0, watch.missed)
    }

    @Test
    fun `without a known pace nothing is counted`() {
        val watch = FrameWatch(0)
        watch.arrived(0L)
        watch.arrived(gap * 9)
        assertEquals(0, watch.missed)
    }
}
