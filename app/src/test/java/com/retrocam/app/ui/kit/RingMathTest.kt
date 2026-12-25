package com.retrocam.app.ui.kit

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingMathTest {

    @Test
    fun notchHoldsTheRingAndLetsGoAgain() {
        val near = RingMath.cling(position = 3.1f, stop = 3f, reach = 0.5f, depth = 1f)
        assertTrue("stays close to the notch: $near", near in 3f..3.05f)
        assertEquals(3.5f, RingMath.cling(3.5f, 3f, 0.5f, 1f), 1e-4f)
        assertEquals(3.2f, RingMath.cling(3.2f, 3f, 0.5f, 0f), 1e-6f)
        var last = -1f
        for (step in 0..100) {
            val shown = RingMath.cling(2.5f + step / 100f, 3f, 0.5f, 1.1f)
            assertTrue("never turns back", shown >= last)
            last = shown
        }
    }

    @Test
    fun catchingAMovingRingDoesNotMoveIt() {
        for (step in -9..9) {
            val shown = 7f + step / 20f
            val push = RingMath.release(shown, 7f, 0.5f, 0.9f)
            assertEquals(shown, RingMath.cling(push, 7f, 0.5f, 0.9f), 1e-4f)
        }
    }

    @Test
    fun ringGivesWayALittleBeyondItsEnds() {
        assertEquals(4f, RingMath.resist(4f, 0f, 9f), 0f)
        val far = RingMath.resist(100f, 0f, 9f)
        assertTrue("$far", far > 9.3f && far < 9f + RingMath.GIVE)
        assertEquals(9f - far, RingMath.resist(-91f, 0f, 9f), 1e-3f)
    }

    @Test
    fun followingTakesTimeButArrives() {
        var place = 0f
        repeat(3) { place = RingMath.follow(place, 1f, 1f / 60f, 0.034f) }
        assertTrue("lags behind the finger: $place", place in 0.5f..0.9f)
        repeat(40) { place = RingMath.follow(place, 1f, 1f / 60f, 0.034f) }
        assertEquals(1f, place, 1e-3f)
        // Two short pictures move it as far as one long one, so slow phones feel the same.
        val twice = RingMath.follow(RingMath.follow(0f, 1f, 0.01f, 0.03f), 1f, 0.01f, 0.03f)
        assertEquals(RingMath.follow(0f, 1f, 0.02f, 0.03f), twice, 1e-5f)
    }

    @Test
    fun ringSettlesWithoutSwingingPast() {
        for (velocity in listOf(0f, 3f, 12f, 40f)) {
            val end = RingMath.coastEnd(0f, velocity, glide = 0.24f, furthest = 9f).coerceAtLeast(1f)
            val pace = RingMath.paceFor(0f, end, velocity, least = 15f)
            var last = 0f
            for (step in 1..200) {
                val place = RingMath.settle(0f, end, velocity, step / 60f, pace)
                assertTrue("speed $velocity swings past $end: $place", place <= end + 1e-3f && place >= last - 1e-4f)
                last = place
            }
            assertEquals(end, last, 1e-2f)
        }
        assertEquals(9f, RingMath.coastEnd(0f, 500f, 0.24f, 9f), 0f)
    }

    @Test
    fun endlessRingTakesTheShortWay() {
        assertEquals(-1f, RingMath.nearestTurn(0f, 19, 20), 0f)
        assertEquals(41f, RingMath.nearestTurn(40f, 1, 20), 0f)
        for (index in 0 until 20) assertTrue(abs(RingMath.nearestTurn(63.4f, index, 20) - 63.4f) <= 10f)
    }

    @Test
    fun tapsPointAtWhatIsDrawnThere() {
        val radius = RingMath.radius(halfWidth = 400f)
        for (offset in listOf(-450f, -100f, 0f, 60f, 430f)) {
            val x = RingMath.place(RingMath.angle(offset, radius), radius)
            assertTrue(abs(x) <= 400f)
            assertEquals(offset, RingMath.offsetAt(x, radius), 0.5f)
        }
    }

    @Test
    fun trackWithoutStopsRestsOnWholeNumbers() {
        val track = RingTrack(range = 0f..9f)
        assertEquals(4f, track.nearestStop(3.6f), 0f)
        assertEquals(4, track.line(3.6f))
        assertEquals(3, track.line(3.4f))
    }

    @Test
    fun trackWithStopsClicksOnItsLinesAndRestsAnywhere() {
        val track = RingTrack(range = 0f..60f, stops = floatArrayOf(0f, 10f, 20f), clicks = floatArrayOf(0f, 1f, 5f, 10f, 20f))
        assertTrue(track.free)
        assertEquals(10f, track.nearestStop(14f), 0f)
        assertEquals(20f, track.nearestStop(59f), 0f)
        assertEquals(1, track.line(4.9f))
        assertEquals(2, track.line(5f))
        assertEquals(4, track.line(60f))
        assertTrue(RingTrack(range = null, stops = FloatArray(0)).nearestStop(3f).isNaN())
    }
}
