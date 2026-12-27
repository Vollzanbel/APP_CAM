package com.retrocam.app.ui.gallery

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.retrocam.app.assistant.OwnThingStore
import com.retrocam.app.assistant.OwnThings
import com.retrocam.app.assistant.Pixels
import com.retrocam.app.assistant.SharedRecognizer
import com.retrocam.app.assistant.Vocabulary
import com.retrocam.app.assistant.WorkPace
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.search.ColourName
import com.retrocam.app.search.FoundPhotos
import com.retrocam.app.search.IndexLine
import com.retrocam.app.search.NoteLog
import com.retrocam.app.search.PhotoIndex
import com.retrocam.app.search.PhotoNote
import com.retrocam.app.search.PhotoSearch
import com.retrocam.app.search.Searched
import com.retrocam.app.search.Sight
import com.retrocam.app.search.UnknownWord
import com.retrocam.app.storage.GalleryEntry
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.uri
import com.retrocam.app.video.VideoTheme
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What photos and videos can have been made with; [own] are the packages of the user. */
class GalleryLibrary(val catalog: RecipeCatalog, val themes: List<VideoTheme>, val own: List<OwnCombo>)

/**
 * Finds photos by what somebody writes, or by a photo that shows the same. For that every file is opened once, and the
 * recognition looks at every picture. This goes on only while the search is open; what is known by then stays on the
 * phone. Only for the main thread.
 */
@Stable
class GallerySearch(private val app: Application, private val repository: GalleryRepository) {

    var isOpen by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
        private set

    /** The photo the others are compared with; it takes the place of the words. */
    var like by mutableStateOf<GalleryEntry?>(null)
        private set
    var found by mutableStateOf(Found())
        private set

    /** False as long as nothing that is written says what to look for, such as the beginning of a word. */
    var isAsked by mutableStateOf(false)
        private set

    /** Words that mean nothing here, each with the one that is perhaps meant. */
    var unknown by mutableStateOf<List<UnknownWord>>(emptyList())
        private set

    /** Ways to go on with the last word. */
    var completions by mutableStateOf<List<IndexLine>>(emptyList())
        private set

    /** Everything that can be found. Null until it is known for the first time. */
    var index by mutableStateOf<PhotoIndex?>(null)
        private set

    /** Null when all photos are known. */
    var learning by mutableStateOf<Learning?>(null)
        private set

    /** The recognition does not work on this phone, so photos can only be found by their equipment and their date. */
    var isBlind by mutableStateOf(false)
        private set

    /** Where the contact sheet with the answer stands. */
    var place by mutableStateOf(LazyGridState())
        private set
    val indexPlace = LazyListState()

    /** Everything in the gallery, the newest first. */
    internal var entries by mutableStateOf<List<GalleryEntry>>(emptyList())

    /** While somebody looks at one of the photos, the others keep their places. */
    internal var isHeld by mutableStateOf(false)

    private val notes = HashMap<Long, PhotoNote>()

    /** Goes up whenever more is known about the photos. */
    private var knowledge by mutableIntStateOf(0)
    private var log: NoteLog? = null
    private val steps = ArrayList<Step>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val desk = Dispatchers.Default.limitedParallelism(1)

    /** What was on the screen before photos like another one were looked for. */
    private class Step(val wasOpen: Boolean, val query: String, val like: GalleryEntry?, val found: Found, val place: LazyGridState)

    /** True as long as the photo the others are compared with has not been looked at itself. */
    var isLooking by mutableStateOf(false)
        private set

    fun open() {
        isOpen = true
    }

    fun close() {
        steps.clear()
        isOpen = false
        change("", null)
    }

    fun ask(words: String) {
        if (like == null && words == query) return
        steps.clear()
        change(words, null)
    }

    fun findAlike(entry: GalleryEntry) {
        steps += Step(isOpen, query, like, found, place)
        isOpen = true
        change("", entry)
    }

