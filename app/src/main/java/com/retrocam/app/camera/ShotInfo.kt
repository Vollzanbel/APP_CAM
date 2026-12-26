package com.retrocam.app.camera

import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** How the phone took a photo: the numbers photographers write next to a picture. Null for what is not known. */
@Serializable
data class ShotInfo(
    val iso: Int? = null,
    val shutterNs: Long? = null,
    val aperture: Float? = null,
    /** Real focal length of the lens in millimetres. */
    val focalLength: Float? = null,
    /** The same view on a camera for 35 mm film. */
    val focalLength35: Int? = null,
) {
    val isEmpty: Boolean get() = iso == null && shutterNs == null && aperture == null && focalLength == null && focalLength35 == null

    /** Such as "1/125, f/1.8, ISO 200, 24 mm". */
    fun describe(): String = listOfNotNull(
        shutterNs?.takeIf { it > 0L }?.let(ProMath::formatShutter),
        aperture?.takeIf { it > 0f }?.let { "f/${short(it)}" },
        iso?.takeIf { it > 0 }?.let { "ISO $it" },
        (focalLength35?.takeIf { it > 0 }?.toFloat() ?: focalLength?.takeIf { it > 0f })?.let { "${short(it)} mm" },
    ).joinToString(", ")

    companion object {
        /** One digit after the point, and only when it says something. */
        private fun short(value: Float): String =
            if (abs(value - value.roundToInt()) < 0.05f) value.roundToInt().toString() else "%.1f".format(Locale.US, value)

        /** What a lens of [focalLength] on a sensor of this size shows, told as a lens for 35 mm film. */
        fun on35(focalLength: Float, sensorWidth: Float, sensorHeight: Float): Int? {
            val diagonal = hypot(sensorWidth, sensorHeight)
            if (focalLength <= 0f || diagonal <= 0f) return null
            // Some phones report the size of their sensor in the wrong unit.
            return (focalLength * FILM_DIAGONAL / diagonal).roundToInt().takeIf { it in REAL_LENSES }
        }

        private const val FILM_DIAGONAL = 43.27f
        private val REAL_LENSES = 4..3000
    }
}
