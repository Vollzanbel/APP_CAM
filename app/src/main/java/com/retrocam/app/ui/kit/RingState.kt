package com.retrocam.app.ui.kit

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.currentCoroutineContext

/** How heavy a ring is. */
@Immutable
data class RingWeight(
    /** How firmly a notch holds the ring; 0 turns freely. */
    val depth: Float,
    /** How long the ring stays behind the finger, in seconds. */
    val lag: Float,
    /** How long friction takes to stop the ring, in seconds. */
    val glide: Float,
    /** The longest way a ring turns by itself after one push, in notches. */
    val furthest: Float,
) {
    companion object {
        /** Names, modes: every step is a decision. */
        val HEAVY = RingWeight(depth = 1.1f, lag = 0.034f, glide = 0.24f, furthest = 9f)

        /** Values with many small lines. */
        val FINE = RingWeight(depth = 0.7f, lag = 0.030f, glide = 0.20f, furthest = 45f)

        /** The menu with the pictures. */
        val MENU = RingWeight(depth = 0.9f, lag = 0.030f, glide = 0.30f, furthest = 9f)
    }
}

/**
 * Where a ring may rest and where it clicks. Without [stops] every whole number is a notch. With them
 * only those places hold the ring back, and it may rest anywhere in between.
 */
@Immutable
class RingTrack(
    /** Null for a ring without an end. */
    val range: ClosedFloatingPointRange<Float>?,
    private val stops: FloatArray? = null,
    /** Lines that click in passing; without them every whole number does. */
    private val clicks: FloatArray? = null,
    /** How far around a stop the ring is held back. */
    val reach: Float = 0.5f,
) {
    val free: Boolean get() = stops != null

    fun nearestStop(position: Float): Float {
        val list = stops ?: return position.roundToInt().toFloat()
        return if (list.isEmpty()) Float.NaN else list[nearest(list, position)]
    }

    /** Number of the last line that was passed; a change is one click. */
    fun line(position: Float): Int {
        val list = clicks ?: return if (stops == null) position.roundToInt() else floor(position + 0.001f).toInt()
        val at = list.binarySearch(position + 0.001f)
        return if (at >= 0) at else -at - 2
    }

    private fun nearest(list: FloatArray, position: Float): Int {
        val at = list.binarySearch(position)
        if (at >= 0) return at
        val after = (-at - 1).coerceAtMost(list.lastIndex)
        val before = (after - 1).coerceAtLeast(0)
        return if (position - list[before] <= list[after] - position) before else after
    }
}

/** Position and motion of one ring. Every part that turns uses it, so all of them have the same mass. */
@Stable
class RingState(position: Float = 0f) {

    /** Place the ring is pushed to; what is drawn is [shown]. */
    var position by mutableFloatStateOf(position)
        private set
    var shown by mutableFloatStateOf(position)
        private set

    /** True while a finger, its own swing, or the app turns the ring. */
    var turning by mutableStateOf(false)
        private set

    /** True only while a finger holds it. */
    var held by mutableStateOf(false)
        private set

    private var wanted = position
    private var depth = 0f
    private val mutex = MutatorMutex()

    fun jumpTo(place: Float) {
        wanted = place
        position = place
        shown = place
    }

    /** A finger takes hold. Caught in the middle of a swing, the ring must not jump. */
    fun grab(track: RingTrack, weight: RingWeight) {
        if (depth == 0f) depth = weight.depth
        position = grip(shown, track)
        wanted = position
        held = true
    }

    /** Moves the finger's place; [follow] lets the ring come after it. */
    fun pull(notches: Float) {
        wanted += notches
    }

    /** Runs as long as the finger is down. */
    suspend fun follow(track: RingTrack, weight: RingWeight, events: RingEvents) = mutex.mutate(MutatePriority.UserInput) {
        turning = true
        held = true
        var waited = 0f
        var reported = Float.NaN
        try {
            eachFrame { seconds, _ ->
                val last = position
                position = RingMath.follow(position, wanted, seconds, weight.lag)
                show(track, weight, seconds, events)
                waited = if (abs(position - last) < 0.004f) waited + seconds else 0f
                val place = if (waited > WAIT_SECONDS) restUnderFinger(track) else Float.NaN
                if (!place.isNaN() && place != reported) {
                    reported = place
                    events.onRest(place)
                }
                true
            }
        } finally {
            held = false
            turning = false
        }
    }

