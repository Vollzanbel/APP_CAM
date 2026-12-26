package com.retrocam.app.video

import kotlin.math.abs
import kotlin.math.ln

/** What a camera can film. The phone tells it before the camera is opened. */
data class VideoAbilities(
    /** The most pictures per second for every size, as long as each of them gets its look right away. */
    val fastest: Map<VideoSize, Int> = mapOf(VideoSize.HD to 30, VideoSize.FULL_HD to 30),
    /** Paces the camera holds while it measures the light by itself. */
    val held: Set<Int> = setOf(30),
    /** The app may set how long every picture takes, and with that any pace up to the fastest. */
    val ownPace: Boolean = false,
    /** Paces of the fast sessions, where the look follows after the recording. */
    val fast: Map<VideoSize, Set<Int>> = emptyMap(),
    /** The camera can steady the picture on the screen and in the video alike. */
    val steady: Boolean = false,
    /** The pace of a video that exists already; nobody can choose another one. */
    val taken: Int? = null,
) {
    private val paces: List<Int> get() = taken?.let(::listOf) ?: VideoOrder.RATES

    val sizes: List<VideoSize> get() = VideoSize.entries.filter { rates(it).isNotEmpty() }

    /** Every pace that works with at least one size. */
    val rates: List<Int> get() = paces.filter { rate -> VideoSize.entries.any { supports(it, rate) } }

    fun rates(size: VideoSize): List<Int> = paces.filter { supports(size, it) }

    fun supports(size: VideoSize, rate: Int): Boolean =
        if (rate > VideoOrder.MOST_LIVE_RATE) rate in fast[size].orEmpty() else rate <= (fastest[size] ?: 0) && (rate in held || ownPace)

    /** The camera would leave this pace whenever it gets darker, so the app has to look after the light. */
    fun needsOwnLight(rate: Int): Boolean = rate <= VideoOrder.MOST_LIVE_RATE && rate !in held

    /** The camera has just failed at this pace in this size, so nothing that is harder will work either. */
    fun without(size: VideoSize, rate: Int): VideoAbilities =
        copy(fast = fast.mapValues { (each, rates) -> if (each >= size) rates.filter { it < rate }.toSet() else rates }.filterValues { it.isNotEmpty() })

    /** Another size, with the closest pace it can keep. */
    fun withSize(order: VideoOrder, size: VideoSize): VideoOrder = if (rates(size).isEmpty()) order else fitted(order.copy(size = size, rate = rates(size).nearest(order.rate)))

    /** Another pace, with the closest size that is fast enough. */
    fun withRate(order: VideoOrder, rate: Int): VideoOrder {
        val possible = sizes.filter { supports(it, rate) }
        val size = possible.lastOrNull { it <= order.size } ?: possible.firstOrNull() ?: return order
        return fitted(order.copy(size = size, rate = rate))
    }

    /** The order as this camera can carry it out. */
    fun allowed(order: VideoOrder): VideoOrder = when {
        supports(order.size, order.rate) -> fitted(order)
        order.rate in rates -> withRate(order, order.rate)
        else -> rates.takeIf { it.isNotEmpty() }?.let { withRate(order, it.nearest(order.rate)) } ?: order
    }

    /** Slow motion ends where too few pictures would be left. */
    private fun fitted(order: VideoOrder): VideoOrder = order.copy(speed = VideoSpeeds.nearest(order.rate, order.speed))

    private fun List<Int>.nearest(rate: Int): Int = minBy { abs(ln(it.toFloat() / rate)) }
}
