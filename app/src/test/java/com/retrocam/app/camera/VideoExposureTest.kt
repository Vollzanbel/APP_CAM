package com.retrocam.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoExposureTest {

    private val limits = ProLimits(iso = 50..3200, shutterNs = 100_000L..500_000_000L)
    private val second = 1_000_000_000L
    private val wished = second / 48

    private fun exposed(measured: ProExposure, limits: ProLimits = this.limits.atPace(24)) = checkNotNull(ProMath.exposure(ProSettings(angle = 180f), measured, limits, wished))

    @Test
    fun noPictureLastsLongerThanItsPlaceInTheVideo() {
        assertEquals(second / 24, limits.atPace(24).shutterNs?.last)
        assertEquals("a camera that is quick anyway stays as it is", 10_000_000L, limits.copy(shutterNs = 100_000L..10_000_000L).atPace(24).shutterNs?.last)
        assertNull(ProLimits().atPace(24).shutterNs)
    }

    @Test
    fun theTimeStaysAndTheIsoFollowsTheLight() {
        assertEquals(ProExposure(384, wished), exposed(ProExposure(400, second / 50)))
        assertEquals(ProExposure(768, wished), exposed(ProExposure(800, second / 50)))
    }

    @Test
    fun theTimeGivesWayOnlyWhereTheIsoEnds() {
        val sun = exposed(ProExposure(50, second / 1000))
        assertEquals(50, sun.iso)
        assertEquals("1/1000", ProMath.formatShutter(sun.shutterNs))
        val night = exposed(ProExposure(3200, second / 10))
        assertEquals("the video stays dark rather than slow", ProExposure(3200, second / 24), night)
    }

    @Test
    fun aValueSetByHandCountsMoreThanTheWish() {
        val measured = ProExposure(400, second / 50)
        assertEquals(ProExposure(1600, second / 200), ProMath.exposure(ProSettings(shutterNs = second / 200), measured, limits, wished))
        assertNull("without a wish the camera decides", ProMath.exposure(ProSettings(), measured, limits))
    }

    @Test
    fun withTheIsoSetTheAngleBecomesATimeThatStays() {
        val both = ProSettings(iso = 200, angle = 180f)
        assertTrue(both.fullyManual)
        assertEquals(ProSettings(iso = 200, shutterNs = second / 48), both.atPace(24))
        val angle = ProSettings(angle = 180f)
        assertFalse(angle.fullyManual)
        assertEquals("the ISO still follows", angle, angle.atPace(24))
        assertEquals(both, both.atPace(null))
    }

    @Test
    fun theAngleBelongsToTheShutter() {
        val angle = ProSettings(iso = 200, angle = 90f)
        assertFalse(angle.isAuto(ProDial.SHUTTER))
        assertEquals(ProSettings(iso = 200), angle.withAuto(ProDial.SHUTTER))
        assertEquals(ProSettings(angle = 90f), angle.withAuto(ProDial.ISO))
    }
}
