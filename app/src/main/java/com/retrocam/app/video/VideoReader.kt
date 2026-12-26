package com.retrocam.app.video

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.view.Surface
import com.retrocam.app.camera.FrameTransform
import java.io.Closeable
import kotlin.math.roundToInt

/** The first track of this kind, such as "video/" or "audio/"; null when there is none. */
internal fun MediaExtractor.trackOf(kind: String): Int? = (0 until trackCount).firstOrNull { getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(kind) }

internal fun MediaFormat.number(key: String): Int? = if (containsKey(key)) runCatching { getInteger(key) }.getOrNull() else null

/** Unpacks the pictures of a video one after the other. Not for several threads. */
internal class VideoReader(context: Context, source: Uri) : Closeable {

    private val extractor = MediaExtractor()
    private val format: MediaFormat
    private var decoder: MediaCodec? = null
    private val info = MediaCodec.BufferInfo()
    private var untilUs = Long.MAX_VALUE

    /** Everything that is wanted lies in the decoder. */
    private var fed = false
    private var ended = false
    private var waiting = NOTHING

    val facts: VideoFacts

    init {
        try {
            extractor.setDataSource(context, source, null)
            val track = checkNotNull(extractor.trackOf("video/")) { "Berkas ini tidak berisi gambar" }
            format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            facts = VideoFacts(
                size = PixelSize(format.getInteger(MediaFormat.KEY_WIDTH), format.getInteger(MediaFormat.KEY_HEIGHT)),
                rotation = FrameTransform.normalizeRotation(format.number(MediaFormat.KEY_ROTATION) ?: 0),
                lengthUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L,
                rate = format.number(MediaFormat.KEY_FRAME_RATE)?.takeIf { it > 0 } ?: measuredPace() ?: USUAL_PACE,
                hasSound = extractor.trackOf("audio/") != null,
                isBright = format.number(MediaFormat.KEY_COLOR_TRANSFER).let { it == MediaFormat.COLOR_TRANSFER_HLG || it == MediaFormat.COLOR_TRANSFER_ST2084 },
            )
        } catch (t: Throwable) {
            extractor.release()
            throw t
        }
    }

    /** Not every file tells its pace, but its first pictures do. */
    private fun measuredPace(): Int? {
        val times = ArrayList<Long>()
        while (times.size < MEASURED_PICTURES && extractor.sampleTime >= 0L) {
            times += extractor.sampleTime
            if (!extractor.advance()) break
        }
        val span = (times.maxOrNull() ?: 0L) - (times.minOrNull() ?: 0L)
        return if (span <= 0L) null else ((times.size - 1) * 1_000_000.0 / span).roundToInt().coerceAtLeast(1)
    }

    /** From now on the pictures go to [surface], as they are stored. The first ones may lie before [fromUs]. */
    fun start(surface: Surface, fromUs: Long, untilUs: Long) {
        this.untilUs = untilUs
        // The engine turns the pictures itself.
        format.setInteger(MediaFormat.KEY_ROTATION, 0)
        format.setInteger(MediaFormat.KEY_PRIORITY, 1)
        // Pictures for brighter screens would look dull and grey on all others.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && facts.isBright) {
            format.setInteger(MediaFormat.KEY_COLOR_TRANSFER_REQUEST, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
        }
        decoder = MediaCodec.createDecoderByType(checkNotNull(format.getString(MediaFormat.KEY_MIME))).apply {
            configure(format, surface, null, 0)
            start()
        }
        extractor.seekTo(fromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
    }

    /** When the next picture is shown, in microseconds of the source, or null after the last one. It has to be either shown or left out. */
    fun next(): Long? {
        val decoder = checkNotNull(decoder)
        val limit = System.nanoTime() + LONGEST_WAIT_NS
        while (!ended) {
            feed(decoder)
            val index = decoder.dequeueOutputBuffer(info, WAIT_US)
            if (index < 0) {
                check(System.nanoTime() < limit) { "Video ini tidak bisa dibaca sampai habis" }
                continue
            }
            ended = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            if (!ended || info.size > 0) {
                waiting = index
                return info.presentationTimeUs
            }
            decoder.releaseOutputBuffer(index, false)
        }
        return null
    }

    fun show() = release(shown = true)

    fun leaveOut() = release(shown = false)

    private fun release(shown: Boolean) {
        if (waiting != NOTHING) decoder?.releaseOutputBuffer(waiting, shown)
        waiting = NOTHING
    }

    private fun feed(decoder: MediaCodec) {
        while (!fed) {
            val index = decoder.dequeueInputBuffer(0L)
            if (index < 0) return
            val size = extractor.readSampleData(checkNotNull(decoder.getInputBuffer(index)), 0)
            val time = extractor.sampleTime
            // Pictures are stored in the order in which they need each other, so an earlier one can follow a later one.
            fed = size < 0 || time > untilUs + OUT_OF_ORDER_US
            if (fed) {
                decoder.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            } else {
                decoder.queueInputBuffer(index, 0, size, time, 0)
                extractor.advance()
            }
        }
    }

    override fun close() {
        runCatching { decoder?.stop() }
        decoder?.release()
        extractor.release()
    }

    private companion object {
        const val NOTHING = -1
        const val WAIT_US = 10_000L
        const val OUT_OF_ORDER_US = 500_000L
        const val LONGEST_WAIT_NS = 5_000_000_000L
        const val MEASURED_PICTURES = 40
        const val USUAL_PACE = 30
    }
}
