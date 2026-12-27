package com.retrocam.app.template

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * Line where the two photos of a template meet, in template units. A horizontal one runs from the left
 * edge at height [from] to the right edge at height [to]; a [vertical] one from the top to the bottom.
 */
@Serializable
data class TemplateSeam(
    val from: Int,
    val to: Int = from,
    val vertical: Boolean = false,
    val style: SeamStyle = SeamStyle.SOFT,
    /** How much of the page the photos fill, from the top; null for all of it. */
    val height: Int? = null,
)

/** How two photos meet. */
enum class SeamStyle(val label: String) {
    /** One photo fades into the other. */
    SOFT("Menyatu"),
    CLOSE("Rapat"),

    /** A thin strip of the background stays between them. */
    LINE("Garis"),
}

/** The photo becomes visible from the first point to the second, measured from the middle of its slot. */
data class SlotFade(val startX: Float, val startY: Float, val endX: Float, val endY: Float)

object TemplateSeams {

    /** Half the width of the fade, as a fraction of the picture. */
    private const val FADE_REACH = 0.06f
    private const val LINE_HALF = 6f

    /** The first photo reaches a little below the second, so rounding never lets the background through. */
    private const val CLOSE_OVERLAP = 2f

    /** Every photo keeps at least this much of the picture. */
    const val MIN_SHARE = 0.25f

    private fun height(template: PhotoTemplate, seam: TemplateSeam): Int = seam.height ?: template.height

    fun across(template: PhotoTemplate, seam: TemplateSeam): Int = if (seam.vertical) template.width else height(template, seam)

    /** Keeps both photos large enough. */
    fun clampShift(template: PhotoTemplate, shift: Float): Float {
        val seam = template.seam ?: return 0f
        val across = across(template, seam)
        return shift.coerceIn(across * MIN_SHARE - min(seam.from, seam.to), across * (1f - MIN_SHARE) - max(seam.from, seam.to)) + 0f
    }

    /** Whether a finger at a place of the arranged [page] is on the line between its two photos. */
    fun isOn(page: PhotoTemplate, px: Float, py: Float, reach: Float): Boolean {
        val seam = page.seam ?: return false
        // Both photos reach from one end of the line to the other.
        val slot = page.slots.first()
        val along = if (seam.vertical) (py - slot.y) / slot.height else (px - slot.x) / slot.width
        return along in 0f..1f && abs((if (seam.vertical) px else py) - (seam.from + (seam.to - seam.from) * along)) <= reach
    }

    /** The template with its two photos and their line placed as [edits] asks; templates without a seam stay the same. */
    fun arrange(template: PhotoTemplate, edits: TemplateEdits): PhotoTemplate {
        val seam = template.seam ?: return template
        val shift = clampShift(template, edits.seamShift)
        val style = edits.seam ?: seam.style
        val reach = when (style) {
            SeamStyle.SOFT -> across(template, seam) * FADE_REACH
            SeamStyle.CLOSE -> 0f
            SeamStyle.LINE -> -LINE_HALF
        }
        val firstReach = if (style == SeamStyle.CLOSE) CLOSE_OVERLAP else reach
        val first = part(template, seam, shift + firstReach, first = true)
        val second = part(template, seam, shift - reach, first = false)
        val fade = if (style == SeamStyle.SOFT) fade(template, seam, shift, reach, second) else null
        val line = seam.copy(from = (seam.from + shift).roundToInt(), to = (seam.to + shift).roundToInt())
        // Only the place comes from the seam; how a photo is printed belongs to its slot.
        val slots = template.slots.zip(listOf(first, second.copy(fade = fade))) { slot, part -> part.copy(tone = slot.tone, light = slot.light) }
        return template.copy(slots = slots, seam = line)
    }

    /** Everything on one side of the seam after moving it by [offset]. */
    private fun part(template: PhotoTemplate, seam: TemplateSeam, offset: Float, first: Boolean): TemplateSlot {
        val across = across(template, seam)
        val a = seam.from + offset
        val b = seam.to + offset
        val start = if (first) 0 else min(a, b).roundToInt()
        val end = if (first) max(a, b).roundToInt() else across
        val length = end - start
        val u = ((a - start) / length).coerceIn(0f, 1f)
        val v = ((b - start) / length).coerceIn(0f, 1f)
        val slot = if (seam.vertical) TemplateSlot(start, 0, length, height(template, seam)) else TemplateSlot(0, start, template.width, length)
        if (seam.from == seam.to) return slot
        val points = when {
            seam.vertical && first -> listOf(0f, 0f, u, 0f, v, 1f, 0f, 1f)
            seam.vertical -> listOf(u, 0f, 1f, 0f, 1f, 1f, v, 1f)
            first -> listOf(0f, 0f, 1f, 0f, 1f, v, 0f, u)
            else -> listOf(0f, u, 1f, v, 1f, 1f, 0f, 1f)
        }
        return slot.copy(form = TemplateForm.POLYGON, points = points)
    }

    private fun fade(template: PhotoTemplate, seam: TemplateSeam, shift: Float, reach: Float, slot: TemplateSlot): SlotFade {
        val along = (if (seam.vertical) height(template, seam) else template.width).toFloat()
        val rise = (seam.to - seam.from).toFloat()
        val length = hypot(along, rise)
        // Straight across the seam, so a slanted one fades evenly along its whole length.
        val step = reach * along / length
        val alongStep = -rise / length * step
        val acrossStep = along / length * step
        val middle = (seam.from + seam.to) / 2f + shift
        return if (seam.vertical) {
            val x = middle - slot.centerX
            val y = along / 2f - slot.centerY
            SlotFade(x - acrossStep, y - alongStep, x + acrossStep, y + alongStep)
        } else {
            val x = along / 2f - slot.centerX
            val y = middle - slot.centerY
            SlotFade(x - alongStep, y - acrossStep, x + alongStep, y + acrossStep)
        }
    }
}
