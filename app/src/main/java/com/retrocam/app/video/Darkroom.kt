package com.retrocam.app.video

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.RecipeRepository
import com.retrocam.app.storage.LutStore
import com.retrocam.app.storage.VideoStore
import com.retrocam.app.storage.recipe
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One video that waits for its look. */
@Serializable
data class LabJob(
    /** Address of the video that is worked on. */
    val source: String,
    val work: LabOrder,
    /** The source is a recording nobody has seen yet. It goes as soon as the video it was made for is in the gallery. */
    val isRecording: Boolean,
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        /** Fails for a text that is no job. */
        fun decode(text: String): LabJob = json.decodeFromString(serializer(), text)
    }
}

/**
 * Works on videos after they were recorded or edited, one after the other. It belongs to the app and not to a screen, and
 * what could not be finished goes on when the app is opened the next time.
 */
class Darkroom private constructor(private val app: Context) {

    /** How much of the video on the table is done, from 0 to 1, and how many more are waiting. */
    data class Work(val part: Float, val waiting: Int)

    /** What became of a job. With an [error] and a [video] the video had to be kept without its look. */
    class Outcome(val job: LabJob, val video: Recorded?, val error: Throwable?)

    private val folder = File(app.filesDir, "developing")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lab = VideoLab(app, LutStore(app)::load)
    private val catalog by lazy { RecipeRepository.loadFromAssets(app.assets) }

    /** Names of the jobs. Each has a sheet of paper in the [folder] that says what is to be done. */
    private val queue = Channel<String>(Channel.UNLIMITED)
    private val waiting = AtomicInteger()

    /** While a video is recorded, the graphics chip belongs to the camera. */
    private val held = MutableStateFlow(false)

    private val _work = MutableStateFlow<Work?>(null)
    val work: StateFlow<Work?> = _work.asStateFlow()

    private val _outcomes = MutableSharedFlow<Outcome>(extraBufferCapacity = 16)
    val outcomes: SharedFlow<Outcome> = _outcomes.asSharedFlow()

    init {
        val left = folder.listFiles().orEmpty()
        scope.launch {
            val papers = left.filter { it.extension == PAPER }
            papers.sortedBy { it.lastModified() }.forEach { enqueue(it.nameWithoutExtension) }
            left.filter { it.extension == ROLL && paper(it.nameWithoutExtension) !in papers }.forEach(::rescue)
            for (name in queue) finish(name)
        }
    }

    /** A place for the pictures of a recording, inside the app. */
    fun newRoll(): File {
        folder.mkdirs()
        return File(folder, "${UUID.randomUUID()}.$ROLL")
    }

    fun hold(hold: Boolean) {
        held.value = hold
    }

    /** Takes [job] on. Does not wait for it. */
    fun develop(job: LabJob) {
        folder.mkdirs()
        val name = if (job.isRecording) Uri.parse(job.source).toFile().nameWithoutExtension else UUID.randomUUID().toString()
        write(name, job)
        enqueue(name)
    }

    private fun enqueue(name: String) {
        waiting.incrementAndGet()
        queue.trySend(name)
    }

    private suspend fun finish(name: String) {
        val job = read(name)
        waiting.decrementAndGet()
        if (job == null) {
            paper(name).delete()
            rescue(File(folder, "$name.$ROLL"))
            return
        }
        var video: Recorded? = null
        var error: Throwable? = null
        var failed = 0
        for (attempt in 1..MOST_TRIES) {
            waitForRoom()
            var last = SystemClock.elapsedRealtime()
            var slept = false
            val result = runCatching {
                lab.develop(Uri.parse(job.source), job.work, recipe(job.work)) { part ->
                    val now = SystemClock.elapsedRealtime()
                    if (now - last > A_NAP_MS) slept = true
                    _work.value = Work(part, waiting.get())
                    held.first { !it }
                    last = SystemClock.elapsedRealtime()
                }
            }
            video = result.getOrNull()
            error = result.exceptionOrNull() ?: break
            Log.e(TAG, "Attempt $attempt at a video failed", error)
            // A phone that puts the app to sleep takes the encoder away as well. That is not the fault of the video.
            slept = slept || !isInFront() || SystemClock.elapsedRealtime() - last > A_NAP_MS
            if (!slept && ++failed == TRIES) break
        }
        _work.value = null
        if (video == null && job.isRecording) video = keepPlain(Uri.parse(job.source), job.work.notes)
        // A recording that could not even be copied stays where it is. The phone may have more room the next time.
        if (video != null || !job.isRecording || !isReadable(Uri.parse(job.source))) throwAway(name, job)
        _outcomes.emit(Outcome(job, video, error))
    }

    /** Out of sight the phone may take the encoder away at any time. */
    private suspend fun waitForRoom() {
        _work.value = Work(0f, waiting.get())
        held.first { !it }
        while (!isInFront()) delay(LOOK_AGAIN_MS)
    }

    private fun isInFront(): Boolean {
        val state = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }

    private fun recipe(work: LabOrder): FinalRecipe = (work.notes.look?.recipe(catalog) ?: FinalRecipe.NEUTRAL).copy(dateStampEnabled = work.dateStamp)

    /** The app was closed before anybody had written down what this recording should become. Without an end nothing can read it. */
    private fun rescue(roll: File) {
        val source = Uri.fromFile(roll)
        if (!roll.exists() || isReadable(source) && keepPlain(source, VideoNotes()) == null) return
        roll.delete()
    }

    /** Better a video without its look than none. */
    private fun keepPlain(source: Uri, notes: VideoNotes): Recorded? = runCatching {
        val length = VideoReader(app, source).use { it.facts.lengthUs }
        val place = VideoStore(app).open()
        try {
            source.toFile().inputStream().use { input -> FileOutputStream(place.file.fileDescriptor).let { input.copyTo(it) } }
            place.keep(notes.copy(look = null, theme = null))
        } catch (t: Throwable) {
            place.discard()
            throw t
        }
        Recorded(place.uri, length * 1_000L, missed = 0, lostSound = false, smaller = null)
    }.onFailure { Log.e(TAG, "The plain recording could not be kept either", it) }.getOrNull()

    private fun isReadable(source: Uri): Boolean = runCatching { VideoReader(app, source).use { it.facts.lengthUs > 0L } }.getOrDefault(false)

    private fun throwAway(name: String, job: LabJob) {
        paper(name).delete()
        if (job.isRecording) Uri.parse(job.source).toFile().delete()
    }

    private fun Uri.toFile() = File(checkNotNull(path))

    private fun paper(name: String) = File(folder, "$name.$PAPER")

    private fun write(name: String, job: LabJob) = paper(name).writeText(job.encode())

    private fun read(name: String): LabJob? = runCatching { LabJob.decode(paper(name).readText()) }
        .onFailure { Log.w(TAG, "The paper of $name cannot be read", it) }.getOrNull()

    companion object {
        private const val TAG = "Darkroom"
        private const val PAPER = "json"
        private const val ROLL = "mp4"
        private const val TRIES = 2
        private const val MOST_TRIES = 8
        private const val A_NAP_MS = 3_000L
        private const val LOOK_AGAIN_MS = 1_500L

        @Volatile
        private var only: Darkroom? = null

        fun of(context: Context): Darkroom = only ?: synchronized(this) { only ?: Darkroom(context.applicationContext).also { only = it } }
    }
}
