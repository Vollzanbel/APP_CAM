package com.retrocam.app.video

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Brings the sound of a video into a new one. Sound that stays as it is only changes its place; otherwise it is
 * unpacked, shaped, and packed again. Trouble with it never ends the work on the video.
 */
internal class SoundCopy private constructor(private val extractor: MediaExtractor, private val format: MediaFormat, private val settings: SoundSettings) : Closeable {

    private interface Way : Closeable {
        /** Takes everything over that belongs before [place], in microseconds of the new video. */
        fun until(place: Long)

        /** Nothing more is wanted. */
        fun finish()
    }

    private var way: Way? = null
    private var file: VideoFile? = null

    /** The sound did not make it into the file. */
    var isLost = false
        private set

    fun start(target: VideoFile, fromUs: Long, untilUs: Long) = safely {
        file = target
        extractor.seekTo(fromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        way = if (format.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_AAC && settings == SoundSettings()) Move(target, fromUs, untilUs) else Rework(target, fromUs, untilUs)
    }

    fun until(place: Long) = safely { way?.until(place) }

    fun finish() = safely { way?.finish() }

    private fun safely(work: () -> Unit) {
        if (isLost) return
        try {
            work()
        } catch (t: Throwable) {
            Log.w(TAG, "The sound of a video was lost", t)
            isLost = true
            file?.loseTrack()
        }
    }

    override fun close() {
        runCatching { way?.close() }
        extractor.release()
    }

    /** The piece that comes next, or null when none is left that starts before [untilUs]. */
    private fun MediaExtractor.time(untilUs: Long): Long? = sampleTime.takeIf { it in 0L until untilUs }

    private inner class Move(private val target: VideoFile, private val fromUs: Long, private val untilUs: Long) : Way {
        private val track = target.addTrack(format)
        private val data = ByteBuffer.allocateDirect(maxOf(format.number(MediaFormat.KEY_MAX_INPUT_SIZE) ?: 0, LARGEST_PIECE))
        private val info = MediaCodec.BufferInfo()

        override fun until(place: Long) {
            while (true) {
                val time = extractor.time(untilUs) ?: return
                if (time - fromUs > place) return
                if (time >= fromUs) {
                    data.clear()
                    info.set(0, extractor.readSampleData(data, 0), time - fromUs, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                    target.write(track, data, info)
                }
                extractor.advance()
            }
        }

        override fun finish() = Unit

        override fun close() = Unit
    }

    private inner class Rework(private val target: VideoFile, private val fromUs: Long, private val untilUs: Long) : Way {
        private val decoder = MediaCodec.createDecoderByType(checkNotNull(format.getString(MediaFormat.KEY_MIME))).apply {
            configure(format, null, null, 0)
            start()
        }
        private val info = MediaCodec.BufferInfo()
        private var channels = format.number(MediaFormat.KEY_CHANNEL_COUNT) ?: 1
        private var rate = format.number(MediaFormat.KEY_SAMPLE_RATE) ?: SoundTrack.RATE
        private var shaper: SoundShaper? = null
        private var packer: SoundPacker? = null
        private var fed = false
        private var ended = false

        override fun until(place: Long) {
            while (!fed) {
                val time = extractor.time(untilUs)
                if (time != null && time - fromUs > place) break
                val index = decoder.dequeueInputBuffer(WAIT_US)
                if (index >= 0) {
                    if (time == null) {
                        fed = true
                        decoder.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    } else {
                        val size = extractor.readSampleData(checkNotNull(decoder.getInputBuffer(index)), 0)
                        decoder.queueInputBuffer(index, 0, size, time, 0)
                        extractor.advance()
                    }
                }
                take(0L)
            }
            take(0L)
        }

        private fun take(wait: Long) {
            while (!ended) {
                val index = decoder.dequeueOutputBuffer(info, wait)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    // Some kinds of sound turn out to have twice the samples that the file speaks of.
                    channels = decoder.outputFormat.number(MediaFormat.KEY_CHANNEL_COUNT) ?: channels
                    rate = decoder.outputFormat.number(MediaFormat.KEY_SAMPLE_RATE) ?: rate
                }
                if (index < 0) return
                val data = decoder.getOutputBuffer(index)
                if (data != null && info.size > 0 && info.presentationTimeUs >= fromUs) pack(data)
                decoder.releaseOutputBuffer(index, false)
                ended = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            }
        }

        private fun pack(data: ByteBuffer) {
            data.position(info.offset)
            data.limit(info.offset + info.size)
            val samples = ShortArray(info.size / 2).also { data.order(ByteOrder.nativeOrder()).asShortBuffer().get(it) }
            val sound = SoundShaper.toStereo(samples, channels)
            val kept = minOf(channels, 2)
            (shaper ?: SoundShaper(settings, rate, kept).also { shaper = it }).shape(sound, sound.size)
            (packer ?: SoundPacker(kept, target, rate).also { packer = it }).add(sound, sound.size, (info.presentationTimeUs - fromUs) * 1_000L)
        }

        override fun finish() {
            until(Long.MAX_VALUE)
            val limit = System.nanoTime() + LONGEST_END_NS
            while (!ended && System.nanoTime() < limit) take(WAIT_US)
            packer?.end()
            check(packer?.isInFile == true) { "No sound came out" }
        }

        override fun close() {
            runCatching { decoder.stop() }
            decoder.release()
            packer?.release()
        }
    }

    companion object {
        private const val TAG = "SoundCopy"
        private const val WAIT_US = 5_000L
        private const val LARGEST_PIECE = 65_536
        private const val LONGEST_END_NS = 3_000_000_000L

        /** Null when the video has no sound, or none that this phone understands. */
        fun open(context: Context, source: Uri, settings: SoundSettings): SoundCopy? {
            val extractor = MediaExtractor()
            return runCatching {
                extractor.setDataSource(context, source, null)
                extractor.trackOf("audio/")?.let { track ->
                    extractor.selectTrack(track)
                    SoundCopy(extractor, extractor.getTrackFormat(track), settings)
                }
            }.onFailure { Log.w(TAG, "The sound of $source cannot be read", it) }.getOrNull().also { if (it == null) extractor.release() }
        }
    }
}
