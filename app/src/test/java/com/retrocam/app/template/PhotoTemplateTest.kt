package com.retrocam.app.template

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoTemplateTest {

    private val raw = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        .resolve(TemplateCatalog.PATH).readText()
    private val errors = mutableListOf<String>()
    private val templates = TemplateCatalog.parse(raw) { errors += it }

    @Test
    fun allTemplatesLoadWithoutProblemsAndDiffer() {
        assertEquals(emptyList<String>(), errors)
        assertEquals(20, templates.size)
        assertEquals(20, templates.map { it.displayName }.toSet().size)
        assertEquals(20, templates.map { it.slots }.toSet().size)
    }

    @Test
    fun theTwoPartTemplateComesFirst() {
        val first = templates.first()
        assertEquals(2, first.slots.size)
        assertEquals("both parts are equally large", first.slots[0].height, first.slots[1].height)
        assertTrue("one above the other", first.slots[1].y >= first.slots[0].y + first.slots[0].height)
    }

    @Test
    fun everyPhotoIsLargeEnoughToAimWith() {
        for (template in templates) {
            assertTrue(template.id, template.aspect in 0.42f..1f)
            assertTrue(template.id, template.slots.size in 2..6)
            for (slot in template.slots) {
                assertTrue(template.id, minOf(slot.width, slot.height) >= 200)
                assertTrue(template.id, slot.aspect in 0.45f..2.4f)
            }
        }
    }

    @Test
    fun noPhotoIsHiddenBehindTheOthers() {
        for (template in templates) for (index in template.slots.indices) {
            var visible = 0
            var all = 0
            for (u in 0..60) for (v in 0..60) {
                val x = u / 60f
                val y = v / 60f
                if (TemplateGeometry.contains(template.slots[index], SlotEdit(), x * template.width, y * template.height)) {
                    all++
                    if (template.slotAt(x, y) == index) visible++
                }
            }
            assertTrue("${template.id} photo $index", visible >= all * 0.6f)
        }
    }

    @Test
    fun slotAt_findsThePhotoUnderAFinger() {
        val template = templates.first { it.id == "sorotan" }
        assertEquals(0, template.slotAt(0.5f, 0.3f))
        assertEquals(1, template.slotAt(0.2f, 0.8f))
        assertEquals(2, template.slotAt(0.8f, 0.8f))
        assertNull(template.slotAt(0.5f, 0.005f))
    }

    @Test
    fun brokenTemplatesAreLeftOutAndReported() {
        val problems = mutableListOf<String>()
        val left = TemplateCatalog.parse(raw.replaceFirst("\"width\": 1000", "\"width\": 1100")) { problems += it }
        assertEquals(templates.size - 1, left.size)
        assertEquals(1, problems.size)
        assertTrue(TemplateCatalog.parse("{ rusak") { problems += it }.isEmpty())
        assertEquals(2, problems.size)
    }

    @Test
    fun progress_fillsInOrderAndIsCompleteOnlyAtTheEnd() {
        var progress = TemplateProgress(3)
        for (slot in 0..2) {
            assertEquals(slot, progress.active)
            assertFalse(progress.isComplete)
            progress = progress.taken(slot)
        }
        assertTrue(progress.isComplete)
        assertFalse(TemplateProgress(0).isComplete)
    }

    @Test
    fun retake_keepsTheOldPhotoUntilReplaced() {
        val full = TemplateProgress(2, setOf(0, 1))
        val again = full.retaking(0)
        assertEquals(0, again.active)
        assertFalse(again.isComplete)
        assertTrue(0 in again.filled)
        assertTrue(again.cancelRetake().isComplete)
        assertTrue(again.taken(0).isComplete)

        // An empty slot cannot be retaken, and a retake in between returns to the next empty one.
        val half = TemplateProgress(3, setOf(0))
        assertEquals(half, half.retaking(2))
        assertEquals(1, half.retaking(0).taken(0).active)
    }

    @Test
    fun outlines_fillTheirSlotWithoutLeavingIt() {
        for (form in TemplateForm.entries - TemplateForm.POLYGON) {
            val outline = TemplateGeometry.outline(form, 600f, 800f)
            val xs = outline.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = outline.filterIndexed { i, _ -> i % 2 == 1 }
            assertTrue(form.name, xs.all { it in -300.5f..300.5f } && ys.all { it in -400.5f..400.5f })
            assertTrue(form.name, xs.max() - xs.min() > 480f && ys.max() - ys.min() > 640f)
        }
    }

    @Test
    fun slotAt_followsMovedAndLiftedPhotos() {
        val slot = TemplateSlot(100, 100, 300, 300, rotation = 10f)
        val template = PhotoTemplate("a", "a", "a", 1000, 1000, "#FFFFFF", listOf(slot, slot.copy(x = 300)))
        assertEquals("the later photo lies on top", 1, template.slotAt(0.35f, 0.25f))
        assertEquals(0, template.slotAt(0.35f, 0.25f, TemplateEdits().onTop(0)))
        val moved = TemplateEdits().with(0, SlotEdit(moveX = 0f, moveY = 500f))
        assertNull(template.slotAt(0.2f, 0.25f, moved))
        assertEquals(0, template.slotAt(0.25f, 0.75f, moved))
    }

    @Test
    fun shifted_neverUncoversTheFrame() {
        var edit = SlotEdit()
        val steps = listOf(Triple(0.2f, 0f, 1f), Triple(-0.5f, 0.3f, 1f), Triple(0f, 0.9f, 1.5f), Triple(0f, 0f, 0.7f), Triple(0.1f, 0f, 0.1f))
        for ((dx, dy, zoom) in steps) {
            edit = edit.shifted(dx, dy, zoom)
            val room = (edit.zoom - 1f) / 2f + 1e-4f
            assertTrue("$edit", kotlin.math.abs(edit.shiftX) <= room && kotlin.math.abs(edit.shiftY) <= room)
        }
        assertEquals("pinching all the way back restores the photo", SlotEdit(), edit)
    }

    @Test
    fun moved_keepsTheMiddleOfThePhotoOnThePicture() {
        val template = templates.first { it.loose }
        val slot = template.slots[0]
        val edit = SlotEdit().moved(slot, template, 9999f, -9999f, 9f, 5f)
        assertEquals(template.width.toFloat(), slot.centerX + edit.moveX, 1e-3f)
        assertEquals(0f, slot.centerY + edit.moveY, 1e-3f)
        assertEquals(SlotEdit.MAX_SIZE, edit.size, 1e-6f)
        assertEquals(5f, edit.turn, 1e-6f)
    }

    @Test
    fun drawOrder_putsPickedUpPhotosOnTop() {
        val edits = TemplateEdits().onTop(0).onTop(2).onTop(0)
        assertEquals(listOf(1, 3, 2, 0), edits.drawOrder(4))
        assertEquals(listOf(0, 1, 2), TemplateEdits().drawOrder(3))
    }
}
