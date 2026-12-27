package com.retrocam.app.template

import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoTemplateTest {

    private val templates = Layouts.all

    @Test
    fun allLayoutsLoadWithoutProblemsAndDiffer() {
        assertEquals(emptyList<String>(), Layouts.errors)
        val written = Json.parseToJsonElement(Layouts.raw).jsonObject.getValue("templates").jsonArray.size
        assertEquals("a repeated id would hide a layout", written, templates.size)
        assertTrue("only $written layouts", written >= 100)
        assertEquals(written, templates.map { it.displayName }.toSet().size)
        assertEquals(written, templates.map { it.copy(id = "", displayName = "", description = "") }.toSet().size)
    }

    @Test
    fun everyGroupOffersEnough_andLiesInOnePiece() {
        // The first group is for what the user makes.
        val groups = TemplateGroup.entries - TemplateGroup.OWN
        assertEquals(groups, templates.map { it.group }.distinct())
        assertEquals("a group is not torn apart", groups.size, 1 + templates.zipWithNext().count { (a, b) -> a.group != b.group })
        for (group in groups) assertTrue(group.name, templates.count { it.group == group } >= 9)
        for (count in 1..4) assertTrue("$count photos", templates.count { it.slots.size == count } >= 10)
    }

    @Test
    fun theFirstLayoutHasOwnWordsAndTheEquipmentBelowThem() {
        val first = templates.first()
        assertEquals("#FFFFFF", first.background)
        val (upper, lower) = first.slots
        assertTrue("one photo above the other", lower.y >= upper.y + upper.height)
        val caption = first.texts[first.captions.single()]
        assertTrue("words below the photos", caption.y >= lower.y + lower.height)
        val info = first.info
        assertNotNull(info)
        assertTrue("equipment below the words", info!!.y >= caption.y + caption.height)
    }

    @Test
    fun everyPhotoIsLargeEnoughToAimWith() {
        for (template in templates) {
            assertTrue(template.id, template.aspect in 0.42f..1.12f)
            for (slot in template.slots) {
                assertTrue(template.id, minOf(slot.width, slot.height) >= template.width * 0.18f)
                assertTrue(template.id, slot.aspect in 0.2f..3.2f)
            }
        }
    }

    @Test
    fun noPhotoIsHiddenBehindTheOthers() {
        for (template in templates) for (index in template.slots.indices) {
            var visible = 0
            var all = 0
            for (u in 0..60) for (v in 0..60) {
                val x = u / 60f * template.width
                val y = v / 60f * template.height
                fun lies(slot: TemplateSlot) = TemplateGeometry.contains(slot, SlotEdit(), x, y)
                if (!lies(template.slots[index])) continue
                all++
                // Light that adds up hides nothing.
                if (template.slots.drop(index + 1).none { it.blend == SlotBlend.COVER && lies(it) }) visible++
            }
            // The photos of a fan lie on each other like cards in a hand.
            val least = if (template.id == "kipas_foto") 0.3f else 0.55f
            assertTrue("${template.id} photo $index: $visible of $all", visible >= all * least)
        }
    }

    @Test
    fun wordsUseOnlyWhatCanBeFilledIn() {
        val known = setOf("kamera", "lensa", "film", "paket", "paparan", "tanggal", "angka", "hari", "tgl", "bulan", "tahun", "jam")
        for (template in templates) for (text in template.texts) for (words in listOfNotNull(text.text, text.hint)) {
            for (place in Regex("\\{([^|}]*)").findAll(words)) assertTrue("${template.id}: ${place.value}", place.groupValues[1] in known)
            assertEquals(template.id, words.count { it == '{' }, words.count { it == '}' })
        }
    }

    @Test
    fun wordsAndEquipmentCanBeReadOnTheirPage() {
        for (template in templates) {
            fun onPaper(x: Float, y: Float) = template.backgroundEnd == null && template.backdrop == null && template.slots.none { TemplateGeometry.contains(it, SlotEdit(), x, y) } &&
                template.shapes.none { shape -> repeatsOver(shape, x, y) }
            for (text in template.texts.filter { it.alpha > 0.6f && onPaper(it.centerX, it.centerY) }) {
                assertTrue("${template.id}: ${text.hint ?: text.text}", TemplatePage.contrast(text.color, template.background) >= 1.6)
            }
            val info = template.info ?: continue
            if (onPaper(info.centerX, info.centerY)) assertTrue(template.id, TemplatePage.contrast(info.color, template.background) >= 2.4)
        }
    }

    private fun repeatsOver(shape: TemplateShape, x: Float, y: Float) = (0 until shape.count).any { i ->
        val (dx, dy) = TemplateGeometry.turn(x - (shape.x + i * shape.stepX + shape.width / 2f), y - (shape.y + i * shape.stepY + shape.height / 2f), -shape.rotation)
        abs(dx) <= shape.width / 2f && abs(dy) <= shape.height / 2f
    }

    @Test
    fun slotAt_findsThePhotoUnderAFinger() {
        val template = Layouts.named("sorotan")
        assertEquals(0, template.slotAt(0.5f, 0.3f))
        assertEquals(1, template.slotAt(0.2f, 0.8f))
        assertEquals(2, template.slotAt(0.8f, 0.8f))
        assertNull(template.slotAt(0.5f, 0.005f))
    }

    @Test
    fun brokenLayoutsAreLeftOutAndReported() {
        val problems = mutableListOf<String>()
        val left = TemplateCatalog.parse(Layouts.raw.replaceFirst("\"height\": 560", "\"height\": 9560")) { problems += it }
        assertEquals(templates.size - 1, left.size)
        assertEquals(1, problems.size)
        assertTrue(TemplateCatalog.parse("{ rusak") { problems += it }.isEmpty())
        assertEquals(2, problems.size)
    }

    @Test
    fun mistakesInALayoutAreNamed() {
        val slot = TemplateSlot(100, 100, 300, 300)
        val good = Layouts.page(slot)
        val words = TemplateText(100, 500, 300, 60, text = "Halo")
        fun problems(template: PhotoTemplate) = TemplateCatalog.validate(template)
        assertEquals(emptyList<String>(), problems(good.copy(texts = listOf(words))))
        val bad = listOf(
            good.copy(slots = emptyList()),
            good.copy(slots = List(10) { slot }),
            good.copy(slots = listOf(slot.copy(x = 800))),
            good.copy(slots = listOf(slot.copy(form = TemplateForm.POLYGON))),
            good.copy(slots = listOf(slot.copy(form = TemplateForm.ARROW))),
            good.copy(backdrop = 1),
            good.copy(background = "putih"),
            good.copy(texts = listOf(words.copy(hint = "dua-duanya"))),
            good.copy(texts = listOf(words.copy(text = ""))),
            good.copy(texts = listOf(words.copy(x = 800))),
            good.copy(texts = listOf(words.copy(on = 3))),
            good.copy(info = TemplateInfo(100, 500, 300, 10)),
            good.copy(shapes = listOf(TemplateShape(0, 0, 10, 10, "#000000", form = TemplateForm.CLIP))),
        )
        for (template in bad) assertEquals("$template", 1, problems(template).size)
    }

    @Test
    fun progress_fillsInOrderAndIsCompleteOnlyAtTheEnd() {
        for (filled in 0..2) {
            val progress = TemplateProgress(3, (0 until filled).toSet())
            assertEquals(filled, progress.active)
            assertFalse(progress.isComplete)
        }
        assertTrue(TemplateProgress(3, setOf(0, 1, 2)).isComplete)
        assertFalse(TemplateProgress(0).isComplete)
    }

    @Test
    fun progress_goesWhereTheUserPoints() {
        val again = TemplateProgress(2, setOf(0, 1), aimed = 0)
        assertEquals(0, again.active)
        assertTrue(again.retaking)
        assertFalse("the photo is about to be taken again", again.isComplete)
        assertTrue("nothing is lost before that", 0 in again.filled)
        val next = TemplateProgress(3, setOf(0), aimed = 2)
        assertEquals(2, next.active)
        assertFalse(next.retaking)
        assertEquals("then the empty one between", 1, TemplateProgress(3, setOf(0, 2)).active)
    }

    @Test
    fun outlines_fillTheirSlotWithoutLeavingIt() {
        for (form in TemplateForm.entries.filter { !it.open && it != TemplateForm.POLYGON }) {
            val outline = TemplateGeometry.outline(form, 600f, 800f)
            val xs = outline.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = outline.filterIndexed { i, _ -> i % 2 == 1 }
            assertTrue(form.name, xs.all { it in -300.5f..300.5f } && ys.all { it in -400.5f..400.5f })
            assertTrue(form.name, xs.max() - xs.min() > 480f && ys.max() - ys.min() > 640f)
        }
    }

    @Test
    fun softEdgesOfTheLayoutsEndOnlyAtTheBorderOfThePage() {
        var soft = 0
        for (template in templates) for (slot in template.slots.filter { it.feather > 0f && it.form == TemplateForm.RECT }) {
            val edge = TemplateGeometry.softEdge(template, slot, SlotEdit())
            fun check(border: Boolean, size: Int, width: Float) = assertEquals(template.id, if (border) 0f else size / 2f * slot.feather, width, 0f)
            check(slot.x == 0, slot.width, edge.left)
            check(slot.y == 0, slot.height, edge.top)
            check(slot.x + slot.width == template.width, slot.width, edge.right)
            check(slot.y + slot.height == template.height, slot.height, edge.bottom)
            soft++
        }
        assertTrue("only $soft soft photos", soft >= 5)
    }

    @Test
    fun aSideThatLeavesTheBorderBeginsToMelt() {
        val slot = TemplateSlot(0, 200, 1000, 400, feather = 0.5f)
        val page = Layouts.page(slot)
        fun soft(move: PageMove) = TemplateGeometry.softEdge(page, slot, SlotEdit(move = move))
        assertEquals(SoftEdge(0f, 100f, 0f, 100f), soft(PageMove()))
        assertEquals("only a little inside", SoftEdge(50f, 100f, 0f, 100f), soft(PageMove(x = 5f)))
        assertEquals("far enough for all of it", SoftEdge(250f, 100f, 0f, 100f), soft(PageMove(x = 25f)))
        assertEquals("smaller, with the page around it", SoftEdge(250f, 100f, 250f, 100f), soft(PageMove(size = 0.5f)))
        assertEquals("over the upper border", SoftEdge(0f, 0f, 0f, 100f), soft(PageMove(y = -250f)))
        assertEquals("stood up, over the upper border", SoftEdge(0f, 100f, 250f, 100f), soft(PageMove(turn = 90f)))
    }

    @Test
    fun slotAt_followsMovedAndLiftedPhotos() {
        val slot = TemplateSlot(100, 100, 300, 300, rotation = 10f)
        val template = Layouts.page(slot, slot.copy(x = 300))
        assertEquals("the later photo lies on top", 1, template.slotAt(0.35f, 0.25f))
        assertEquals(0, template.slotAt(0.35f, 0.25f, TemplateEdits().onTop(0)))
        val moved = TemplateEdits().with(0, SlotEdit(move = PageMove(y = 500f)))
        assertNull(template.slotAt(0.2f, 0.25f, moved))
        assertEquals(0, template.slotAt(0.25f, 0.75f, moved))
    }
}
