package com.retrocam.app.ui.layout

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.template.LayoutWork
import com.retrocam.app.template.TemplatePage

/** Makes the finished picture of a layout in full quality and puts it into the gallery of the phone. */
class LayoutPrinter(private val saver: PhotoSaver, context: Context, private val store: LayoutPhotoStore) {

    private val app = context.applicationContext

    /** Slow; call it off the main thread. */
    fun print(work: LayoutWork<LayoutPhoto>, notes: LayoutNotes): Result<Uri> = runCatching {
        val page = TemplatePage.arrange(work.template, work.edits)
        val photos = work.shown.toSortedMap()
        // Letters are measured off the main thread here, so nothing is shared with the screen.
        val measurer = TextMeasurer(createFontFamilyResolver(app), Density(1f), LayoutDirection.Ltr)
        val behind = page.backdrop?.let { photos[it] ?: photos.values.firstOrNull() }
        var last: Bitmap? = null
        val picture = composeLayout(page, work.edits, LayoutInk(measurer, notes, WordStage.FINISHED), behind?.let { blurred(it.picture) }) { slot, width, height ->
            // Everything is drawn at once, so the photo before this one is no longer needed.
            last?.recycle()
            val photo = photos[slot]
            last = photo?.let { store.print(it, width, height) }
            // A photo deleted in the meantime still has its picture from the screen.
            last?.asImageBitmap() ?: photo?.picture
        }
        last?.recycle()
        val bitmap = picture.asAndroidBitmap()
        val saved = saver.saveJpeg(
            bitmap = bitmap,
            metadata = photos.values.firstNotNullOfOrNull { it.facts.look },
            // The numbers of one photo out of many would only confuse.
            shot = photos.values.singleOrNull()?.facts?.shot ?: ShotInfo(),
        )
        bitmap.recycle()
        saved.getOrThrow()
    }
}
