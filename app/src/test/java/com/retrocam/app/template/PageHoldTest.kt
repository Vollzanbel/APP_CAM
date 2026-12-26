package com.retrocam.app.template

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageHoldTest {

    private val page = Layouts.page(
        TemplateSlot(100, 100, 300, 300, frame = SlotFrame("#FFFFFF", side = 10, bottom = 90)),
        TemplateSlot(550, 500, 200, 400),
    ).copy(
        texts = listOf(TemplateText(100, 420, 300, 40, hint = "nama", size = 30, on = 0)),
        info = TemplateInfo(300, 930, 400, 40),
    )

    @Test
    fun aFrameFollowsTheFingersAndComesToTheTop() {
        val edits = PageHold.Frame(0).moved(page, TemplateEdits(), 30f, 40f, sizeBy = 1.5f, turnBy = 5f)
        assertEquals(PageMove(30f, 40f, 1.5f, 5f), edits.of(0).move)
        assertEquals(listOf(0), edits.lifted)
        assertEquals("a photo that is not there", TemplateEdits(), PageHold.Frame(7).moved(page, TemplateEdits(), 30f, 40f))
    }

    @Test
    fun thePhotoFollowsTheFingersInATurnedAndLargerFrameToo() {
        val edits = TemplateEdits().with(0, SlotEdit(zoom = 3f, move = PageMove(size = 2f, turn = 90f)))
        // To the right on the page is up in a frame that was turned a quarter clockwise.
        val moved = PageHold.Content(0, aspect = 1f).moved(page, edits, 60f, 0f).of(0)
        assertEquals(0f, moved.shiftX, 1e-4f)
        assertEquals(-60f / (300f * 2f), moved.shiftY, 1e-4f)
        assertEquals("the frame stays", edits.of(0).move, moved.move)
    }

    @Test
    fun aWidePhotoMovesSidewaysWithoutGettingLarger() {
        val moved = PageHold.Content(1, aspect = 1.5f).moved(page, TemplateEdits(), 100f, 0f).of(1)
        assertEquals(1f, moved.zoom, 0f)
        assertEquals(0.5f, moved.shiftX, 1e-4f)
    }

    @Test
    fun wordsStartFromWhereTheirPhotoTookThem() {
        val taken = TemplateEdits().with(0, SlotEdit(move = PageMove(x = 200f, y = 100f)))
        val before = TemplatePage.words(page, taken).getValue(0)
        val moved = PageHold.Words(0).moved(page, taken, 25f, -15f)
        val after = TemplatePage.words(page, moved).getValue(0)
        assertEquals(before.centerX + 25f, after.centerX, 1f)
        assertEquals(before.centerY - 15f, after.centerY, 1f)
        val far = TemplatePage.words(page, PageHold.Words(0).moved(page, taken, 9999f, 9999f)).getValue(0)
        assertTrue("the middle stays on the page", abs(far.centerX - 1000f) <= 1f && abs(far.centerY - 1000f) <= 1f)
    }

    @Test
    fun theEquipmentCanBePutElsewhere() {
        val moved = PageHold.Info.moved(page, TemplateEdits(), 10f, -300f, sizeBy = 1.2f)
        val info = TemplatePage.info(page, moved)!!
        assertEquals(510f, info.centerX, 1f)
        assertEquals(650f, info.centerY, 1f)
        assertEquals(480, info.width)
    }

    @Test
    fun theSeamStaysWithinItsLimits() {
        val joined = Layouts.page(TemplateSlot(0, 0, 1000, 500), TemplateSlot(0, 500, 1000, 500)).copy(seam = TemplateSeam(500))
        assertEquals(40f, PageHold.Seam.moved(joined, TemplateEdits(), 99f, 40f).seamShift, 1e-3f)
        assertEquals(250f, PageHold.Seam.moved(joined, TemplateEdits(), 0f, 9999f).seamShift, 1e-3f)
        assertEquals("a layout without one", 0f, PageHold.Seam.moved(page, TemplateEdits(), 0f, 40f).seamShift, 0f)
    }

    @Test
    fun snappingWorksOnTheEnlargedPage() {
        val edits = PageHold.Frame(1).moved(page, TemplateEdits(format = PageFormat.STORY), -145f, 0f)
        val snapped = PageHold.Frame(1).snapped(page, edits)
        assertEquals("the middle from left to right", -150f, snapped.edits.of(1).move.x, 0.01f)
        assertEquals(SnapGuide(true, 500f), snapped.guides.first())
    }
}