    private fun change(words: String, photo: GalleryEntry?) {
        query = words
        like = photo
        // What was found for other words stays until the new answer is there, unless there is nothing to look for.
        if (words.isBlank()) {
            found = Found()
            isAsked = false
            unknown = emptyList()
            completions = emptyList()
        }
        isLooking = photo != null && !isBlind && notes[photo.mediaId]?.sight == null
        place = LazyGridState()
    }

    /** One step back. Returns the photo that filled the screen then, if one did. */
    fun goBack(): GalleryEntry? {
        val photo = like
        val before = steps.removeLastOrNull()
        when {
            photo != null && before != null -> {
                change(before.query, before.like)
                isOpen = before.wasOpen
                found = before.found
                place = before.place
            }
            query.isNotEmpty() || photo != null -> ask("")
            else -> close()
        }
        return photo.takeIf { before != null }
    }

    internal fun drop(entry: GalleryEntry) {
        found = found.without(entry)
        entries = entries.filterNot { it.mediaId == entry.mediaId }
    }

    /** Gets to know the photos and answers what is asked, until it is cancelled. */
    suspend fun run(library: GalleryLibrary): Unit = coroutineScope {
        val vocabulary = withContext(Dispatchers.Default) { Vocabulary.parse(app.assets.open(Vocabulary.PATH).bufferedReader().use { it.readText() }) }
        val written = log ?: NoteLog(File(app.noBackupFilesDir, NOTES), vocabulary.model.sha256).also { fresh ->
            val there = entries.mapTo(HashSet()) { it.mediaId }
            notes += withContext(Dispatchers.IO) { fresh.load { it in there } }
            log = fresh
        }
        knowledge++
        val search = withContext(Dispatchers.Default) { PhotoSearch(vocabulary, library.catalog, library.themes, library.own, lessons(vocabulary)) }

        // Whatever the user writes is answered at once. More photos join the answer a little later, so that it stands still for a moment.
        launch { snapshotFlow { query to like }.collectLatest { answer(search) } }
        launch {
            snapshotFlow { knowledge to isHeld }.conflate().collect {
                answer(search)
                delay(ANSWER_PAUSE_MS)
            }
        }
        launch {
            snapshotFlow { knowledge to entries }.conflate().collect {
                val photos = photos()
                index = withContext(desk) { PhotoIndex.of(search, photos) }
                delay(INDEX_PAUSE_MS)
            }
        }
        learn(library, written)
    }

    private suspend fun lessons(vocabulary: Vocabulary): OwnThings {
        val store = OwnThingStore(app)
        return if (store.fits(vocabulary)) store.load() else SharedRecognizer.use(app, store::refresh) ?: OwnThings()
    }

    private fun photos(): List<Searched> {
        val here = ZoneId.systemDefault()
        return entries.map { Searched(it.mediaId, it.isVideo, LocalDateTime.ofInstant(Instant.ofEpochSecond(it.addedSeconds), here), notes[it.mediaId]) }
    }

    private class Answer(val found: Found, val isAsked: Boolean = true, val unknown: List<UnknownWord> = emptyList(), val completions: List<IndexLine> = emptyList())

    private suspend fun answer(search: PhotoSearch) {
        val words = query
        val photo = like
        if (isHeld || words.isBlank() && photo == null) return
        val photos = photos()
        val all = entries
        val index = index
        val note = photo?.let { notes[it.mediaId] }
        val answer = withContext(desk) {
            val entryOf = all.associateBy { it.mediaId }
            fun FoundPhotos.entries() = Found(sure.mapNotNull(entryOf::get), maybe.mapNotNull(entryOf::get))
            if (photo != null) {
                Answer(if (note == null) Found() else search.similar(note, photos).entries())
            } else {
                val question = search.read(words, LocalDate.now())
                Answer(search.find(question, photos).entries(), !question.isEmpty, question.unknown, index?.complete(words).orEmpty())
            }
        }
        // Somebody has gone on writing, or has opened a photo.
        if (words != query || photo != like || isHeld) return
        found = answer.found
        isAsked = answer.isAsked
        unknown = answer.unknown
        completions = answer.completions
        isLooking = photo != null && !isBlind && notes[photo.mediaId]?.sight == null
    }

