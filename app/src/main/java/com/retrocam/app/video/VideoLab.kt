package com.retrocam.app.video

import android.content.Context
import android.net.Uri
import com.retrocam.app.effects.CubeLut
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.FilmGate
import com.retrocam.app.effects.StampTime
import com.retrocam.app.effects.endFilm
import com.retrocam.app.effects.film
import com.retrocam.app.effects.source
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.storage.VideoStore
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** What is to become of a video that exists already. */
@Serializable
data class LabOrder(
    /** The new video. Its rate is that of the source. */
    val order: VideoOrder,
    val heldUpright: Boolean = true,
    /** See [FilmGate.heldDegrees]. */
    val heldDegrees: Int = 0,
    /** The front camera shows people the way they know themselves from a mirror. */
    val mirror: Boolean = false,
    /** The part of the source that is used, in microseconds. */
    val fromUs: Long = 0L,
    val untilUs: Long = Long.MAX_VALUE,
    val sound: SoundSettings = SoundSettings(),
    val dateStamp: Boolean = false,
    /** The day it was recorded on, as yymmdd, and the minute of that day. */
    val day: Int? = null,
    val minute: Int? = null,
    val notes: VideoNotes = VideoNotes(),
)

/** Gives the pictures of a finished video a look, one after the other and as fast as the phone can. The result is a new file. */
class VideoLab(context: Context, private val colourTables: (String) -> CubeLut?) {

    private val app = context.applicationContext
    private val store = VideoStore(app)

    /** Works through [source] and puts the new video into the gallery. [onPart] gets how much is done, from 0 to 1, and may take its time. */
    suspend fun develop(source: Uri, work: LabOrder, recipe: FinalRecipe, onPart: suspend (Float) -> Unit): Recorded = withContext(Dispatchers.IO) {
        val place = store.open()
        try {
            val result = VideoReader(app, source).use { reader -> work(reader, source, work, recipe, place, onPart) }
            place.keep(work.notes)
            result
        } catch (t: Throwable) {
            place.discard()
            throw t
        }
    }

    private suspend fun work(reader: VideoReader, source: Uri, work: LabOrder, recipe: FinalRecipe, place: VideoStore.Place, onPart: suspend (Float) -> Unit): Recorded {
        val order = work.order
        val facts = reader.facts
        val sound = if (order.hasSound) SoundCopy.open(app, source, work.sound) else null
        val file = VideoFile(place.file.fileDescriptor, if (sound == null) 1 else 2)
        val broken = AtomicReference<Throwable?>()
        val engine = EffectEngine(app, colourTables)
        var pictures: PictureEncoder? = null
        try {
            val wanted = PictureOrder(order.file(work.heldUpright), order.playedRate, order.bitRate(work.heldUpright), order.codec, live = false)
            val encoder = PictureEncoder.open(wanted, file) { broken.compareAndSet(null, it) }.also { pictures = it }
            encoder.start()
            engine.stamped = work.day?.let { StampTime(it, work.minute) }
            engine.setRecipe(recipe, atOnce = true)
            val surface = checkNotNull(engine.source(facts.size.width, facts.size.height, facts.rotation, work.mirror)) { "Kartu grafis tidak siap" }
            val missed = try {
                val drawn = Semaphore(0)
                val next = Next()
                check(engine.film(encoder.gate(order, work.heldUpright, work.heldDegrees, onPicture = { drawn.release() }) { next.place })) { "Penyandi video tidak siap" }
                reader.start(surface, work.fromUs, minOf(work.untilUs, facts.lengthUs))
                draw(reader, work, sound, file, next, drawn, broken, onPart)
            } finally {
                withContext(NonCancellable) { engine.endFilm() }
                engine.closeSource(surface)
            }
            encoder.finish()
            sound?.finish()
            broken.get()?.let { throw it }
            check(file.close()) { "Hasilnya kosong" }
            return Recorded(
                uri = place.uri,
                lengthNs = file.lengthUs * 1_000L,
                missed = missed,
                lostSound = order.hasSound && sound?.isLost != false,
                smaller = encoder.order.size.takeIf { it != wanted.size },
            )
        } finally {
            pictures?.release()
            sound?.close()
            engine.release()
            // Only a file that was not finished is still open.
            runCatching { file.close() }
        }
    }

    /** The place in the new video of the picture that is about to be drawn. */
    private class Next {
        @Volatile
        var place = 0L
    }

    /** Returns how many pictures were lost on the way. */
    private suspend fun draw(
        reader: VideoReader,
        work: LabOrder,
        sound: SoundCopy?,
        file: VideoFile,
        next: Next,
        drawn: Semaphore,
        broken: AtomicReference<Throwable?>,
        onPart: suspend (Float) -> Unit,
    ): Int {
        val pace = VideoPace(work.order)
        val until = minOf(work.untilUs, reader.facts.lengthUs + 1L)
        // The first picture is the beginning, for the sound as well.
        var from = NOT_YET
        var missed = 0
        var inARow = 0
        while (true) {
            val time = reader.next() ?: break
            broken.get()?.let { throw it }
            if (time < work.fromUs || time >= until) {
                reader.leaveOut()
                continue
            }
            if (from == NOT_YET) {
                from = time
                sound?.start(file, from, until)
            }
            val place = pace.place((time - from) * 1_000L)
            if (place == null) {
                reader.leaveOut()
                continue
            }
            next.place = place
            drawn.drainPermits()
            reader.show()
            if (drawn.tryAcquire(LONGEST_PICTURE_MS, TimeUnit.MILLISECONDS)) {
                inARow = 0
            } else {
                missed++
                check(++inARow < MOST_IN_A_ROW) { "Kartu grafis berhenti menjawab" }
            }
            sound?.until(place / 1_000L + SOUND_AHEAD_US)
            onPart(((time - from) / (until - from).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f))
        }
        check(from != NOT_YET) { "Bagian yang dipilih kosong" }
        return missed
    }

    private companion object {
        const val NOT_YET = -1L
        const val LONGEST_PICTURE_MS = 1_500L
        const val MOST_IN_A_ROW = 5

        /** Picture and sound lie side by side in the file, so a player never has to look far for the other one. */
        const val SOUND_AHEAD_US = 500_000L
    }
}
