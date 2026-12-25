package com.retrocam.app.camera

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/** How far each colour of the sensor is raised, so that something grey also comes out grey. */
data class LightGains(val red: Float, val green: Float, val blue: Float) {

    /** Whether both ask for the same balance; how bright they make the picture does not matter. */
    fun near(other: LightGains, tolerance: Float = 0.06f): Boolean =
        abs(ln(red / green) - ln(other.red / other.green)) < tolerance && abs(ln(blue / green) - ln(other.blue / other.green)) < tolerance
}

/**
 * The colour of light, seen by one particular sensor. Android tells how the sensor sees colours under two
 * known lights, the same numbers that are written into DNG files. From them follows how a grey wall looks
 * to the sensor under a light of any temperature, and what has to be raised to make it grey again.
 */
class WhitePoint(private val first: Calibration, private val second: Calibration? = null) {

    /** Under a light of [kelvin], [matrix] turns CIE XYZ into the colours of the sensor, row by row. */
    class Calibration(val kelvin: Int, val matrix: FloatArray) {
        init {
            require(matrix.size == 9)
        }
    }

    /** False when the numbers of the phone make no sense, which some phones never fill in. */
    val isPlausible: Boolean
        get() {
            val warm = gains(2_856)
            val cold = gains(6_504)
            return listOf(warm, cold).all { it.red in 0.5f..8f && it.green in 0.5f..8f && it.blue in 0.5f..8f } &&
                // A warm lamp brings plenty of red and little blue, so blue has to be raised.
                warm.red / warm.green < cold.red / cold.green && warm.blue / warm.green > cold.blue / cold.green
        }

    fun gains(kelvin: Int): LightGains {
        val (red, green, blue) = grey(kelvin)
        // Nothing is ever lowered: a colour below 1 could not reach white any more and would stain it.
        val least = minOf(green / red, 1f, green / blue)
        return LightGains(green / red / least, 1f / least, green / blue / least)
    }

    /** The temperature whose gains come closest to [gains], for showing what the camera chose by itself. */
    fun kelvin(gains: LightGains): Int {
        val red = ln(gains.red / gains.green)
        val blue = ln(gains.blue / gains.green)
        fun miss(mired: Float): Float {
            val guess = gains((MIRED / mired).roundToInt())
            val r = ln(guess.red / guess.green) - red
            val b = ln(guess.blue / guess.green) - blue
            return r * r + b * b
        }
        val coarse = generateSequence(COLDEST) { it + 10f }.takeWhile { it <= WARMEST }.minByOrNull(::miss) ?: return DAYLIGHT
        val fine = generateSequence(coarse - 10f) { it + 1f }.takeWhile { it <= coarse + 10f }.filter { it in COLDEST..WARMEST }.minByOrNull(::miss) ?: coarse
        return (MIRED / fine).roundToInt()
    }

    /** What the sensor reports for something grey in this light. */
    private fun grey(kelvin: Int): FloatArray {
        val matrix = matrixAt(kelvin)
        val light = LightColour.xyz(kelvin)
        return FloatArray(3) { row -> (matrix[row * 3] * light[0] + matrix[row * 3 + 1] * light[1] + matrix[row * 3 + 2] * light[2]).coerceAtLeast(0.01f) }
    }

    /** Between the two known lights the matrix changes evenly in mired, as DNG prescribes. */
    private fun matrixAt(kelvin: Int): FloatArray {
        val other = second ?: return first.matrix
        if (other.kelvin == first.kelvin) return first.matrix
        val part = ((MIRED / kelvin - MIRED / other.kelvin) / (MIRED / first.kelvin - MIRED / other.kelvin)).coerceIn(0f, 1f)
        return FloatArray(9) { first.matrix[it] * part + other.matrix[it] * (1f - part) }
    }

