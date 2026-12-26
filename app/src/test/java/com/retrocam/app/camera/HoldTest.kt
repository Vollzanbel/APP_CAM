package com.retrocam.app.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class HoldTest {

    @Test
    fun aQuarterTurnCountsAgainstTheClock() {
        assertEquals(0, Hold.quarter(0, 0))
        assertEquals("turned to the right by a quarter", 270, Hold.quarter(0, 90))
        assertEquals("turned to the left by a quarter", 90, Hold.quarter(0, 270))
        assertEquals(180, Hold.quarter(0, 180))
        assertEquals(180, Hold.quarter(90, 170))
    }

    @Test
    fun aPhoneHeldAslantDoesNotFlipBackAndForth() {
        assertEquals(0, Hold.quarter(0, 55))
        assertEquals(270, Hold.quarter(0, 65))
        assertEquals("it stays there until the way back is just as clear", 270, Hold.quarter(270, 35))
        assertEquals(0, Hold.quarter(270, 25))
        assertEquals(0, Hold.quarter(0, 310))
        assertEquals(90, Hold.quarter(90, 325))
        assertEquals(0, Hold.quarter(90, 335))
    }

    @Test
    fun aScreenThatTurnsAlongLeavesNothingToCorrect() {
        for (rotation in 0..3) assertEquals(0, Hold.against(rotation * 90, rotation))
        assertEquals("a locked screen in a phone turned to the left", 90, Hold.against(90, 0))
        assertEquals(270, Hold.against(0, 1))
    }

    @Test
    fun aTurnedPhoneFilmsLikeOneWhoseScreenHasTurned() {
        for (sensor in listOf(90, 270)) for (front in listOf(true, false)) for (display in listOf(0, 90, 180, 270)) for (held in listOf(0, 90, 180, 270)) {
            assertEquals(
                "sensor $sensor, front $front, display $display, held $held",
                FrameTransform.computeCameraOrientation(sensor, display + held, front),
                FrameTransform.computeCameraOrientation(sensor, display, front).heldAt(held),
            )
        }
    }
}
