package com.retrocam.app.assistant

import kotlin.math.max
import kotlin.math.min

/**
 * Squeezes a part of a picture into the small square the model looks at. Every pixel counts, weighted the way the
 * pictures were made that the model learned from, so fine patterns do not turn into noise.
 */
object PictureSqueeze {

    /** [pixels] is ARGB, row by row. The result holds red, green, and blue from 0 to 255 one after the other. */
    fun squeeze(pixels: IntArray, width: Int, height: Int, size: Int, part: PicturePart = PicturePart.WHOLE): FloatArray {
        require(width > 0 && height > 0 && pixels.size >= width * height)
        val columns = Mix(part.left * width, part.right * width, width, size)
        val rows = Mix(part.top * height, part.bottom * height, height, size)
        val first = rows.first.min()
        val last = (0 until size).maxOf { rows.first[it] + rows.weights[it].size }
        // First across, then down; the rows in between are only needed once.
        val narrow = FloatArray((last - first) * size * 3)
        for (y in first until last) for (x in 0 until size) {
            val weights = columns.weights[x]
            var red = 0f
            var green = 0f
            var blue = 0f
            var at = y * width + columns.first[x]
            for (weight in weights) {
                val p = pixels[at++]
                red += weight * (p shr 16 and 255)
                green += weight * (p shr 8 and 255)
                blue += weight * (p and 255)
            }
            val into = ((y - first) * size + x) * 3
            narrow[into] = red
            narrow[into + 1] = green
            narrow[into + 2] = blue
        }
        val result = FloatArray(size * size * 3)
        for (y in 0 until size) for ((step, weight) in rows.weights[y].withIndex()) {
            var from = (rows.first[y] + step - first) * size * 3
            var into = y * size * 3
            repeat(size * 3) { result[into++] += weight * narrow[from++] }
        }
        return result
    }

    /** Which pixels of a line make up each pixel of the shorter one, and how much each of them counts. */
    private class Mix(from: Float, to: Float, length: Int, size: Int) {
        val first = IntArray(size)
        val weights: List<FloatArray>

        init {
            val scale = (to - from) / size
            val reach = max(scale, 1f)
            weights = List(size) { place ->
                val middle = from + (place + 0.5f) * scale
                val start = max((middle - reach + 0.5f).toInt(), 0)
                val end = min((middle + reach + 0.5f).toInt(), length)
                first[place] = min(start, length - 1)
                val raw = FloatArray(max(end - first[place], 1)) { max(0f, 1f - kotlin.math.abs(first[place] + it + 0.5f - middle) / reach) }
                val sum = raw.sum()
                if (sum <= 0f) FloatArray(raw.size) { 1f / raw.size } else FloatArray(raw.size) { raw[it] / sum }
            }
        }
    }
}
