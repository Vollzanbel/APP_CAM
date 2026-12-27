package com.retrocam.app.template

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateEditsTest {

    private val slot = TemplateSlot(100, 100, 300, 300)
    private val caption = TemplateText(100, 500, 400, 80, hint = "judul", size = 50)

    /** Two photos, one printed word, and as many places for own words as wanted. */
    private fun page(captions: Int) = Layouts.page(slot, slot.copy(x = 600)).copy(id = "$captions", texts = listOf(TemplateText(0, 0, 100, 40, text = "Edisi")) + List(captions) { caption })

    @Test
    fun shifted_neverUncoversTheFrame() {
        var edit = SlotEdit()
        val steps = listOf(Triple(0.2f, 0f, 1f), Triple(-0.5f, 0.3f, 1f), Triple(0f, 0.9f, 1.5f), Triple(0f, 0f, 0.7f), Triple(0.1f, 0f, 0.1f))
        for ((dx, dy, zoom) in steps) {
            edit = edit.shifted(dx, dy, zoom)
            val room = (edit.zoom - 1f) / 2f + 1e-4f
            assertTrue("$edit", abs(edit.shiftX) <= room && abs(edit.shiftY) <= room)
        }
        assertEquals("pinching all the way back restores the photo", SlotEdit(), edit)
    }

    @Test
    fun shifted_usesWhatIsSpareBeforeItEnlarges() {
        val wide = SlotEdit().shifted(0.4f, 0f, 1f, spareX = 2f)
        assertEquals("a wide photo moves sideways as it is", SlotEdit(shiftX = 0.4f), wide)
        val high = SlotEdit().shifted(0f, 0.4f, 1f, spareX = 2f)
        assertEquals("nothing is spare above and below", 1.8f, high.zoom, 1e-4f)
    }

    @Test
    fun moved_keepsTheMiddleOnThePage() {
        val page = page(0)
        val move = SlotEdit().moved(slot, page, 9999f, -9999f, 9f, 5f).move
        assertEquals(1000f, slot.centerX + move.x, 1e-3f)
        assertEquals(0f, slot.centerY + move.y, 1e-3f)
        assertEquals(SlotEdit.SIZES.endInclusive, move.size, 1e-6f)
        assertEquals(5f, move.turn, 1e-6f)
    }

    @Test
    fun drawOrder_putsPickedUpPhotosOnTop() {
        val four = Layouts.page(slot, slot, slot, slot)
        val edits = TemplateEdits().onTop(0).onTop(2).onTop(0)
        assertEquals(listOf(1, 3, 2, 0), edits.drawOrder(four))
        assertEquals(listOf(0, 1, 2, 3), TemplateEdits().drawOrder(four))
        val stacked = four.copy(lifted = listOf(1, 0))
        assertEquals("a layout may have an order of its own", listOf(2, 3, 1, 0), TemplateEdits().drawOrder(stacked))
        assertEquals("the finger comes last", listOf(3, 0, 2, 1), TemplateEdits().onTop(2).onTop(1).drawOrder(stacked))
    }

    @Test
    fun ownWordsReplaceTheHint_andEmptyOnesBringItBack() {
        val page = page(1)
        val written = TemplateEdits().written(page, 1, "  sedang bersantai ")
        val words = written.text(1).on(page.texts[1])!!
        assertEquals("sedang bersantai", words.text)
        assertNull(words.hint)
        val again = written.written(page, 1, " ").text(1)
        assertNull(again.written)
        assertEquals("judul", again.on(page.texts[1])!!.hint)
        assertNull("words can be taken off the page", TextEdit(hidden = true).on(page.texts[1]))
        assertEquals("writing brings them back", false, TemplateEdits().withText(1, TextEdit(hidden = true)).written(page, 1, "a").text(1).hidden)
    }

    @Test
    fun severalLinesGetTheirRoom() {
        val three = caption.holding("satu\ndua\ntiga")
        assertEquals(3, three.lines)
        assertEquals("around the same middle", caption.centerY, three.centerY, 1f)
        assertTrue(three.height > 3 * three.size)
        assertEquals(2, TextEdit(text = "satu\ndua").on(caption)!!.lines)
    }

    @Test
    fun addedWordsKeepTheirNumbersInOrder() {
        val page = page(1)
        val two = TemplateEdits().withAdded(caption.holding("pertama")).withAdded(caption.holding("kedua"))
            .withText(2, TextEdit(color = "#FF0000")).withText(3, TextEdit(color = "#00FF00"))
        assertEquals("changed in place", listOf("pertama", "lain"), two.written(page, 3, "lain").added.map { it.text })
        val one = two.withoutAdded(page, 2)
        assertEquals(listOf("kedua"), one.added.map { it.text })
        assertEquals("the colour moves up with its words", mapOf(2 to TextEdit(color = "#00FF00")), one.texts)
        assertEquals("words of the layout cannot be deleted", two, two.withoutAdded(page, 1))
    }

    @Test
    fun wordsGoAlongToAnotherLayout_andWaitWhereThereIsNoPlace() {
        val two = page(2)
        val edits = TemplateEdits().written(two, 1, "judul saya").written(two, 2, "baris kedua")
        val single = edits.carried(two, page(1))
        assertEquals("judul saya", single.text(1).written)
        assertEquals(listOf("baris kedua"), single.waiting)
        val none = single.carried(page(1), page(0))
        assertEquals(listOf("judul saya", "baris kedua"), none.waiting)
        val back = none.carried(page(0), two)
        assertEquals("judul saya", back.text(1).written)
        assertEquals("baris kedua", back.text(2).written)
        assertTrue(back.waiting.isEmpty())
    }

    @Test
    fun anEmptyPlaceStaysEmptyAsLongAsAllWordsFindTheirOwn() {
        val two = page(2)
        val edits = TemplateEdits().written(two, 2, "hanya yang kedua")
        assertNull(edits.carried(two, page(3)).text(1).written)
        assertEquals("hanya yang kedua", edits.carried(two, page(3)).text(2).written)
        assertEquals("the only place left is taken", "hanya yang kedua", edits.carried(two, page(1)).text(1).written)
    }

    @Test
    fun anotherLayoutStartsWithItsOwnLook() {
        val from = page(1)
        val to = page(0).copy(id = "to", width = 2000, height = 3000)
        val edits = TemplateEdits(background = "#000000", paper = PaperKind.DOTS, backdrop = true, info = InfoEdit(shown = false, style = InfoStyle.TAPE, fields = setOf(InfoField.FILM), color = "#FFFFFF"), format = PageFormat.STORY)
            .with(0, SlotEdit(zoom = 2f, tone = SlotTone.MONO, light = 1.2f, move = PageMove(x = 40f)))
            .withAdded(caption.holding("tambahan"))
        val carried = edits.carried(from, to)
        assertEquals("how a photo is printed belongs to the photo", SlotEdit(tone = SlotTone.MONO, light = 1.2f), carried.of(0))
        assertEquals(InfoEdit(shown = false, fields = setOf(InfoField.FILM)), carried.info)
        assertEquals(PageFormat.STORY, carried.format)
        assertNull(carried.background)
        assertNull(carried.paper)
        assertNull(carried.backdrop)
        val words = carried.added.single()
        assertEquals("in the same part of the page", caption.centerX / 1000f, words.centerX / 2000f, 0.002f)
        assertEquals(caption.centerY / 1000f, words.centerY / 3000f, 0.002f)
        assertEquals(caption.size * 2, words.size)
    }

    @Test
    fun startingAgainKeepsWhatWasWritten_andTheNextPhotosKeepTheLook() {
        val page = page(1)
        val edits = TemplateEdits(background = "#000000", lifted = listOf(1), info = InfoEdit(style = InfoStyle.MUSEUM, fields = setOf(InfoField.CAMERA)))
            .with(0, SlotEdit(zoom = 2f, tone = SlotTone.SEPIA, move = PageMove(x = 9f)))
            .written(page, 1, "liburan").let { it.withText(1, it.text(1).copy(color = "#C8321F")) }
            .withAdded(caption.holding("tambahan"))
        val designed = edits.asDesigned()
        assertEquals(TextEdit(text = "liburan"), designed.text(1))
        assertEquals("tambahan", designed.added.single().text)
        assertEquals(TemplateEdits(texts = designed.texts, added = designed.added, info = InfoEdit(fields = setOf(InfoField.CAMERA))), designed)
        val next = edits.forNext(page)
        assertEquals("#000000", next.background)
        assertEquals(InfoStyle.MUSEUM, next.info.style)
        assertEquals("the frame stands in its place for the camera", SlotEdit(tone = SlotTone.SEPIA), next.of(0))
        assertEquals("the lettering stays, the words do not", TextEdit(color = "#C8321F"), next.text(1))
        assertTrue(next.added.isEmpty() && next.lifted.isEmpty())
    }

    @Test
    fun aNewPhotoStartsInTheMiddleOfItsFrame() {
        val edits = TemplateEdits().with(0, SlotEdit(zoom = 2f, shiftX = 0.3f, tone = SlotTone.MONO, move = PageMove(x = 50f)))
        assertEquals(SlotEdit(move = PageMove(x = 50f)), edits.withoutShift(0).of(0))
        assertEquals(edits, edits.withoutShift(1))
    }
}