    companion object {
        private const val MIRED = 1_000_000f
        private const val COLDEST = MIRED / 12_000f
        private const val WARMEST = MIRED / 1_800f
        private const val DAYLIGHT = 5_500

        /** [second] first, then [first]; both row by row. */
        fun product(first: FloatArray, second: FloatArray): FloatArray =
            FloatArray(9) { place -> (0..2).sumOf { (first[place / 3 * 3 + it] * second[it * 3 + place % 3]).toDouble() }.toFloat() }

        /**
         * Temperature of a light by the number Android and EXIF give it, or null for one without a
         * temperature.
         */
        fun kelvinOfLight(code: Int): Int? = when (code) {
            3, 17 -> 2_856 // tungsten, standard light A
            24 -> 3_200 // studio lamp
            15 -> 3_450 // white fluorescent
            2, 14 -> 4_150 // fluorescent, cool white
            13, 23 -> 5_000 // day white, D50
            1, 4, 9, 18, 20 -> 5_500 // daylight, flash, fine weather, standard light B, D55
            12 -> 6_400 // daylight fluorescent
            10, 19, 21 -> 6_500 // cloudy, standard light C, D65
            11, 22 -> 7_500 // shade, D75
            else -> null
        }
    }
}

/** The colour of light itself: glowing metal at the warm end, daylight at the cold one. */
object LightColour {

    /** CIE xy of a light of [kelvin]. */
    fun xy(kelvin: Int): Pair<Float, Float> {
        val t = kelvin.coerceIn(1_600, 15_000).toDouble()
        if (t <= GLOWING) return glowing(t)
        if (t >= DAYLIGHT) return daylight(t)
        // Both lines run side by side here; changing over slowly keeps a turning ring free of jumps.
        val part = (t - GLOWING) / (DAYLIGHT - GLOWING)
        val (warmX, warmY) = glowing(t)
        val (coldX, coldY) = daylight(t)
        return (warmX + (coldX - warmX) * part).toFloat() to (warmY + (coldY - warmY) * part).toFloat()
    }

    /** CIE XYZ with a brightness of 1. */
    fun xyz(kelvin: Int): FloatArray {
        val (x, y) = xy(kelvin)
        return floatArrayOf(x / y, 1f, (1f - x - y) / y)
    }

    /** Planck's curve, in the approximation of Krystek (1985). */
    private fun glowing(t: Double): Pair<Float, Float> {
        val u = (0.860117757 + 1.54118254e-4 * t + 1.28641212e-7 * t * t) / (1.0 + 8.42420235e-4 * t + 7.08145163e-7 * t * t)
        val v = (0.317398726 + 4.22806245e-5 * t + 4.20481691e-8 * t * t) / (1.0 - 2.89741816e-5 * t + 1.61456053e-7 * t * t)
        val below = 2.0 * u - 8.0 * v + 4.0
        return (3.0 * u / below).toFloat() to (2.0 * v / below).toFloat()
    }

    /** The daylight curve of the CIE. */
    private fun daylight(t: Double): Pair<Float, Float> {
        val x = if (t <= 7_000.0) {
            -4.6070e9 / (t * t * t) + 2.9678e6 / (t * t) + 0.09911e3 / t + 0.244063
        } else {
            -2.0064e9 / (t * t * t) + 1.9018e6 / (t * t) + 0.24748e3 / t + 0.237040
        }
        return x.toFloat() to (-3.0 * x * x + 2.870 * x - 0.275).toFloat()
    }

    private const val GLOWING = 4_000.0
    private const val DAYLIGHT = 5_500.0
}

/**
 * Places on the ring for the colour of light. Equal steps on it change the picture equally much, which
 * equal steps in kelvin do not: from 2000 to 2500 the light changes as much as from 5000 to 10000.
 */
object KelvinScale {
    const val MIN = 2_000
    const val MAX = 10_000
    private const val MIRED = 1_000_000f
    private const val MIRED_PER_PLACE = 5f

    val places: ClosedFloatingPointRange<Float> = 0f..place(MAX)

    /** The values that photographers know by heart carry their number. */
    val named = listOf(2_000, 2_500, 3_200, 4_000, 5_000, 5_600, 6_500, 8_000, 10_000)
    val lines: List<Int> = ((MIN..6_500 step 100) + (7_000..MAX step 500) + named).distinct().sorted()

    fun place(kelvin: Int): Float = (MIRED / MIN - MIRED / kelvin.coerceIn(MIN, MAX)) / MIRED_PER_PLACE

    /** A round number, because it is read and remembered. */
    fun at(place: Float): Int {
        val exact = MIRED / (MIRED / MIN - place.coerceIn(places) * MIRED_PER_PLACE)
        val step = if (exact < 4_000f) 10 else 50
        return ((exact / step).roundToInt() * step).coerceIn(MIN, MAX)
    }
}
