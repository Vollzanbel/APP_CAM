package com.retrocam.app.camera

import com.retrocam.app.camera.FrameTransform.Dimensions
import com.retrocam.app.storage.PhotoSaver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoPlanTest {

    private fun plan(result: PhotoResult, flash: FlashSetting = FlashSetting.OFF, original: Boolean = false, template: Boolean = false) =
        PhotoPlan.of(result, flash, keepOriginal = original, inTemplate = template)

    @Test
    fun eachChoiceMakesItsOwnPictures() {
        assertEquals(setOf(PhotoSource.CAMERA), plan(PhotoResult.CAMERA).sources)
        assertEquals(setOf(PhotoSource.SCREEN), plan(PhotoResult.SCREEN).sources)
        assertEquals(setOf(PhotoSource.CAMERA, PhotoSource.SCREEN), plan(PhotoResult.ASK).sources)
        assertFalse("a screen copy needs no real photo", plan(PhotoResult.SCREEN).needsStill)
    }

    @Test
    fun flashAlwaysUsesTheCameraPhoto() {
        for (flash in listOf(FlashSetting.ON, FlashSetting.AUTO)) {
            for (result in PhotoResult.entries) assertEquals(setOf(PhotoSource.CAMERA), plan(result, flash).sources)
        }
        assertEquals("the torch is visible on screen", setOf(PhotoSource.SCREEN), plan(PhotoResult.SCREEN, FlashSetting.TORCH).sources)
    }

    @Test
    fun aLongExposureAlwaysUsesTheCameraPhoto() {
        for (result in PhotoResult.entries) {
            val plan = PhotoPlan.of(result, FlashSetting.OFF, keepOriginal = false, inTemplate = false, longExposure = true)
            assertEquals("the screen cannot show it", setOf(PhotoSource.CAMERA), plan.sources)
        }
    }

    @Test
    fun templatesAreNotInterruptedByQuestions() {
        assertEquals(setOf(PhotoSource.CAMERA), plan(PhotoResult.ASK, template = true).sources)
        assertFalse(plan(PhotoResult.CAMERA, original = true, template = true).keepOriginal)
    }

    @Test
    fun photosThatBelongTogetherAreNotComparedButKeepTheirOriginals() {
        val plan = PhotoPlan.of(PhotoResult.ASK, FlashSetting.OFF, keepOriginal = true, inTemplate = false, single = true)
        assertEquals(setOf(PhotoSource.CAMERA), plan.sources)
        assertTrue(plan.keepOriginal)
        assertEquals(setOf(PhotoSource.SCREEN), PhotoPlan.of(PhotoResult.SCREEN, FlashSetting.OFF, keepOriginal = false, inTemplate = false, single = true).sources)
    }

    @Test
    fun originalAlsoWorksWithTheScreenCopy() {
        val plan = plan(PhotoResult.SCREEN, original = true)
        assertTrue(plan.needsStill)
        assertEquals(setOf(PhotoSource.SCREEN), plan.sources)
    }

    @Test
    fun unknownSavedChoiceFallsBackToTheCamera() {
        assertEquals(PhotoResult.CAMERA, PhotoResult.decode(null))
        assertEquals(PhotoResult.CAMERA, PhotoResult.decode("LAMA"))
        for (result in PhotoResult.entries) assertEquals(result, PhotoResult.decode(result.name))
    }

    @Test
    fun screenCopyKeepsTheShapeOfTheViewfinder() {
        assertEquals(Dimensions(1440, 1920), FrameTransform.screenCopySize(Dimensions(1080, 1440)))
        assertEquals(Dimensions(1920, 1440), FrameTransform.screenCopySize(Dimensions(800, 600)))
        val wide = FrameTransform.screenCopySize(Dimensions(1080, 2520))
        assertEquals(21f / 9f, wide.height.toFloat() / wide.width, 0.01f)
    }

    @Test
    fun originalIsMarkedWithItsRotation() {
        assertEquals(listOf(1, 6, 3, 8), listOf(0, 90, 180, 270).map(PhotoSaver::exifOrientation))
    }
}
