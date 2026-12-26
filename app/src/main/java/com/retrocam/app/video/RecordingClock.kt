package com.retrocam.app.video

/**
 * Turns the times of the camera and of the microphone into times of the video. Everything runs on the clock of
 * `System.nanoTime`. The pictures come from one thread and the sound from another, always a little late, so a time
 * is judged by when it happened and not by when it arrives.
 */
class RecordingClock(private val start: Long) {

    /** Beginning and end of every pause; the last one may still be open. */
    private val pauses = ArrayList<LongArray>()

    val isPaused: Boolean
        @Synchronized get() = pauses.lastOrNull()?.get(1) == OPEN

    @Synchronized
    fun pause(now: Long) {
        if (pauses.lastOrNull()?.get(1) != OPEN) pauses += longArrayOf(now, OPEN)
    }

    @Synchronized
    fun resume(now: Long) {
        pauses.lastOrNull()?.takeIf { it[1] == OPEN }?.set(1, now)
    }

    /** Time since the start without the pauses, or null for what happened before the start or during a pause. */
    @Synchronized
    fun place(time: Long): Long? {
        if (time < start) return null
        var rest = 0L
        for ((from, to) in pauses) {
            if (time < from) break
            if (time < to) return null
            rest += to - from
        }
        return time - start - rest
    }

    /** How long the recording is at this moment. */
    @Synchronized
    fun length(now: Long): Long {
        val until = pauses.lastOrNull()?.takeIf { it[1] == OPEN }?.get(0) ?: now
        return (until - start - pauses.filter { it[1] != OPEN }.sumOf { it[1] - it[0] }).coerceAtLeast(0L)
    }

    private operator fun LongArray.component1() = this[0]
    private operator fun LongArray.component2() = this[1]

    private companion object {
        const val OPEN = Long.MAX_VALUE
    }
}

/**
 * Translates the time stamps of a camera to the clock of `System.nanoTime`. Some cameras count the time since the phone
 * was started, others leave out the time it has slept, and a few have a clock of their own; for those the first picture
 * counts as taken when it arrives. The first picture decides for all of them, so the steps between them stay true.
 */
class StampClock {
    private var shift: Long? = null

    fun taken(stamp: Long, nanoTime: Long, sinceBoot: Long): Long {
        shift?.let { if (nanoTime - (stamp + it) in 0..LATEST) return stamp + it }
        val found = when {
            nanoTime - stamp in 0..LATEST -> 0L
            sinceBoot - stamp in 0..LATEST -> nanoTime - sinceBoot
            else -> nanoTime - stamp
        }
        shift = found
        return stamp + found
    }

    private companion object {
        /** No picture takes longer than this from the sensor to the app. */
        const val LATEST = 2_000_000_000L
    }
}
