package com.retrocam.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProControlsTest {

    private val limits = ProLimits(
        iso = 50..3200,
        shutterNs = 100_000L..500_000_000L,
        nearestFocus = 10f,
        whiteBalances = ProWhiteBalance.entries,
    )
    private val second = 1_000_000_000L

    @Test
    fun stopsStayInsideWhatTheCameraCanDo() {
        val iso = ProMath.isoStops(limits)
        assertEquals(50, iso.first())
        assertEquals(3200, iso.last())
        val shutter = ProMath.shutterStops(limits)
        assertTrue(shutter.all { it in 100_000L..500_000_000L })
        assertEquals("1/8000", ProMath.formatShutter(shutter.first()))
        assertEquals("1/4", ProMath.formatShutter(shutter.last()))
        assertTrue(ProMath.isoStops(ProLimits()).isEmpty())
    }

    @Test
    fun oneManualValueKeepsTheBrightness() {
        val measured = ProExposure(iso = 400, shutterNs = second / 50)
        assertNull(ProMath.exposure(ProSettings(), measured, limits))
        assertEquals(ProExposure(800, second / 100), ProMath.exposure(ProSettings(iso = 800), measured, limits))
        assertEquals(ProExposure(1600, second / 200), ProMath.exposure(ProSettings(shutterNs = second / 200), measured, limits))
    }

    @Test
    fun valuesBeyondTheCameraAreLimited() {
        val measured = ProExposure(iso = 3200, shutterNs = second / 10)
        assertEquals(3200, ProMath.exposure(ProSettings(shutterNs = second / 4000), measured, limits)?.iso)
        // Low ISO in the dark would need seconds; the preview would stand still.
        assertEquals(second / 4, ProMath.exposure(ProSettings(iso = 50), measured, limits)?.shutterNs)
        val both = ProSettings(iso = 100, shutterNs = second / 30)
        assertEquals(ProExposure(100, second / 30), ProMath.exposure(both, null, limits))
        assertNull("automatic-only camera", ProMath.exposure(both, measured, ProLimits()))
    }

    @Test
    fun focusRunsFromFarToNear() {
        assertEquals(0f, ProMath.focusDioptres(0f, limits), 1e-6f)
        assertEquals(10f, ProMath.focusDioptres(1f, limits), 1e-6f)
        assertTrue(ProMath.focusDioptres(0.5f, limits) < 5f)
        assertEquals("Jauh", ProMath.formatFocus(0f))
        assertEquals("Dekat", ProMath.formatFocus(1f))
    }

    @Test
    fun eachDialGoesBackToAutomaticOnItsOwn() {
        val all = ProSettings(iso = 200, shutterNs = second / 60, whiteBalance = ProWhiteBalance.SUN, focus = 0.4f)
        for (dial in ProDial.entries) {
            assertFalse(all.isAuto(dial))
            val rest = all.withAuto(dial)
            assertTrue(rest.isAuto(dial))
            assertEquals(3, ProDial.entries.count { !rest.isAuto(it) })
        }
    }

    @Test
    fun sliderFindsTheClosestStop() {
        val stops = ProMath.isoStops(limits)
        assertEquals(400, stops[ProMath.nearestIso(stops, 412)])
        val times = ProMath.shutterStops(limits)
        assertEquals("1/160", ProMath.formatShutter(ProMath.standardShutter(second / 156, limits)))
        assertEquals("unknown range keeps the value", 123L, ProMath.standardShutter(123L, ProLimits()))
        assertEquals("1/60", ProMath.formatShutter(times[ProMath.nearestShutter(times, 16_600_000L)]))
    }

    @Test
    fun fixedFocusAndSimpleCamerasOfferLess() {
        val simple = ProLimits(whiteBalances = listOf(ProWhiteBalance.AUTO))
        assertTrue(ProDial.entries.none(simple::supports))
        assertTrue(ProDial.entries.all(limits::supports))
    }
}
