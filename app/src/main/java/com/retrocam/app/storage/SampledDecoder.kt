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
        return decodeAt(
            GalleryPagination.computeInSampleSize(
                srcWidth = size.width,
                srcHeight = size.height,
                reqMaxEdge = maxEdgePx,
            ),
        )
    }
}
