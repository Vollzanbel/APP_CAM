package com.retrocam.app.ui.layout

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.asImageBitmap
import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.storage.BitmapScaler
import com.retrocam.app.storage.PhotoImporter
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.template.KeptLayout
import com.retrocam.app.template.PhotoFacts
import java.io.File
import java.util.Collections

/**
 * The photos of a layout that is being filled. Those taken for it wait in a folder of the app called [name] until
 * the layout is saved; photos of the phone stay where they are and are only read. Everything here is slow.
 */
class LayoutPhotoStore(context: Context, name: String) {

    private val app = context.applicationContext
    private val importer = PhotoImporter(app)

    // The system may empty the cache at any time, but never this place. It is no part of a backup either.
    private val folder = File(app.noBackupFilesDir, name)
    private val list = File(app.noBackupFilesDir, "$name.json")

    /** Photos of the phone that stay readable after the app was closed. */
    private val held: MutableSet<String> = Collections.synchronizedSet(HashSet())

    /** Photos just taken or opened, which are no part of the layout yet. */
    private val fresh: MutableSet<String> = Collections.synchronizedSet(HashSet())

    /** Puts a photo of the camera aside in full quality. The caller may recycle [photo] afterwards. */
    fun keep(photo: Bitmap, look: RecipeExifMetadata?, shot: ShotInfo): LayoutPhoto {
        folder.mkdirs()
        val now = System.currentTimeMillis()
        val file = File(folder, "$now.jpg")
        val source = Uri.fromFile(file).toString()
        fresh += source
        file.outputStream().use { out -> check(photo.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)) { "Foto tidak dapat disimpan sementara" } }
        return shown(photo, PhotoFacts(source = source, look = look, shot = shot, takenAt = now))
    }

    /** A photo of the phone; null when it cannot be read. */
    fun open(uri: Uri): LayoutPhoto? {
        fresh += uri.toString()
        hold(uri)
        val notes = importer.notes(uri)
        return open(PhotoFacts(uri.toString(), notes.metadata, notes.device, notes.shot, notes.takenAt ?: 0L))
    }

    fun open(facts: PhotoFacts): LayoutPhoto? {
        val photo = importer.loadCovering(Uri.parse(facts.source), SCREEN_EDGE, SCREEN_EDGE) ?: return null
        return shown(photo, facts).also { photo.recycle() }
    }

    /** The photo as large as it is. */
    fun full(photo: LayoutPhoto): Bitmap? = importer.load(Uri.parse(photo.facts.source), PhotoImporter.FULL_PIXELS)

    /** The photo in the size a finished picture needs. */
    fun print(photo: LayoutPhoto, width: Int, height: Int): Bitmap? = importer.loadCovering(Uri.parse(photo.facts.source), width, height)

    private fun shown(photo: Bitmap, facts: PhotoFacts): LayoutPhoto {
        val small = BitmapScaler.within(photo, SCREEN_EDGE)
        val sample = BitmapScaler.within(small, SAMPLE_EDGE)
        val pixels = IntArray(sample.width * sample.height)
        sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
        sample.recycle()
        return LayoutPhoto(facts, small.asImageBitmap(), pixels)
    }

    /** Asks the system to let the app read a chosen photo again after a restart. Not every place of a photo allows that. */
    private fun hold(uri: Uri) {
        runCatching { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.onSuccess { held += uri.toString() }
    }

    /** Deletes the photos in the folder of this store that nobody needs any more. Photos of the phone are never touched. */
    fun forgetAllBut(used: Set<String>) {
        fresh -= used
        folder.listFiles().orEmpty().filter { file -> Uri.fromFile(file).toString().let { it !in used && it !in fresh } }.forEach { it.delete() }
        for (source in held.toList().filter { it !in used && it !in fresh }) {
            runCatching { app.contentResolver.releasePersistableUriPermission(Uri.parse(source), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            held -= source
        }
    }

    fun write(layout: KeptLayout?) {
        runCatching { if (layout == null) list.delete() else list.writeText(layout.encode()) }.onFailure { Log.w(TAG, "The layout could not be kept", it) }
    }

    fun read(): KeptLayout? {
        val layout = runCatching { list.takeIf { it.exists() }?.readText() }.getOrNull()?.let(KeptLayout::decode) ?: return null
        held += layout.photos.values.map { it.source }.filter { it.startsWith("content:") }
        return layout
    }

    private companion object {
        const val TAG = "LayoutPhotoStore"

        /** Close to nothing is lost before the finished picture is made. */
        const val QUALITY = 97

        /** Longer side of the pictures on screen. */
        const val SCREEN_EDGE = 1440
        const val SAMPLE_EDGE = 40
    }
}
