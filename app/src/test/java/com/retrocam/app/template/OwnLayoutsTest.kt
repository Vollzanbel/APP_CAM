package com.retrocam.app.template

import kotlin.math.abs
import kotlin.math.round
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnLayoutsTest {

    private fun <T> Random.maybe(value: () -> T): T? = if (nextInt(3) == 0) value() else null
    private fun <T> Random.oneOf(entries: List<T>): T = entries[nextInt(entries.size)]
    private fun Random.between(from: Double, to: Double): Float = nextDouble(from, to).toFloat()

    /** What a user could do to a layout, made up anew for every [number] but always the same for one. */
    private fun changed(template: PhotoTemplate, number: Int): TemplateEdits {
        val random = Random(template.id.hashCode() * 31 + number)
        var edits = TemplateEdits(
            background = random.maybe { random.oneOf(listOf("#FFFFFF", "#111111", "#A6402E", "#F6E3A1")) },
            paper = random.maybe { random.oneOf(PaperKind.entries) },
            backdrop = random.maybe { random.nextBoolean() },
            info = InfoEdit(
                shown = random.maybe { random.nextBoolean() },
                style = random.maybe { random.oneOf(InfoStyle.entries) },
                fields = random.maybe { InfoField.entries.filter { random.nextBoolean() }.toSet() },
                color = random.maybe { "#C8321F" },
            ),
            format = random.maybe { random.oneOf(PageFormat.entries) },
            seam = random.maybe { random.oneOf(SeamStyle.entries) },
            seamShift = random.maybe { random.between(-500.0, 500.0) } ?: 0f,
        )
        random.maybe { edits = edits.withAdded(TemplatePage.newWords(TemplatePage.arrange(template, edits), edits, "sedang bersantai")) }
        val words = template.texts.size + edits.added.size
        for (index in 0 until words) {
            random.maybe { edits = edits.withText(index, TextEdit(font = TextFont.PEN, color = "#2C5AA0", align = TextSide.LEFT)) }
            random.maybe { edits = edits.written(template, index, "dua baris\nsaja") }
            random.maybe { edits = edits.withText(index, edits.text(index).copy(hidden = true)) }
            random.maybe { edits = PageHold.Words(index).moved(template, edits, random.between(-300.0, 300.0), random.between(-300.0, 300.0), random.between(0.5, 2.0), random.between(-40.0, 40.0)) }
        }
        random.maybe { edits = PageHold.Info.moved(template, edits, random.between(-200.0, 200.0), random.between(-200.0, 200.0), random.between(0.6, 1.8), random.between(-20.0, 20.0)) }
        for (slot in template.slots.indices) {
            if (template.seam == null) random.maybe {
                edits = PageHold.Frame(slot).moved(template, edits, random.between(-300.0, 300.0), random.between(-300.0, 300.0), random.between(0.5, 2.0), random.between(-200.0, 200.0))
            }
            random.maybe { edits = edits.with(slot, edits.of(slot).copy(tone = random.oneOf(SlotTone.entries), light = 1.3f, zoom = 1.6f, shiftX = 0.2f)) }
        }
        return edits
    }

    private fun near(what: String, expected: Number, actual: Number, by: Float = 1.01f) =
        assertTrue("$what: $expected, not $actual", abs(expected.toFloat() - actual.toFloat()) <= by)

    private fun sameAngle(what: String, expected: Float, actual: Float) = near(what, 0f, (expected - actual).let { it - 360f * round(it / 360f) }, 0.01f)

    /** Middle, size, and angle of every photo and every decoration as they are drawn, from the bottom to the top. */
    private fun drawn(page: PhotoTemplate, edits: TemplateEdits): List<List<Float>> = edits.drawOrder(page).flatMap { index ->
        val slot = page.slots[index]
        val move = edits.of(index).move
        val photo = listOf(slot.centerX + move.x, slot.centerY + move.y, slot.width * move.size, slot.height * move.size, slot.rotation + move.turn)
        val paper = slot.frame?.let { listOf(it.side, it.top, it.bottom, it.corner).map { side -> side * move.size } + 0f }
        listOfNotNull(photo, paper) + page.shapes.filter { it.on == index }.flatMap { shape ->
            List(shape.count) { i ->
                val x = shape.x + i * shape.stepX + shape.width / 2f - slot.centerX
                val y = shape.y + i * shape.stepY + shape.height / 2f - slot.centerY
                val (dx, dy) = TemplateGeometry.turn(x * move.size, y * move.size, move.turn)
                listOf(slot.centerX + move.x + dx, slot.centerY + move.y + dy, shape.width * move.size, shape.height * move.size, shape.rotation + move.turn)
            }
        }
    }

    @Test
    fun aLayoutOfTheUserLooksLikeThePageItWasMadeOf() {
        var moved = 0
        for (template in Layouts.all) for (number in 0 until 12) {
            val what = "${template.id} $number"
            val edits = changed(template, number)
            val own = OwnLayouts.from(template, edits, "Punyaku", "own_$number")
            assertEquals(what, emptyList<String>(), TemplateCatalog.validate(own.template))
            val before = TemplatePage.arrange(template, edits)
            val after = TemplatePage.arrange(own.template, own.edits)

            assertEquals(what, before.width to before.height, after.width to after.height)
            assertEquals(what, before.background to before.backgroundEnd, after.background to after.backgroundEnd)
            assertEquals(what, before.paper to before.backdrop, after.paper to after.backdrop)
            val expected = drawn(before, edits)
            val actual = drawn(after, own.edits)
            assertEquals(what, expected.size, actual.size)
            for ((a, b) in expected.zip(actual)) {
                for (i in 0..3) near("$what $a $b", a[i], b[i], 1.5f)
                sameAngle("$what $a $b", a[4], b[4])
            }
            assertEquals("$what loose", before.shapes.filter { it.on == null }, after.shapes.filter { it.on == null })
            for ((index, slot) in before.slots.withIndex()) {
                val other = after.slots[index]
                assertEquals(what, slot.tone, other.tone)
                assertEquals(what, slot.light, other.light, 1e-4f)
                assertEquals("$what content", edits.of(index).run { listOf(zoom, shiftX, shiftY) }, own.edits.of(index).run { listOf(zoom, shiftX, shiftY) })
                assertEquals("$what joined", slot.fade == null, other.fade == null)
                if (slot.feather > 0f) {
                    val size = edits.of(index).move.size
                    val soft = TemplateGeometry.softEdge(before, slot, edits.of(index))
                    val kept = TemplateGeometry.softEdge(after, other, own.edits.of(index))
                    // Whole units: close to the border, one of them makes ten of the soft edge.
                    near("$what left $soft $kept", soft.left * size, kept.left, 16f)
                    near("$what top $soft $kept", soft.top * size, kept.top, 16f)
                    near("$what right $soft $kept", soft.right * size, kept.right, 16f)
                    near("$what bottom $soft $kept", soft.bottom * size, kept.bottom, 16f)
                }
                if (edits.of(index).move != PageMove()) moved++
            }

            val words = TemplatePage.words(before, edits).toSortedMap().values.toList()
            val others = TemplatePage.words(after, own.edits).toSortedMap().values.toList()
            assertEquals("$what words", words.map { listOf(it.text, it.hint, it.font, it.color, it.align, it.capitals, it.spacing, it.lines, it.on) }, others.map { listOf(it.text, it.hint, it.font, it.color, it.align, it.capitals, it.spacing, it.lines, it.on) })
            for ((a, b) in words.zip(others)) {
                near("$what $a $b", a.centerX, b.centerX)
                near("$what $a $b", a.centerY, b.centerY)
                assertEquals(what, listOf(a.width, a.height, a.size), listOf(b.width, b.height, b.size))
                assertEquals(what, a.rotation, b.rotation, 1e-3f)
            }

            val info = TemplatePage.info(before, edits)
            val told = TemplatePage.info(after, own.edits)
            assertEquals(what, info?.run { listOf(width, height, style, color, align, fields, rotation) }, told?.run { listOf(width, height, style, color, align, fields, rotation) })
            if (info != null) {
                near(what, info.centerX, told!!.centerX)
                near(what, info.centerY, told.centerY)
            }
        }
        assertTrue("only $moved photos were moved", moved > 500)
    }

    @Test
    fun aLayoutOfTheUserSurvivesTheEndOfTheApp() {
        val own = Layouts.all.map { OwnLayouts.from(it, changed(it, 3), it.displayName.take(20), "own_${it.id}").template }
        assertEquals(own, OwnLayouts.decode(OwnLayouts.encode(own)))
        val broken = OwnLayouts.encode(own.take(2)).replaceFirst("\"slots\":[", "\"slots\":[7,")
        assertEquals("a broken one does not take the others with it", listOf(own[1]), OwnLayouts.decode(broken))
        for (text in listOf(null, "", "{", "7")) assertTrue(OwnLayouts.decode(text).isEmpty())
        assertTrue("a layout of the app is no layout of the user", OwnLayouts.decode(OwnLayouts.encode(Layouts.all.take(3))).isEmpty())
    }

    @Test
    fun whatBelongsToThePhotosStaysAChange() {
        val template = Layouts.all.first()
        val caption = template.captions.first()
        val edits = TemplateEdits(waiting = listOf("menunggu"))
            .with(0, SlotEdit(zoom = 2f, shiftX = 0.3f, move = PageMove(x = 20f), tone = SlotTone.MONO, light = 1.4f))
            .written(template, caption, "sedang bersantai")
            .withAdded(TemplateText(100, 100, 400, 60, "Jakarta", size = 40))
        val own = OwnLayouts.from(template, edits, "Punyaku", "own_1")
        assertEquals(SlotEdit(zoom = 2f, shiftX = 0.3f, light = 1.4f), own.edits.of(0))
        assertEquals(SlotTone.MONO, own.template.slots[0].tone)
        assertEquals(1f, own.template.slots[0].light, 0f)
        assertEquals(template.slots[0].x + 20, own.template.slots[0].x)
        val place = own.template.captions.first()
        assertEquals("the place for words is empty again", "" to template.texts[caption].hint, own.template.texts[place].run { text to hint })
        assertEquals("sedang bersantai", own.edits.text(place).written)
        assertEquals(listOf("menunggu"), own.edits.waiting)
        assertEquals("words of the user belong to the page", "Jakarta", own.template.texts.last().text)
        assertEquals("Dibuat dari ${template.displayName}.", own.template.description)
        assertEquals("the next photos begin with an empty page", TemplateEdits(), own.edits.forNext(own.template))

        val again = OwnLayouts.from(own.template, own.edits.copy(background = "#111111"), "Malam", "own_2")
        assertEquals("it still says where it came from", own.template.description, again.template.description)
        assertEquals(own.template.slots, again.template.slots)
        assertEquals("#111111", again.template.background)
    }

    @Test
    fun wordsThatWereTakenOffDoNotComeBack() {
        val template = Layouts.all.first { it.texts.size >= 2 }
        val own = OwnLayouts.from(template, TemplateEdits().withText(0, TextEdit(hidden = true)), "Punyaku", "own_1").template
        assertEquals(template.texts.size - 1, own.texts.size)
        assertNull(OwnLayouts.from(Layouts.all.first { it.info != null }, TemplateEdits(info = InfoEdit(shown = false)), "Punyaku", "own_1").template.info)
    }

    @Test
    fun theShapeOfThePictureStaysWhateverIsToldUnderIt() {
        val template = Layouts.all.first { it.info == null && it.seam == null }
        val own = OwnLayouts.from(template, TemplateEdits(format = PageFormat.SQUARE, info = InfoEdit(shown = true)), "Punyaku", "own_1").template
        assertEquals(PageFormat.SQUARE, own.format)
        val more = TemplatePage.arrange(own, TemplateEdits(info = InfoEdit(style = InfoStyle.RECEIPT, fields = InfoField.entries.toSet())))
        assertEquals(1f, more.aspect, 0.002f)
        val designed = TemplatePage.arrange(own, TemplateEdits(format = PageFormat.OWN))
        assertTrue("without the paper around it", designed.aspect != 1f)
    }

    @Test
    fun lessToTellNeedsLessRoomAgain() {
        val page = Layouts.page(TemplateSlot(100, 100, 800, 500)).copy(info = TemplateInfo(100, 700, 800, 120, InfoStyle.RECEIPT))
        val own = OwnLayouts.from(page, TemplateEdits(info = InfoEdit(fields = InfoField.entries.toSet())), "Punyaku", "own_1").template
        assertEquals(InfoField.entries.toSet(), own.info!!.fields)
        near("twice the room", 240, own.info!!.height, 2f)
        val back = TemplatePage.arrange(own, TemplateEdits(info = InfoEdit(fields = InfoField.USUAL)))
        near("as before", 120, back.info!!.height, 2f)
        near("as before", page.height, back.height, 2f)
    }

    @Test
    fun joinedPhotosLeaveTheStripBelowThemFree() {
        val template = Layouts.all.first { it.seam != null && it.info == null }
        val own = OwnLayouts.from(template, TemplateEdits(info = InfoEdit(shown = true), seam = SeamStyle.LINE, seamShift = 60f), "Punyaku", "own_1").template
        assertTrue(own.height > template.height)
        assertEquals(template.height, own.seam!!.height)
        val page = TemplatePage.arrange(own, TemplateEdits())
        assertNull("no photo lies on the words", page.info!!.let { page.slotAt(it.centerX / page.width, it.centerY / page.height) })
        assertNotNull(page.slotAt(0.5f, 0.1f))
    }

    @Test
    fun theCameraFindsAllOfItsPlaceOnThePage() {
        for (template in Layouts.all) for (slot in template.slots) {
            val upright = SlotEdit.upright(slot, template).move
            assertEquals(template.id, PageBox(slot.x, slot.y, slot.width, slot.height), upright.box(slot.centerX, slot.centerY, slot.width, slot.height))
            sameAngle(template.id, 0f, slot.rotation + upright.turn)
        }
        val page = Layouts.page(TemplateSlot(-100, 800, 400, 400, rotation = 30f), TemplateSlot(-200, 100, 2000, 1000))
        fun live(index: Int) = page.slots[index].let { SlotEdit.upright(it, page).move.box(it.centerX, it.centerY, it.width, it.height) }
        assertEquals("moved back onto the page", PageBox(0, 600, 400, 400), live(0))
        assertEquals("made small enough for it", PageBox(0, 350, 1000, 500), live(1))
    }
}
