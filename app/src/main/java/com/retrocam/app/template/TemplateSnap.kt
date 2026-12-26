package com.retrocam.app.template

import kotlin.math.abs
import kotlin.math.round

/** Helper line shown while something is lined up with it, in template units. */
data class SnapGuide(val vertical: Boolean, val position: Float)

data class Snapped(val edits: TemplateEdits, val guides: List<SnapGuide> = emptyList())

/**
 * Pulls something that is being dragged over an arranged page into a tidy position when it is almost there:
 * middle, margin, in line with a photo, or upright. The caller keeps the unsnapped position, so a longer
 * drag breaks free.
 */
object TemplateSnap {

    private const val REACH = 14f
    private const val MARGIN = 40f
    private const val TURN_REACH = 2.5f
    private const val SIZE_REACH = 0.03f
    private const val SHIFT_REACH = 0.025f

    /** Box around something turned, in template units. */
    data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val middleX: Float get() = (left + right) / 2f
        val middleY: Float get() = (top + bottom) / 2f
    }

    /** Box around a photo with its paper. */
    fun bounds(slot: TemplateSlot, edit: SlotEdit): Bounds {
        val side = slot.frame?.side ?: 0
        return around(
            slot.centerX + edit.move.x,
            slot.centerY + edit.move.y,
            slot.rotation + edit.move.turn,
            edit.move.size,
            Bounds(-(slot.width / 2f + side), -(slot.height / 2f + (slot.frame?.top ?: 0)), slot.width / 2f + side, slot.height / 2f + (slot.frame?.bottom ?: 0)),
        )
    }

    private fun around(x: Float, y: Float, rotation: Float, size: Float, box: Bounds): Bounds {
        val corners = listOf(box.left, box.right).flatMap { cx -> listOf(box.top, box.bottom).map { cy -> TemplateGeometry.turn(cx * size, cy * size, rotation) } }
        return Bounds(x + corners.minOf { it.first }, y + corners.minOf { it.second }, x + corners.maxOf { it.first }, y + corners.maxOf { it.second })
    }

    /** For a frame that is being moved. */
    fun frame(page: PhotoTemplate, edits: TemplateEdits, index: Int): Snapped {
        val slot = page.slots[index]
        val edit = edits.of(index).let { it.copy(move = tidy(it.move, slot.rotation)) }
        val met = Meeting(page, others(page, edits, except = index), bounds(slot, edit))
        return Snapped(edits.with(index, edit.copy(move = met.pull(edit.move))), met.guides)
    }

    /** For words; only the side they are written from can be seen, so only that one lines up. */
    fun words(page: PhotoTemplate, edits: TemplateEdits, index: Int): Snapped {
        val designed = page.texts.getOrNull(index) ?: return Snapped(edits)
        val edit = edits.text(index).let { it.copy(move = tidy(it.move, designed.rotation)) }
        val text = TemplatePage.words(page, edits.withText(index, edit))[index] ?: return Snapped(edits)
        val met = Meeting(page, others(page, edits), box(text.centerX, text.centerY, text.width, text.height, text.rotation), text.align)
        return Snapped(edits.withText(index, edit.copy(move = met.pull(edit.move))), met.guides)
    }

    /** For the names of the equipment. */
    fun info(page: PhotoTemplate, edits: TemplateEdits): Snapped {
        val designed = page.info ?: return Snapped(edits)
        val edit = edits.info.let { it.copy(move = tidy(it.move, designed.rotation)) }
        val info = TemplatePage.info(page, edits.copy(info = edit)) ?: return Snapped(edits)
        val met = Meeting(page, others(page, edits), box(info.centerX, info.centerY, info.width, info.height, info.rotation), info.align)
        return Snapped(edits.copy(info = edit.copy(move = met.pull(edit.move))), met.guides)
    }

    /** For the picture inside a frame: exactly in the middle of the frame, for each direction on its own. */
    fun content(page: PhotoTemplate, edits: TemplateEdits, index: Int): Snapped {
        val slot = page.slots[index]
        val edit = edits.of(index)
        val middleX = abs(edit.shiftX) <= SHIFT_REACH
        val middleY = abs(edit.shiftY) <= SHIFT_REACH
        val snapped = edit.copy(shiftX = if (middleX) 0f else edit.shiftX, shiftY = if (middleY) 0f else edit.shiftY)
        val straight = slot.rotation + edit.move.turn == 0f
        return Snapped(
            edits.with(index, snapped),
            listOfNotNull(
                SnapGuide(vertical = true, slot.centerX + edit.move.x).takeIf { straight && middleX },
                SnapGuide(vertical = false, slot.centerY + edit.move.y).takeIf { straight && middleY },
            ),
        )
    }

    /** For the line between two photos of the [template] as it was designed: halves or thirds. */
    fun seam(template: PhotoTemplate, edits: TemplateEdits): Snapped {
        val seam = template.seam ?: return Snapped(edits)
        val across = TemplateSeams.across(template, seam)
        val middle = (seam.from + seam.to) / 2f
        val (_, target) = nearest(listOf(1f / 3f, 0.5f, 2f / 3f).map { middle + edits.seamShift to across * it })
            ?: return Snapped(edits)
        val snapped = edits.copy(seamShift = TemplateSeams.clampShift(template, target - middle))
        // The page may be larger than the layout, and the line lies somewhere else on it.
        val line = TemplatePage.arrange(template, snapped).seam?.takeIf { it.from == it.to }
        return Snapped(snapped, listOfNotNull(line?.let { SnapGuide(it.vertical, it.from.toFloat()) }))
    }

    /** Upright, or as it was [designed], and in its own size when it is almost there. */
    private fun tidy(move: PageMove, designed: Float): PageMove {
        val angle = designed + move.turn
        val upright = round(angle / 90f) * 90f
        return move.copy(
            size = if (abs(move.size - 1f) <= SIZE_REACH) 1f else move.size,
            turn = if (abs(move.turn) <= TURN_REACH) 0f else if (abs(angle - upright) <= TURN_REACH) upright - designed else move.turn,
        )
    }

    private fun box(x: Float, y: Float, width: Int, height: Int, rotation: Float) =
        around(x, y, rotation, 1f, Bounds(-width / 2f, -height / 2f, width / 2f, height / 2f))

    private fun others(page: PhotoTemplate, edits: TemplateEdits, except: Int? = null): List<Bounds> =
        page.slots.indices.filter { it != except }.map { bounds(page.slots[it], edits.of(it)) }

    /** The closest things a box meets on its page. With a [side], it is written from there and has no other edge. */
    private class Meeting(page: PhotoTemplate, others: List<Bounds>, box: Bounds, side: TextSide? = null) {
        private val wide = page.width.toFloat()
        private val high = page.height.toFloat()
        private val across = nearest(
            when (side) {
                TextSide.LEFT -> lefts(box, others)
                TextSide.CENTER -> middles(box, others)
                TextSide.RIGHT -> rights(box, others)
                null -> middles(box, others) + lefts(box, others) + rights(box, others)
            },
        )
        private val down = nearest(
            listOf(box.middleY to high / 2f) + others.map { box.middleY to it.middleY } +
                if (side != null) emptyList() else {
                    listOf(box.top to 0f, box.bottom to high, box.top to MARGIN, box.bottom to high - MARGIN) + others.flatMap { listOf(box.top to it.top, box.bottom to it.bottom) }
                },
        )

        private fun middles(box: Bounds, others: List<Bounds>) = listOf(box.middleX to wide / 2f) + others.map { box.middleX to it.middleX }
        private fun lefts(box: Bounds, others: List<Bounds>) = listOf(box.left to 0f, box.left to MARGIN) + others.map { box.left to it.left }
        private fun rights(box: Bounds, others: List<Bounds>) = listOf(box.right to wide, box.right to wide - MARGIN) + others.map { box.right to it.right }

        fun pull(move: PageMove): PageMove = move.copy(
            x = move.x + (across?.let { it.second - it.first } ?: 0f),
            y = move.y + (down?.let { it.second - it.first } ?: 0f),
        )

        val guides: List<SnapGuide> = listOfNotNull(across?.let { SnapGuide(vertical = true, it.second) }, down?.let { SnapGuide(vertical = false, it.second) })
    }

    /** The closest pair of own position and target, or null when all are too far away. */
    private fun nearest(pairs: List<Pair<Float, Float>>): Pair<Float, Float>? =
        pairs.minByOrNull { abs(it.second - it.first) }?.takeIf { abs(it.second - it.first) <= REACH }
}
