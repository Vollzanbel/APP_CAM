package com.retrocam.app.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.camera.shotInfo
import com.retrocam.app.effects.OverlayMath
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.sqrt

/** Opens any photo of the phone for editing: upright, and small enough for the memory. Never writes to it. */
class PhotoImporter(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    /** Null when the file is gone, damaged, or not a picture this phone can read. */
    fun load(uri: Uri, maxPixels: Long): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decodeModern(uri, maxPixels) else decodeLegacy(uri, maxPixels)
    } catch (t: Throwable) {
        Log.w(TAG, "Failed opening photo for editing", t)
        null
    }

    /** What a photo tells about itself. */
    class Notes(
        /** Day it was taken as yymmdd, for the date stamp; null when the file does not say. */
        val takenOn: Int? = null,
        /** True for photos that RetroCam already gave a look. */
        val hasLook: Boolean = false,
        val shot: ShotInfo = ShotInfo(),
    )

    fun notes(uri: Uri): Notes = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            Notes(
                takenOn = PhotoImportMath.parseExifDate(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)),
                hasLook = RecipeExifMetadata.decode(exif.getAttribute(ExifInterface.TAG_USER_COMMENT)) != null,
                shot = exif.shotInfo(),
            )
        }
    }.getOrNull() ?: Notes()

    private fun decodeModern(uri: Uri, maxPixels: Long): Bitmap {
        val source = ImageDecoder.createSource(resolver, uri)
        // ImageDecoder already turns the photo upright.
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            decoder.setTargetSampleSize(PhotoImportMath.sampleSize(info.size.width, info.size.height, maxPixels))
        }
    }

    private fun decodeLegacy(uri: Uri, maxPixels: Long): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = Integer.highestOneBit(
                PhotoImportMath.sampleSize(bounds.outWidth, bounds.outHeight, maxPixels) * 2 - 1,
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val orientation = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        return BitmapScaler.upright(bitmap, ExifOrientation.of(orientation))
    }

    companion object {
        private const val TAG = "PhotoImporter"

        /** Full 12 to 16 MP photos stay complete; larger ones are reduced so that editing cannot run out of memory. */
        const val FULL_PIXELS = 16_500_000L
        const val PREVIEW_PIXELS = 1_600_000L
    }
}

object PhotoImportMath {

    /** Smallest whole reduction that brings a picture to at most [maxPixels]. */
    fun sampleSize(width: Int, height: Int, maxPixels: Long): Int {
        val pixels = width.toLong() * height
        if (pixels <= maxPixels || maxPixels <= 0L) return 1
        return ceil(sqrt(pixels.toDouble() / maxPixels)).toInt()
    }

    /** "2019:07:04 18:22:10" -> 190704. Cameras without a set clock write zeros, which count as unknown. */
    fun parseExifDate(text: String?): Int? {
        val parts = text?.trim()?.substringBefore(' ')?.split(':')?.mapNotNull { it.toIntOrNull() } ?: return null
        if (parts.size != 3) return null
        val (year, month, day) = parts
        if (year !in 1900..2199 || month !in 1..12 || day !in 1..31) return null
        return OverlayMath.encodeDateYmd(year, month, day)
    }

    fun dateYmd(epochMillis: Long): Int {
        val calendar = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return OverlayMath.encodeDateYmd(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH),
        )
    }
}
