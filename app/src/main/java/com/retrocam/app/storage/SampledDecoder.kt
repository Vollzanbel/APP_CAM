package com.retrocam.app.storage

/**
 * Two-step picture decoding (read the size, then decode at a fitting scale) without Android classes.
 *
 * The size step must return the size itself: Android's decoder always answers `null` for a
 * size-only read, so its return value says nothing about whether the file could be opened.
 */
object SampledDecoder {

    data class PictureSize(val width: Int, val height: Int)

    fun <T : Any> decode(
        maxEdgePx: Int,
        readSize: () -> PictureSize?,
        decodeAt: (sampleSize: Int) -> T?,
    ): T? {
        val size = readSize() ?: return null
        if (size.width <= 0 || size.height <= 0) return null
        return decodeAt(sampleSize(size, maxEdgePx))
    }

    /** The largest step that leaves the longer edge at least [maxEdgePx] long. */
    private fun sampleSize(size: PictureSize, maxEdgePx: Int): Int {
        if (maxEdgePx <= 0) return 1
        var step = 1
        while (maxOf(size.width, size.height) / (step * 2) >= maxEdgePx) step *= 2
        return step
    }
}
