package com.retrocam.app.template

import kotlin.math.abs
import kotlin.math.round

/** Helper line shown while something is lined up with it, in template units. */
data class SnapGuide(val vertical: Boolean, val position: Float)

data class Snapped(val edits: TemplateEdits, val guides: List<SnapGuide> = emptyList())

/**
 * Pulls a dragged photo into a tidy position when it is almost there: middle, margin, in line with
 * another photo, or upright. The caller keeps the unsnapped position, so a longer drag breaks free.
 */
object TemplateSnap {

    private const val REACH = 14f
    private const val MARGIN = 40f
    private const val TURN_REACH = 2.5f
    private const val SIZE_REACH = 0.03f
    private const val SHIFT_REACH = 0.025f

    /** Box around a turned photo with its paper, in template units. */
    data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val middleX: Float get() = (left + right) / 2f
        val middleY: Float get() = (top + bottom) / 2f
    }

    fun bounds(slot: TemplateSlot, edit: SlotEdit): Bounds {
        val side = slot.frame?.side ?: 0
        val top = slot.frame?.top ?: 0
        val bottom = slot.frame?.bottom ?: 0
        val xs = listOf(-(slot.width / 2f + side), slot.width / 2f + side)
        val ys = listOf(-(slot.height / 2f + top), slot.height / 2f + bottom)
        val corners = xs.flatMap { x -> ys.map { y -> TemplateGeometry.turn(x * edit.size, y * edit.size, slot.rotation + edit.turn) } }
        val x = slot.centerX + edit.moveX
        val y = slot.centerY + edit.moveY
        return Bounds(
            left = x + corners.minOf { it.first },
            top = y + corners.minOf { it.second },
            right = x + corners.maxOf { it.first },
            bottom = y + corners.maxOf { it.second },
        )
    }

    /** For a frame that is being moved. */
    fun frame(template: PhotoTemplate, edits: TemplateEdits, index: Int): Snapped {
        val slot = template.slots[index]
        var edit = edits.of(index)
        val angle = slot.rotation + edit.turn
        val upright = round(angle / 90f) * 90f
        edit = when {
            abs(edit.turn) <= TURN_REACH && edit.turn != 0f -> edit.copy(turn = 0f)
            abs(angle - upright) <= TURN_REACH -> edit.copy(turn = upright - slot.rotation)
            else -> edit
        }
        if (abs(edit.size - 1f) <= SIZE_REACH) edit = edit.copy(size = 1f)

        val box = bounds(slot, edit)
        val others = template.slots.indices.filter { it != index }.map { bounds(template.slots[it], edits.of(it)) }
        val x = nearest(
            listOf(box.middleX to template.width / 2f, box.left to 0f, box.right to template.width.toFloat()) +
                listOf(box.left to MARGIN, box.right to template.width - MARGIN) +
                others.flatMap { listOf(box.middleX to it.middleX, box.left to it.left, box.right to it.right) },
        )
        val y = nearest(
            listOf(box.middleY to template.height / 2f, box.top to 0f, box.bottom to template.height.toFloat()) +
                listOf(box.top to MARGIN, box.bottom to template.height - MARGIN) +
                others.flatMap { listOf(box.middleY to it.middleY, box.top to it.top, box.bottom to it.bottom) },
        )
        if (x != null) edit = edit.copy(moveX = edit.moveX + x.second - x.first)
        if (y != null) edit = edit.copy(moveY = edit.moveY + y.second - y.first)
        return Snapped(
            edits.with(index, edit),
            listOfNotNull(x?.let { SnapGuide(vertical = true, it.second) }, y?.let { SnapGuide(vertical = false, it.second) }),
        )
    }

    /** For the picture inside a frame: exactly in the middle of the frame, for each direction on its own. */
    fun content(template: PhotoTemplate, edits: TemplateEdits, index: Int): Snapped {
        val slot = template.slots[index]
        val edit = edits.of(index)
        val middleX = abs(edit.shiftX) <= SHIFT_REACH
        val middleY = abs(edit.shiftY) <= SHIFT_REACH
        val snapped = edit.copy(shiftX = if (middleX) 0f else edit.shiftX, shiftY = if (middleY) 0f else edit.shiftY)
        val straight = slot.rotation + edit.turn == 0f
        return Snapped(
            edits.with(index, snapped),
            listOfNotNull(
                SnapGuide(vertical = true, slot.centerX + edit.moveX).takeIf { straight && middleX },
                SnapGuide(vertical = false, slot.centerY + edit.moveY).takeIf { straight && middleY },
            ),
        )
    }

    /** For the line between two photos: halves or thirds. */
    fun seam(template: PhotoTemplate, edits: TemplateEdits): Snapped {
        val seam = template.seam ?: return Snapped(edits)
        val across = TemplateSeams.across(template, seam)
        val middle = (seam.from + seam.to) / 2f
        val (_, target) = nearest(listOf(1f / 3f, 0.5f, 2f / 3f).map { middle + edits.seamShift to across * it })
            ?: return Snapped(edits)
        val guide = SnapGuide(seam.vertical, target).takeIf { seam.from == seam.to }
        return Snapped(edits.copy(seamShift = TemplateSeams.clampShift(template, target - middle)), listOfNotNull(guide))
    }

    /** The closest pair of own position and target, or null when all are too far away. */
    private fun nearest(pairs: List<Pair<Float, Float>>): Pair<Float, Float>? =
        pairs.minByOrNull { abs(it.second - it.first) }?.takeIf { abs(it.second - it.first) <= REACH }
}
