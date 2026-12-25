package com.retrocam.app.effects

import com.retrocam.app.camera.FrameTransform

/** One opened camera as the preview sees it: its own frame size and its own way up. */
data class PreviewStream(
    val id: Int,
    val isFrontCamera: Boolean,
    val width: Int,
    val height: Int,
    val orientation: FrameTransform.CameraOrientation,
)

/**
 * Decides which camera's frames are drawn while cameras are switched. The last frame of the old camera
 * stays on screen until the new one delivers its first, and front and
 * back sensors are mounted differently: a frame drawn with the other camera's orientation is upside down.
 */
class PreviewStreams {

    var shown: PreviewStream? = null
        private set
    private var next: PreviewStream? = null
    private val orientations = mutableMapOf<Boolean, FrameTransform.CameraOrientation>()
    private var lastId = 0

    /** Registers a camera that is about to deliver frames. */
    fun open(isFrontCamera: Boolean, width: Int, height: Int): PreviewStream {
        val stream = PreviewStream(
            id = ++lastId,
            isFrontCamera = isFrontCamera,
            width = width,
            height = height,
            orientation = orientations[isFrontCamera]
                ?: FrameTransform.CameraOrientation(rotationDegrees = 0, mirrorHorizontal = isFrontCamera),
        )
        next = stream
        return stream
    }

    /** Applies to frames of this camera only; the other camera keeps its own orientation. */
    fun orient(isFrontCamera: Boolean, orientation: FrameTransform.CameraOrientation) {
        orientations[isFrontCamera] = orientation
        shown = shown?.let { if (it.isFrontCamera == isFrontCamera) it.copy(orientation = orientation) else it }
        next = next?.let { if (it.isFrontCamera == isFrontCamera) it.copy(orientation = orientation) else it }
    }

    /** True when [id] has just become the picture on screen. */
    fun frameArrived(id: Int): Boolean {
        val candidate = next?.takeIf { it.id == id } ?: return false
        shown = candidate
        next = null
        return true
    }
}
