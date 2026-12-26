package com.retrocam.app.effects

import android.view.Surface
import kotlin.math.roundToInt

/** Where a recording takes its pictures: it gets every new one of the camera, with the look of the screen. */
class FilmGate(
    /** What the encoder takes in. */
    val surface: Surface,
    val width: Int,
    val height: Int,
    /** Size of the picture in the middle of it; the rest stays black. */
    val pictureWidth: Int = width,
    val pictureHeight: Int = height,
    /** How far the phone is turned against its screen, counted like the rotation of a display. */
    val heldDegrees: Int = 0,
    /** Pictures per second the camera should deliver; 0 when nobody knows. */
    val rate: Int = 0,
    /** Place in the video, in nanoseconds, for the picture with this time stamp; null leaves the picture out. */
    val place: (Long) -> Long?,
    /** Runs on the drawing thread after every new picture, also after one that was left out. */
    val onPicture: () -> Unit = {},
)

/** Notices when the phone cannot keep up with the camera while it records. */
class FrameWatch(rate: Int) {
    private val gap = if (rate > 0) 1_000_000_000f / rate else 0f
    private var last = Long.MIN_VALUE
    private var trouble = 0

    /** Pictures of the camera that nobody had the time for. */
    var missed = 0
        private set

    /** The screen should then leave out every other picture, so that the recording gets all of them. */
    val isBehind: Boolean get() = trouble > 0

    fun arrived(stamp: Long) {
        val before = last
        last = stamp
        if (gap == 0f || before == Long.MIN_VALUE) return
        val lost = ((stamp - before) / gap).roundToInt() - 1
        // Whoever is away for so long was not too slow: the camera had a pause.
        if (lost in 1..LONGEST_GAP) {
            missed += lost
            trouble = PATIENCE
        } else if (trouble > 0) {
            trouble--
        }
    }

    private companion object {
        const val LONGEST_GAP = 30

        /** So many pictures in a row have to arrive in time before the screen gets all of them again. */
        const val PATIENCE = 240
    }
}
