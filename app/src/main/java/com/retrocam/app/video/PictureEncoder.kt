package com.retrocam.app.video

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.util.Log
import android.view.Surface
import com.retrocam.app.effects.FilmGate

/** What the encoder has to know about the pictures it gets. [live] pictures cannot wait. */
data class PictureOrder(val size: PixelSize, val rate: Int, val bitRate: Int, val codec: VideoCodec, val live: Boolean = true)

/**
 * Packs the pictures that are drawn on [surface] and hands them to [file]; their look is already in them. Works on a
 * thread of its own, and [onError] comes from there.
 */
internal class PictureEncoder private constructor(
    private val codec: MediaCodec,
    /** What the encoder agreed to, which can be less than what was asked for. */
    val order: PictureOrder,
    private val file: VideoFile,
    private val onError: (Throwable) -> Unit,
) {
    val surface: Surface = codec.createInputSurface()
    private val thread = Thread(::work, "PictureEncoder")

    /** Set when nobody waits for more pictures. */
    @Volatile
    private var given = false

    fun start() {
        codec.start()
        thread.start()
    }

    private fun work() {
        val info = MediaCodec.BufferInfo()
        var track = -1
        try {
            while (!given) {
                val index = codec.dequeueOutputBuffer(info, WAIT_US)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && track < 0) track = file.addTrack(codec.outputFormat)
                if (index < 0) continue
                val data = codec.getOutputBuffer(index)
                val isHeader = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (data != null && !isHeader && track >= 0) file.write(track, data, info)
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        } catch (t: Throwable) {
            if (!given) onError(t)
        }
    }

    /** Where an engine draws the pictures of [video]. The encoder may have agreed to a smaller file than the one that was asked for. */
    fun gate(video: VideoOrder, heldUpright: Boolean, heldDegrees: Int, rate: Int = 0, onPicture: () -> Unit = {}, place: (Long) -> Long?): FilmGate {
        val size = order.size
        val picture = video.picture(heldUpright).times(size.width.toFloat() / video.file(heldUpright).width)
        return FilmGate(
            surface = surface,
            width = size.width,
            height = size.height,
            pictureWidth = minOf(picture.width, size.width),
            pictureHeight = minOf(picture.height, size.height),
            heldDegrees = heldDegrees,
            rate = rate,
            place = place,
            onPicture = onPicture,
        )
    }

    /** Nothing is drawn any more: waits until the last picture is in the file, and gives everything back. */
    fun finish() {
        if (runCatching { codec.signalEndOfInputStream() }.isSuccess) thread.join(LONGEST_END_MS)
        if (thread.isAlive) Log.w(TAG, "The encoder did not come to an end")
        release()
    }

    fun release() {
        given = true
        if (thread.isAlive) thread.join(LONGEST_END_MS)
        runCatching { codec.stop() }
        codec.release()
        surface.release()
    }

    companion object {
        private const val TAG = "PictureEncoder"
        private const val WAIT_US = 10_000L
        private const val LONGEST_END_MS = 4_000L
        private const val SMALLEST = 480

        /** Pictures per second that no phone reaches. Much larger numbers make some encoders fail. */
        private const val AS_FAST_AS_POSSIBLE = 1_000

        /**
         * Opens an encoder for [wanted]. Phones promise different things, so what they refuse is asked for again in
         * simpler words, and only then in a smaller size.
         */
        fun open(wanted: PictureOrder, file: VideoFile, onError: (Throwable) -> Unit): PictureEncoder {
            var reason: Throwable? = null
            for (order in simpler(wanted)) for (precise in listOf(true, false)) {
                var codec: MediaCodec? = null
                try {
                    val opened = encoderFor(order).also { codec = it }
                    val agreed = order.within(opened)
                    opened.configure(format(agreed, opened, precise), null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    return PictureEncoder(opened, agreed, file, onError)
                } catch (t: Throwable) {
                    Log.w(TAG, "The encoder refused $order (precise: $precise)", t)
                    reason = reason ?: t
                    codec?.release()
                }
            }
            throw IllegalStateException("HP ini tidak punya penyandi video yang cocok", reason)
        }

        /** The order itself, and what to ask for when nobody takes it. */
        internal fun simpler(order: PictureOrder): List<PictureOrder> {
            val orders = arrayListOf(order)
            if (order.codec != VideoCodec.H264) orders += order.copy(codec = VideoCodec.H264, bitRate = (order.bitRate / order.codec.share).toInt())
            var smaller = orders.last()
            while (true) {
                smaller = smaller.copy(size = smaller.size.times(2f / 3f), bitRate = (smaller.bitRate * 0.55f).toInt())
                if (minOf(smaller.size.width, smaller.size.height) < SMALLEST) return orders
                orders += smaller
            }
        }

        private fun encoderFor(order: PictureOrder): MediaCodec {
            val plain = MediaFormat.createVideoFormat(order.codec.mime, order.size.width, order.size.height)
            val name = MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(plain) ?: error("No encoder for ${order.codec.mime} at ${order.size}")
            return MediaCodec.createByCodecName(name)
        }

        private fun PictureOrder.within(codec: MediaCodec): PictureOrder {
            val video = codec.codecInfo.getCapabilitiesForType(this.codec.mime).videoCapabilities
            check(video.isSizeSupported(size.width, size.height)) { "Size not supported" }
            // A video that is developed afterwards may take its time.
            check(!live || video.areSizeAndRateSupported(size.width, size.height, rate.toDouble())) { "Too fast for this size" }
            return copy(bitRate = video.bitrateRange.clamp(bitRate))
        }

        private fun format(order: PictureOrder, codec: MediaCodec, precise: Boolean) = MediaFormat.createVideoFormat(order.codec.mime, order.size.width, order.size.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, order.bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, order.rate)
            // A picture that stands on its own every second: jumping around in the video and cutting it stay quick.
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            if (!precise) return@apply
            setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)
            setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
            setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
            setInteger(MediaFormat.KEY_PRIORITY, if (order.live) 0 else 1)
            // Without a number many encoders take as long as if they had to wait for a camera.
            if (order.live || Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) setInteger(MediaFormat.KEY_OPERATING_RATE, if (order.live) order.rate else AS_FAST_AS_POSSIBLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
            bestProfile(codec, order.codec)?.let { (profile, level) ->
                setInteger(MediaFormat.KEY_PROFILE, profile)
                setInteger(MediaFormat.KEY_LEVEL, level)
            }
        }

        /** The profile that keeps the most detail for the same number of bits and is still understood everywhere. */
        private fun bestProfile(codec: MediaCodec, kind: VideoCodec): Pair<Int, Int>? {
            val wanted = if (kind == VideoCodec.HEVC) MediaCodecInfo.CodecProfileLevel.HEVCProfileMain else MediaCodecInfo.CodecProfileLevel.AVCProfileHigh
            val levels = codec.codecInfo.getCapabilitiesForType(kind.mime).profileLevels.filter { it.profile == wanted }
            return levels.maxOfOrNull { it.level }?.let { wanted to it }
        }
    }
}
