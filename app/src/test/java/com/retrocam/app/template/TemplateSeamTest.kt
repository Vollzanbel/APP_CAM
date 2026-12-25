package com.retrocam.app.template

import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateSeamTest {

    private val raw = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        .resolve(TemplateCatalog.PATH).readText()
    private val templates = TemplateCatalog.parse(raw)
    private val joined = templates.filter { it.seam != null }

    private fun covers(template: PhotoTemplate, slot: Int, u: Float, v: Float) =
        TemplateGeometry.contains(template.slots[slot], SlotEdit(), u * template.width, v * template.height)

    @Test
    fun theFirstTemplatesAreJoinedAndBlendByDefault() {
        assertEquals(listOf("atas_bawah", "kiri_kanan", "belah_miring"), joined.map { it.id })
        for (template in joined) {
            val shown = TemplateSeams.arrange(template, TemplateEdits())
            assertNull(shown.slots[0].fade)
            assertNotNull(template.id, shown.slots[1].fade)
        }
    }

    @Test
    fun theCameraSlotsMatchTheSeam() {
        for (template in joined) {
            val shown = TemplateSeams.arrange(template, TemplateEdits(seam = SeamStyle.CLOSE))
            for ((designed, arranged) in template.slots.zip(shown.slots)) {
                assertTrue(template.id, abs(designed.x - arranged.x) <= 2 && abs(designed.y - arranged.y) <= 2)
                assertTrue(template.id, abs(designed.width - arranged.width) <= 2 && abs(designed.height - arranged.height) <= 2)
                assertEquals(template.id, designed.form, arranged.form)
            }
        }
    }

    @Test
    fun joinedPhotosLeaveNoGap_andALineLeavesOne() {
        for (template in joined) for (shift in listOf(-400f, -90f, 0f, 55f, 400f)) for (style in SeamStyle.entries) {
            val shown = TemplateSeams.arrange(template, TemplateEdits(seam = style, seamShift = shift))
            var gaps = 0
            for (i in 1 until 200) for (j in listOf(0.03f, 0.5f, 0.97f)) {
                val (u, v) = if (template.seam!!.vertical) i / 200f to j else j to i / 200f
                if (!covers(shown, 0, u, v) && !covers(shown, 1, u, v)) gaps++
            }
            assertEquals("${template.id} $style $shift gaps=$gaps", style == SeamStyle.LINE, gaps > 0)
        }
    }

    @Test
    fun movingTheSeamKeepsBothPhotosLargeEnough() {
        val template = joined.first()
        val up = TemplateSeams.arrange(template, TemplateEdits(seam = SeamStyle.CLOSE, seamShift = -9999f))
        assertEquals(360, up.slots[1].y)
        val down = TemplateSeams.arrange(template, TemplateEdits(seam = SeamStyle.CLOSE, seamShift = 9999f))
        assertEquals(1080, down.slots[1].y)
    }

    @Test
    fun theFadeCrossesTheSeamInItsMiddle() {
        for (template in joined) {
            val seam = template.seam!!
            val slot = TemplateSeams.arrange(template, TemplateEdits(seamShift = 30f)).slots[1]
            val fade = slot.fade!!
            val x = slot.centerX + (fade.startX + fade.endX) / 2f
            val y = slot.centerY + (fade.startY + fade.endY) / 2f
            assertEquals(template.id, (seam.from + seam.to) / 2f + 30f, if (seam.vertical) x else y, 0.01f)
            // At right angles to the seam.
            val rise = (seam.to - seam.from).toFloat()
            val dx = fade.endX - fade.startX
            val dy = fade.endY - fade.startY
            val dot = if (seam.vertical) dy * template.height + dx * rise else dx * template.width + dy * rise
            assertEquals(template.id, 0f, dot / template.width, 0.01f)
        }
    }

    @Test
    fun badSeamsAreReported() {
        val template = joined.first()
        assertTrue(TemplateCatalog.validate(template.copy(seam = TemplateSeam(100))).isNotEmpty())
        assertTrue(TemplateCatalog.validate(templates.first { it.slots.size == 3 }.copy(seam = TemplateSeam(700))).isNotEmpty())
    }
}
