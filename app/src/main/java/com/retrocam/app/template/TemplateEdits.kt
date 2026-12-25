package com.retrocam.app.template

import kotlin.math.abs

/** What the user changed about one photo of a template. */
data class SlotEdit(
    /** Enlargement of the photo inside its frame; 1 just fills it. */
    val zoom: Float = 1f,
    /** Shift of the photo inside its frame, in frame widths and heights. */
    val shiftX: Float = 0f,
    val shiftY: Float = 0f,
    /** Shift of the whole frame in template units, its size, and its extra turn in degrees. */
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val size: Float = 1f,
    val turn: Float = 0f,
) {
    /**
     * Moves the photo behind its frame. A shift needs spare picture at the edge, so dragging enlarges
     * the photo just enough to keep the frame filled.
     */
    fun shifted(dx: Float, dy: Float, zoomBy: Float): SlotEdit {
        val x = (shiftX + dx).coerceIn(-MAX_SHIFT, MAX_SHIFT)
        val y = (shiftY + dy).coerceIn(-MAX_SHIFT, MAX_SHIFT)
        if (zoomBy < 1f) {
            // Making it smaller pulls the photo back to the middle instead of leaving a gap.
            val smaller = (zoom * zoomBy).coerceIn(1f, MAX_ZOOM)
            val room = (smaller - 1f) / 2f
            // Adding zero turns a minus zero into a plain one, so an undone edit equals no edit.
            return copy(zoom = smaller, shiftX = x.coerceIn(-room, room) + 0f, shiftY = y.coerceIn(-room, room) + 0f)
        }
        val needed = 1f + 2f * maxOf(abs(x), abs(y))
        return copy(zoom = (zoom * zoomBy).coerceIn(1f, MAX_ZOOM).coerceAtLeast(needed), shiftX = x, shiftY = y)
    }

    /** Moves, resizes, and turns the frame; its middle always stays on the picture. */
    fun moved(slot: TemplateSlot, template: PhotoTemplate, dx: Float, dy: Float, sizeBy: Float, turnBy: Float): SlotEdit = copy(
        moveX = (moveX + dx).coerceIn(-slot.centerX, template.width - slot.centerX),
        moveY = (moveY + dy).coerceIn(-slot.centerY, template.height - slot.centerY),
        size = (size * sizeBy).coerceIn(MIN_SIZE, MAX_SIZE),
        turn = turn + turnBy,
    )

    companion object {
        const val MAX_ZOOM = 4f
        const val MAX_SHIFT = 0.5f
        const val MIN_SIZE = 0.5f
        const val MAX_SIZE = 2f
    }
}

/** All changes to one filled template; empty means exactly as designed. */
data class TemplateEdits(
    val slots: Map<Int, SlotEdit> = emptyMap(),
    /** Colour behind the photos, or null for the designed one. */
    val background: String? = null,
    /** Photos the user picked up, the last one on top. */
    val lifted: List<Int> = emptyList(),
    /** How two joined photos meet, and how far their line was moved in template units. */
    val seam: SeamStyle = SeamStyle.SOFT,
    val seamShift: Float = 0f,
) {
    fun of(slot: Int): SlotEdit = slots[slot] ?: SlotEdit()

    fun with(slot: Int, edit: SlotEdit): TemplateEdits = copy(slots = slots + (slot to edit))

    fun onTop(slot: Int): TemplateEdits = if (lifted.lastOrNull() == slot) this else copy(lifted = lifted - slot + slot)

    /** Slot numbers from the bottom to the top. */
    fun drawOrder(slotCount: Int): List<Int> =
        (0 until slotCount).filterNot { it in lifted } + lifted.filter { it in 0 until slotCount }

    /** A new or swapped photo starts centred again, while its frame stays where the user put it. */
    fun withoutShift(slot: Int): TemplateEdits {
        val edit = slots[slot] ?: return this
        return with(slot, edit.copy(zoom = 1f, shiftX = 0f, shiftY = 0f))
    }
}
