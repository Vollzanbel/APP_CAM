package com.retrocam.app.effects

import com.retrocam.app.recipe.ReelSpec
import kotlin.math.floor

/** How a film lies in its projector at one moment. Nothing moves in a photo; only its dust is somewhere else on each. */
internal data class ReelMotion(
    /** How far the film lies beside its place, in short sides of the picture. */
    val x: Float = 0f,
    val y: Float = 0f,
    /** Part of the picture that is cut off, so its edge never comes into view. */
    val cut: Float = 0f,
    /** More or less light than usual, around 0. */
    val light: Float = 0f,
    /** Another number for every picture of the film, small enough for the arithmetic of a shader. */
    val step: Int = 0,
) {
    companion object {
        /** Pictures of a small film in a second. */
        const val PICTURES = 18
        private const val AGAIN = 4096
        private const val SIDEWAYS = 0.0034f
        private const val UPWARDS = 0.0056f
        private const val LIGHT = 0.085f

        fun of(reel: ReelSpec, frame: FrameRenderParams): ReelMotion {
            if (reel.isNone) return ReelMotion()
            val cut = reel.weave * UPWARDS * 2.4f
            if (frame.quality == RenderQuality.PHOTO) return ReelMotion(cut = cut, step = frame.marks.mod(AGAIN))
            val picture = floor(frame.timeSec * PICTURES).toInt()
            // Mostly a slow wandering, and a little that jumps with every picture.
            fun sway(row: Int, speed: Float) = 0.62f * wave(frame.timeSec * speed, row) + 0.38f * chance(picture, row + 1)
            return ReelMotion(
                x = reel.weave * SIDEWAYS * sway(3, 1.1f),
                y = reel.weave * UPWARDS * sway(11, 1.7f),
                cut = cut,
                light = reel.flicker * LIGHT * (0.45f * wave(frame.timeSec * 2.3f, 23) + 0.55f * chance(picture, 29)),
                step = picture.mod(AGAIN),
            )
        }

        /** A number from -1 to 1 that is always the same for the same place. */
        private fun chance(place: Int, row: Int): Float {
            var bits = place * 374_761_393 + row * 668_265_263
            bits = (bits xor (bits ushr 13)) * 1_274_126_177
            return ((bits xor (bits ushr 16)) and 0xFFFF) / 32_767.5f - 1f
        }

        /** Runs smoothly from one [chance] to the next. */
        private fun wave(place: Float, row: Int): Float {
            val before = floor(place)
            val part = place - before
            val from = chance(before.toInt(), row)
            return from + (chance(before.toInt() + 1, row) - from) * part * part * (3f - 2f * part)
        }
    }
}
