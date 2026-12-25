package com.retrocam.app.camera

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/** Fixed light colours of the camera; [awbMode] is Android's CONTROL_AWB_MODE value. */
enum class ProWhiteBalance(val label: String, val awbMode: Int) {
    AUTO("Auto", 1),
    LAMP("Lampu", 2),
    NEON("Neon", 3),
    SUN("Cerah", 5),
    CLOUDY("Mendung", 6),
    SHADE("Teduh", 8),
}

/** One dial of the Pro row. */
enum class ProDial(val label: String) {
    ISO("ISO"),
    SHUTTER("Kecepatan"),
    WHITE_BALANCE("Warna"),
    FOCUS("Fokus"),
}

/** ISO and exposure time of one frame. */
data class ProExposure(val iso: Int, val shutterNs: Long)

/** What the active camera lets an app set by hand; null or empty means automatic only. */
data class ProLimits(
    val iso: IntRange? = null,
    val shutterNs: LongRange? = null,
    /** Closest focus in dioptres; 0 for a fixed-focus camera. */
    val nearestFocus: Float = 0f,
    val whiteBalances: List<ProWhiteBalance> = emptyList(),
) {
    fun supports(dial: ProDial): Boolean = when (dial) {
        ProDial.ISO, ProDial.SHUTTER -> iso != null && shutterNs != null
        ProDial.WHITE_BALANCE -> whiteBalances.size > 1
        ProDial.FOCUS -> nearestFocus > 0f
    }
}

/** Values set by hand; null stays automatic. [focus] runs from 0 (far away) to 1 (as close as possible). */
data class ProSettings(
    val iso: Int? = null,
    val shutterNs: Long? = null,
    val whiteBalance: ProWhiteBalance = ProWhiteBalance.AUTO,
    val focus: Float? = null,
) {
    val manualExposure: Boolean get() = iso != null || shutterNs != null

    fun withAuto(dial: ProDial): ProSettings = when (dial) {
        ProDial.ISO -> copy(iso = null)
        ProDial.SHUTTER -> copy(shutterNs = null)
        ProDial.WHITE_BALANCE -> copy(whiteBalance = ProWhiteBalance.AUTO)
        ProDial.FOCUS -> copy(focus = null)
    }

    fun isAuto(dial: ProDial): Boolean = this == withAuto(dial)
}

/** Pure math of the Pro row, unit-testable without a camera. */
object ProMath {

    private val ISO_STOPS = listOf(
        50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400,
    )

    /** Fractions of a second, from fast to slow. Slower than 1/4 cannot be held by hand. */
    private val SHUTTER_STOPS = listOf(
        8000, 6400, 5000, 4000, 3200, 2500, 2000, 1600, 1250, 1000, 800, 640, 500, 400, 320, 250, 200, 160, 125, 100,
        80, 60, 50, 40, 30, 25, 20, 15, 13, 10, 8, 6, 5, 4,
    )
    private const val SECOND_NS = 1_000_000_000L

    /** Used until the camera has reported its own measurement. */
    val TYPICAL = ProExposure(iso = 200, shutterNs = SECOND_NS / 60)

    fun isoStops(limits: ProLimits): List<Int> = limits.iso?.let { range -> ISO_STOPS.filter { it in range } }.orEmpty()

    fun shutterStops(limits: ProLimits): List<Long> =
        limits.shutterNs?.let { range -> SHUTTER_STOPS.map { SECOND_NS / it }.filter { it in range } }.orEmpty()

    fun nearestIso(stops: List<Int>, iso: Int): Int = nearest(stops.map { it.toDouble() }, iso.toDouble())

    fun nearestShutter(stops: List<Long>, shutterNs: Long): Int = nearest(stops.map { it.toDouble() }, shutterNs.toDouble())

    /** Index of the closest stop, counted in brightness steps rather than plain numbers. */
    private fun nearest(stops: List<Double>, value: Double): Int =
        stops.indices.minByOrNull { abs(ln(stops[it]) - ln(value.coerceAtLeast(1e-9))) } ?: 0

    /**
     * Exposure to send, or null for automatic. With only one value set by hand the other one follows the
     * last automatic measurement, so the picture keeps its brightness as far as the camera allows.
     */
    fun exposure(settings: ProSettings, measured: ProExposure?, limits: ProLimits): ProExposure? {
        if (!settings.manualExposure) return null
        val isoRange = limits.iso ?: return null
        val shutterRange = limits.shutterNs ?: return null
        val base = measured ?: TYPICAL
        val light = base.iso.toDouble() * base.shutterNs.toDouble()
        val iso = settings.iso
        val shutter = settings.shutterNs
        return ProExposure(
            iso = (iso ?: (light / checkNotNull(shutter).toDouble()).coerceIn(1.0, 1e9).roundToInt())
                .coerceIn(isoRange.first, isoRange.last),
            shutterNs = (shutter ?: (light / checkNotNull(iso).toDouble()).toLong().coerceAtMost(SECOND_NS / 4))
                .coerceIn(shutterRange.first, shutterRange.last),
        )
    }

    /** Slider position to dioptres; squared, because most subjects are in the far half of the range. */
    fun focusDioptres(focus: Float, limits: ProLimits): Float {
        val safe = if (focus.isFinite()) focus.coerceIn(0f, 1f) else 0f
        return safe * safe * limits.nearestFocus
    }

    /** The usual camera value next to a computed or measured time, such as 1/160 for 1/156. */
    fun standardShutter(shutterNs: Long, limits: ProLimits): Long {
        val stops = shutterStops(limits)
        return stops.getOrNull(nearestShutter(stops, shutterNs)) ?: shutterNs
    }

    fun formatShutter(shutterNs: Long): String {
        if (shutterNs <= 0L) return "-"
        return "1/${(SECOND_NS.toDouble() / shutterNs).roundToInt().coerceAtLeast(1)}"
    }

    fun formatFocus(focus: Float): String = when {
        focus <= 0.02f -> "Jauh"
        focus >= 0.98f -> "Dekat"
        else -> "${(focus * 100).roundToInt()}%"
    }
}
