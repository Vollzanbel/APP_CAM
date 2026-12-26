package com.retrocam.app.video

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.FileDescriptor
import java.nio.ByteBuffer

/**
 * Puts coded pictures and coded sound into one MP4 file. Any thread may write. A file can only be started once all
 * its [tracks] are known, so what arrives earlier waits.
 */
internal class VideoFile(output: FileDescriptor, private var tracks: Int) {

    private class Sample(val track: Int, val data: ByteArray, val time: Long, val flags: Int)

    private val muxer = MediaMuxer(output, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val waiting = ArrayList<Sample>()
    private var known = 0
    private var started = false
    private var closed = false

    /** Microseconds of the last sample that was written; the file is at least that long. */
    @Volatile
    var lengthUs = 0L
        private set

    @Volatile
    var bytes = 0L
        private set

    @Synchronized
    fun addTrack(format: MediaFormat): Int {
        check(!started && !closed) { "The file has its tracks already" }
        val track = muxer.addTrack(format)
        known++
        startWhenReady()
        return track
    }

    /** One of the tracks will never come, so the file no longer waits for it. */
    @Synchronized
    fun loseTrack() {
        if (started || closed) return
        tracks--
        startWhenReady()
    }

    private fun startWhenReady() {
        if (known == 0 || known < tracks) return
        muxer.start()
        started = true
        for (sample in waiting) put(sample.track, ByteBuffer.wrap(sample.data), sample.data.size, sample.time, sample.flags)
        waiting.clear()
    }

    @Synchronized
    fun write(track: Int, data: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (closed || info.size <= 0) return
        data.position(info.offset)
        data.limit(info.offset + info.size)
        if (started) {
            put(track, data, info.size, info.presentationTimeUs, info.flags)
        } else {
            waiting += Sample(track, ByteArray(info.size).also { data.get(it) }, info.presentationTimeUs, info.flags)
        }
    }

    private fun put(track: Int, data: ByteBuffer, size: Int, time: Long, flags: Int) {
        muxer.writeSampleData(track, data, MediaCodec.BufferInfo().apply { set(if (data.hasArray()) 0 else data.position(), size, time, flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) })
        lengthUs = maxOf(lengthUs, time)
        bytes += size
    }

    /** Finishes the file. False when nothing usable was written. */
    @Synchronized
    fun close(): Boolean {
        if (closed) return false
        closed = true
        val usable = started && bytes > 0 && runCatching { muxer.stop() }.isSuccess
        muxer.release()
        return usable
    }
}
