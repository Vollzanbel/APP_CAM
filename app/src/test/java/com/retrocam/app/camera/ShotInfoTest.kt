package com.retrocam.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShotInfoTest {

    @Test
    fun readsLikeTheNotesOfAPhotographer() {
        val shot = ShotInfo(iso = 200, shutterNs = 8_000_000L, aperture = 1.8f, focalLength = 6.81f, focalLength35 = 24)
        assertEquals("1/125, f/1.8, ISO 200, 24 mm", shot.describe())
        assertEquals("the real length when nothing else is known", "6.8 mm", ShotInfo(focalLength = 6.81f).describe())
        assertEquals("2.5\", f/2, ISO 50", ShotInfo(iso = 50, shutterNs = 2_500_000_000L, aperture = 2f).describe())
    }

    @Test
    fun unknownValuesAreLeftOut() {
        assertTrue(ShotInfo().isEmpty)
        assertEquals("", ShotInfo().describe())
        assertFalse(ShotInfo(iso = 100).isEmpty)
        assertEquals("zero means unknown", "ISO 100", ShotInfo(iso = 100, shutterNs = 0L, aperture = 0f, focalLength35 = 0).describe())
    }

    @Test
    fun lensesAreComparedWithThirtyFiveMillimetreFilm() {
        assertEquals(50, ShotInfo.on35(50f, 36f, 24f))
        assertEquals("a usual main camera", 24, ShotInfo.on35(6.81f, 9.8f, 7.3f))
        assertNull(ShotInfo.on35(0f, 9.8f, 7.3f))
        assertNull(ShotInfo.on35(6.81f, 0f, 0f))
        assertNull("a sensor measured in metres instead of millimetres", ShotInfo.on35(5f, 0.0121f, 0.0091f))
    }
}
