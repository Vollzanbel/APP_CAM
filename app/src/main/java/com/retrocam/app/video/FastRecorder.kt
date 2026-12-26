package com.retrocam.app.video

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Records a fast session. CameraX packs the pictures as they come from the camera, and the [Darkroom] gives them their
 * look afterwards, as [work] describes. One instance per recording. See [VideoRecorder] for [onBroken].
 */
class FastRecorder(
    context: Context,
    private val capture: VideoCapture<Recorder>,
    private val work: LabOrder,
    private val onBroken: (Throwable) -> Unit,
) : RunningVideo {
    private val app = context.applicationContext
    private val darkroom = Darkroom.of(app)
    private val roll = darkroom.newRoll()
    private val order = work.order
    private val begun = CompletableDeferred<Boolean>()
    private val ended = CompletableDeferred<VideoRecordEvent.Finalize>()
    private var recording: Recording? = null

    @Volatile
    private var clock: RecordingClock? = null

    @Volatile
    private var written = 0L

    @Volatile
    private var ending = false

    @Volatile
    override var level: Float? = null
        private set

    override val length: Long get() = clock?.length(System.nanoTime())?.let { (it / order.speed).toLong() } ?: 0L
    override val owed: Long get() = (length / 1e9 * order.bitRate(work.heldUpright) / 8).toLong()

    /** Neither the recording nor what becomes of it may get larger than a file can be. */
    override val bytes: Long get() = maxOf(written, owed)

    // Without the permission for the microphone no sound is asked for.
    @SuppressLint("MissingPermission")
    override suspend fun start(withSound: Boolean) {
        val pending = capture.output.prepareRecording(app, FileOutputOptions.Builder(roll).setFileSizeLimit(VideoRecorder.MOST_BYTES).build())
        if (order.hasSound) pending.withAudioEnabled()
        recording = pending.start(Dispatchers.Default.asExecutor(), ::took)
        if (withTimeoutOrNull(TimeUnit.SECONDS.toMillis(LONGEST_START_S)) { begun.await() } != true) {
            discard()
            error("Kamera tidak mulai merekam")
        }
    }

    private fun took(event: VideoRecordEvent) {
        written = event.recordingStats.numBytesRecorded
        if (order.hasSound) level = event.recordingStats.audioStats.audioAmplitude.toFloat().coerceIn(0f, 1f)
        when (event) {
            is VideoRecordEvent.Start -> {
                clock = RecordingClock(System.nanoTime())
                begun.complete(true)
            }
            is VideoRecordEvent.Finalize -> {
                clock?.pause(System.nanoTime())
                ended.complete(event)
                val early = !begun.complete(false) && !ending
                if (early) onBroken(event.cause ?: IllegalStateException())
            }
            else -> Unit
        }
    }

    override fun pause() {
        recording?.pause()
        clock?.pause(System.nanoTime())
    }

    override fun resume() {
        recording?.resume()
        clock?.resume(System.nanoTime())
    }

    override suspend fun stop(notes: VideoNotes): Recorded? = withContext(Dispatchers.IO + NonCancellable) {
        end()
        if (!isReadable()) {
            roll.delete()
            error("Rekaman terlalu singkat")
        }
        darkroom.develop(LabJob(Uri.fromFile(roll).toString(), work.copy(notes = notes), isRecording = true))
        null
    }

    override suspend fun discard(): Unit = withContext(Dispatchers.IO + NonCancellable) {
        end()
        roll.delete()
    }

    private suspend fun end() {
        ending = true
        clock?.pause(System.nanoTime())
        val running = recording ?: return
        running.stop()
        withTimeoutOrNull(TimeUnit.SECONDS.toMillis(LONGEST_END_S)) { ended.await() }
    }

    private fun isReadable(): Boolean = runCatching { VideoReader(app, Uri.fromFile(roll)).use { it.facts.lengthUs > 0L } }.getOrDefault(false)

    private companion object {
        const val LONGEST_START_S = 6L
        const val LONGEST_END_S = 15L
    }
}
