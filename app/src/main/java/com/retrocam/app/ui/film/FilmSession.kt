package com.retrocam.app.ui.film

import android.app.Application
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.retrocam.app.storage.VideoStore
import com.retrocam.app.video.Darkroom
import com.retrocam.app.video.RunningVideo
import com.retrocam.app.video.VideoNotes
import com.retrocam.app.video.VideoOrder
import com.retrocam.app.video.VideoRecorder
import com.retrocam.app.video.VideoWords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The recording that runs right now. It ends by itself before anything can get lost: when the phone is almost full,
 * when the file gets too large, and when the camera or the encoder gives up.
 */
@Stable
class FilmSession(application: Application) : AndroidViewModel(application) {

    var stage by mutableStateOf(FilmStage.READY)
        private set

    /** Nanoseconds of finished video. */
    var length by mutableLongStateOf(0L)
        private set

    /** The loudest sound of the last moment from 0 to 1; null without sound. */
    var level by mutableStateOf<Float?>(null)
        private set

    /** The microphone is open, so the phone has to keep quiet. */
    var isListening by mutableStateOf(false)
        private set

    /** Something the user has to know. The screen shows it and takes it away. */
    var message by mutableStateOf<String?>(null)

    /** Counts the videos that went into the gallery. */
    var saved by mutableIntStateOf(0)
        private set

    /** The videos that get their look after the recording; null when there are none. */
    var developing by mutableStateOf<Darkroom.Work?>(null)
        private set

    private val darkroom = Darkroom.of(application)
    private var video: RunningVideo? = null
    private var order = VideoOrder()
    private var notes: () -> VideoNotes = { VideoNotes() }
    private var number = 0

    /** Somebody wanted the end while the recording was still being started. */
    private var endsEarly = false
    private var reason: String? = null

    init {
        viewModelScope.launch { darkroom.work.collect { developing = it } }
        viewModelScope.launch { darkroom.outcomes.collect(::tell) }
    }

    private fun tell(outcome: Darkroom.Outcome) {
        val video = outcome.video
        val reason = outcome.error?.localizedMessage.orEmpty()
        if (video != null) saved++
        message = when {
            video != null && outcome.error != null -> "Video tersimpan tanpa gaya. $reason".trim()
            video != null && outcome.job.isRecording -> VideoWords.saved(outcome.job.work.order, video.lengthNs, video.missed, video.lostSound, video.smaller)
            video != null -> "Video baru tersimpan. Aslinya tetap ada."
            outcome.job.isRecording -> "Rekaman belum bisa diolah. $reason Dicoba lagi saat aplikasi dibuka berikutnya."
            else -> "Video baru gagal dibuat. $reason".trim()
        }
    }

    /**
     * Starts what [open] returns; it gets a function that may be called from any thread when the recording cannot go on.
     * [notes] is asked at the end, because the look may still change.
     */
    fun start(order: VideoOrder, withSound: Boolean, notes: () -> VideoNotes, open: (onBroken: (Throwable) -> Unit) -> RunningVideo) {
        if (stage != FilmStage.READY) return
        stage = FilmStage.STARTING
        this.order = order
        this.notes = notes
        isListening = withSound && order.hasSound
        endsEarly = false
        reason = null
        darkroom.hold(true)
        val mine = ++number
        viewModelScope.launch {
            val next = open { error -> viewModelScope.launch { if (number == mine) stop("Rekaman terhenti. ${error.localizedMessage.orEmpty()}".trim()) } }
            runCatching { next.start(withSound) }.onFailure {
                end("Rekaman gagal dimulai. ${it.localizedMessage.orEmpty()}".trim())
                return@launch
            }
            video = next
            stage = FilmStage.RUNNING
            if (endsEarly) stop(reason) else watch(next)
        }
    }

    private suspend fun watch(running: RunningVideo) {
        var round = 0
        while (video === running && stage.isRecording) {
            length = running.length
            level = running.level
            if (running.bytes > VideoRecorder.MOST_BYTES) stop("Berkasnya sudah sebesar yang bisa disimpan.")
            if (round++ % ROOM_ROUNDS == 0 && withContext(Dispatchers.IO) { VideoStore.room() } < VideoRecorder.LEAST_ROOM + running.owed) stop("Ruang di HP hampir habis.")
            delay(WATCH_PAUSE_MS)
        }
    }

    fun togglePause() {
        val running = video ?: return
        if (stage == FilmStage.RUNNING) {
            running.pause()
            stage = FilmStage.PAUSED
        } else if (stage == FilmStage.PAUSED) {
            running.resume()
            stage = FilmStage.RUNNING
        }
    }

    /** Ends the recording and keeps it. The [reason] is told together with the result. */
    fun stop(reason: String? = null) {
        if (stage == FilmStage.STARTING) {
            endsEarly = true
            this.reason = reason
            return
        }
        val running = video ?: return
        if (!stage.isRecording) return
        stage = FilmStage.SAVING
        length = running.length
        level = null
        val last = notes()
        viewModelScope.launch {
            // Closing the app ends this scope, but not the work of the recorder, which finishes its file anyway.
            val text = runCatching { running.stop(last) }.fold(
                onSuccess = {
                    if (it != null) saved++
                    if (it == null) VideoWords.FAST_OVER else VideoWords.saved(order, it.lengthNs, it.missed, it.lostSound, it.smaller)
                },
                onFailure = { "Video tidak tersimpan. ${it.localizedMessage.orEmpty()}".trim() },
            )
            end(listOfNotNull(reason, text).joinToString(" "))
        }
    }

    private fun end(text: String) {
        video = null
        isListening = false
        length = 0L
        level = null
        stage = FilmStage.READY
        message = text
        darkroom.hold(false)
    }

    private companion object {
        const val WATCH_PAUSE_MS = 80L

        /** The free room is looked up every other second. */
        const val ROOM_ROUNDS = 25
    }
}
