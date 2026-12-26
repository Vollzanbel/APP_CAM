package com.retrocam.app.camera

import com.retrocam.app.video.ShutterAngle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Fixed light colours of the camera, for one that takes no temperature; [awbMode] is Android's CONTROL_AWB_MODE value. */
enum class ProWhiteBalance(val label: String, val awbMode: Int) {
    AUTO("Auto", 1),
    LAMP("Lampu", 2),
    NEON("Neon", 3),
    SUN("Cerah", 5),
    CLOUDY("Mendung", 6),
    SHADE("Teduh", 8),
}

/** What can be set by hand. */
enum class ProDial(val label: String) {
    ISO("ISO"),
    SHUTTER("Kecepatan"),
    WHITE_BALANCE("Warna cahaya"),
    FOCUS("Fokus"),
}

/** ISO and exposure time of one frame. */
data class ProExposure(val iso: Int, val shutterNs: Long) {
    /** Together they decide how bright the frame gets. */
    val light: Double get() = iso.toDouble() * shutterNs.toDouble()

    /** How many stops brighter this is than [other]. */
    fun stopsAbove(other: ProExposure): Float = log2(light / other.light).toFloat()
}

/** What the active camera lets an app set by hand; null or empty means automatic only. */
data class ProLimits(
    val iso: IntRange? = null,
    val shutterNs: LongRange? = null,
    /** Closest focus in dioptres; 0 for a fixed-focus camera. */
    val nearestFocus: Float = 0f,
    /** Whether the lens knows its distances in metres. */
    val focusInMetres: Boolean = false,
    val whiteBalances: List<ProWhiteBalance> = emptyList(),
    /** Null for a camera that takes no colour temperature; it then offers [whiteBalances]. */
    val whitePoint: WhitePoint? = null,
) {
    fun supports(dial: ProDial): Boolean = when (dial) {
        ProDial.ISO, ProDial.SHUTTER -> iso != null && shutterNs != null
        ProDial.WHITE_BALANCE -> whitePoint != null || whiteBalances.size > 1
        ProDial.FOCUS -> nearestFocus > 0f
    }

    /** For a video of so many pictures per second: none of them can be exposed for longer than it lasts. */
    fun atPace(rate: Int): ProLimits =
        copy(shutterNs = shutterNs?.let { it.first..minOf(it.last, 1_000_000_000L / rate).coerceAtLeast(it.first) })
}

/** What the camera chose a moment ago. The controls stand at these values until somebody turns them. */
data class ProReading(
    /** ISO and time that give the brightness the camera, or the light meter, thinks is right. */
    val exposure: ProExposure? = null,
    val kelvin: Int? = null,
    /** From 0 (far away) to 1 (as close as possible). */
    val focus: Float? = null,
) {
    /** Keeps the values of [before] that have hardly changed, so nothing on the screen trembles. */
    fun calmed(before: ProReading): ProReading = ProReading(
        exposure = keep(before.exposure, exposure) { old, new -> abs(log2(old.iso.toFloat() / new.iso)) < 0.2f && abs(log2(old.shutterNs.toFloat() / new.shutterNs)) < 0.2f },
        kelvin = keep(before.kelvin, kelvin) { old, new -> abs(KelvinScale.place(old) - KelvinScale.place(new)) < 1.2f },
        focus = keep(before.focus, focus) { old, new -> abs(old - new) < 0.02f },
    )

    private inline fun <T : Any> keep(old: T?, new: T?, close: (T, T) -> Boolean): T? = if (old != null && new != null && close(old, new)) old else new
}

