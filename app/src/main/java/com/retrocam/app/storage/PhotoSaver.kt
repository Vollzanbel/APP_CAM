package com.retrocam.app.storage

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves processed photos to the Android MediaStore gallery with RetroCam EXIF recipe metadata.
 */
class PhotoSaver(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    fun saveJpeg(
        bitmap: Bitmap,
        quality: Int = 98,
        metadata: RecipeExifMetadata? = null,
    ): Result<Uri> = save(namePrefix = "RetroCam", album = PHOTO_ALBUM) { uri ->
        write(uri) { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                throw IllegalStateException("Bitmap.compress failed")
            }
        }
        if (metadata != null) writeRecipeExif(uri, metadata)
    }

    /** Keeps the camera's own JPEG as it is, in an album of its own; only its rotation is noted in the file. */
    fun saveOriginal(jpeg: ByteArray, rotationDegrees: Int): Result<Uri> =
        save(namePrefix = "Asli_RetroCam", album = ORIGINAL_ALBUM) { uri ->
            write(uri) { it.write(jpeg) }
            resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                exif.setAttribute(ExifInterface.TAG_ORIENTATION, exifOrientation(rotationDegrees).toString())
                exif.saveAttributes()
            }
        }

    private fun save(namePrefix: String, album: String, fill: (Uri) -> Unit): Result<Uri> {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${namePrefix}_$timestamp.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$album")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return Result.failure(IllegalStateException("MediaStore insert failed"))

        return try {
            fill(uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publish, null, null)
            }
            Result.success(uri)
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            Result.failure(t)
        }
    }

    private fun write(uri: Uri, block: (OutputStream) -> Unit) {
        val stream = resolver.openOutputStream(uri)
            ?: throw IllegalStateException("Unable to open output stream for $uri")
        stream.use { out ->
            block(out)
            out.flush()
        }
    }

    private fun writeRecipeExif(uri: Uri, metadata: RecipeExifMetadata) {
        try {
            val encoded = RecipeExifMetadata.encode(metadata)
            resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                exif.setAttribute(ExifInterface.TAG_USER_COMMENT, encoded)
                exif.saveAttributes()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed writing EXIF UserComment for $uri", t)
        }
    }

    companion object {
        private const val TAG = "PhotoSaver"

        /** Album of the finished photos, the only one the in-app gallery shows. */
        const val PHOTO_ALBUM = "RetroCam"
        const val ORIGINAL_ALBUM = "RetroCam Asli"

        /** EXIF orientation value for a picture that must be turned clockwise by [rotationDegrees]. */
        fun exifOrientation(rotationDegrees: Int): Int = when (rotationDegrees) {
            90 -> 6
            180 -> 3
            270 -> 8
            else -> 1
        }
    }
}
