package com.retrocam.app.video

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How sharp a video is, by the pixels of its short side while it has the shape 16:9. */
@Serializable
enum class VideoSize(val label: String, val shortSide: Int, val about: String) {
    @SerialName("720") HD("720p", 720, "Berkas kecil, cepat dikirim"),
    @SerialName("1080") FULL_HD("1080p", 1080, "Pas untuk hampir semua video"),
    @SerialName("1440") QUAD_HD("1440p", 1440, "Lebih tajam dari 1080p"),
    @SerialName("2160") ULTRA_HD("4K", 2160, "Paling tajam, berkasnya besar"),
    ;

    val longSide: Int get() = shortSide * 16 / 9
}

/**
 * Shape of the picture, long side to short side. The shapes of the cinema always lie across, the others follow the
 * way the phone is held.
 */
@Serializable
enum class VideoShape(val ratio: Float, private val across: String, private val upright: String, val about: String, val cinema: Boolean = false) {
    @SerialName("16:9") WIDE(16f / 9f, "16:9", "9:16", "Layar penuh di HP dan TV"),
    @SerialName("4:3") CLASSIC(4f / 3f, "4:3", "3:4", "Seperti TV lama dan film rumahan"),
    @SerialName("5:4") FEED(5f / 4f, "5:4", "4:5", "Mengisi layar di beranda media sosial"),
    @SerialName("1:1") SQUARE(1f, "1:1", "1:1", "Kotak, seperti film format sedang"),
    @SerialName("1.85") THEATRE(1.85f, "1.85:1", "1.85:1", "Layar bioskop biasa", cinema = true),
    @SerialName("2.00") SERIES(2f, "2:1", "2:1", "Banyak dipakai serial masa kini", cinema = true),
    @SerialName("2.39") SCOPE(2.39f, "2.39:1", "2.39:1", "Bioskop layar lebar", cinema = true),
    ;

    fun label(heldUpright: Boolean): String = if (heldUpright) upright else across
}

/** How much room a video may take. */
@Serializable
enum class VideoQuality(val label: String, val share: Float, val about: String) {
    @SerialName("small") SMALL("Hemat", 0.55f, "Berkas kecil, butiran film sedikit luntur"),
    @SerialName("usual") USUAL("Standar", 1f, "Seimbang antara mutu dan ukuran"),
    @SerialName("high") HIGH("Tinggi", 1.8f, "Butiran film tetap tajam, untuk diedit lagi"),
}

/** How the pictures are packed. */
@Serializable
enum class VideoCodec(val label: String, val mime: String, val share: Float, val about: String) {
    @SerialName("h264") H264("H.264", "video/avc", 1f, "Bisa dibuka di mana saja"),
    @SerialName("hevc") HEVC("HEVC", "video/hevc", 0.65f, "Sepertiga lebih kecil, butuh perangkat yang lebih baru"),
}

/** Width and height in pixels. */
data class PixelSize(val width: Int, val height: Int) {
    val pixels: Int get() = width * height

    /** Encoders only take even sizes. */
    fun times(factor: Float) = PixelSize(even(width * factor), even(height * factor))

    companion object {
        fun even(length: Float): Int = (length / 2f).roundToInt() * 2
    }
}