/** Values set by hand; null stays automatic. [focus] runs from 0 (far away) to 1 (as close as possible). */
data class ProSettings(
    val iso: Int? = null,
    val shutterNs: Long? = null,
    /** Colour of the light in kelvin. */
    val kelvin: Int? = null,
    /** Only for cameras that take no [kelvin]. */
    val whiteBalance: ProWhiteBalance = ProWhiteBalance.AUTO,
    val focus: Float? = null,
    /**
     * For videos: how far the shutter opens in degrees, see [ShutterAngle]. The ISO follows the light, and the time gives
     * way when there is more or less of it than the camera can take.
     */
    val angle: Float? = null,
) {
    val manualExposure: Boolean get() = iso != null || shutterNs != null

    /** Nothing is left to the camera, so nobody but the photographer looks after the brightness. */
    val fullyManual: Boolean get() = iso != null && (shutterNs != null || angle != null)

    /** With the ISO set by hand nothing is left that could follow the light, so the angle becomes a time that stays. */
    fun atPace(rate: Int?): ProSettings =
        if (rate == null || angle == null || iso == null) this else copy(shutterNs = ShutterAngle.time(angle, rate), angle = null)

    fun withAuto(dial: ProDial): ProSettings = when (dial) {
        ProDial.ISO -> copy(iso = null)
        ProDial.SHUTTER -> copy(shutterNs = null, angle = null)
        ProDial.WHITE_BALANCE -> copy(kelvin = null, whiteBalance = ProWhiteBalance.AUTO)
        ProDial.FOCUS -> copy(focus = null)
    }

    fun isAuto(dial: ProDial): Boolean = this == withAuto(dial)

    /** Holds what the camera has chosen for [dial] right now, or hands the value back to it. */
    fun toggled(dial: ProDial, reading: ProReading, limits: ProLimits): ProSettings {
        if (!isAuto(dial)) return withAuto(dial)
        val exposure = ProMath.shown(this, reading, limits) ?: ProMath.TYPICAL
        return when (dial) {
            ProDial.ISO -> copy(iso = ProMath.isoStops(limits).let { it.getOrNull(ProMath.nearestIso(it, exposure.iso)) })
            ProDial.SHUTTER -> copy(shutterNs = ProMath.shutterStops(limits).let { it.getOrNull(ProMath.nearestShutter(it, exposure.shutterNs)) })
            ProDial.WHITE_BALANCE -> if (limits.whitePoint == null) this else copy(kelvin = KelvinScale.at(KelvinScale.place(reading.kelvin ?: ProMath.TYPICAL_KELVIN)))
            ProDial.FOCUS -> copy(focus = reading.focus ?: 0f)
        }
    }
}

/** What the camera is asked for: [photo] for the picture itself, [preview] for the screen until then. */
data class ProFrames(val photo: ProExposure, val preview: ProExposure)

/** Pure math of the manual controls, unit-testable without a camera. */
object ProMath {

    private val ISO_STOPS = listOf(
        25, 32, 40, 50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600, 2000, 2500, 3200,
        4000, 5000, 6400, 8000, 10000, 12800, 16000, 20000, 25600,
    )

    private const val SECOND_NS = 1_000_000_000L

    /** Fractions of a second and whole seconds as they stand on a camera, from fast to slow. */
    private val SHUTTER_STOPS: List<Long> = listOf(
        16000, 12800, 10000, 8000, 6400, 5000, 4000, 3200, 2500, 2000, 1600, 1250, 1000, 800, 640, 500, 400, 320, 250, 200, 160, 125, 100,
        80, 60, 50, 40, 30, 25, 20, 15, 13, 10, 8, 6, 5, 4,
    ).map { SECOND_NS / it } + listOf(
        0.3, 0.4, 0.5, 0.6, 0.8, 1.0, 1.3, 1.6, 2.0, 2.5, 3.2, 4.0, 5.0, 6.0, 8.0, 10.0, 13.0, 15.0, 20.0, 25.0, 30.0,
    ).map { (it * SECOND_NS).toLong() }

    /** A slower picture on the screen would stutter, so from here on it shows the same light with a higher ISO. */
    private const val PREVIEW_SLOWEST_NS = SECOND_NS / 10

    /** The slowest time that follows by itself while only the ISO is set by hand; more cannot be held still. */
    private const val HAND_HELD_NS = PREVIEW_SLOWEST_NS

    /** From here on the phone has to stand still, and the screen says so. */
    const val LONG_NS = 300_000_000L

    /** Used until the camera has reported its own measurement. */
    val TYPICAL = ProExposure(iso = 200, shutterNs = SECOND_NS / 60)
    const val TYPICAL_KELVIN = 5_000

    fun isoStops(limits: ProLimits): List<Int> = limits.iso?.let { range -> ISO_STOPS.filter { it in range } }.orEmpty()

