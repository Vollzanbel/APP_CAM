package com.retrocam.app.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateSnapTest {

    private val template = Layouts.page(TemplateSlot(100, 100, 300, 300, rotation = 8f), TemplateSlot(600, 620, 200, 240))

    private fun frame(move: PageMove, index: Int = 0) = TemplateSnap.frame(template, TemplateEdits().with(index, SlotEdit(move = move)), index)

    @Test
    fun aFrameNearTheMiddleGoesExactlyThere() {
        val snapped = frame(PageMove(x = 243f, y = 259f))
        val move = snapped.edits.of(0).move
        assertEquals(250f, move.x, 0.01f)
        assertEquals(250f, move.y, 0.01f)
        assertEquals(listOf(SnapGuide(true, 500f), SnapGuide(false, 500f)), snapped.guides)
    }

    @Test
    fun aFrameFarFromEverythingStaysWhereItIs() {
        val move = PageMove(x = 180f, y = 160f, turn = 20f, size = 1.3f)
        val snapped = frame(move)
        assertEquals(move, snapped.edits.of(0).move)
        assertTrue(snapped.guides.isEmpty())
    }

    @Test
    fun aFrameLinesUpWithAnotherPhotoAndWithTheMargin() {
        val slot = template.slots[1]
        val upright = PageMove(turn = -8f)
        val other = TemplateSnap.bounds(slot, SlotEdit())
        val near = frame(upright.copy(x = other.left - 100f + 9f, y = 200f))
        assertEquals(other.left, TemplateSnap.bounds(template.slots[0], near.edits.of(0)).left, 0.01f)
        val margin = frame(upright.copy(x = -52f, y = 200f))
        assertEquals(40f, TemplateSnap.bounds(template.slots[0], margin.edits.of(0)).left, 0.01f)
    }

    @Test
    fun almostUprightBecomesUpright_andTheDesignedTiltAndSizeReturn() {
        assertEquals(-8f, frame(PageMove(x = 180f, y = 160f, turn = -6.2f)).edits.of(0).move.turn, 0.001f)
        val back = frame(PageMove(x = 180f, y = 160f, turn = 1.5f, size = 1.02f)).edits.of(0).move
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
    fun wordsLineUpOnTheSideTheyAreWrittenFrom() {
        val words = TemplateText(100, 900, 300, 50, text = "Halo", align = TextSide.LEFT)
        val page = template.copy(texts = listOf(words))
        fun snapped(move: PageMove, align: TextSide) = TemplateSnap.words(page.copy(texts = listOf(words.copy(align = align))), TemplateEdits().withText(0, TextEdit(move = move)), 0)
        val left = snapped(PageMove(x = -54f), TextSide.LEFT)
        assertEquals("the margin", -60f, left.edits.text(0).move.x, 0.01f)
        assertEquals("nobody sees where the box ends on the right", 254f, snapped(PageMove(x = 254f), TextSide.LEFT).edits.text(0).move.x, 0.01f)
        assertEquals("the same place for words in the middle", 250f, snapped(PageMove(x = 254f), TextSide.CENTER).edits.text(0).move.x, 0.01f)
        assertEquals(SnapGuide(true, 500f), snapped(PageMove(x = 254f), TextSide.CENTER).guides.first())
    }

    @Test
    fun theEquipmentLinesUpToo() {
        val page = template.copy(info = TemplateInfo(300, 900, 300, 40))
        val snapped = TemplateSnap.info(page, TemplateEdits(info = InfoEdit(move = PageMove(x = 45f, turn = 2f))))
        assertEquals(50f, snapped.edits.info.move.x, 0.01f)
        assertEquals(0f, snapped.edits.info.move.turn, 0f)
        assertEquals("a page without it", TemplateEdits(), TemplateSnap.info(template, TemplateEdits()).edits)
    }

    @Test
    fun theSeamStopsAtHalvesAndThirds() {
        val joined = template.copy(seam = TemplateSeam(500))
        fun shift(value: Float) = TemplateSnap.seam(joined, TemplateEdits(seamShift = value)).edits.seamShift
        assertEquals(0f, shift(11f), 0f)
        assertEquals(1000f / 6f, shift(160f), 0.01f)
        assertEquals(-1000f / 6f, shift(-175f), 0.01f)
        assertEquals(80f, shift(80f), 0f)
    }

    @Test
    fun theGuideOfTheSeamLiesOnTheLargerPage() {
        val joined = template.copy(seam = TemplateSeam(500))
        val snapped = TemplateSnap.seam(joined, TemplateEdits(seamShift = 8f, format = PageFormat.STORY))
        val added = (TemplatePage.arrange(joined, snapped.edits).height - 1000) / 2f
        assertTrue(added > 0f)
        assertEquals(listOf(SnapGuide(false, 500f + added)), snapped.guides)
    }
}
