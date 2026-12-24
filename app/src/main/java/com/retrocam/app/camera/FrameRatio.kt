package com.retrocam.app.camera

import kotlin.math.max
import kotlin.math.min

/**
 * Picture shape chosen by the user instead of the camera's own, as [width] : [height] of a phone held
 * upright. Turning the phone turns the frame with it. Preview and photo both follow the viewfinder
 * shape, so this only has to size the viewfinder.
 */
data class FrameRatio(val width: Int, val height: Int) {

    val isValid: Boolean
        get() = width in SIDES && height in SIDES && max(width, height) <= min(width, height) * MAX_STRETCH

    fun displayAspect(isLandscapeDisplay: Boolean): Float =
        if (isLandscapeDisplay) height.toFloat() / width else width.toFloat() / height

    fun turned(): FrameRatio = FrameRatio(height, width)

    /** Same shape regardless of the direction it is held in. */
    fun sameShapeAs(other: FrameRatio): Boolean =
        max(width, height) * min(other.width, other.height) == min(width, height) * max(other.width, other.height)

    /** Usual way to name a format: long side first. */
    val formatName: String
        get() = "${max(width, height)}:${min(width, height)}"

    fun encode(): String = "$width:$height"

    companion object {
        val SIDES = 1..21

        /** Longer strips leave no room for the controls on the viewfinder. */
        const val MAX_STRETCH = 2.4f

        val PRESETS = listOf(
            FrameRatio(1, 1),
            FrameRatio(4, 5),
            FrameRatio(3, 4),
            FrameRatio(2, 3),
            FrameRatio(9, 16),
            FrameRatio(9, 21),
        )

        fun decode(text: String?): FrameRatio? {
            val sides = text?.split(":")?.mapNotNull { it.trim().toIntOrNull() } ?: return null
            return if (sides.size == 2) FrameRatio(sides[0], sides[1]).takeIf { it.isValid } else null
        }

        /** Shape of a recipe's own ratio on an upright phone ("3:2" is held as 2:3 there). */
        fun ofRecipe(aspectRatio: String): FrameRatio {
            val ratio = decode(aspectRatio) ?: FrameRatio(3, 4)
            val upright = FrameTransform.resolveDisplayAspectRatio(aspectRatio, isLandscapeDisplay = false)
            return if ((ratio.width > ratio.height) == (upright > 1f)) ratio else ratio.turned()
        }
    }
}
