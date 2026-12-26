package com.retrocam.app.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingClockTest {

    @Test
    fun `time runs from the start`() {
        val clock = RecordingClock(1_000L)
        assertNull(clock.place(999L))
        assertEquals(0L, clock.place(1_000L))
        assertEquals(500L, clock.place(1_500L))
        assertEquals(500L, clock.length(1_500L))
        assertEquals(0L, clock.length(200L))
    }

    @Test
    fun `a pause leaves no gap in the video`() {
        val clock = RecordingClock(0L)
        clock.pause(100L)
        assertTrue(clock.isPaused)
        // A second press changes nothing.
        clock.pause(150L)
        assertNull(clock.place(120L))
        assertEquals(100L, clock.length(180L))
        clock.resume(300L)
        assertFalse(clock.isPaused)
        assertNull(clock.place(299L))
        assertEquals(100L, clock.place(300L))
        assertEquals(150L, clock.place(350L))
        clock.pause(400L)
        clock.resume(500L)
        assertEquals(200L, clock.place(500L))
        assertEquals(250L, clock.length(550L))
    }

    @Test
    fun `what comes late still gets the place where it belongs`() {
        val clock = RecordingClock(0L)
        clock.pause(100L)
        // Taken before the pause, delivered after it has begun.
        assertEquals(90L, clock.place(90L))
        clock.resume(200L)
        assertEquals(95L, clock.place(95L))
        assertNull(clock.place(199L))
    }

    @Test
    fun `resuming without a pause does nothing`() {
        val clock = RecordingClock(0L)
        clock.resume(50L)
        assertEquals(70L, clock.place(70L))
    }

    @Test
    fun `both clocks of a phone are understood`() {
        val second = 1_000_000_000L
        val now = 5_000 * second
        val sinceBoot = now + 90_000 * second
        assertEquals(now - 40_000_000L, StampClock().taken(now - 40_000_000L, now, sinceBoot))
        assertEquals(now - 40_000_000L, StampClock().taken(sinceBoot - 40_000_000L, now, sinceBoot))
        // A clock nobody knows: the first picture counts as taken right now, the others keep their distance.
        val own = StampClock()
        assertEquals(now, own.taken(77L, now, sinceBoot))
        assertEquals(now + 33_000_000L, own.taken(77L + 33_000_000L, now + 60_000_000L, sinceBoot + 60_000_000L))
    }

    @Test
    fun `the first picture decides which clock is meant`() {
        val clock = StampClock()
        val now = 10_000_000_000L
        // The phone has slept for 60 ms only, so both clocks would fit now and then.
        val slept = 60_000_000L
        val times = (0 until 20).map { frame ->
            val taken = now + frame * 33_000_000L
            val age = if (frame % 2 == 0) 40_000_000L else 80_000_000L
            clock.taken(taken + slept, taken + age, taken + age + slept)
        }
        times.zipWithNext { a, b -> assertEquals(33_000_000L, b - a) }
    }
}
