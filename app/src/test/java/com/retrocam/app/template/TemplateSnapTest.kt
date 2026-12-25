package com.retrocam.app.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateSnapTest {

    private val template = PhotoTemplate(
        "a", "a", "a", 1000, 1000, "#FFFFFF",
        listOf(TemplateSlot(100, 100, 300, 300, rotation = 8f), TemplateSlot(600, 620, 200, 240)),
    )

    private fun frame(edit: SlotEdit, index: Int = 0) = TemplateSnap.frame(template, TemplateEdits().with(index, edit), index)

    @Test
    fun aFrameNearTheMiddleGoesExactlyThere() {
        val snapped = frame(SlotEdit(moveX = 243f, moveY = 259f))
        val edit = snapped.edits.of(0)
        assertEquals(250f, edit.moveX, 0.01f)
        assertEquals(250f, edit.moveY, 0.01f)
        assertEquals(listOf(SnapGuide(true, 500f), SnapGuide(false, 500f)), snapped.guides)
    }

    @Test
    fun aFrameFarFromEverythingStaysWhereItIs() {
        val edit = SlotEdit(moveX = 180f, moveY = 160f, turn = 20f, size = 1.3f)
        val snapped = frame(edit)
        assertEquals(edit, snapped.edits.of(0))
        assertTrue(snapped.guides.isEmpty())
    }

    @Test
    fun aFrameLinesUpWithAnotherPhotoAndWithTheMargin() {
        val slot = template.slots[1]
        val upright = SlotEdit(turn = -8f)
        val other = TemplateSnap.bounds(slot, SlotEdit())
        val near = frame(upright.copy(moveX = other.left - 100f + 9f, moveY = 200f))
        assertEquals(other.left, TemplateSnap.bounds(template.slots[0], near.edits.of(0)).left, 0.01f)
        val margin = frame(upright.copy(moveX = -52f, moveY = 200f))
        assertEquals(40f, TemplateSnap.bounds(template.slots[0], margin.edits.of(0)).left, 0.01f)
    }

    @Test
    fun almostUprightBecomesUpright_andTheDesignedTiltAndSizeReturn() {
        assertEquals(-8f, frame(SlotEdit(moveX = 180f, moveY = 160f, turn = -6.2f)).edits.of(0).turn, 0.001f)
        val back = frame(SlotEdit(moveX = 180f, moveY = 160f, turn = 1.5f, size = 1.02f)).edits.of(0)
        assertEquals(0f, back.turn, 0f)
        assertEquals(1f, back.size, 0f)
    }

    @Test
    fun boundsIncludeThePaper() {
        val slot = TemplateSlot(100, 100, 200, 200, frame = SlotFrame("#FFFFFF", side = 10, top = 10, bottom = 50))
        assertEquals(TemplateSnap.Bounds(90f, 90f, 310f, 350f), TemplateSnap.bounds(slot, SlotEdit()))
    }

    @Test
    fun contentReturnsToTheMiddleOnlyWhenClose() {
        val edits = TemplateEdits().with(1, SlotEdit(zoom = 1.5f, shiftX = 0.02f, shiftY = -0.1f))
        val snapped = TemplateSnap.content(template, edits, 1)
        assertEquals(SlotEdit(zoom = 1.5f, shiftX = 0f, shiftY = -0.1f), snapped.edits.of(1))
        assertEquals(listOf(SnapGuide(true, 700f)), snapped.guides)
    }

    @Test
    fun theSeamStopsAtHalvesAndThirds() {
        val joined = template.copy(slots = template.slots, seam = TemplateSeam(500))
        fun shift(value: Float) = TemplateSnap.seam(joined, TemplateEdits(seamShift = value)).edits.seamShift
        assertEquals(0f, shift(11f), 0f)
        assertEquals(1000f / 6f, shift(160f), 0.01f)
        assertEquals(-1000f / 6f, shift(-175f), 0.01f)
        assertEquals(80f, shift(80f), 0f)
    }
}
