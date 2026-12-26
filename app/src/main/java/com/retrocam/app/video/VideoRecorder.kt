package com.retrocam.app.video

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.FilmGate
import com.retrocam.app.effects.endFilm
import com.retrocam.app.effects.film
import com.retrocam.app.storage.VideoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Records what [engine] shows, with its look, together with the sound of the microphone. One instance per recording.
 * [onBroken] comes from any thread when the recording cannot go on; what there is until then can still be kept.
 */
class VideoRecorder(
    context: Context,
    private val engine: EffectEngine,
    private val order: VideoOrder,
    /** The shape follows the way the phone is held. */
    private val heldUpright: Boolean,
    /** See [FilmGate.heldDegrees]. */
    private val heldDegrees: Int,
    private val sound: SoundSettings,
    private val onBroken: (Throwable) -> Unit,
) : RunningVideo {
    private val store = VideoStore(context)
    private var place: VideoStore.Place? = null
    private var file: VideoFile? = null
    private var pictures: PictureEncoder? = null
    private var microphone: SoundTrack? = null
    private var clock: RecordingClock? = null
    private var lostSound = false

    override val length: Long get() = clock?.length(System.nanoTime())?.let { (it / order.speed).toLong() } ?: 0L
    override val bytes: Long get() = file?.bytes ?: 0L
    override val level: Float? get() = microphone?.level

    override suspend fun start(withSound: Boolean) = withContext(Dispatchers.IO) {
        try {
            val wantsSound = withSound && order.hasSound
            val place = store.open().also { place = it }
            // The number of tracks has to be known first, and only an open microphone counts.
            val clock = RecordingClock(System.nanoTime() + START_NS)
            val file = VideoFile(place.file.fileDescriptor, if (wantsSound) 2 else 1)
            var target = file
            if (wantsSound) {
                microphone = SoundTrack.open(sound, clock, file)
                if (microphone == null) {
                    lostSound = true
                    file.close()
                    target = VideoFile(place.file.fileDescriptor, 1)
                }
            }
            this@VideoRecorder.file = target
            this@VideoRecorder.clock = clock
            val size = order.file(heldUpright)
            val encoder = PictureEncoder.open(PictureOrder(size, order.playedRate, order.bitRate(heldUpright), order.codec), target, onBroken).also { pictures = it }
            encoder.start()
            microphone?.start()
            val pace = VideoPace(order)
            val stamps = StampClock()
            val gate = encoder.gate(order, heldUpright, heldDegrees, order.rate) { stamp ->
                clock.place(stamps.taken(stamp, System.nanoTime(), SystemClock.elapsedRealtimeNanos()))?.let(pace::place)
            }
            check(engine.film(gate)) { "Layar gambar belum siap" }
        } catch (t: Throwable) {
            withContext(NonCancellable) { giveBack() }
            place?.discard()
            throw t
        }
    }

    override fun pause() {
        clock?.pause(System.nanoTime())
    }

    override fun resume() {
        clock?.resume(System.nanoTime())
    }

    override suspend fun stop(notes: VideoNotes): Recorded = withContext(Dispatchers.IO + NonCancellable) {
        val length = length
        val given = pictures?.order?.size
        val missed = giveBack()
        val place = checkNotNull(place) { "Rekaman belum dimulai" }
        val usable = runCatching { file?.close() == true }.getOrDefault(false)
        if (!usable) {
            place.discard()
            error("Rekaman terlalu singkat")
        }
        place.keep(notes)
        Recorded(place.uri, length, missed, lostSound, smaller = given?.takeIf { it != order.file(heldUpright) })
    }

    override suspend fun discard(): Unit = withContext(Dispatchers.IO + NonCancellable) {
        giveBack()
        runCatching { file?.close() }
        place?.discard()
    }

    /** The clock stops first: picture and sound that are still on their way get their place, and both end at the same moment. */
    private suspend fun giveBack(): Int {
        clock?.let {
            it.pause(System.nanoTime())
            delay(ON_THEIR_WAY_MS)
        }
        val missed = engine.endFilm()
        runCatching { microphone?.finish() }.onFailure { Log.w(TAG, "The sound did not end well", it) }
        runCatching { pictures?.finish() }.onFailure { Log.w(TAG, "The pictures did not end well", it) }
        return missed
    }

    companion object {
        private const val TAG = "VideoRecorder"

        /** Sound and picture need a moment to get going; what comes before this moment is left out by both. */
        private const val START_NS = 120_000_000L
        private const val ON_THEIR_WAY_MS = 150L

        /** Older phones cannot write longer files. */
        const val MOST_BYTES = 3_900_000_000L

        /** Less free room than this ends a recording before the phone does it. */
        const val LEAST_ROOM = 200_000_000L
    }
}
