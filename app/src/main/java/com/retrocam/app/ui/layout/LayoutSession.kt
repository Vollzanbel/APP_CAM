package com.retrocam.app.ui.layout

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.template.LayoutWork
import com.retrocam.app.template.PhotoTemplate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The layouts that are being filled right now. */
class LayoutSessions(application: Application) : AndroidViewModel(application) {

    /** Filled photo by photo with the camera. */
    val camera = LayoutSession(application, viewModelScope, "susunan")

    /** Filled with photos that were already there. */
    val gallery = LayoutSession(application, viewModelScope, "susunan_galeri")
}

/** One layout with its photos. It survives turning the phone, visits to other screens, and the end of the app. */
@Stable
class LayoutSession(application: Application, private val scope: CoroutineScope, name: String) {

    val bench = LayoutBench()
    val desk = LayoutDesk()
    private val store = LayoutPhotoStore(application, name)
    private val saver = PhotoSaver(application)
    private val printer = LayoutPrinter(saver, application, store)

    /** What is being done; nothing can be changed meanwhile. */
    var busy by mutableStateOf<String?>(null)
        private set

    /** Something the user has to know. The screen shows it and takes it away. */
    var message by mutableStateOf<String?>(null)

    /** A picture went into the gallery just now. The screen says so and takes it away. */
    var saved by mutableStateOf(false)

    /** False until it is known whether a layout was left unfinished last time. */
    var ready by mutableStateOf(false)
        private set
    private var asked = false

    /** Brings back what was left unfinished, and keeps every change from then on. */
    fun restore(templates: List<PhotoTemplate>) {
        if (asked) return
        asked = true
        scope.launch {
            val kept = withContext(Dispatchers.IO) { store.read() }
            val template = kept?.own ?: templates.firstOrNull { it.id == kept?.template }
            if (kept != null && template != null) {
                val photos = withContext(Dispatchers.IO) { kept.photos.mapNotNull { (place, facts) -> store.open(facts)?.let { place to it } }.toMap() }
                // Somebody quick may have begun something new.
                if (bench.work == null) bench.start(LayoutWork(template, photos, kept.edits))
            }
            ready = true
            tidy()
            snapshotFlow { bench.work }.collectLatest { work ->
                delay(KEEP_PAUSE_MS)
                withContext(Dispatchers.IO) { store.write(work?.kept()) }
            }
        }
    }

    /** Puts a photo of the camera aside. Slow; the camera calls it off the main thread. */
    fun keep(photo: Bitmap, look: RecipeExifMetadata?, shot: ShotInfo): LayoutPhoto = store.keep(photo, look, shot)

    fun take(place: Int, photo: LayoutPhoto) {
        bench.take(place, photo)
        tidy()
    }

    /**
     * Opens photos of the phone and puts them into the empty places, the first one [at] a certain place. [layout]
     * chooses a layout for so many photos when there are none yet.
     */
    fun fill(uris: List<Uri>, at: Int? = null, layout: ((Int) -> PhotoTemplate?)? = null) {
        if (uris.isEmpty() || busy != null) return
        if (layout != null && bench.photos.isEmpty()) start(LayoutWork(layout(uris.size) ?: return))
        busy = "Memuat foto"
        scope.launch {
            val photos = uris.mapIndexedNotNull { index, uri ->
                if (uris.size > 1) busy = "Memuat foto ${index + 1}/${uris.size}"
                withContext(Dispatchers.IO) { store.open(uri) }
            }
            bench.fill(photos, at)
            tidy()
            busy = null
            val waiting = bench.work?.waiting ?: 0
            message = when {
                photos.isEmpty() -> "Foto ini tidak bisa dibuka"
                photos.size < uris.size -> "${uris.size - photos.size} foto tidak bisa dibuka"
                waiting > 0 -> "$waiting foto menunggu susunan yang lebih besar"
                else -> return@launch
            }
        }
    }

    /** Makes the finished picture. The bench is then clear for the next photos on the same layout. */
    fun save(catalog: RecipeCatalog, own: List<OwnCombo>, memory: LayoutMemory) {
        val work = bench.work ?: return
        if (busy != null) return
        busy = "Menyimpan susunan"
        val notes = bench.notes(catalog, own)
        scope.launch {
            val result = withContext(Dispatchers.Default) { printer.print(work, notes) }
            busy = null
            result.fold(
                onSuccess = {
                    memory.used(work.template.id, work.edits.texts.values.mapNotNull { it.written })
                    start(work.forNext())
                    saved = true
                },
                onFailure = { message = "Susunan gagal disimpan. ${it.localizedMessage.orEmpty()}".trim() },
            )
        }
    }

    /** Puts one photo that was taken for the layout into the gallery by itself. */
    fun saveSingle(place: Int) {
        val photo = bench.photos[place] ?: return
        if (busy != null) return
        busy = "Menyimpan foto ${place + 1}"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val full = checkNotNull(store.full(photo)) { "Foto ini tidak bisa dibaca" }
                    saver.saveJpeg(bitmap = full, metadata = photo.facts.look, shot = photo.facts.shot).also { full.recycle() }.getOrThrow()
                }
            }
            busy = null
            message = if (result.isSuccess) "Foto ${place + 1} tersimpan di galeri" else "Foto ${place + 1} gagal disimpan"
        }
    }

    /** The same layout again, with no photos and as it was designed. */
    fun startOver() {
        start(LayoutWork(bench.template ?: return))
    }

    /** Nothing lies here any more. */
    fun clear() = start(null)

    fun start(work: LayoutWork<LayoutPhoto>?) {
        bench.start(work)
        desk.reset()
        tidy()
    }

    /** Photos that were replaced must not fill the storage of the phone. */
    private fun tidy() {
        val used = bench.used
        scope.launch(Dispatchers.IO) { store.forgetAllBut(used) }
    }

    private companion object {
        const val KEEP_PAUSE_MS = 700L
    }
}
