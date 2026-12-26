package com.retrocam.app.ui

import com.retrocam.app.camera.Exposure
import org.junit.Assert.assertEquals
import org.junit.Test

class DoubleExposureTest {

    @Test
    fun theNumberGoesRoundButNeverBelowWhatTheFilmHasSeen() {
        assertEquals(listOf(3, 4, 2, 3), generateSequence(DoubleExposure.countAfter(2, 0)) { DoubleExposure.countAfter(it, 0) }.take(4).toList())
        // One exposure is there: a photo of two is still possible.
        assertEquals(2, DoubleExposure.countAfter(4, 1))
        // With two there has to be at least a third one.
        assertEquals(3, DoubleExposure.countAfter(4, 2))
        assertEquals(4, DoubleExposure.countAfter(4, 3))
    }

    @Test
    fun largePhotosAreReducedByHalvesForTheScreen() {
        assertEquals(1, Exposure.sample(1440, 1080))
        assertEquals(1, Exposure.sample(800, 600))
        // 12, 50, and 200 megapixels.
        assertEquals(2, Exposure.sample(4080, 3060))
        assertEquals(4, Exposure.sample(8160, 6120))
        assertEquals(8, Exposure.sample(16320, 12240))
    }
}