    /** First what the files say, which is quick, and then what the pictures show, the newest first. */
    private suspend fun learn(library: GalleryLibrary, log: NoteLog) {
        val pace = WorkPace()
        var warm = false
        while (true) {
            val all = entries
            val unread = all.filter { notes[it.mediaId]?.changedSeconds != it.changedSeconds }
            if (unread.isNotEmpty()) {
                if (unread.size > FILES_AT_ONCE) learning = Learning.of("Membaca catatan foto", all.size - unread.size, all.size)
                val read = withContext(Dispatchers.IO) { unread.take(FILES_AT_ONCE).map { async { noteOf(it, library.catalog).also { note -> log.keep(note) } } }.awaitAll() }
                for (note in read) notes[note.mediaId] = note
                knowledge++
                continue
            }
            val unseen = if (isBlind) emptyList() else all.filter { notes[it.mediaId]?.sight == null }
            // Nobody should wait for the whole gallery to see what is like one photo.
            val next = unseen.firstOrNull { it.mediaId == like?.mediaId } ?: unseen.firstOrNull()
            if (next == null) {
                learning = null
                knowledge++
                snapshotFlow { entries }.first { it !== all }
                continue
            }
            learning = Learning.of("Membaca isi foto", all.size - unseen.size, all.size, pace.remaining(unseen.size))
            val started = SystemClock.elapsedRealtime()
            val sight = sightOf(next)
            if (sight == null) {
                isBlind = true
                isLooking = false
                continue
            }
            val note = notes.getValue(next.mediaId).with(sight)
            notes[next.mediaId] = note
            knowledge++
            // A picture that could not be opened is tried again when the app starts the next time.
            if (sight !== Sight.NOTHING) withContext(Dispatchers.IO) { log.keep(note) }
            delay(pace.breakMillis)
            // Opening the model takes longer than using it, and happens once.
            if (warm) pace.record(SystemClock.elapsedRealtime() - started)
            warm = true
        }
    }

    private fun NoteLog.keep(note: PhotoNote) = synchronized(this) {
        runCatching { add(note) }.onFailure { Log.w("GallerySearch", "A note about a photo cannot be kept", it) }
    }

    private fun noteOf(entry: GalleryEntry, catalog: RecipeCatalog): PhotoNote {
        val item = repository.open(entry, catalog)
        val look = item?.metadata?.let { LookIds(it.cameraId, it.lensId, it.filmId) }
        return PhotoNote(entry.mediaId, entry.changedSeconds, look, item?.clip?.theme, item?.metadata?.exposures ?: 1)
    }

    /** What a picture shows. Null when the recognition does not work on this phone. */
    private suspend fun sightOf(entry: GalleryEntry): Sight? {
        val pixels = withContext(Dispatchers.IO) { repository.loadPreviewBitmap(entry.uri, LOOK_EDGE_PX)?.let(Pixels::of) } ?: return Sight.NOTHING
        return SharedRecognizer.use(app) { recognizer ->
            runCatching {
                val (whole, near) = recognizer.lookTwice(pixels)
                Sight.of(recognizer.reader, whole, near, ColourName.shares(pixels.argb))
            }.getOrDefault(Sight.NOTHING)
        }
    }

    private companion object {
        /** Not part of the backup of the phone: what is in somebody's photos stays where they are. */
        const val NOTES = "gallery/notes.bin"

        /** Large enough for the main thing of a photo to be looked at from closer. */
        const val LOOK_EDGE_PX = 1000
        const val FILES_AT_ONCE = 16
        const val ANSWER_PAUSE_MS = 700L
        const val INDEX_PAUSE_MS = 3_000L
    }
}
