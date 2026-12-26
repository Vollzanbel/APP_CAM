package com.retrocam.app.video

import kotlin.math.abs
import kotlin.math.ln

/** What a finished video is like. */
data class VideoFacts(
    /** Size of a picture as it is stored, before it is turned upright. */
    val size: PixelSize,
    /** How far the pictures have to be turned clockwise to be upright. */
    val rotation: Int = 0,
    val lengthUs: Long = 0L,
    /** Pictures per second. */
    val rate: Int = 30,
    val hasSound: Boolean = false,
    /** Its colours are made for screens that shine brighter than usual. */
    val isBright: Boolean = false,
) {
    /** Size of a picture the way people see it. */
    val shown: PixelSize get() = if (rotation % 180 == 0) size else PixelSize(size.height, size.width)
    val isUpright: Boolean get() = shown.height >= shown.width

    private val long: Int get() = maxOf(size.width, size.height)
    private val short: Int get() = minOf(size.width, size.height).coerceAtLeast(1)

    /** What can still be chosen for a new video: the pace is given, and nothing gets better by being made larger. */
    val abilities: VideoAbilities
        get() {
            val sizes = VideoSize.entries.filter { it.shortSide <= short * ALMOST || it.longSide <= long * ALMOST }.ifEmpty { listOf(VideoSize.entries.first()) }
            return VideoAbilities(fastest = sizes.associateWith { rate }, held = setOf(rate), fast = sizes.associateWith { setOf(rate) }, taken = rate)
        }

    /** The new video that is most like this one. The shapes of the cinema lie across, so they are no match for one that stands. */
    val order: VideoOrder
        get() = VideoOrder(
            size = abilities.sizes.last(),
            rate = rate,
            shape = VideoShape.entries.filter { !it.cinema || !isUpright }.minBy { abs(ln(it.ratio * short / long)) },
            steady = false,
        )

    private companion object {
        /** Some encoders cut off a few rows. */
        const val ALMOST = 1.05f
    }
}

/** The part of a video that is used, in microseconds. */
data class ClipPart(val from: Long, val until: Long) {
    val length: Long get() = until - from

    fun startingAt(time: Long): ClipPart = copy(from = time.coerceIn(0L, (until - LEAST).coerceAtLeast(0L)))

    fun endingAt(time: Long, whole: Long): ClipPart = copy(until = time.coerceIn(minOf(from + LEAST, whole), whole))

    companion object {
        /** Half a second. Anything shorter is no video. */
        const val LEAST = 500_000L
    }
}
