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
    fun tenDifferentTemplatesLoadWithoutProblems() {
        assertEquals(emptyList<String>(), errors)
        assertEquals(10, templates.size)
        assertEquals(10, templates.map { it.displayName }.toSet().size)
        assertEquals(10, templates.map { it.slots }.toSet().size)
    }

    @Test
    fun everyPhotoIsLargeEnoughToAimWith() {
        for (template in templates) {
            assertTrue(template.id, template.aspect in 0.42f..1f)
            assertTrue(template.id, template.slots.size in 2..6)
            for (slot in template.slots) {
                assertTrue(template.id, minOf(slot.width, slot.height) >= 200)
                assertTrue(template.id, slot.aspect in 0.5f..2.4f)
            }
        }
    }

    @Test
    fun textsStartInsideThePicture() {
        for (template in templates) for (text in template.texts) {
            assertTrue(template.id, text.x in 0 until template.width && text.y + text.size <= template.height)
        }
    }

    @Test
    fun ownWordsReplaceTheTextsAndNothingElse() {
        val template = templates.first { it.texts.size >= 2 }
        val changed = template.withTexts(listOf("Liburan"))
        assertEquals("Liburan", changed.texts[0].text)
        assertEquals("a missing word stays", template.texts[1], changed.texts[1])
        assertEquals(template, changed.withTexts(template.texts.map { it.text }))
        assertEquals("too many words are ignored", template.texts.size, template.withTexts(List(9) { "x" }).texts.size)
    }

    @Test
    fun everyTextHasRoomForWordsOfTheUser() {
        for (template in templates) for (text in template.texts) {
            assertTrue("${template.id} ${text.text}", text.roomIn(template.width) >= 200)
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
        assertEquals(9, left.size)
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
}