/** Everything that decides what a recording becomes, apart from its look. */
@Serializable
data class VideoOrder(
    val size: VideoSize = VideoSize.FULL_HD,
    /** Pictures per second that the camera takes. */
    val rate: Int = 30,
    val shape: VideoShape = VideoShape.WIDE,
    /** Keeps the file at 16:9 and leaves the rest black. */
    val bars: Boolean = false,
    /** How fast time runs in the video: 0.25 for a slow motion of four times, 10 for a time lapse. */
    val speed: Float = 1f,
    val quality: VideoQuality = VideoQuality.USUAL,
    val codec: VideoCodec = VideoCodec.H264,
    val sound: Boolean = true,
    val steady: Boolean = true,
) {
    /** The camera needs a session of its own for so many pictures, and the look follows after the recording. */
    val isFast: Boolean get() = rate > MOST_LIVE_RATE

    /** Slowed down or sped up sound is no use, so it is only recorded at its own speed. */
    val hasSound: Boolean get() = sound && speed == 1f

    /** Pictures per second in the finished file. */
    val playedRate: Int get() = if (speed < 1f) (rate * speed).roundToInt() else rate

    /** The picture inside the file; without bars both are the same. */
    fun picture(heldUpright: Boolean): PixelSize {
        val across = shape.cinema || !heldUpright
        // A picture that lies across has less room while the phone is held upright.
        val room = if (heldUpright && shape.cinema) size.shortSide else size.longSide
        val high = if (heldUpright && shape.cinema) size.longSide else size.shortSide
        val wide = minOf(room.toFloat(), high * shape.ratio)
        val long = PixelSize.even(wide)
        val short = PixelSize.even(wide / shape.ratio)
        return if (across) PixelSize(long, short) else PixelSize(short, long)
    }

    fun file(heldUpright: Boolean): PixelSize = when {
        !bars -> picture(heldUpright)
        heldUpright -> PixelSize(size.shortSide, size.longSide)
        else -> PixelSize(size.longSide, size.shortSide)
    }

    /**
     * Bits per second for a file of this size. Twice the pixels need less than twice the bits, and so do twice the
     * pictures, because neighbours resemble each other more.
     */
    fun bitRate(heldUpright: Boolean): Int {
        val size = file(heldUpright).pixels / FULL_HD_PIXELS
        val pace = playedRate.coerceAtLeast(1) / 30f
        return (FULL_HD_BITS * size.pow(0.73f) * pace.pow(0.68f) * quality.share * codec.share).roundToInt()
    }

    /** Megabytes for a minute of finished video. */
    fun megabytesAMinute(heldUpright: Boolean): Int = ((bitRate(heldUpright) + if (hasSound) SOUND_BITS else 0) * 60.0 / 8 / 1_000_000).roundToInt()

    /** Megabytes the phone has to have free for a minute of finished video. A fast recording is kept until its look is worked in. */
    fun roomAMinute(heldUpright: Boolean): Int {
        val recording = if (isFast) VideoOrder(size, rate, quality = VideoQuality.HIGH).bitRate(heldUpright = false) * 60.0 * speed / 8 / 1_000_000 else 0.0
        return megabytesAMinute(heldUpright) + recording.roundToInt()
    }

    companion object {
        /** Up to here every picture gets its look while it is recorded. */
        const val MOST_LIVE_RATE = 60
        val RATES = listOf(24, 25, 30, 50, 60, 120, 240)

        const val SOUND_BITS = 192_000
        private const val FULL_HD_PIXELS = 1920f * 1080f
        private const val FULL_HD_BITS = 20_000_000f
    }
}

/**
 * Decides which pictures of the camera become part of the video, and at what moment they are shown there. Times are
 * nanoseconds since the start of the recording, without its pauses.
 */
class VideoPace(private val order: VideoOrder) {

    private val gap = 1_000_000_000.0 / order.playedRate
    private var last = Long.MIN_VALUE

    /** The place in the video for a picture taken at [time], or null for one that is left out. */
    fun place(time: Long): Long? {
        val shown = (time / order.speed.toDouble()).roundToLong()
        // A little early is fine: the pictures of a camera never arrive perfectly even.
        if (last != Long.MIN_VALUE && shown - last < gap * SOON) return null
        last = shown
        return shown
    }

    private companion object {
        const val SOON = 0.7
    }
}

/** The names of the speeds, and which of them make sense. */
object VideoSpeeds {
    private val slow = listOf(0.1f, 0.125f, 0.2f, 0.25f, 0.4f, 0.5f)
    private val fast = listOf(2f, 4f, 8f, 15f, 30f, 60f)

    /** Fewer than 24 pictures per second would stutter, so slow motion needs a camera that is fast enough. */
    fun forRate(rate: Int): List<Float> = slow.filter { rate * it >= 23.9f } + 1f + (if (rate <= VideoOrder.MOST_LIVE_RATE) fast else emptyList())

    fun nearest(rate: Int, speed: Float): Float = forRate(rate).minBy { abs(it.log() - speed.log()) }

    fun label(speed: Float): String = when {
        speed == 1f -> "Asli"
        speed < 1f -> "Lambat ${number(1f / speed)}x"
        else -> "Cepat ${number(speed)}x"
    }

    private fun Float.log(): Float = kotlin.math.ln(this)

    private fun number(value: Float): String = if (abs(value - value.roundToInt()) < 0.05f) value.roundToInt().toString() else "%.1f".format(java.util.Locale.US, value)
}

/**
 * The opening of the shutter as cinema cameras count it: 360 degrees is the whole time of a picture. At 180 degrees
 * movement looks the way people know it from films.
 */
object ShutterAngle {
    const val USUAL = 180f
    val CHOICES = listOf(45f, 90f, 135f, 180f, 270f, 360f)

    fun time(angle: Float, rate: Int): Long = (angle / 360.0 * 1_000_000_000.0 / rate).roundToLong()

    fun angle(shutterNs: Long, rate: Int): Float = (shutterNs * rate.toDouble() / 1_000_000_000.0 * 360.0).toFloat()
}
