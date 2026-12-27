package com.retrocam.app.ui.layout

import com.retrocam.app.template.PageFormat
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateGroup
import com.retrocam.app.template.TemplateSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutShelfTest {

    private fun layout(id: String, photos: Int) =
        PhotoTemplate(id, id, id, TemplateGroup.GRID, 1000, 1000, "#FFFFFF", slots = List(photos) { TemplateSlot(0, 0, 300, 300) })

    private val templates = listOf(layout("a2", 2), layout("a1", 1), layout("b2", 2), layout("a4", 4))

    @Test
    fun theMemoryStartsWithTheNewestAndStaysShort() {
        var kept = 0
        val memory = LayoutMemory { kept++ }
        for (i in 1..12) memory.used("l$i", listOf("tulisan $i", " ", ""))
        memory.used("l5", listOf(" tulisan 5 "))
        assertEquals("l5", memory.layouts.first())
        assertEquals("l12", memory.layouts[1])
        assertEquals(9, memory.layouts.size)
        assertEquals(memory.layouts.toSet().size, memory.layouts.size)
        assertEquals(listOf("tulisan 5", "tulisan 12"), memory.captions.take(2))
        assertEquals(12, memory.captions.size)
        assertEquals("written down every time", 13, kept)
    }

    @Test
    fun pickedPhotosFindALayoutWithEnoughPlaces() {
        val shelf = LayoutShelf(templates)
        assertEquals("a1", shelf.startFor(1)?.id)
        assertEquals("a2", shelf.startFor(2)?.id)
        assertEquals("one place stays empty", "a4", shelf.startFor(3)?.id)
        assertEquals("more than any layout has", "a4", shelf.startFor(9)?.id)
        assertNull(LayoutShelf(emptyList()).startFor(1))
    }

    @Test
    fun aLayoutOfTheUserGetsAName_andTakesThePlaceOfOneWithTheSame() {
        val saved = mutableListOf<List<String>>()
        val own = OwnLayoutShelf { layouts -> saved += layouts.map { it.displayName } }
        val a2 = templates.first()
        assertEquals("a2 saya", own.suggestedName(a2))
        val first = own.keep(a2, TemplateEdits(background = "#000000"), "  a2  saya ").template
        assertEquals("a2 saya", first.displayName)
        assertTrue(own.has(first))
        assertEquals("nothing is replaced by accident", "a2 saya 2", own.suggestedName(a2))
        assertEquals("one of the user's own keeps its name", "a2 saya", own.suggestedName(first))

        val second = own.keep(first, TemplateEdits(format = PageFormat.STORY), "A2 SAYA").template
        assertNotEquals("another page is another layout", first.id, second.id)
        assertEquals(listOf(second), own.layouts)
        val third = own.keep(a2, TemplateEdits(), " ").template
        assertEquals("without a name it gets a number", "Susunan 1", third.displayName)

        own.rename(third, "A2 saya")
        assertEquals("a name that is taken gets a number", listOf("A2 SAYA", "A2 saya 2"), own.layouts.map { it.displayName })
        assertEquals("the page itself stays", third.copy(displayName = "A2 saya 2"), own.layouts.last())
        own.remove(second)
        assertEquals(listOf("A2 saya 2"), own.layouts.map { it.displayName })
        assertEquals("every change is written down", listOf(listOf("a2 saya"), listOf("A2 SAYA"), listOf("A2 SAYA", "Susunan 1"), listOf("A2 SAYA", "A2 saya 2"), listOf("A2 saya 2")), saved)
    }

    @Test
    fun theLayoutsOfTheUserStandBeforeThoseOfTheApp() {
        val own = OwnLayoutShelf()
        val mine = own.keep(templates[0], TemplateEdits(), "Punyaku").template
        val shelf = LayoutShelf(templates, own = own)
        assertEquals(listOf("Punyaku", "a2", "a1", "b2", "a4"), shelf.templates.map { it.displayName })
        own.rename(mine, "Milikku")
        val renamed = LayoutShelf(templates, own = own)
        assertEquals("the page on the desk knows its new name", "Milikku", renamed.current(mine).displayName)
        own.remove(mine)
        val without = LayoutShelf(templates, own = own)
        assertEquals("one that was deleted can still be finished", mine, without.current(mine))
        assertEquals(listOf("Punyaku", "a2", "b2"), without.around(mine) { it.slots.size == 2 }.map { it.displayName })
        assertEquals(listOf("a2", "b2"), without.around(templates[0]) { it.slots.size == 2 }.map { it.displayName })
    }

    @Test
    fun theLayoutUsedLastComesFirst() {
        val shelf = LayoutShelf(templates, LayoutMemory(layouts = listOf("gone", "a4", "b2", "a2")))
        assertEquals("b2", shelf.startFor(2)?.id)
        assertEquals("a1", shelf.startFor(1)?.id)
    }
}
