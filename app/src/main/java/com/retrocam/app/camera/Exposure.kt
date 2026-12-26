package com.retrocam.app.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import com.retrocam.app.effects.EarlierPhoto

/** A photo that was taken but not developed, because the same film is exposed once more. */
class Exposure private constructor(
    /** Upright and whole, about as large as the moving picture. */
    val small: Bitmap,
    /** The photo as the camera made it, and how to get it upright; null when [small] is all there is. */
    private val jpeg: ByteArray?,
    private val turn: Int,
    private val mirrored: Boolean,
    /** The untouched photo was to be kept as well, and that did not work. */
    val originalFailed: Boolean,
) : EarlierPhoto {

    override val rotationDegrees: Int get() = turn
    override val mirrorHorizontal: Boolean get() = mirrored

    override fun <T> open(work: (Bitmap) -> T): T {
        if (jpeg == null) return work(small)
        val whole = checkNotNull(BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)) { DAMAGED }
        try {
            return work(whole)
        } finally {
            whole.recycle()
        }
    }

    companion object {
        /** From an upright copy of the moving picture. */
        fun of(picture: Bitmap) = Exposure(picture, null, 0, mirrored = false, originalFailed = false)

        /** From a photo of the camera: [turn] turns it upright, and after that it may have to be [mirrored]. */
        fun of(jpeg: ByteArray, turn: Int, mirrored: Boolean, originalFailed: Boolean): Exposure {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, size)
            val options = BitmapFactory.Options().apply { inSampleSize = sample(size.outWidth, size.outHeight) }
            val picture = checkNotNull(BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)) { DAMAGED }
            val upright = Matrix().apply {
                postRotate(turn.toFloat())
                if (mirrored) postScale(-1f, 1f)
            }
            val small = Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, upright, true)
            if (small !== picture) picture.recycle()
            return Exposure(small, jpeg, turn, mirrored, originalFailed)
        }

        /** Decoders keep fine detail clean for halves only, and only down to an eighth. */
        fun sample(width: Int, height: Int): Int = Integer.highestOneBit((minOf(width, height) / SHORT_SIDE).coerceIn(1, 8))

        private const val SHORT_SIDE = 1080
        private const val DAMAGED = "Gagal decode hasil JPEG kamera"
    }
}
