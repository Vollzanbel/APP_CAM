package com.retrocam.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WheelMathTest {

    @Test
    fun startPosition_showsTheFirstItemFarFromBothEnds() {
        for (count in 1..14) {
            val start = WheelMath.startPosition(count)
            assertEquals(0, WheelMath.itemAt(start, count))
            assertTrue(start > 1_000_000 && WheelMath.ENDLESS - start > 1_000_000)
        }
    }

    @Test
    fun turningPastTheLastItemStartsOverInBothDirections() {
        val start = WheelMath.startPosition(9)
        assertEquals(0, WheelMath.itemAt(start + 9, 9))
        assertEquals(8, WheelMath.itemAt(start - 1, 9))
    }

    @Test
    fun pose_isLargestInTheMiddleAndSymmetric() {
        val middle = WheelMath.pose(0f, 400f)
        assertEquals(0f, middle.shift, 1e-4f)
        assertEquals(0f, middle.degrees, 1e-4f)
        assertEquals(1f, middle.alpha, 1e-4f)
        var last = middle
        for (step in 1..10) {
            val right = WheelMath.pose(step / 10f, 400f)
            val left = WheelMath.pose(-step / 10f, 400f)
            assertTrue(right.scale < last.scale && right.alpha < last.alpha)
            assertEquals(right.scale, left.scale, 1e-4f)
            assertEquals(right.shift, -left.shift, 1e-3f)
            last = right
        }
        // Still readable at the edge.
        assertTrue(last.alpha >= 0.25f)
    }

    @Test
    fun pose_neverLetsNeighboursSwapPlaces() {
        val positions = (-10..10).map { it / 10f * 400f + WheelMath.pose(it / 10f, 400f).shift }
        assertEquals(positions.sorted(), positions)
        assertTrue(positions.all { abs(it) <= 400f })
    }
}
