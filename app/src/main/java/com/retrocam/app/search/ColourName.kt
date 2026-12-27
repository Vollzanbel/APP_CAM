package com.retrocam.app.search

/**
 * The colours of a picture by the names people give them. [enough] is how much of a picture has to have one before
 * somebody would call the picture by it: a little red is seen at once, but leaves, the sky, and wood are everywhere.
 */
enum class ColourName(val label: String, val enough: Float, vararg val calledToo: String) {
    RED("Merah", 0.1f, "red"),
    ORANGE("Jingga", 0.1f, "oranye", "orange", "oren"),
    YELLOW("Kuning", 0.1f, "yellow"),
    GREEN("Hijau", 0.2f, "green"),
    BLUE("Biru", 0.2f, "biru muda", "biru tua", "toska", "blue"),
    PURPLE("Ungu", 0.1f, "violet", "purple"),
    PINK("Merah muda", 0.1f, "pink", "merah jambu"),
    BROWN("Cokelat", 0.25f, "coklat", "brown"),
    WHITE("Putih", 0.4f, "white"),
    GREY("Abu-abu", 0.4f, "abu", "kelabu", "grey", "gray"),
    BLACK("Hitam", 0.4f, "black"),
    ;

    /** Every photo has some shadow and some grey; only the others say something about it. */
    val isColour: Boolean get() = this < WHITE

    companion object {
        /** How much of a picture each of them covers, from 0 to 1. What has no clear name counts for none. */
        fun shares(argb: IntArray): FloatArray {
            val counts = IntArray(entries.size)
            var seen = 0
            for (i in argb.indices step STEP) {
                of(argb[i])?.let { counts[it.ordinal]++ }
                seen++
            }
            return FloatArray(entries.size) { counts[it] / seen.coerceAtLeast(1).toFloat() }
        }

        internal fun of(argb: Int): ColourName? {
            val r = argb shr 16 and 0xFF
            val g = argb shr 8 and 0xFF
            val b = argb and 0xFF
            val most = maxOf(r, g, b)
            val range = most - minOf(r, g, b)
            val light = most / 255f
            val strength = if (most == 0) 0f else range / most.toFloat()
            if (light < 0.14f || light < 0.24f && strength < 0.45f) return BLACK
            if (strength < 0.12f) return if (light > 0.8f) WHITE else GREY
            val hue = when (most) {
                r -> 60f * (g - b) / range + if (g < b) 360f else 0f
                g -> 60f * (b - r) / range + 120f
                else -> 60f * (r - g) / range + 240f
            }
            return when {
                hue < 14f || hue >= 345f -> if (strength >= 0.55f) RED else if (light > 0.7f) PINK.takeIf { hue !in 5f..14f } else BROWN.takeIf { strength > 0.25f }
                // Skin and wood lie between orange and brown; only the strong ones have a name of their own.
                hue < 42f -> if (light < 0.62f) BROWN.takeIf { strength > 0.35f } else ORANGE.takeIf { strength >= 0.7f }
                hue < 68f -> YELLOW.takeIf { light >= 0.5f && strength >= 0.42f }
                hue < 165f -> GREEN.takeIf { strength >= 0.18f }
                hue < 255f -> BLUE.takeIf { strength >= 0.22f }
                hue < 292f -> PURPLE.takeIf { strength >= 0.18f }
                light > 0.55f -> PINK.takeIf { strength >= 0.18f }
                hue < 322f -> PURPLE
                // Wine is a dark red and not purple.
                else -> RED.takeIf { strength >= 0.5f }
            }
        }

        /** Every fourth pixel tells enough. */
        private const val STEP = 4
    }
}