    fun shutterStops(limits: ProLimits): List<Long> = limits.shutterNs?.let { range -> SHUTTER_STOPS.filter { it in range } }.orEmpty()

    fun nearestIso(stops: List<Int>, iso: Int): Int = nearest(stops.map { it.toDouble() }, iso.toDouble())

    fun nearestShutter(stops: List<Long>, shutterNs: Long): Int = nearest(stops.map { it.toDouble() }, shutterNs.toDouble())

    /** Index of the closest stop, counted in brightness steps rather than plain numbers. */
    private fun nearest(stops: List<Double>, value: Double): Int =
        stops.indices.minByOrNull { abs(ln(stops[it]) - ln(value.coerceAtLeast(1e-9))) } ?: 0

    /**
     * Exposure of the photo, or null for automatic. With only one value set by hand the other one follows
     * [measured], so the picture keeps its brightness as far as the camera allows. A video with neither can have a
     * [wished] time.
     */
    fun exposure(settings: ProSettings, measured: ProExposure?, limits: ProLimits, wished: Long? = null): ProExposure? {
        val isoRange = limits.iso ?: return null
        val shutterRange = limits.shutterNs ?: return null
        val light = (measured ?: TYPICAL).light
        if (!settings.manualExposure) return wished?.let { program(light, it.coerceIn(shutterRange.first, shutterRange.last), isoRange, shutterRange) }
        val iso = settings.iso
        val shutter = settings.shutterNs
        return ProExposure(
            iso = (iso ?: (light / checkNotNull(shutter).toDouble()).coerceIn(1.0, 1e9).roundToInt())
                .coerceIn(isoRange.first, isoRange.last),
            shutterNs = (shutter ?: (light / checkNotNull(iso).toDouble()).toLong().coerceAtMost(HAND_HELD_NS))
                .coerceIn(shutterRange.first, shutterRange.last),
        )
    }

    /** Keeps the [wished] time as long as the ISO can follow the light, and leaves it no further than needed. */
    private fun program(light: Double, wished: Long, isoRange: IntRange, shutterRange: LongRange): ProExposure {
        val iso = (light / wished).coerceIn(1.0, 1e9).roundToInt()
        if (iso in isoRange) return ProExposure(iso, wished)
        val end = iso.coerceIn(isoRange.first, isoRange.last)
        return ProExposure(end, (light / end).toLong().coerceIn(shutterRange.first, shutterRange.last))
    }

    /** [exposure] together with what the screen shows until the photo is taken. */
    fun frames(settings: ProSettings, measured: ProExposure?, limits: ProLimits, wished: Long? = null): ProFrames? {
        val photo = exposure(settings, measured, limits, wished) ?: return null
        val isoRange = limits.iso ?: return null
        val shutterRange = limits.shutterNs ?: return null
        if (photo.shutterNs <= PREVIEW_SLOWEST_NS) return ProFrames(photo, photo)
        val time = PREVIEW_SLOWEST_NS.coerceIn(shutterRange.first, shutterRange.last)
        val iso = (photo.light / time).coerceIn(1.0, 1e9).roundToInt().coerceIn(isoRange.first, isoRange.last)
        return ProFrames(photo, ProExposure(iso, time))
    }

    /**
     * Brings a photo that gets [stops] too bright back to normal, for ISO and time set by hand: with the time
     * first, and with the ISO where the time has come to its end. It never makes the time so slow that the
     * photo shakes, unless it was slower already. In a video of [rate] pictures per second the time decides how
     * movement looks, so there only the ISO changes.
     */
    fun matched(settings: ProSettings, stops: Float, limits: ProLimits, rate: Int? = null): ProSettings {
        val iso = settings.iso ?: return settings
        val shutter = settings.atPace(rate).shutterNs ?: return settings
        val light = ProExposure(iso, shutter).light / 2.0.pow(stops.toDouble())
        if (rate != null) return settings.copy(iso = isoFor(light, shutter, limits) ?: iso)
        val times = shutterStops(limits).filter { it <= maxOf(shutter, HAND_HELD_NS) }
        val time = times.getOrNull(nearestShutter(times, (light / iso).toLong())) ?: return settings
        val missing = log2(light / ProExposure(iso, time).light)
        if (abs(missing) < 0.5) return settings.copy(shutterNs = time)
        return settings.copy(iso = isoFor(light, time, limits) ?: iso, shutterNs = time)
    }

