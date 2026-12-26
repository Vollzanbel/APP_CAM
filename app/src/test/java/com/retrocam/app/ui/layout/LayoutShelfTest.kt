package com.retrocam.app.ui.layout

import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateGroup
import com.retrocam.app.template.TemplateSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun theLayoutUsedLastComesFirst() {
        val shelf = LayoutShelf(templates, LayoutMemory(layouts = listOf("gone", "a4", "b2", "a2")))
        assertEquals("b2", shelf.startFor(2)?.id)
        assertEquals("a1", shelf.startFor(1)?.id)
    }
}
