package com.retrocam.app.template

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplatePageTest {

    private val first = Layouts.all.first()
    private fun arranged(template: PhotoTemplate, edits: TemplateEdits = TemplateEdits()) = TemplatePage.arrange(template, edits)

    @Test
    fun withoutChangesALayoutIsPrintedAsDesigned() {
        for (template in Layouts.all.filter { it.seam == null }) assertEquals(template.id, template, arranged(template))
    }

    @Test
    fun everyLayoutStaysWholeInEveryShape() {
        for (template in Layouts.all) for (format in PageFormat.entries) {
            val page = arranged(template, TemplateEdits(format = format))
            assertEquals("${template.id} $format", emptyList<String>(), TemplateCatalog.validate(page.copy(seam = null)))
            assertEquals("${template.id} $format", format.aspect ?: template.aspect, page.aspect, 0.002f)
            assertTrue("paper is only added", page.width >= template.width && page.height >= template.height)
        }
    }

    @Test
    fun aLayoutWithoutTheEquipmentGetsAStripForIt() {
        for (template in Layouts.all.filter { it.info == null }) {
            val page = arranged(template, TemplateEdits(info = InfoEdit(shown = true)))
            val info = page.info
            assertNotNull(template.id, info)
            assertTrue(template.id, page.height > template.height)
            assertEquals("${template.id} is still sound", emptyList<String>(), TemplateCatalog.validate(page.copy(seam = null)))
            assertNull("${template.id}: a photo lies there", page.slotAt(info!!.centerX / page.width, info.centerY / page.height))
            assertTrue(template.id, TemplatePage.contrast(info.color, template.backgroundEnd ?: template.background) >= 4.0)
        }
    }

    @Test
    fun theEquipmentCanBeTakenOff() {
        assertNotNull(first.info)
        assertNull(arranged(first, TemplateEdits(info = InfoEdit(shown = false))).info)
    }

    @Test
    fun everyStyleOfTheEquipmentFitsEveryLayout() {
        val wrong = Layouts.all.flatMap { template ->
            InfoStyle.entries.mapNotNull { style ->
                val page = arranged(template, TemplateEdits(info = InfoEdit(shown = true, style = style)))
                assertEquals("${template.id} $style", style, page.info?.style)
                TemplateCatalog.validate(page.copy(seam = null)).takeIf { it.isNotEmpty() }?.let { "${template.id} $style $it" }
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun moreToTellGetsMoreRoom() {
        val all = InfoField.entries.toSet()
        for (template in Layouts.all) for (style in InfoStyle.entries) {
            val usual = arranged(template, TemplateEdits(info = InfoEdit(shown = true, style = style)))
            val more = arranged(template, TemplateEdits(info = InfoEdit(shown = true, style = style, fields = all)))
            assertEquals("${template.id} $style", emptyList<String>(), TemplateCatalog.validate(more.copy(seam = null)))
            assertTrue("${template.id} $style", more.info!!.height >= usual.info!!.height && more.height >= usual.height)
        }
        val receipt = Layouts.page(TemplateSlot(100, 100, 800, 500)).copy(info = TemplateInfo(100, 700, 800, 120, InfoStyle.RECEIPT))
        assertEquals("six rows need twice the room of three", 240f, arranged(receipt, TemplateEdits(info = InfoEdit(fields = all))).info!!.height.toFloat(), 2f)
        val one = setOf(InfoField.CAMERA)
        assertEquals("one name less leaves the rest of the page as it is", receipt.copy(info = receipt.info!!.copy(fields = one)), arranged(receipt, TemplateEdits(info = InfoEdit(fields = one))))
    }

    @Test
    fun aHigherStylePushesAwayWhatStandsBelowIt() {
        val template = Layouts.page(TemplateSlot(100, 100, 300, 300), TemplateSlot(100, 600, 300, 300)).copy(info = TemplateInfo(100, 450, 800, 50))
        val page = arranged(template, TemplateEdits(info = InfoEdit(style = InfoStyle.PICTURES)))
        val grown = page.info!!.height - 50
        assertTrue(grown > 0)
        assertEquals(1000 + grown, page.height)
        assertEquals("above it nothing moves", 100, page.slots[0].y)
        assertEquals(600 + grown, page.slots[1].y)
    }

    @Test
    fun aLowerStyleBesideOtherWordsKeepsThePageAsLongAsTheyNeedIt() {
        val template = Layouts.page(TemplateSlot(100, 100, 800, 500))
            .copy(texts = listOf(TemplateText(100, 650, 400, 280, hint = "judul")), info = TemplateInfo(520, 650, 380, 280, InfoStyle.STAMP))
        val page = arranged(template, TemplateEdits(info = InfoEdit(style = InfoStyle.LINE)))
        assertEquals(1000, page.height)
        assertEquals("in the middle of the room it had", 790f, page.info!!.centerY, 1f)
        val alone = arranged(template.copy(texts = emptyList()), TemplateEdits(info = InfoEdit(style = InfoStyle.LINE)))
        assertTrue("nobody else needs that room", alone.height < 1000)
    }

    @Test
    fun wordsStayReadableOnEveryPageColour() {
        for (template in Layouts.all) for (color in listOf("#FFFFFF", "#111111", "#A6402E", "#F6E3A1")) {
            val page = arranged(template, TemplateEdits(background = color))
            assertEquals(color, page.background)
            assertNull(page.backgroundEnd)
            for ((before, after) in template.texts.zip(page.texts)) if (after.color != before.color) {
                assertTrue("${template.id}: only what could not be read changes", TemplatePage.contrast(before.color, color) < 2.4)
                assertTrue(template.id, TemplatePage.contrast(after.color, color) >= 3.0)
            }
        }
        val own = arranged(first, TemplateEdits(background = "#111111", info = InfoEdit(color = "#C8321F")))
        assertEquals("a colour of the user is only changed when nobody could read it", "#C8321F", own.info!!.color)
    }

    @Test
    fun aPageColourTakesTheBlurredPhotoAway_unlessItIsAskedFor() {
        val blurred = Layouts.all.first { it.backdrop != null }
        assertNull(arranged(blurred, TemplateEdits(background = "#FFFFFF")).backdrop)
        assertEquals(blurred.backdrop, arranged(blurred, TemplateEdits(background = "#FFFFFF", backdrop = true)).backdrop)
        assertEquals(0, arranged(first, TemplateEdits(backdrop = true)).backdrop)
        assertNull(arranged(blurred, TemplateEdits(backdrop = false)).backdrop)
    }

    @Test
    fun wordsOnThePaperOfAPhotoGoAlongWithIt() {
        val slot = TemplateSlot(300, 300, 200, 200, frame = SlotFrame("#FFFFFF", side = 10, bottom = 80))
        val template = Layouts.page(slot).copy(texts = listOf(TemplateText(300, 510, 200, 40, hint = "nama", size = 30, on = 0), TemplateText(0, 900, 200, 40, text = "Halo", size = 30)))
        val moved = TemplateEdits().with(0, SlotEdit(move = PageMove(x = 100f, y = -50f, size = 2f)))
        val words = TemplatePage.words(template, moved)
        val on = words.getValue(0)
        assertEquals("the photo and its words get twice as large around the middle of the photo", 400f + 100f, on.centerX, 1f)
        assertEquals(400f - 50f + 2f * (530f - 400f), on.centerY, 1f)
        assertEquals(60, on.size)
        assertEquals("other words stay", template.texts[1], words[1])
        val quarter = TemplatePage.words(template, TemplateEdits().with(0, SlotEdit(move = PageMove(turn = 90f)))).getValue(0)
        assertEquals(400f - 130f, quarter.centerX, 1f)
        assertEquals(400f, quarter.centerY, 1f)
        assertEquals(90f, quarter.rotation, 0f)
    }

    @Test
    fun thePhotoStandsUprightWhileTheCameraFillsIt() {
        val slot = TemplateSlot(300, 300, 200, 200, rotation = 12f, frame = SlotFrame("#FFFFFF", side = 10, bottom = 80))
        val template = Layouts.page(slot).copy(texts = listOf(TemplateText(300, 510, 200, 40, hint = "nama", size = 30, rotation = 12f, on = 0)))
        assertEquals(12f, TemplatePage.words(template, TemplateEdits()).getValue(0).rotation, 0f)
        assertEquals(0f, TemplatePage.words(template, TemplateEdits(), liveSlot = 0).getValue(0).rotation, 0f)
    }

    @Test
    fun hiddenWordsAreMissing_andOthersKeepTheirNumbers() {
        val template = Layouts.page(TemplateSlot(0, 0, 100, 100)).copy(texts = List(3) { TemplateText(0, 300 + it * 100, 200, 40, text = "$it", size = 30) })
        assertEquals(setOf(0, 2), TemplatePage.words(template, TemplateEdits().withText(1, TextEdit(hidden = true))).keys)
    }

    @Test
    fun newWordsStandInTheMiddleAndCanBeReadThere() {
        val white = Layouts.page(TemplateSlot(0, 0, 100, 100))
        val words = TemplatePage.newWords(white, TemplateEdits(), "halo")
        assertEquals(500f, words.centerX, 1f)
        assertEquals(500f, words.centerY, 1f)
        assertEquals(TemplatePage.DARK_INK, words.color)
        assertEquals(TemplatePage.LIGHT_INK, TemplatePage.newWords(white.copy(background = "#101010"), TemplateEdits(), "halo").color)
        assertEquals("on a photo", TemplatePage.LIGHT_INK, TemplatePage.newWords(Layouts.page(TemplateSlot(0, 0, 1000, 1000)), TemplateEdits(), "halo").color)
    }

    @Test
    fun aFingerFindsWordsBeforeTheEquipmentBeforeThePhotos() {
        val template = Layouts.page(TemplateSlot(100, 100, 800, 800)).copy(
            texts = listOf(TemplateText(200, 200, 200, 50, hint = "judul")),
            info = TemplateInfo(200, 240, 400, 50),
        )
        fun at(x: Float, y: Float) = TemplatePage.pickAt(template, TemplateEdits(), x, y)
        assertEquals(PagePick.Words(0), at(300f, 225f))
        assertEquals(PagePick.Info, at(550f, 270f))
        assertEquals(PagePick.Photo(0), at(700f, 700f))
        assertNull(at(20f, 20f))
        assertEquals("a finger a little beside", PagePick.Words(0), at(190f, 225f))
    }

    @Test
    fun contrastIsCountedAsUsual() {
        assertEquals(21.0, TemplatePage.contrast("#000000", "#FFFFFF"), 0.01)
        assertEquals(1.0, TemplatePage.contrast("#336699", "#336699"), 1e-9)
        assertTrue(abs(TemplatePage.contrast("#FFFFFF", "#777777") - 4.48) < 0.02)
        assertEquals(TemplatePage.DARK_INK, TemplatePage.inkOn("#F6E3A1"))
        assertEquals(TemplatePage.LIGHT_INK, TemplatePage.inkOn("#23443A"))
    }
}
