package com.retrocam.app.video

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Process
import android.util.Log
import java.nio.ByteOrder

/**
 * Records the microphone into [file] on a thread of its own. [clock] tells which sound belongs to the video and where,
 * so sound and picture stay together over every pause.
 */
internal class SoundTrack private constructor(
    private val microphone: AudioRecord,
    private val channels: Int,
    settings: SoundSettings,
    private val clock: RecordingClock,
    private val file: VideoFile,
) {
    /** The loudest sound of the last moment, from 0 to 1. */
    @Volatile
    var level = 0f
        private set

    @Volatile
    private var running = true
    private val shaper = SoundShaper(settings, RATE, channels)
    private val packer = SoundPacker(channels, file)
    private val thread = Thread(::work, "SoundTrack")

    fun start() {
        microphone.startRecording()
        check(microphone.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Mikrofon sedang dipakai aplikasi lain" }
        thread.start()
    }

    /** Returns once the last sound is in the file. The [clock] has to be stopped before; what it still counts is waited for. */
    fun finish() {
        running = false
        thread.join(LONGEST_END_MS)
    }

    private fun work() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        try {
            val samples = ShortArray(CHUNK * channels)
            val stamp = AudioTimestamp()
            var frames = 0L
            while (true) {
                val count = microphone.read(samples, 0, samples.size)
                if (count < 0) error("The microphone stopped: $count")
                if (count == 0) continue
                val time = clock.place(timeOf(frames, count / channels, stamp))
                frames += count / channels
                level = shaper.shape(samples, count)
                if (time != null) packer.add(samples, count, time) else if (!running) break
            }
            packer.end()
        } catch (t: Throwable) {
            // A video without the rest of its sound is still worth keeping.
            Log.e(TAG, "Recording the sound failed", t)
        } finally {
            level = 0f
            if (!packer.isInFile) file.loseTrack()
            runCatching { microphone.stop() }
            microphone.release()
            packer.release()
        }
    }

    /** When the microphone heard the frame with this number. */
    private fun timeOf(frame: Long, count: Int, stamp: AudioTimestamp): Long {
        val now = System.nanoTime()
        val guess = now - count * 1_000_000_000L / RATE
        if (microphone.getTimestamp(stamp, AudioTimestamp.TIMEBASE_MONOTONIC) != AudioRecord.SUCCESS) return guess
        val time = stamp.nanoTime + (frame - stamp.framePosition) * 1_000_000_000L / RATE
        // Some phones report nonsense at the start.
        return if (now - time in 0..FURTHEST_NS) time else guess
    }

    companion object {
        private const val TAG = "SoundTrack"
        const val RATE = 48_000

        /** An AAC frame holds as many. */
        private const val CHUNK = 1024
        private const val LONGEST_END_MS = 2_000L
        private const val FURTHEST_NS = 1_000_000_000L

        /** Opens the microphone; the permission for it has to be there. Null when no microphone answers. */
        @SuppressLint("MissingPermission")
        fun open(settings: SoundSettings, clock: RecordingClock, file: VideoFile): SoundTrack? {
            for (channels in listOf(2, 1)) {
                val mask = if (channels == 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
                val least = AudioRecord.getMinBufferSize(RATE, mask, AudioFormat.ENCODING_PCM_16BIT)
                if (least <= 0) continue
                val microphone = runCatching {
                    AudioRecord(MediaRecorder.AudioSource.CAMCORDER, RATE, mask, AudioFormat.ENCODING_PCM_16BIT, maxOf(least * 4, CHUNK * channels * 2 * 8))
                }.getOrNull() ?: continue
                if (microphone.state == AudioRecord.STATE_INITIALIZED) return SoundTrack(microphone, channels, settings, clock, file)
                microphone.release()
            }
            return null
        }
    }
}

/** Packs sound as AAC. Not for several threads. */
internal class SoundPacker(private val channels: Int, private val file: VideoFile, private val rate: Int = SoundTrack.RATE) {

    private val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            // Sound with fewer samples has room for fewer bits.
            setInteger(MediaFormat.KEY_BIT_RATE, minOf(VideoOrder.SOUND_BITS / 2, rate * 4) * channels)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        start()
    }
    private val info = MediaCodec.BufferInfo()
    private var track = -1
    val isInFile: Boolean get() = track >= 0

    /** Microseconds where the next sound goes; it follows the last one unless there was a pause. */
    private var next = Long.MIN_VALUE
    private var written = Long.MIN_VALUE

    /** [time] is the place of the first sample in the video, in nanoseconds. */
    fun add(samples: ShortArray, count: Int, time: Long) {
        val wanted = time / 1_000L
        if (next == Long.MIN_VALUE || wanted - next > MOST_DRIFT_US || next - wanted > MOST_DRIFT_US) next = maxOf(wanted, next)
        var from = 0
        while (from < count) {
            val index = codec.dequeueInputBuffer(WAIT_US)
            drain()
            if (index < 0) continue
            val buffer = checkNotNull(codec.getInputBuffer(index)).order(ByteOrder.nativeOrder())
            buffer.clear()
            val part = minOf(count - from, buffer.remaining() / 2)
            buffer.asShortBuffer().put(samples, from, part)
            codec.queueInputBuffer(index, 0, part * 2, next, 0)
            next += part / channels * 1_000_000L / rate
            from += part
        }
        drain()
    }

    fun end() {
        var asked = false
        val limit = System.nanoTime() + LONGEST_END_NS
        while (System.nanoTime() < limit) {
            if (!asked) {
                val index = codec.dequeueInputBuffer(WAIT_US)
                if (index >= 0) {
                    codec.queueInputBuffer(index, 0, 0, maxOf(next, 0L), MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    asked = true
                }
            }
            if (drain()) return
        }
    }

    /** Takes out what is ready. True once the last piece has come. */
    private fun drain(): Boolean {
        while (true) {
            val index = codec.dequeueOutputBuffer(info, 0)
            when {
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> if (track < 0) track = file.addTrack(codec.outputFormat)
                index >= 0 -> {
                    val data = codec.getOutputBuffer(index)
                    val isHeader = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (data != null && !isHeader && info.size > 0 && track >= 0) {
                        // The file takes no two pieces with the same time.
                        info.presentationTimeUs = maxOf(info.presentationTimeUs, written + 1)
                        written = info.presentationTimeUs
                        file.write(track, data, info)
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
                }
                else -> return false
            }
        }
    }

    fun release() {
        runCatching { codec.stop() }
        codec.release()
    }

    private companion object {
        const val WAIT_US = 10_000L
        const val MOST_DRIFT_US = 60_000L
        const val LONGEST_END_NS = 1_500_000_000L
    }
}