    /** The finger lets go at [velocity] notches per second. */
    suspend fun letGo(velocity: Float, track: RingTrack, weight: RingWeight, events: RingEvents) = mutex.mutate(MutatePriority.UserInput) {
        turning = true
        try {
            val from = position
            val speed = if (abs(velocity) < RingMath.STILL) 0f else velocity
            val coast = RingMath.coastEnd(from, speed, weight.glide, weight.furthest)
            val end = restingPlace(coast, track)
            val struck = track.range?.let { coast !in it && from in it } ?: false
            val pace = RingMath.paceFor(from, end, speed, SNAP_PACE)
            if (motionAllowed()) {
                eachFrame { seconds, elapsed ->
                    position = RingMath.settle(from, end, speed, elapsed, pace)
                    show(track, weight, seconds, events)
                    abs(position - end) > 0.0015f && elapsed < LONGEST_SECONDS
                }
            }
            jumpTo(end)
            events.onMove(end)
            if (struck) events.onEnd() else events.onLand(end, abs(end - from))
        } finally {
            turning = false
        }
    }

    /** Turned by the app, for example because something was chosen in a list. */
    suspend fun glideTo(target: Float, track: RingTrack, weight: RingWeight) = mutex.mutate(MutatePriority.Default) {
        turning = true
        try {
            // From far away only the last part is shown; the rest would be a blur.
            val from = if (abs(target - position) > weight.furthest) target - weight.furthest * (if (target > position) 1f else -1f) else position
            depth = weight.depth
            if (motionAllowed()) {
                eachFrame { _, elapsed ->
                    position = RingMath.settle(from, target, 0f, elapsed, GLIDE_PACE)
                    shown = hold(position, track)
                    abs(position - target) > 0.002f && elapsed < LONGEST_SECONDS
                }
            }
            jumpTo(target)
        } finally {
            turning = false
        }
    }

    /** Calls [step] for every picture until it returns false; it gets the time of this picture and in total. */
    private suspend inline fun eachFrame(step: (seconds: Float, elapsed: Float) -> Boolean) {
        var before = withFrameNanos { it }
        var elapsed = 0f
        while (true) {
            val now = withFrameNanos { it }
            // A stutter of the phone must not throw the ring around.
            val seconds = ((now - before) / 1e9f).coerceIn(0f, 0.05f)
            before = now
            elapsed += seconds
            if (!step(seconds, elapsed)) return
        }
    }

    /** False when animations are switched off on the phone. */
    private suspend fun motionAllowed(): Boolean = currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f

    private fun restUnderFinger(track: RingTrack): Float {
        if (track.free) return shown
        val stop = track.nearestStop(position)
        return if (abs(shown - stop) <= 0.2f) stop else Float.NaN
    }

    private fun show(track: RingTrack, weight: RingWeight, seconds: Float, events: RingEvents) {
        val line = track.line(shown)
        val before = shown
        val range = track.range
        val bounded = if (range == null) position else RingMath.resist(position, range.start, range.endInclusive)
        shown = hold(bounded, track)
        val speed = if (seconds > 0f) abs(shown - before) / seconds else 0f
        depth = RingMath.follow(depth, RingMath.depthAt(speed, weight.depth), seconds, 0.08f)
        if (track.line(shown) != line && (range == null || shown in range.start - 0.02f..range.endInclusive + 0.02f)) {
            events.onLine(track.line(shown), speed)
        }
        if (range != null && (before in range) && shown !in range) events.onEnd()
        events.onMove(if (range == null) shown else shown.coerceIn(range))
    }

    private fun hold(place: Float, track: RingTrack): Float {
        val stop = track.nearestStop(place)
        return if (stop.isNaN()) place else RingMath.cling(place, stop, track.reach, depth)
    }

    private fun grip(shown: Float, track: RingTrack): Float {
        val stop = track.nearestStop(shown)
        return if (stop.isNaN()) shown else RingMath.release(shown, stop, track.reach, depth)
    }

    private fun restingPlace(place: Float, track: RingTrack): Float {
        val range = track.range
        val inside = if (range == null) place else place.coerceIn(range)
        val stop = track.nearestStop(inside)
        if (stop.isNaN()) return inside
        if (!track.free || abs(stop - inside) < track.reach * 0.6f) return if (range == null) stop else stop.coerceIn(range)
        return inside
    }

    private companion object {
        const val WAIT_SECONDS = 0.22f
        const val LONGEST_SECONDS = 3f
        const val SNAP_PACE = 15f
        const val GLIDE_PACE = 11f
    }
}

/** What happens while a ring turns. */
interface RingEvents {
    /** Place under the marker, reported for every picture. */
    fun onMove(place: Float) = Unit

    /** A line passed the marker at [speed] notches per second. */
    fun onLine(line: Int, speed: Float) = Unit

    /** The finger still holds the ring, but waits at [place]. */
    fun onRest(place: Float) = Unit

    /** The ring lies still at [place] after turning by itself over [distance] notches. */
    fun onLand(place: Float, distance: Float) = Unit

    /** The ring was pushed against its end, by a finger or by its own swing. */
    fun onEnd() = Unit
}