    private fun isoFor(light: Double, shutterNs: Long, limits: ProLimits): Int? =
        isoStops(limits).let { it.getOrNull(nearestIso(it, (light / shutterNs).coerceIn(1.0, 1e9).roundToInt())) }

    /** What the light meter says, such as +1.3, or a word when nothing has to be changed. */
    fun formatStops(stops: Float): String = if (abs(stops) < 0.17f) "Pas" else "%+.1f".format(Locale.US, stops)

    /** ISO and time as the display shows them: set by hand, or chosen by the camera. */
    fun shown(settings: ProSettings, reading: ProReading, limits: ProLimits): ProExposure? =
        exposure(settings, reading.exposure, limits) ?: reading.exposure

    /** Place of the focus ring to dioptres; squared, because most subjects are in the far half of the range. */
    fun focusDioptres(focus: Float, limits: ProLimits): Float {
        val safe = if (focus.isFinite()) focus.coerceIn(0f, 1f) else 0f
        return safe * safe * limits.nearestFocus
    }

    /** The other way round: where the ring stands for what the lens reports. */
    fun focusPlace(dioptres: Float, limits: ProLimits): Float? {
        if (limits.nearestFocus <= 0f || !dioptres.isFinite()) return null
        return sqrt((dioptres / limits.nearestFocus).coerceIn(0f, 1f))
    }

    /** The usual camera value next to a computed or measured time, such as 1/160 for 1/156. */
    fun standardShutter(shutterNs: Long, limits: ProLimits): Long {
        val stops = shutterStops(limits)
        return stops.getOrNull(nearestShutter(stops, shutterNs)) ?: shutterNs
    }

    /** Such as 1/125, or 2.5" for whole seconds. */
    fun formatShutter(shutterNs: Long): String {
        if (shutterNs <= 0L) return "-"
        val seconds = shutterNs.toDouble() / SECOND_NS
        if (seconds < 0.28) return "1/${(1.0 / seconds).roundToInt().coerceAtLeast(1)}"
        return (if (seconds >= 9.95) seconds.roundToInt().toString() else "%.1f".format(Locale.US, seconds).removeSuffix(".0")) + "\""
    }

    fun formatFocus(focus: Float, limits: ProLimits = ProLimits()): String = when {
        limits.focusInMetres -> formatDistance(focusDioptres(focus, limits))
        focus <= 0.02f -> "Jauh"
        focus >= 0.98f -> "Dekat"
        else -> "${(focus * 100).roundToInt()}%"
    }

    /** Dioptres as a distance: one divided by metres. */
    private fun formatDistance(dioptres: Float): String {
        if (dioptres < 0.05f) return "\u221E"
        val metres = 1f / dioptres
        return when {
            metres >= 3f -> "${metres.roundToInt()} m"
            metres >= 1f -> "%.1f".format(Locale.US, metres).removeSuffix(".0") + " m"
            else -> "${(metres * 100f).roundToInt()} cm"
        }
    }

    /** Distances in metres that get a number on the focus ring of this lens, with their place from 0 to 1. */
    fun focusMarks(limits: ProLimits): List<Pair<Float, String>> {
        if (!limits.focusInMetres || limits.nearestFocus <= 0f) return listOf(0f to "\u221E", 1f to "Dekat")
        val marks = ArrayList<Pair<Float, String>>()
        marks += 0f to "\u221E"
        val nearest = 1f / limits.nearestFocus
        for (metres in listOf(5f, 3f, 2f, 1.5f, 1f, 0.7f, 0.5f, 0.4f, 0.3f, 0.2f, 0.15f, 0.1f, 0.07f, 0.05f)) {
            if (metres <= nearest) break
            val place = checkNotNull(focusPlace(1f / metres, limits))
            // Two numbers need some room between them, and the last place belongs to the closest distance.
            if (place - marks.last().first >= 0.075f && 1f - place >= 0.075f) marks += place to metresText(metres)
        }
        return marks + (1f to metresText(nearest))
    }

    private fun metresText(metres: Float): String =
        "%.2f".format(Locale.US, metres).trimEnd('0').trimEnd('.')
}
