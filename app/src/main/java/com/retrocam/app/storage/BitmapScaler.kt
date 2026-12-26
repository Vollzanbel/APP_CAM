package com.retrocam.app.storage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.retrocam.app.edit.Framing
import kotlin.math.roundToInt

object BitmapScaler {

    /** Centre crop of [source] in exactly [width] x [height]. Always a new bitmap; [source] stays untouched. */
    fun cropTo(source: Bitmap, width: Int, height: Int): Bitmap {
        val crop = centerCrop(source.width, source.height, width, height)
        var current = Bitmap.createBitmap(source, crop.left, crop.top, crop.width, crop.height)
        // Halving first keeps fine detail from turning into jagged edges on large reductions.
        while (current.width >= width * 2 && current.height >= height * 2) {
            current = replace(current, source, Bitmap.createScaledBitmap(current, current.width / 2, current.height / 2, true))
        }
        if (current.width != width || current.height != height) {
            current = replace(current, source, Bitmap.createScaledBitmap(current, width, height, true))
        }
        return if (current === source) source.copy(Bitmap.Config.ARGB_8888, false) else current
    }

    /** [source] with a longer side of at most [edge]. Always a new bitmap; [source] stays untouched. */
    fun within(source: Bitmap, edge: Int): Bitmap {
        val scale = minOf(1f, edge.toFloat() / maxOf(source.width, source.height))
        return cropTo(source, (source.width * scale).roundToInt().coerceAtLeast(1), (source.height * scale).roundToInt().coerceAtLeast(1))
    }

    /** [source] turned upright according to its EXIF orientation; [source] is recycled when a copy was needed. */
    fun upright(source: Bitmap, orientation: ExifOrientation): Bitmap {
        if (orientation == ExifOrientation.NORMAL) return source
        val matrix = Matrix().apply {
            if (orientation.mirrored) postScale(-1f, 1f)
            postRotate(orientation.degrees.toFloat())
        }
        val turned = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (turned !== source) source.recycle()
        return turned
    }

    /** What [framing] keeps of [source]; [source] itself when that is all of it. It is never altered. */
    fun framed(source: Bitmap, framing: Framing): Bitmap {
        if (framing.isWhole) return source
        val size = framing.size(source.width, source.height)
        val kept = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        val places = Matrix().apply { setValues(framing.matrix(source.width, source.height)) }
        Canvas(kept).drawBitmap(source, places, Paint(Paint.FILTER_BITMAP_FLAG))
        return kept
    }

    private fun replace(old: Bitmap, keep: Bitmap, new: Bitmap): Bitmap {
        if (old !== keep && old !== new) old.recycle()
        return new
    }
}

data class CropBox(val left: Int, val top: Int, val width: Int, val height: Int)

/** Largest centred part of a picture that has the shape [targetWidth] : [targetHeight]. */
fun centerCrop(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int): CropBox {
    val scale = minOf(sourceWidth.toFloat() / targetWidth, sourceHeight.toFloat() / targetHeight)
    val width = (targetWidth * scale).roundToInt().coerceIn(1, sourceWidth)
    val height = (targetHeight * scale).roundToInt().coerceIn(1, sourceHeight)
    return CropBox((sourceWidth - width) / 2, (sourceHeight - height) / 2, width, height)
}

/** EXIF orientation values 1..8 as "mirror left-right, then turn clockwise". */
enum class ExifOrientation(val degrees: Int, val mirrored: Boolean) {
    NORMAL(0, false),
    MIRRORED(0, true),
    TURNED_180(180, false),
    MIRRORED_180(180, true),
    MIRRORED_270(270, true),
    TURNED_90(90, false),
    MIRRORED_90(90, true),
    TURNED_270(270, false),
    ;

    companion object {
        /** Unknown or missing values count as upright. */
        fun of(exifValue: Int): ExifOrientation = entries.getOrNull(exifValue - 1) ?: NORMAL
    }
}
