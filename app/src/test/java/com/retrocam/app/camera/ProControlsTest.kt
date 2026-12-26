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
        assertEquals("1/10000", ProMath.formatShutter(shutter.first()))
        assertEquals("0.5\"", ProMath.formatShutter(shutter.last()))
        assertTrue(ProMath.isoStops(ProLimits()).isEmpty())
        assertEquals("a camera that can do more gets more", "30\"", ProMath.formatShutter(ProMath.shutterStops(limits.copy(shutterNs = 10_000L..60 * second)).last()))
    }

    @Test
    fun timesReadLikeOnACamera() {
        val names = listOf(second / 4_000 to "1/4000", second / 60 to "1/60", second / 4 to "1/4", 3 * second / 10 to "0.3\"", second to "1\"", 5 * second / 2 to "2.5\"", 13 * second to "13\"")
        for ((time, name) in names) assertEquals(name, ProMath.formatShutter(time))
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
        // Low ISO in the dark would need seconds, which nobody can hold still by hand.
        assertEquals(second / 10, ProMath.exposure(ProSettings(iso = 50), measured, limits)?.shutterNs)
        val both = ProSettings(iso = 100, shutterNs = second / 30)
        assertEquals(ProExposure(100, second / 30), ProMath.exposure(both, null, limits))
        assertNull("automatic-only camera", ProMath.exposure(both, measured, ProLimits()))
    }

    @Test
    fun longTimesAreShownWithMoreIsoInstead() {
        val short = ProMath.frames(ProSettings(iso = 200, shutterNs = second / 100), null, limits)
        assertEquals("a short time looks the same on the screen", short?.photo, short?.preview)
        assertNull(ProMath.frames(ProSettings(), ProExposure(100, second / 100), limits))

        val long = checkNotNull(ProMath.frames(ProSettings(iso = 100, shutterNs = second / 2), null, limits))
        assertEquals(ProExposure(100, second / 2), long.photo)
        assertEquals("the same light in less time", ProExposure(500, second / 10), long.preview)
        assertEquals(0f, long.photo.stopsAbove(long.preview), 0.01f)

        val brighter = checkNotNull(ProMath.frames(ProSettings(iso = 1600, shutterNs = second / 2), null, limits))
        assertEquals("the ISO of the screen ends where the camera ends", 3200, brighter.preview.iso)
        assertTrue(brighter.photo.stopsAbove(brighter.preview) > 1f)
    }

    @Test
    fun touchingAFieldHoldsWhatTheCameraChose() {
        val camera = limits.copy(whitePoint = WhitePointTest.screenSensor)
        val reading = ProReading(ProExposure(iso = 412, shutterNs = 16_600_000L), kelvin = 5_132, focus = 0.4f)
        val iso = ProSettings().toggled(ProDial.ISO, reading, camera)
        assertEquals(ProSettings(iso = 400), iso)
        assertEquals("the other value stays with the camera", second / 60, iso.toggled(ProDial.SHUTTER, reading, camera).shutterNs?.let { ProMath.standardShutter(it, camera) })
        assertEquals(5_150, ProSettings().toggled(ProDial.WHITE_BALANCE, reading, camera).kelvin)
        assertEquals(0.4f, ProSettings().toggled(ProDial.FOCUS, reading, camera).focus)
        for (dial in ProDial.entries) {
            val held = ProSettings().toggled(dial, reading, camera)
            assertFalse(held.isAuto(dial))
            assertEquals("a second touch gives it back", ProSettings(), held.toggled(dial, reading, camera))
        }
        assertEquals("without a temperature there is nothing to hold", ProSettings(), ProSettings().toggled(ProDial.WHITE_BALANCE, reading, limits))
    }

    @Test
    fun theLightMeterCanBeFollowed() {
        val now = ProSettings(iso = 200, shutterNs = second / 50)
        assertEquals("two stops too bright: a quarter of the time", ProSettings(iso = 200, shutterNs = second / 200), ProMath.matched(now, 2f, limits))
        assertEquals("nothing to do", now, ProMath.matched(now, 0f, limits))
        // Four stops too dark: the time stops at a tenth of a second, the ISO does the rest.
        val dark = ProMath.matched(now, -4f, limits)
        assertEquals(second / 10, dark.shutterNs)
        assertEquals(640, dark.iso)
        val tripod = ProSettings(iso = 50, shutterNs = second / 2)
        assertEquals("a slow time may stay slow", second / 2, ProMath.matched(tripod, -1f, limits).shutterNs)
        assertEquals("only for an exposure set completely by hand", ProSettings(iso = 200), ProMath.matched(ProSettings(iso = 200), 2f, limits))
        assertEquals(listOf("Pas", "+1.3", "-0.7"), listOf(0.1f, 1.33f, -0.67f).map(ProMath::formatStops))
    }

    @Test
    fun inAVideoOnlyTheIsoFollowsTheLightMeter() {
        val film = ProSettings(iso = 800, angle = 180f)
        assertEquals("two stops too bright", ProSettings(iso = 200, angle = 180f), ProMath.matched(film, 2f, limits, rate = 24))
        val still = ProSettings(iso = 400, shutterNs = second / 50)
        assertEquals("the time decides how movement looks", ProSettings(iso = 800, shutterNs = second / 50), ProMath.matched(still, -1f, limits, rate = 24))
    }

    @Test
    fun smallChangesDoNotReachTheDisplay() {
        val before = ProReading(ProExposure(200, second / 100), kelvin = 5_000, focus = 0.50f)
        val trembling = ProReading(ProExposure(208, second / 103), kelvin = 5_060, focus = 0.51f)
        assertEquals(before, trembling.calmed(before))
        val changed = ProReading(ProExposure(400, second / 100), kelvin = 3_200, focus = 0.80f)
        assertEquals(changed, changed.calmed(before))
        assertEquals("a value that is gone is gone", ProReading(), ProReading().calmed(before))
    }

    @Test
    fun theFocusRingHasRealDistances() {
        val lens = limits.copy(focusInMetres = true)
        val marks = ProMath.focusMarks(lens)
        assertEquals(0f to "\u221E", marks.first())
        assertEquals("10 dioptres are 10 cm", 1f to "0.1", marks.last())
        assertTrue(marks.size >= 6)
        for ((one, next) in marks.zipWithNext()) assertTrue("${one.second} and ${next.second} need room", next.first - one.first >= 0.074f)
        for ((place, name) in marks.drop(1)) assertEquals(1f / name.toFloat(), ProMath.focusDioptres(place, lens), 0.01f)

        assertEquals("1 m", ProMath.formatFocus(checkNotNull(ProMath.focusPlace(1f, lens)), lens))
        assertEquals("25 cm", ProMath.formatFocus(checkNotNull(ProMath.focusPlace(4f, lens)), lens))
        assertEquals("\u221E", ProMath.formatFocus(0f, lens))
        assertEquals("a lens without distances only knows its ends", listOf("\u221E", "Dekat"), ProMath.focusMarks(limits).map { it.second })
        assertNull(ProMath.focusPlace(1f, ProLimits()))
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
