package com.retrocam.app.effects

import kotlin.math.cbrt
import kotlin.math.pow

/**
 * The OkLab colour space by Björn Ottosson: equal steps look equally large, so hue, strength and
 * brightness can be changed one at a time. All functions work in place on an array of three values.
 */
internal object OkColor {

    fun toLinear(v: Float): Float = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

    fun toGamma(v: Float): Float = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - 0.055f

    /** Screen colour (0 to 1) to lightness, a and b. */
    fun fromScreen(c: FloatArray) {
        val r = toLinear(c[0])
        val g = toLinear(c[1])
        val b = toLinear(c[2])
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        c[0] = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        c[1] = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        c[2] = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
    }

    /**
     * Back to a screen colour. A colour the screen cannot show loses strength until it fits, instead of
     * being cut off per channel, which would turn a strong blue into violet.
     */
    fun toScreen(c: FloatArray) {
        val lightness = c[0].coerceIn(0f, 1f)
        val a = c[1]
        val b = c[2]
        light(lightness, a, b, c)
        if (!fits(c)) {
            var fitting = 0f
            var over = 1f
            repeat(9) {
                val middle = (fitting + over) / 2f
                light(lightness, a * middle, b * middle, c)
                if (fits(c)) fitting = middle else over = middle
            }
            light(lightness, a * fitting, b * fitting, c)
        }
        for (i in 0..2) c[i] = toGamma(c[i].coerceIn(0f, 1f)).coerceIn(0f, 1f)
    }

    private fun light(lightness: Float, a: Float, b: Float, into: FloatArray) {
        val l = cube(lightness + 0.3963377774f * a + 0.2158037573f * b)
        val m = cube(lightness - 0.1055613458f * a - 0.0638541728f * b)
        val s = cube(lightness - 0.0894841775f * a - 1.2914855480f * b)
        into[0] = 4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
        into[1] = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
        into[2] = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s
    }

    private fun fits(c: FloatArray) = c[0] in ROOM && c[1] in ROOM && c[2] in ROOM

    private val ROOM = -0.0002f..1.0002f

    private fun cube(v: Float) = v * v * v
}
