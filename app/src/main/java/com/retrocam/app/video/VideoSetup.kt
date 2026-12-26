package com.retrocam.app.video

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything about the next recording that is not its look. Each of the two video modes has its own. */
@Serializable
data class VideoSetup(
    val order: VideoOrder = VideoOrder(),
    val sound: SoundSettings = SoundSettings(),
    /** How far the shutter opens, in degrees; null leaves it to the camera. */
    val angle: Float? = null,
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        /** The mode for professionals starts at the pace of the cinema, with its shutter. */
        val PRO = VideoSetup(VideoOrder(rate = 24, quality = VideoQuality.HIGH), angle = ShutterAngle.USUAL)

        private val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        fun decode(text: String?): VideoSetup? = text?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() }
    }
}

/** What the screen says about videos. */
object VideoWords {

    /** Such as 0:07, 12:30, or 1:02:09. */
    fun clock(nanoseconds: Long): String {
        val seconds = nanoseconds.coerceAtLeast(0L) / 1_000_000_000L
        val (hours, minutes) = seconds / 3600 to seconds / 60 % 60
        return if (hours > 0) "%d:%02d:%02d".format(Locale.US, hours, minutes, seconds % 60) else "%d:%02d".format(Locale.US, minutes, seconds % 60)
    }

    /** The same with tenths of a second, for a place inside a video that is given in microseconds. */
    fun place(microseconds: Long): String = clock(microseconds * 1_000L) + ",${microseconds.coerceAtLeast(0L) / 100_000L % 10}"

    /** What comes out of a [part] of a finished video. */
    fun result(part: ClipPart, order: VideoOrder, heldUpright: Boolean): String {
        val length = (part.length / order.speed).toLong()
        return "Hasil ${clock(length * 1_000L)}, sekitar ${megabytes(length, order, heldUpright)} MB"
    }

    /** Megabytes for so many microseconds of finished video. */
    fun megabytes(length: Long, order: VideoOrder, heldUpright: Boolean): Int = ceil(length / 60_000_000.0 * order.megabytesAMinute(heldUpright)).toInt().coerceAtLeast(1)

    /** The kind of file it became, such as "1080p, 24 FPS, 2.39:1". */
    fun kind(order: VideoOrder): String = listOfNotNull(order.size.label, "${order.playedRate} FPS", order.shape.label(heldUpright = false), order.speed.takeIf { it != 1f }?.let(VideoSpeeds::label)).joinToString(", ")

    /** How long [bytes] of free room last, such as "42 menit", or null when nobody needs to care. */
    fun room(bytes: Long, megabytesAMinute: Int): String? {
        val minutes = bytes / 1_000_000.0 / megabytesAMinute.coerceAtLeast(1)
        return when {
            minutes >= 600 -> null
            minutes >= 120 -> "${(minutes / 60).toInt()} jam"
            minutes >= 1 -> "${minutes.toInt()} menit"
            else -> "kurang dari 1 menit"
        }
    }

    fun degrees(angle: Float): String = "${angle.roundToInt()}\u00B0"

    /** What an opening of the shutter does to everything that moves. */
    fun angle(angle: Float?, rate: Int): String {
        if (angle == null) return "Kamera memilih kecepatan rana sendiri"
        val time = "${degrees(angle)} pada $rate FPS berarti 1/${(rate * 360f / angle).roundToInt()} detik"
        return time + when {
            angle < ShutterAngle.USUAL -> ", gerakannya tegas dan sedikit patah"
            angle > ShutterAngle.USUAL -> ", gerakannya kabur dan lembut"
            else -> ", gerakannya seperti di film"
        }
    }

    fun rate(rate: Int): String = when {
        rate <= 24 -> "24 gambar per detik, seperti film bioskop"
        rate == 25 -> "25 gambar per detik, seperti siaran TV"
        rate == 30 -> "30 gambar per detik, umum untuk HP dan media sosial"
        rate <= VideoOrder.MOST_LIVE_RATE -> "$rate gambar per detik, mulus untuk gerakan cepat"
        else -> "$rate gambar per detik, untuk gerak lambat. Gayanya diterapkan setelah merekam."
    }

    fun speed(order: VideoOrder): String = when {
        order.speed == 1f -> "Waktu berjalan seperti aslinya, lengkap dengan suara"
        order.speed < 1f -> "Direkam ${order.rate} gambar per detik dan diputar ${order.playedRate}, tanpa suara"
        else -> "Satu menit menjadi ${(60f / order.speed).roundToInt()} detik, tanpa suara"
    }

    /** How large the files get. */
    fun weight(order: VideoOrder, heldUpright: Boolean): String = "Sekitar ${order.megabytesAMinute(heldUpright)} MB per menit"

    /** What the user should know about a video that was just saved; [asked] is what was wanted. */
    fun saved(asked: VideoOrder, length: Long, missed: Int, lostSound: Boolean, smaller: PixelSize?): String {
        val pictures = length / 1_000_000_000.0 * asked.speed * asked.rate
        return "Video tersimpan" + when {
            lostSound -> " tanpa suara. Mikrofon mungkin sedang dipakai aplikasi lain."
            smaller != null -> " dengan ukuran ${smaller.width} x ${smaller.height}. HP ini tidak bisa menyimpan yang lebih besar."
            missed > MUCH && missed > pictures * TOO_MANY -> ", tetapi HP melewatkan sebagian gambar. Coba ukuran atau FPS yang lebih kecil."
            else -> ""
        }
    }

    /** What happens to a video after its recording; [part] runs from 0 to 1. */
    fun developing(part: Float, waiting: Int): String = "Mengembangkan video ${(part * 100).toInt()}%" + if (waiting > 0) ", $waiting lagi menunggu" else ""

    /** The camera had promised this pace and then did not keep it. */
    fun refused(size: VideoSize, rate: Int, instead: Int): String = "HP ini tidak memberi $rate FPS ${size.label} kepada RetroCam. Sekarang memakai $instead FPS."

    const val FAST_ALONE = "Pada 120 dan 240 FPS kamera mengatur cahaya, warna, dan fokus sendiri. Terang gambar tetap bisa diubah."
    const val FAST_OVER = "Rekaman selesai. Gayanya sedang diterapkan."

    private const val TOO_MANY = 0.03
    private const val MUCH = 5
}
