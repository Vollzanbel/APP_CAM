package com.retrocam.app.recipe

import kotlin.math.max
import kotlin.math.min

/** Shape of a picture as the catalog writes it, width before height: "3:2", or "3:4" for a frame that stands upright. */
object PictureShape {

    const val USUAL = "4:3"

    val SIDES = 1..21

    /** Longer strips leave no room for a picture on a phone. */
    const val MAX_STRETCH = 2.85f

    fun fits(width: Int, height: Int): Boolean =
        width in SIDES && height in SIDES && max(width, height) <= min(width, height) * MAX_STRETCH

    /** Width divided by height; null for text that is no shape a picture can have. */
    fun parse(text: String): Float? {
        val sides = text.split(":").map { it.trim().toIntOrNull() ?: return null }
        return if (sides.size == 2 && fits(sides[0], sides[1])) sides[0].toFloat() / sides[1] else null
    }

    fun isValid(text: String): Boolean = parse(text) != null

    fun orUsual(text: String): String = if (isValid(text)) text else USUAL
}
