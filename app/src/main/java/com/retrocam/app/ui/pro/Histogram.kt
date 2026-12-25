package com.retrocam.app.ui.pro

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/** How much of the picture has which brightness, from black on the left to white on the right; heights run from 0 to 1. */
@Immutable
class Histogram(
    val red: FloatArray,
    val green: FloatArray,
    val blue: FloatArray,
    val luma: FloatArray,
    /** Share of the picture without any detail left, at both ends. */
    val lostDark: Float,
    val lostBright: Float,
) {
    companion object {
        const val BINS = 64

        fun of(pixels: IntArray): Histogram {
            val counts = Array(4) { IntArray(BINS) }
            var dark = 0
            var bright = 0
            for (pixel in pixels) {
                val r = pixel shr 16 and 0xFF
                val g = pixel shr 8 and 0xFF
                val b = pixel and 0xFF
                counts[0][r * BINS / 256]++
                counts[1][g * BINS / 256]++
                counts[2][b * BINS / 256]++
                counts[3][(54 * r + 183 * g + 19 * b) / 256 * BINS / 256]++
                if (r <= 3 && g <= 3 && b <= 3) dark++
                if (r >= 252 && g >= 252 && b >= 252) bright++
            }
            // One single tone, such as a white wall, must not press everything else flat.
            val most = counts.maxOf { bins -> bins.sortedDescending()[2] }.coerceAtLeast(1)
            fun heights(bins: IntArray) = FloatArray(BINS) { sqrt(bins[it] / most.toFloat()).coerceAtMost(1f) }
            val all = pixels.size.coerceAtLeast(1).toFloat()
            return Histogram(heights(counts[0]), heights(counts[1]), heights(counts[2]), heights(counts[3]), dark / all, bright / all)
        }
    }
}

/** Turns what the phone feels as "up" into the lean of the picture. */
object LevelMath {

    /** Closer than this counts as straight, in degrees. */
    const val STRAIGHT = 0.8f

    /**
     * How far the picture leans clockwise, in degrees. [x], [y] and [z] point upwards in the axes of the
     * phone, [displayDegrees] is how far the screen contents are turned. Null while the phone lies flat.
     */
    fun lean(x: Float, y: Float, z: Float, displayDegrees: Int): Float? {
        val upright = hypot(x, y)
        if (upright < 0.32f * sqrt(x * x + y * y + z * z)) return null
        val turned = atan2(-x, y) * 180f / PI.toFloat() + displayDegrees
        return (turned + 180f).mod(360f) - 180f
    }

    /** Distance to the nearest straight position, whether the phone is held upright or on its side. */
    fun error(lean: Float): Float = (lean + 45f).mod(90f) - 45f

    /** The next shown value: calm, but without lagging behind a real turn. */
    fun smooth(shown: Float?, measured: Float): Float {
        if (shown == null) return measured
        val away = (measured - shown + 180f).mod(360f) - 180f
        val part = if (abs(away) > 8f) 0.6f else 0.18f
        return (shown + away * part + 180f).mod(360f) - 180f
    }
}
