package com.retrocam.app.storage

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.MediaStore
import android.util.Log
import com.retrocam.app.video.VideoNotes
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The picture closest to [time] that can be shown quickly, upright and no larger than [edge]. */
fun MediaMetadataRetriever.frame(time: Long, edge: Int): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) return getScaledFrameAtTime(time, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, edge, edge)
    val full = getFrameAtTime(time, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
    val part = edge / maxOf(full.width, full.height).toFloat()
    return if (part >= 1f) full else Bitmap.createScaledBitmap(full, (full.width * part).toInt().coerceAtLeast(1), (full.height * part).toInt().coerceAtLeast(1), true)
}

/** Puts videos into the gallery of the phone. Others see one only when it is finished. */
class VideoStore(context: Context) {

    private val app = context.applicationContext
    private val resolver = app.contentResolver

    /** An empty place in the gallery, to be filled and then either kept or thrown away. */
    inner class Place internal constructor(val uri: Uri, val file: ParcelFileDescriptor) {

        fun keep(notes: VideoNotes) {
            // A video without its notes is still a video.
            runCatching { FileOutputStream(file.fileDescriptor).channel.let { VideoNotes.append(it, notes) } }
                .onFailure { Log.w(TAG, "The notes of a video could not be written", it) }
            runCatching { file.close() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            } else {
                runCatching { askToLookAgain() }.onFailure { Log.w(TAG, "The gallery does not know how long $uri is", it) }
            }
        }

        /** Before Android 10 the gallery only learns how long a video is when it is told to look into the file. */
        private fun askToLookAgain() {
            resolver.query(uri, arrayOf(MediaStore.Video.Media.DATA), null, null, null)?.use { row ->
                if (row.moveToFirst()) MediaScannerConnection.scanFile(app, arrayOf(row.getString(0)), arrayOf("video/mp4"), null)
            }
        }

        fun discard() {
            runCatching { file.close() }
            runCatching { resolver.delete(uri, null, null) }
        }
    }

    fun open(): Place {
        val name = "RetroCam_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$ALBUM")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)) { "Galeri tidak menerima video baru" }
        try {
            return Place(uri, checkNotNull(resolver.openFileDescriptor(uri, "rw")) { "Berkas video tidak bisa dibuka" })
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    fun notes(uri: Uri): VideoNotes? = runCatching {
        resolver.openFileDescriptor(uri, "r")?.use { file -> VideoNotes.read(FileInputStream(file.fileDescriptor).channel) }
    }.onFailure { Log.w(TAG, "Unable to read the notes of $uri", it) }.getOrNull()

    /** The first picture of a video, upright and no larger than [edge]; null when it cannot be read. */
    fun firstPicture(uri: Uri, edge: Int): Bitmap? {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(app, uri)
            reader.frame(0L, edge)
        } catch (t: RuntimeException) {
            Log.w(TAG, "No picture came out of $uri", t)
            null
        } finally {
            runCatching { reader.release() }
        }
    }

    companion object {
        private const val TAG = "VideoStore"
        const val ALBUM = "RetroCam"

        /** Bytes that are still free where the videos go. */
        fun room(): Long = runCatching { StatFs(Environment.getExternalStorageDirectory().path).availableBytes }.getOrDefault(Long.MAX_VALUE)
    }
}
