package com.retrocam.app.ui.pro

import com.retrocam.app.effects.OkColor
import com.retrocam.app.recipe.MixerBand
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Finds out which family of colours lies under a finger. */
object ColourPick {

    /** Half the side of the square that is read, as a part of the shorter side of the picture. */
    private const val REACH = 0.02f

    /** Weaker colours look grey, and grey belongs to no family. */
    private const val PALE = 0.022f

    /** [u] and [v] run from 0 to 1 across [pixels]; null where there is hardly any colour. */
    fun band(pixels: IntArray, width: Int, height: Int, u: Float, v: Float): MixerBand? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        val reach = (minOf(width, height) * REACH).roundToInt().coerceAtLeast(1)
        val x = (u * width).toInt().coerceIn(0, width - 1)
        val y = (v * height).toInt().coerceIn(0, height - 1)
        var a = 0f
        var b = 0f
        var count = 0
        val lab = FloatArray(3)
        for (row in (y - reach).coerceAtLeast(0)..(y + reach).coerceAtMost(height - 1)) {
            for (column in (x - reach).coerceAtLeast(0)..(x + reach).coerceAtMost(width - 1)) {
                val pixel = pixels[row * width + column]
                lab[0] = (pixel shr 16 and 0xFF) / 255f
                lab[1] = (pixel shr 8 and 0xFF) / 255f
                lab[2] = (pixel and 0xFF) / 255f
                OkColor.fromScreen(lab)
                a += lab[1]
                b += lab[2]
                count++
            }
        }
        a /= count
        b /= count
        if (hypot(a, b) < PALE) return null
        return MixerBand.nearest((atan2(b, a) * 180f / PI.toFloat()).mod(360f))
    }
}
