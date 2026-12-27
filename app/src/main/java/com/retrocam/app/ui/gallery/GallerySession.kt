package com.retrocam.app.ui.gallery

import android.app.Application
import android.util.LruCache
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.retrocam.app.storage.GalleryEntry
import com.retrocam.app.storage.GalleryItem
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The gallery with everything that was opened in it. It stays as it is while a photo is edited or laid out, and is put
 * away when the user goes back to the camera.
 */
class GallerySession(application: Application) : AndroidViewModel(application) {

    private val repository = GalleryRepository(application)
    val search = GallerySearch(application, repository)
    lateinit var library: GalleryLibrary

    /** Everything there is; the last one that was finished comes first. */
    var entries by mutableStateOf<List<GalleryEntry>>(emptyList())
        private set

    /** False until the phone has answered for the first time. */
    var isRead by mutableStateOf(false)
        private set

    /** Why the phone gave no answer, so that this is never shown as an empty gallery. */
    var error by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)

    /** The number of the photo or video that fills the screen. */
    var opened by mutableStateOf<Long?>(null)
        private set

    /** The last one that did. It is circled on the contact sheet, so that its place is found again. */
    var lookedAt by mutableStateOf<Long?>(null)
        private set

    val place = LazyGridState()
    private val items = mutableStateMapOf<Long, GalleryItem>()
    private val pictures = LruCache<Long, ImageBitmap>(KEPT_PICTURES)
    private var reading: Job? = null

    /** What lies on the contact sheet: everything, or what was found. */
    val shown: List<GalleryEntry> get() = if (search.isOpen) search.found.all else entries

    private val numbers by derivedStateOf { entries.withIndex().associate { (index, entry) -> entry.mediaId to entries.size - index } }

    /** Frames are counted from the first photo ever made. */
    fun numberOf(entry: GalleryEntry): Int = numbers[entry.mediaId] ?: 1

    /** Asks the phone what is there now. New photos come in at the front without moving what the user looks at. */
    fun refresh() {
        reading?.cancel()
        reading = viewModelScope.launch {
            val answer = withContext(Dispatchers.IO) { repository.entries() }
            answer.onSuccess(::take)
            error = answer.exceptionOrNull()?.let { it.localizedMessage ?: it.javaClass.simpleName }
            isRead = true
        }
    }

    private fun take(now: List<GalleryEntry>) {
        if (now == entries) return
        val atTop = !place.canScrollBackward
        entries = now
        search.entries = now
        if (atTop) place.requestScrollToItem(0)
        if (now.none { it.mediaId == opened }) close()
    }

    fun show(entry: GalleryEntry) {
        opened = entry.mediaId
        lookedAt = entry.mediaId
        notice = null
        search.isHeld = true
    }

    fun close() {
        val left = opened ?: return
        opened = null
        search.isHeld = false
        // Whoever has gone on to other photos finds the last one on the sheet.
        val sheet = if (search.isOpen) search.place else place
        val at = if (search.isOpen) search.found.placeOf(left) else entries.indexOfFirst { it.mediaId == left }.takeIf { it >= 0 }
        if (at != null && sheet.layoutInfo.visibleItemsInfo.none { it.index == at }) sheet.requestScrollToItem(at)
    }

    /** Whether something is open that is closed before the gallery itself. */
    val canGoBack: Boolean get() = opened != null || search.isOpen

    fun goBack() {
        if (opened != null) close() else search.goBack()?.let(::show)
    }

    fun findAlike(entry: GalleryEntry) {
        opened = null
        search.isHeld = false
        search.findAlike(entry)
    }

    /** The beginning of the contact sheet, where what has just been made comes in. */
    fun showNewest() {
        opened = null
        search.isHeld = false
        search.close()
        place.requestScrollToItem(0)
    }

    /** Puts everything away, because the camera needs the memory. */
    fun leave() {
        showNewest()
        lookedAt = null
        notice = null
        items.clear()
        pictures.evictAll()
    }

    /** What is written in a file, if it has been read already. */
    fun itemOf(entry: GalleryEntry): GalleryItem? = items[entry.mediaId]?.takeIf { it.entry == entry }

    /** Reads what is written in a file. One that is not there any more leaves the gallery. */
    suspend fun read(entry: GalleryEntry): GalleryItem? {
        itemOf(entry)?.let { return it }
        val item = withContext(Dispatchers.IO) { repository.open(entry, library.catalog) }
        if (item == null) lose(entry) else items[entry.mediaId] = item
        return item
    }

    fun smallPicture(entry: GalleryEntry): ImageBitmap? = pictures.get(entry.mediaId)

    suspend fun loadSmallPicture(entry: GalleryEntry): ImageBitmap? = smallPicture(entry)
        ?: withContext(Dispatchers.IO) { repository.loadThumbnail(entry.uri) }?.asImageBitmap()?.also { pictures.put(entry.mediaId, it) }

    /** The photo, or the first picture of the video. */
    suspend fun loadPicture(entry: GalleryEntry, edge: Int): ImageBitmap? {
        val picture = withContext(Dispatchers.IO) { repository.loadPreviewBitmap(entry.uri, edge) }
        if (picture == null) isThere(entry)
        return picture?.asImageBitmap()
    }

    /** Another app can have deleted the file meanwhile. */
    suspend fun isThere(entry: GalleryEntry): Boolean = withContext(Dispatchers.IO) { repository.exists(entry.uri) }.also { if (!it) lose(entry) }

    private fun lose(entry: GalleryEntry) {
        if (entries.none { it.mediaId == entry.mediaId }) return
        drop(entry)
        notice = "${entry.kind} sudah dihapus dari penyimpanan perangkat."
    }

    suspend fun delete(entry: GalleryEntry): GalleryRepository.Deletion {
        val outcome = withContext(Dispatchers.IO) { repository.delete(entry.uri) }
        if (outcome == GalleryRepository.Deletion.Done) deleted(entry)
        return outcome
    }

    fun deleted(entry: GalleryEntry) {
        drop(entry)
        notice = "${entry.kind} dihapus."
    }

    /** Takes a photo out of all lists. Its neighbour fills the screen now. */
    private fun drop(entry: GalleryEntry) {
        if (opened == entry.mediaId) {
            val before = shown
            val at = before.indexOfFirst { it.mediaId == entry.mediaId }
            val next = before.getOrNull(at + 1) ?: before.getOrNull(at - 1)
            if (next == null) close() else opened = next.mediaId
        }
        entries = entries.filterNot { it.mediaId == entry.mediaId }
        search.drop(entry)
        items.remove(entry.mediaId)
        pictures.remove(entry.mediaId)
    }

    private companion object {
        const val KEPT_PICTURES = 90
    }
}

/** What the user calls it. */
val GalleryEntry.kind: String get() = if (isVideo) "Video" else "Foto"
