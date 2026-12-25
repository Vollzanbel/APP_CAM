package com.retrocam.app.assistant

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A face found in the picture, as fractions of its width and height. */
data class FaceBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val area: Float get() = (right - left) * (bottom - top)
}

/** Average colour inside the faces: hue in degrees, and how strong and how bright it is from 0 to 1. */
data class SkinTone(val hue: Float, val saturation: Float, val brightness: Float)

/** What the assistant measures in a picture. Everything runs from 0 to 1 unless noted. */
data class PhotoStats(
    val brightness: Float,
    /** Part of the picture that is nearly black or nearly white, where no detail is left. */
    val blackShare: Float,
    val whiteShare: Float,
    /** Spread of bright and dark; about 0.25 is lively, below 0.1 is flat. */
    val contrast: Float,
    /** Red minus blue: above 0 is warm, below 0 is cool. */
    val warmth: Float,
    /** Average strength of the colours; a black and white picture has 0. */
    val colorfulness: Float,
    val greenShare: Float,
    val blueShare: Float,
    val skin: SkinTone? = null,
) {
    val isMonochrome: Boolean get() = colorfulness < 0.03f

    companion object {
        private const val SAMPLES = 24_000
        private const val BLACK = 0.07f
        private const val WHITE = 0.97f
        private const val VISIBLE_COLOR = 0.08f

        /** Reads [pixels] (ARGB, row by row); large pictures are sampled evenly. */
        fun of(pixels: IntArray, width: Int, height: Int, faces: List<FaceBox> = emptyList()): PhotoStats {
            require(width > 0 && height > 0 && pixels.size >= width * height)
            val step = max(1, sqrt(width.toFloat() * height / SAMPLES).toInt())
            var count = 0
            var light = 0.0
            var lightSquared = 0.0
            var warmth = 0.0
            var color = 0.0
            var black = 0
            var white = 0
            var green = 0
            var blue = 0
            for (y in 0 until height step step) for (x in 0 until width step step) {
                val p = pixels[y * width + x]
                val r = (p shr 16 and 255) / 255f
                val g = (p shr 8 and 255) / 255f
                val b = (p and 255) / 255f
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                val chroma = max(r, max(g, b)) - min(r, min(g, b))
                count++
                light += luma
                lightSquared += luma * luma
                warmth += r - b
                color += chroma
                if (luma < BLACK) black++
                if (luma > WHITE) white++
                if (chroma > VISIBLE_COLOR) {
                    val hue = hue(r, g, b)
                    if (hue in 65f..170f) green++ else if (hue in 170f..260f) blue++
                }
            }
            val mean = light / count
            return PhotoStats(
                brightness = mean.toFloat(),
                blackShare = black.toFloat() / count,
                whiteShare = white.toFloat() / count,
                contrast = sqrt(max(0.0, lightSquared / count - mean * mean)).toFloat(),
                warmth = (warmth / count).toFloat(),
                colorfulness = (color / count).toFloat(),
                greenShare = green.toFloat() / count,
                blueShare = blue.toFloat() / count,
                skin = skin(pixels, width, height, faces),
            )
        }

        private fun skin(pixels: IntArray, width: Int, height: Int, faces: List<FaceBox>): SkinTone? {
            var r = 0L
            var g = 0L
            var b = 0L
            var count = 0L
            for (face in faces) {
                // The inner half of the box is skin; its edge is mostly hair and background.
                val insetX = (face.right - face.left) / 4f
                val insetY = (face.bottom - face.top) / 4f
                val columns = pixelRange(face.left + insetX, face.right - insetX, width)
                val rows = pixelRange(face.top + insetY, face.bottom - insetY, height)
                for (y in rows) for (x in columns) {
                    val p = pixels[y * width + x]
                    r += p shr 16 and 255
                    g += p shr 8 and 255
                    b += p and 255
                    count++
                }
            }
            if (count == 0L) return null
            val red = r / 255f / count
            val green = g / 255f / count
            val blue = b / 255f / count
            val high = max(red, max(green, blue))
            val low = min(red, min(green, blue))
            return SkinTone(
                hue = hue(red, green, blue),
                saturation = if (high <= 0f) 0f else (high - low) / high,
                brightness = 0.299f * red + 0.587f * green + 0.114f * blue,
            )
        }

        private fun pixelRange(from: Float, to: Float, size: Int): IntRange =
            (from * size).toInt().coerceIn(0, size - 1)..(to * size).toInt().coerceIn(0, size - 1)

        private fun hue(r: Float, g: Float, b: Float): Float {
            val high = max(r, max(g, b))
            val chroma = high - min(r, min(g, b))
            if (chroma <= 0f) return 0f
            val sector = when (high) {
                r -> ((g - b) / chroma).mod(6f)
                g -> (b - r) / chroma + 2f
                else -> (r - g) / chroma + 4f
            }
            return sector * 60f
        }
    }
}
