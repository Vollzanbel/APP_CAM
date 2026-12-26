package com.retrocam.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameRatioTest {

    @Test
    fun turningThePhoneTurnsTheFrame() {
        val ratio = FrameRatio(2, 3)
        assertEquals(2f / 3f, ratio.displayAspect(isLandscapeDisplay = false), 1e-5f)
        assertEquals(3f / 2f, ratio.displayAspect(isLandscapeDisplay = true), 1e-5f)
        assertEquals(3f / 2f, ratio.turned().displayAspect(isLandscapeDisplay = false), 1e-5f)
    }

    @Test
    fun savedRatioSurvivesARoundTripAndBadTextIsIgnored() {
        for (ratio in FrameRatio.PRESETS + FrameRatio(7, 5)) assertEquals(ratio, FrameRatio.decode(ratio.encode()))
        for (text in listOf(null, "", "4", "a:b", "0:3", "3:-4", "1:21", "4:3:2", "40:30")) {
            assertNull(text, FrameRatio.decode(text))
        }
    }

    @Test
    fun presetsAreValidDistinctAndNamedLongSideFirst() {
        assertTrue(FrameRatio.PRESETS.all { it.isValid })
        assertEquals(listOf("1:1", "5:4", "4:3", "3:2", "16:9", "21:9"), FrameRatio.PRESETS.map { it.formatName })
    }

    @Test
    fun shapeComparisonIgnoresDirectionAndScale() {
        assertTrue(FrameRatio(3, 4).sameShapeAs(FrameRatio(4, 3)))
        assertTrue(FrameRatio(6, 8).sameShapeAs(FrameRatio(3, 4)))
        assertFalse(FrameRatio(2, 3).sameShapeAs(FrameRatio(3, 4)))
    }

    @Test
    fun recipeRatioMatchesWhatTheViewfinderShowsUpright() {
        for (text in listOf("4:3", "3:4", "3:2", "2:3", "16:9", "1:1", "7:6", "12:5", "19:7", "14:5")) {
            assertEquals(
                text,
                FrameTransform.resolveDisplayAspectRatio(text, isLandscapeDisplay = false),
                FrameRatio.ofRecipe(text).displayAspect(isLandscapeDisplay = false),
                1e-5f,
            )
        }
    }

    @Test
    fun photoKeepsTheChosenShape() {
        for (ratio in FrameRatio.PRESETS.flatMap { listOf(it, it.turned()) } + FrameRatio(7, 5)) {
            // Viewfinder of that shape, photo from an upright 12 MP frame.
            val viewWidth = 1000
            val viewHeight = (viewWidth / ratio.displayAspect(false)).toInt()
            val photo = FrameTransform.computeCroppedOutputDimensions(3072, 4096, viewWidth, viewHeight)
            assertEquals(ratio.encode(), ratio.displayAspect(false), photo.width.toFloat() / photo.height, 0.005f)
        }
    }
}
