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
import com.retrocam.app.camera.ShotInfo
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saves finished photos to the gallery of the phone, together with notes about their look and how they were taken. */
class PhotoSaver(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    fun saveJpeg(
        bitmap: Bitmap,
        quality: Int = 98,
        metadata: RecipeExifMetadata? = null,
        shot: ShotInfo = ShotInfo(),
    ): Result<Uri> = save(namePrefix = "RetroCam", album = PHOTO_ALBUM) { uri ->
        val notes = notes(metadata, shot)
        write(uri) { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, if (notes == null) out else NotesInserter(out, notes))) {
                throw IllegalStateException("Bitmap.compress failed")
            }
        }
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

    /** A photo without its notes is still a photo, so nothing in here may stop it. */
    private fun notes(metadata: RecipeExifMetadata?, shot: ShotInfo): ByteArray? = try {
        val now = Date()
        ExifNotes(
            time = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(now),
            offset = SimpleDateFormat("XXX", Locale.US).format(now),
            shot = shot,
            comment = metadata?.let(RecipeExifMetadata::encode),
        ).segment()
    } catch (t: Throwable) {
        Log.w(TAG, "The notes of a photo could not be written", t)
        null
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
