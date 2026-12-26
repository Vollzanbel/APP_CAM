package com.retrocam.app.effects

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** How several exposures come together on one piece of film. The order of the entries is known to exposures.frag. */
enum class ExposureMix(val label: String, val about: String) {
    EVEN("Rata", "Semua bidikan sama kuat, terangnya selalu pas"),
    ADD("Tumpuk", "Cahaya bertumpuk seperti pada film: bagian gelap terisi gambar lain"),
    LIGHTER("Terang", "Di tiap titik, bidikan yang lebih terang yang tampak"),
    DARKER("Gelap", "Di tiap titik, bidikan yang lebih gelap yang tampak"),
    ;

    fun next(): ExposureMix = entries[(ordinal + 1) % entries.size]

    /** What becomes of one colour value from 0 to 1. The shader does the same for every point. */
    fun blend(earlier: Float, now: Float, share: Float): Float = when (this) {
        EVEN -> codeOf(lightOf(now) + (lightOf(earlier) - lightOf(now)) * share)
        ADD -> codeOf(1f - (1f - lightOf(now)) * (1f - lightOf(earlier)))
        LIGHTER -> max(now, earlier)
        DARKER -> min(now, earlier)
    }

    companion object {
        /** How much of an even mix came before, when [exposures] were taken already. */
        fun share(exposures: Int): Float = exposures / (exposures + 1f)

        private fun lightOf(code: Float): Float = if (code < 0.04045f) code / 12.92f else ((code + 0.055f) / 1.055f).pow(2.4f)

        private fun codeOf(light: Float): Float = if (light < 0.0031308f) light * 12.92f else 1.055f * light.pow(1f / 2.4f) - 0.055f
    }
}
