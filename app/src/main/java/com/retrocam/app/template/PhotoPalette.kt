package com.retrocam.app.template

import com.retrocam.app.effects.OkColor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The colours a photo is made of. */
object PhotoPalette {

    const val COLOURS = 5
    private const val ROUNDS = 12

    /** Shades this close together count as one before the search starts. */
    private const val STEP = 16

    private class Shade(val lab: FloatArray, val count: Int)

    /**
     * The main colours among [pixels], which are colour numbers of a small copy of the photo, from dark to
     * light. A small red boat on a blue sea counts too: colours far from all others are picked first.
     */
    fun of(pixels: IntArray, colours: Int = COLOURS): List<Int> {
        val shades = shades(pixels)
        if (shades.isEmpty()) return emptyList()
        val centers = ArrayList<FloatArray>()
        centers += shades.maxBy { it.count }.lab.copyOf()
        while (centers.size < minOf(colours, shades.size)) {
            centers += shades.maxBy { shade -> sqrt(shade.count.toFloat()) * centers.minOf { distance(it, shade.lab) } }.lab.copyOf()
        }
        repeat(ROUNDS) {
            val sums = Array(centers.size) { FloatArray(4) }
            for (shade in shades) {
                val sum = sums[centers.indices.minBy { distance(centers[it], shade.lab) }]
                for (i in 0..2) sum[i] += shade.lab[i] * shade.count
                sum[3] += shade.count.toFloat()
            }
            for ((center, sum) in centers.zip(sums)) if (sum[3] > 0f) for (i in 0..2) center[i] = sum[i] / sum[3]
        }
        return centers.sortedBy { it[0] }.map(::toNumber)
    }

    private fun shades(pixels: IntArray): List<Shade> {
        val bins = HashMap<Int, FloatArray>()
        for (pixel in pixels) {
            val r = pixel shr 16 and 255
            val g = pixel shr 8 and 255
            val b = pixel and 255
            val bin = bins.getOrPut((r / STEP shl 8) or (g / STEP shl 4) or b / STEP) { FloatArray(4) }
            bin[0] += r.toFloat()
            bin[1] += g.toFloat()
            bin[2] += b.toFloat()
            bin[3]++
        }
        // In the order of their numbers, so the same photo always gets the same colours.
        return bins.toSortedMap().values.map { bin ->
            val lab = FloatArray(3) { bin[it] / bin[3] / 255f }
            OkColor.fromScreen(lab)
            Shade(lab, bin[3].roundToInt())
        }
    }

    private fun distance(a: FloatArray, b: FloatArray): Float {
        val l = a[0] - b[0]
        val x = a[1] - b[1]
        val y = a[2] - b[2]
        // Colour tells two things apart better than brightness does.
        return l * l + 2.5f * (x * x + y * y)
    }

    private fun toNumber(lab: FloatArray): Int {
        val c = lab.copyOf()
        OkColor.toScreen(c)
        fun part(i: Int) = (c[i] * 255f).roundToInt().coerceIn(0, 255)
        return (255 shl 24) or (part(0) shl 16) or (part(1) shl 8) or part(2)
    }
}
