package com.retrocam.app.camera

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow

/**
 * The light meter for an exposure set by hand. A camera measures only as long as it chooses ISO and time
 * by itself. After that the picture on the screen is the instrument: [learn] remembers how bright the
 * camera made it, [stops] tells how far another picture is away from that, and [correct] finds the light
 * that brings it back when only one of the two values is set by hand.
 */
class ProMeter {
    private var usual = MIDDLE_GREY
    private var steady = Float.NaN

    /** The camera made this [brightness] by itself, asked to be brighter by [ev] stops. */
    fun learn(brightness: Float, ev: Float) {
        steady = Float.NaN
        if (!brightness.isFinite() || brightness <= 0f) return
        val now = (brightness / 2f.pow(ev)).coerceIn(DARKEST, BRIGHTEST)
        usual += (now - usual) * LEARNING
    }

    /** How many stops [brightness] lies above what the camera would have chosen; calmed, because it is read. */
    fun stops(brightness: Float): Float {
        val now = distance(brightness)
        steady = if (steady.isNaN() || abs(now - steady) > JUMP) now else steady + (now - steady) * 0.5f
        return steady
    }

    /**
     * What [light], the product of ISO and time, has to become for a picture that is [ev] stops brighter
     * than usual. Null while the picture is right.
     */
    fun correct(light: Double, brightness: Float, ev: Float): Double? {
        val away = distance(brightness) - ev
        if (abs(away) < CLOSE_ENOUGH) return null
        // In pure black or white the picture no longer tells how far it is, so the steps stay limited.
        return light * 2.0.pow((-away * GENTLY).coerceIn(-LONGEST_STEP, LONGEST_STEP).toDouble())
    }

    /** The same in one long step, for a picture that cannot show the way there. */
    fun wanted(light: Double, brightness: Float, ev: Float): Double = light * 2.0.pow((ev - distance(brightness)).coerceIn(-FURTHEST, FURTHEST).toDouble())

    private fun distance(brightness: Float): Float = log2(brightness.coerceIn(0.0005f, 1f) / usual)

    companion object {
        private const val MIDDLE_GREY = 0.18f
        private const val DARKEST = 0.05f
        private const val BRIGHTEST = 0.34f
        private const val LEARNING = 0.35f
        private const val CLOSE_ENOUGH = 0.12f
        private const val GENTLY = 0.6f
        private const val LONGEST_STEP = 1.5f
        private const val FURTHEST = 8f
        private const val JUMP = 1f

        /** Light behind each of the 256 steps of a colour on the screen. */
        private val linear = FloatArray(256) { step ->
            val value = step / 255f
            if (value <= 0.04045f) value / 12.92f else ((value + 0.055f) / 1.055f).pow(2.4f)
        }

        /** Mean light of a small picture. The middle counts more than the edges, as in the finder of a real camera. */
        fun brightness(pixels: IntArray, width: Int, height: Int): Float {
            var sum = 0.0
            var weights = 0.0
            for (y in 0 until height) for (x in 0 until width) {
                val pixel = pixels[y * width + x]
                val light = 0.2126f * linear[pixel shr 16 and 0xFF] + 0.7152f * linear[pixel shr 8 and 0xFF] + 0.0722f * linear[pixel and 0xFF]
                val dx = (x + 0.5f) / width * 2f - 1f
                val dy = (y + 0.5f) / height * 2f - 1f
                val weight = 1f - 0.35f * (dx * dx + dy * dy)
                sum += light * weight
                weights += weight
            }
            return if (weights > 0.0) (sum / weights).toFloat() else 0f
        }
    }
}
