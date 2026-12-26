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
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.camera.FrameTransform.Dimensions
import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.camera.shotInfo
import com.retrocam.app.effects.OverlayMath
import com.retrocam.app.effects.StampTime
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.sqrt

/** Opens any photo of the phone for editing: upright, and small enough for the memory. Never writes to it. */
class PhotoImporter(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    /** Null when the file is gone, damaged, or not a picture this phone can read. */
    fun load(uri: Uri, maxPixels: Long): Bitmap? = decode(uri) { width, height -> PhotoImportMath.sampleSize(width, height, maxPixels) }

    /** Large enough to fill [width] x [height] without becoming soft, as far as the photo itself is, and hardly larger. */
    fun loadCovering(uri: Uri, width: Int, height: Int): Bitmap? = decode(uri) { w, h -> PhotoImportMath.coverSample(w, h, width, height) }

    /** Size of the upright photo when it is opened with at most [maxPixels]; null when the file does not tell. */
    fun size(uri: Uri, maxPixels: Long): Dimensions? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val orientation = resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        val upright = FrameTransform.uprightDimensions(bounds.outWidth, bounds.outHeight, ExifOrientation.of(orientation ?: ExifInterface.ORIENTATION_NORMAL).degrees)
        val reduction = PhotoImportMath.sampleSize(upright.width, upright.height, maxPixels)
        Dimensions(upright.width / reduction, upright.height / reduction)
    }.getOrNull()

    /** [sample] gets the size of the upright photo and tells by how much to reduce it. */
    private fun decode(uri: Uri, sample: (width: Int, height: Int) -> Int): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decodeModern(uri, sample) else decodeLegacy(uri, sample)
    } catch (t: Throwable) {
        Log.w(TAG, "Failed opening a photo", t)
        null
    }

    /** What a photo tells about itself. */
    class Notes(
        /** For the date stamp; null when the file does not say. */
        val stamp: StampTime? = null,
        /** The same moment in milliseconds since 1970. */
        val takenAt: Long? = null,
        /** The look RetroCam gave the photo; null for photos made elsewhere. */
        val metadata: RecipeExifMetadata? = null,
        /** The camera the file names, such as "Canon EOS 600D". */
        val device: String? = null,
        val shot: ShotInfo = ShotInfo(),
    ) {
        val hasLook: Boolean get() = metadata != null
    }

    fun notes(uri: Uri): Notes = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            val time = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            Notes(
                stamp = PhotoImportMath.parseExifDate(time),
                takenAt = PhotoImportMath.parseExifTime(time),
                metadata = RecipeExifMetadata.decode(exif.getAttribute(ExifInterface.TAG_USER_COMMENT)),
                device = PhotoImportMath.deviceName(exif.getAttribute(ExifInterface.TAG_MAKE), exif.getAttribute(ExifInterface.TAG_MODEL)),
                shot = exif.shotInfo(),
            )
        }
    }.getOrNull() ?: Notes()

    private fun decodeModern(uri: Uri, sample: (Int, Int) -> Int): Bitmap {
        val source = ImageDecoder.createSource(resolver, uri)
        // ImageDecoder already turns the photo upright.
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            decoder.setTargetSampleSize(sample(info.size.width, info.size.height))
        }
    }

    private fun decodeLegacy(uri: Uri, sample: (Int, Int) -> Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val orientation = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.let { ExifOrientation.of(it ?: ExifInterface.ORIENTATION_NORMAL) }
        val lying = orientation.degrees % 180 != 0
        val reduction = if (lying) sample(bounds.outHeight, bounds.outWidth) else sample(bounds.outWidth, bounds.outHeight)
        val options = BitmapFactory.Options().apply {
            inSampleSize = Integer.highestOneBit(reduction * 2 - 1)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        return BitmapScaler.upright(bitmap, orientation)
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

    /**
     * Strongest reduction by halves that leaves enough of a picture to fill [needWidth] x [needHeight]. Only halves
     * keep fine detail clean; the rest of the way is left to whoever draws it.
     */
    fun coverSample(width: Int, height: Int, needWidth: Int, needHeight: Int, maxPixels: Long = PhotoImporter.FULL_PIXELS): Int {
        val spare = minOf(width / needWidth.coerceAtLeast(1), height / needHeight.coerceAtLeast(1)).coerceAtLeast(1)
        return maxOf(Integer.highestOneBit(spare), sampleSize(width, height, maxPixels))
    }

    /** Day and minute of "2019:07:04 18:22:10". Cameras without a set clock write zeros, which count as unknown. */
    fun parseExifDate(text: String?): StampTime? {
        val parts = text?.trim()?.substringBefore(' ')?.split(':')?.mapNotNull { it.toIntOrNull() } ?: return null
        if (parts.size != 3) return null
        val (year, month, day) = parts
        if (year !in 1900..2199 || month !in 1..12 || day !in 1..31) return null
        val clock = text.trim().substringAfter(' ', "").split(':').mapNotNull { it.toIntOrNull() }
        val minute = if (clock.size >= 2 && clock[0] in 0..23 && clock[1] in 0..59) clock[0] * 60 + clock[1] else null
        return StampTime(OverlayMath.encodeDateYmd(year, month, day), minute)
    }

    /** The moment of "2019:07:04 18:22:10". The file does not say where on earth, so it is taken as a time in [zone]. */
    fun parseExifTime(text: String?, zone: ZoneId = ZoneId.systemDefault()): Long? = try {
        text?.let { LocalDateTime.parse(it.trim().take(19), EXIF_TIME).atZone(zone).toInstant().toEpochMilli() }?.takeIf { it > 0L }
    } catch (_: DateTimeException) {
        null
    }

    /** The moment of "20260704T182210.000Z", as videos write it. A recorder without a clock starts at 1904 or 1970. */
    fun parseVideoTime(text: String?): Long? = try {
        text?.let { LocalDateTime.parse(it.trim().take(15), VIDEO_TIME).toInstant(ZoneOffset.UTC).toEpochMilli() }?.takeIf { it > OLDEST_VIDEO }
    } catch (_: DateTimeException) {
        null
    }

    /** Maker and model as people say them: files write "NIKON CORPORATION" and "NIKON D750", or only a code. */
    fun deviceName(make: String?, model: String?): String? {
        val name = model?.trim().orEmpty()
        val maker = make?.trim().orEmpty().substringBefore(' ')
        if (name.isEmpty()) return null
        if (maker.isEmpty() || name.startsWith(maker, ignoreCase = true)) return name
        val plain = maker.length > 3 && (maker == maker.uppercase() || maker == maker.lowercase())
        return "${if (plain) maker.lowercase().replaceFirstChar(Char::uppercase) else maker} $name"
    }

    private val EXIF_TIME = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")
    private val VIDEO_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private const val OLDEST_VIDEO = 315_532_800_000L // 1980
}
