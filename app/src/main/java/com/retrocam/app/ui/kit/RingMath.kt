package com.retrocam.app.ui.kit

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * The movement of a turning part, as plain numbers. Positions count in notches: at 3.0 the ring rests
 * in the third notch, at 3.5 it stands right between two.
 */
object RingMath {

    /** How far a ring gives way past its last notch, in notches. */
    const val GIVE = 0.45f

    /** A ring let go slower than this, in notches per second, simply stays where it is. */
    const val STILL = 0.4f

    /**
     * What a ring held back by the notch at [stop] shows while it is pushed to [position]. Close to the
     * notch it hardly follows, further out it hurries to catch up; at [reach] both agree again.
     */
    fun cling(position: Float, stop: Float, reach: Float, depth: Float): Float {
        val away = position - stop
        if (depth <= 0f || reach <= 0f || abs(away) >= reach) return position
        val part = (abs(away) / reach).pow(1f + depth) * reach
        return if (away < 0f) stop - part else stop + part
    }

    /** The push that makes [cling] show [shown]; a finger catching a moving ring starts from it. */
    fun release(shown: Float, stop: Float, reach: Float, depth: Float): Float {
        val away = shown - stop
        if (depth <= 0f || reach <= 0f || abs(away) >= reach) return shown
        val part = (abs(away) / reach).pow(1f / (1f + depth)) * reach
        return if (away < 0f) stop - part else stop + part
    }

    /** Beyond the ends the ring moves less and less, and never further than [GIVE]. */
    fun resist(position: Float, first: Float, last: Float): Float = when {
        position < first -> first - soften(first - position)
        position > last -> last + soften(position - last)
        else -> position
    }

    private fun soften(excess: Float): Float = GIVE * (1f - 1f / (excess / GIVE + 1f))

    /** The ring has mass, so it reaches the finger a moment later. */
    fun follow(current: Float, wanted: Float, seconds: Float, lag: Float): Float =
        wanted + (current - wanted) * exp(-seconds / lag)

    /** Where friction would stop a ring let go at [velocity] notches per second. */
    fun coastEnd(position: Float, velocity: Float, glide: Float, furthest: Float): Float =
        position + (velocity * glide).coerceIn(-furthest, furthest)

    /**
     * Position [seconds] after a ring left [from] at [velocity] for [to]. It keeps its speed at the start
     * and arrives without swinging past, when [pace] comes from [paceFor].
     */
    fun settle(from: Float, to: Float, velocity: Float, seconds: Float, pace: Float): Float {
        val away = from - to
        return to + (away + (velocity + pace * away) * seconds) * exp(-pace * seconds)
    }

    /** Speed of [settle]; a ring that is already fast must not turn back at its goal. */
    fun paceFor(from: Float, to: Float, velocity: Float, least: Float): Float {
        val way = to - from
        return if (way * velocity > 0f) maxOf(least, velocity / way) else least
    }

    /** A notch holds a fast ring less than a slow one, otherwise it would rattle. */
    fun depthAt(speed: Float, depth: Float): Float = depth / (1f + speed / 6f)

    /** The turn from [position] to item [index] of an endless ring with [count] items that is shortest. */
    fun nearestTurn(position: Float, index: Int, count: Int): Float {
        val base = position - position.mod(count.toFloat()) + index
        return listOf(base - count, base, base + count).minBy { abs(it - position) }
    }

    // A ring seen from the front is a cylinder: marks crowd together and turn away towards the edges.

    /** Radius of a ring that fills [halfWidth] and shows its surface up to [EDGE] on both sides. */
    fun radius(halfWidth: Float): Float = halfWidth / sin(EDGE)

    fun angle(offset: Float, radius: Float): Float = offset / radius

    fun place(angle: Float, radius: Float): Float = radius * sin(angle)

    /** How narrow something looks at [angle]; 1 in the middle. */
    fun squeeze(angle: Float): Float = cos(angle)

    /** Distance along the surface that a tap [x] pixels beside the middle points at. */
    fun offsetAt(x: Float, radius: Float): Float = asin((x / radius).coerceIn(-1f, 1f)) * radius

    /** Half the visible part of the cylinder, in radians. */
    const val EDGE = 1.22f
}
