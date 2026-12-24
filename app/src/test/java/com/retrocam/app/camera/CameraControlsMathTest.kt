package com.retrocam.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraControlsMathTest {

    private val eps = 1e-4f

    @Test
    fun flashSetting_cyclesThroughAllModesAndStartsOver() {
        assertEquals(FlashSetting.AUTO, FlashSetting.OFF.next())
        assertEquals(FlashSetting.ON, FlashSetting.AUTO.next())
        assertEquals(FlashSetting.TORCH, FlashSetting.ON.next())
        assertEquals(FlashSetting.OFF, FlashSetting.TORCH.next())
    }

    @Test
    fun zoomBounds_followHardwareButCapExcessiveDigitalZoom() {
        assertEquals(ZoomBounds(0.6f, 8f), CameraControlsMath.computeZoomBounds(0.6f, 8f))
        assertEquals(ZoomBounds(1f, 10f), CameraControlsMath.computeZoomBounds(1f, 100f))
        assertFalse(CameraControlsMath.computeZoomBounds(1f, 1f).supported)
        assertFalse(CameraControlsMath.computeZoomBounds(Float.NaN, 5f).supported)
        assertFalse(CameraControlsMath.computeZoomBounds(4f, 2f).supported)
    }

    @Test
    fun pinch_multipliesCurrentRatioAndNeverLeavesBounds() {
        val bounds = ZoomBounds(1f, 8f)
        assertEquals(3f, CameraControlsMath.applyPinch(2f, 1.5f, bounds), eps)
        assertEquals(8f, CameraControlsMath.applyPinch(6f, 2f, bounds), eps)
        assertEquals(1f, CameraControlsMath.applyPinch(1.2f, 0.5f, bounds), eps)
        assertEquals(2f, CameraControlsMath.applyPinch(2f, Float.NaN, bounds), eps)
        assertEquals(2f, CameraControlsMath.applyPinch(2f, 0f, bounds), eps)
        assertEquals("2.0x", CameraControlsMath.formatZoom(2f))
    }

    @Test
    fun zoomDial_isSlowSymmetricAndLogarithmic() {
        assertEquals(1f, CameraControlsMath.dialZoomFactor(0f), eps)
        assertEquals(1f, CameraControlsMath.dialZoomFactor(Float.NaN), eps)
        assertEquals(2f, CameraControlsMath.dialZoomFactor(-CameraControlsMath.DIAL_DP_PER_DOUBLING), eps)
        // One millimetre of finger travel (about 6 dp) changes the zoom by less than five percent.
        assertTrue(CameraControlsMath.dialZoomFactor(-6f) in 1.01f..1.05f)
        // Sliding away and back returns to the same zoom.
        assertEquals(1f, CameraControlsMath.dialZoomFactor(-37f) * CameraControlsMath.dialZoomFactor(37f), eps)
        // The ruler moves exactly with the finger.
        assertEquals(-40f, CameraControlsMath.dialOffsetDp(3f, 3f * CameraControlsMath.dialZoomFactor(-40f)), 1e-2f)
    }

    @Test
    fun zoomTicks_coverTheRangeInOrderAndLabelOneX() {
        for (bounds in listOf(ZoomBounds(0.6f, 10f), ZoomBounds(1f, 8f), ZoomBounds(1f, 4f))) {
            val ticks = CameraControlsMath.zoomTicks(bounds)
            assertEquals(bounds.minRatio, ticks.first().ratio, eps)
            assertEquals(bounds.maxRatio, ticks.last().ratio, eps)
            assertEquals(ticks.map { it.ratio }.distinct().sorted(), ticks.map { it.ratio })
            assertEquals("1", ticks.single { it.ratio == 1f }.label)
        }
        assertEquals("0.6", CameraControlsMath.zoomTicks(ZoomBounds(0.6f, 10f)).first().label)
    }

    @Test
    fun tapCenter_mapsToBufferCenterForEveryOrientation() {
        for (rotation in listOf(0, 90, 180, 270)) {
            for (mirror in listOf(false, true)) {
                val (x, y) = CameraControlsMath.viewfinderToBuffer(
                    u = 0.5f,
                    v = 0.5f,
                    orientation = FrameTransform.CameraOrientation(rotation, mirror),
                    bufferWidth = 1280,
                    bufferHeight = 960,
                    viewportWidth = 900,
                    viewportHeight = 900,
                )
                assertEquals(0.5f, x, eps)
                assertEquals(0.5f, y, eps)
            }
        }
    }

    @Test
    fun tapInPortrait_accountsForSensorRotationMirrorAndCrop() {
        // Portrait 3:4 viewfinder on a 4:3 back sensor (90 degrees): no crop.
        val back = FrameTransform.CameraOrientation(90, false)
        val (bx, by) = CameraControlsMath.viewfinderToBuffer(0f, 0f, back, 1280, 960, 900, 1200)
        assertEquals(0f, bx, eps)
        assertEquals(1f, by, eps)

        // Front camera is mirrored: the same screen corner hits the opposite sensor row.
        val front = FrameTransform.CameraOrientation(90, true)
        val (_, fy) = CameraControlsMath.viewfinderToBuffer(0f, 0f, front, 1280, 960, 900, 1200)
        assertEquals(0f, fy, eps)

        // Square viewfinder crops the long sensor axis, so its top edge is not the sensor edge.
        val (sx, _) = CameraControlsMath.viewfinderToBuffer(0.5f, 0f, back, 1280, 960, 900, 900)
        assertEquals(0.125f, sx, eps)
        assertTrue(sx > 0f)
    }
}
