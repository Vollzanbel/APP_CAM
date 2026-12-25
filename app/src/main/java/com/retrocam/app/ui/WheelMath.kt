package com.retrocam.app.ui

import kotlin.math.abs
import kotlin.math.sin

/** How one item of the turning menu is drawn, worked out from its distance to the middle. */
data class WheelPose(val scale: Float, val alpha: Float, val degrees: Float, val shift: Float)

object WheelMath {

    /** Long enough that nobody reaches the end by swiping. */
    const val ENDLESS = Int.MAX_VALUE

    private const val EDGE_ANGLE = 0.95f

    /** First position in the middle of the endless list that shows item 0. */
    fun startPosition(itemCount: Int): Int {
        require(itemCount > 0)
        val middle = ENDLESS / 2
        return middle - middle % itemCount
    }

    fun itemAt(position: Int, itemCount: Int): Int = position.mod(itemCount)

    /**
     * Pose on a drum seen from the front. [distance] runs from -1 at one edge over 0 in the middle to
     * 1 at the other edge; [halfLength] is the way from the middle to an edge, in pixels.
     */
    fun pose(distance: Float, halfLength: Float): WheelPose {
        val d = distance.coerceIn(-1.2f, 1.2f)
        val away = abs(d).coerceAtMost(1f)
        val angle = d * EDGE_ANGLE
        return WheelPose(
            scale = 1.08f - 0.24f * away,
            alpha = 1f - 0.72f * away * away,
            degrees = angle * 48f,
            // The drum turns away from the viewer, so items move closer together towards the edges.
            shift = halfLength / EDGE_ANGLE * (sin(angle) - angle) * 0.6f,
        )
    }
}
