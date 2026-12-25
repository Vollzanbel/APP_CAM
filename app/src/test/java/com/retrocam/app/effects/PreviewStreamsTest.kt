package com.retrocam.app.effects

import com.retrocam.app.camera.FrameTransform.CameraOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewStreamsTest {

    private val back = CameraOrientation(rotationDegrees = 90, mirrorHorizontal = false)
    private val front = CameraOrientation(rotationDegrees = 270, mirrorHorizontal = true)

    @Test
    fun oldCameraKeepsItsOrientationUntilTheNewOneDelivers() {
        val streams = PreviewStreams()
        streams.orient(isFrontCamera = false, back)
        val first = streams.open(isFrontCamera = false, 1440, 1080)
        assertNull(streams.shown)
        assertTrue(streams.frameArrived(first.id))
        assertEquals(back, streams.shown?.orientation)

        // Switching: the front camera's orientation is known before its first frame. Drawing the last
        // back camera frame with it turned the preview upside down.
        streams.orient(isFrontCamera = true, front)
        val second = streams.open(isFrontCamera = true, 1280, 960)
        assertEquals(back, streams.shown?.orientation)
        assertFalse("late frame of the old camera", streams.frameArrived(first.id))
        assertEquals(first.id, streams.shown?.id)

        assertTrue(streams.frameArrived(second.id))
        assertEquals(front, streams.shown?.orientation)
        assertEquals(1280, streams.shown?.width)
    }

    @Test
    fun turningThePhoneAppliesToTheRunningCameraAtOnce() {
        val streams = PreviewStreams()
        val stream = streams.open(isFrontCamera = false, 1440, 1080)
        streams.frameArrived(stream.id)
        val turned = CameraOrientation(rotationDegrees = 0, mirrorHorizontal = false)
        streams.orient(isFrontCamera = false, turned)
        assertEquals(turned, streams.shown?.orientation)
    }

    @Test
    fun quickDoubleSwitchShowsOnlyTheLastCamera() {
        val streams = PreviewStreams()
        val skipped = streams.open(isFrontCamera = true, 1280, 960)
        val wanted = streams.open(isFrontCamera = false, 1440, 1080)
        assertFalse(streams.frameArrived(skipped.id))
        assertTrue(streams.frameArrived(wanted.id))
        assertFalse("only the first frame is new", streams.frameArrived(wanted.id))
    }
}
