package com.retrocam.app.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutWorkTest {

    private fun page(places: Int, id: String = "$places") = Layouts.page(*Array(places) { TemplateSlot(100 * it, 0, 90, 90) }).copy(id = id)
    private fun work(places: Int, vararg photos: String) = LayoutWork<String>(page(places)).filled(photos.toList())

    @Test
    fun photosGoIntoTheEmptyPlacesInOrder() {
        val work = LayoutWork<String>(page(4)).with(1, "x").filled(listOf("a", "b"))
        assertEquals(mapOf(0 to "a", 1 to "x", 2 to "b"), work.photos)
        assertEquals(listOf(3), work.empty)
    }

    @Test
    fun theFirstPhotoGoesWhereTheUserPointed() {
        assertEquals(mapOf(0 to "b", 2 to "a"), LayoutWork<String>(page(3)).filled(listOf("a", "b"), at = 2).photos)
        assertEquals("also in place of another one", mapOf(0 to "a", 1 to "neu"), work(2, "a", "b").filled(listOf("neu"), at = 1).photos)
    }

    @Test
    fun photosWithoutAPlaceWaitForALargerLayout() {
        val work = work(2, "a", "b", "c", "d")
        assertEquals(mapOf(0 to "a", 1 to "b"), work.shown)
        assertEquals(2, work.waiting)
        val more = work.on(page(3))
        assertEquals(listOf("a", "b", "c"), more.shown.toSortedMap().values.toList())
        assertEquals(1, more.waiting)
        assertEquals("nothing gets lost on the way", setOf("a", "b", "c", "d"), more.on(page(1)).on(page(5)).photos.values.toSet())
    }

    @Test
    fun goingToASmallerLayoutAndBackKeepsTheOrder() {
        val four = work(4, "a", "b", "c", "d")
        val back = four.on(page(2)).on(page(4))
        assertEquals(four.photos, back.photos)
    }

    @Test
    fun aSinglePhotoNeverHidesBehindTheLastPlace() {
        val work = LayoutWork<String>(page(3)).with(2, "a").on(page(1))
        assertEquals(mapOf(0 to "a"), work.photos)
    }

    @Test
    fun theWayAPhotoIsPrintedGoesAlongWithIt() {
        val work = work(3, "a", "b", "c").let { it.copy(edits = it.edits.with(2, SlotEdit(tone = SlotTone.MONO, zoom = 2f))) }
        val single = work.copy(photos = work.photos - 0 - 1).on(page(1))
        assertEquals(mapOf(0 to "c"), single.photos)
        assertEquals(SlotEdit(tone = SlotTone.MONO), single.edits.of(0))
    }

    @Test
    fun twoPhotosChangePlaces_andTheirFramesStay() {
        val work = work(3, "a", "b").let {
            it.copy(edits = it.edits.with(0, SlotEdit(tone = SlotTone.SEPIA, zoom = 2f, move = PageMove(x = 5f))).with(1, SlotEdit(move = PageMove(x = 9f))))
        }
        val swapped = work.swapped(0, 1)
        assertEquals(mapOf(0 to "b", 1 to "a"), swapped.photos)
        assertEquals(SlotEdit(move = PageMove(x = 5f)), swapped.edits.of(0))
        assertEquals(SlotEdit(tone = SlotTone.SEPIA, move = PageMove(x = 9f)), swapped.edits.of(1))
        assertEquals("into an empty place", mapOf(1 to "b", 2 to "a"), work.swapped(0, 2).photos)
        assertSame(work, work.swapped(0, 0))
        assertSame("nothing to move", work, LayoutWork<String>(page(3)).let { empty -> if (empty.swapped(1, 2) === empty) work else empty })
    }

    @Test
    fun theSameLayoutIsReadyForTheNextPhotos() {
        val next = work(2, "a", "b").let { it.copy(edits = it.edits.copy(background = "#000000")) }.forNext()
        assertTrue(next.photos.isEmpty())
        assertEquals("#000000", next.edits.background)
        assertEquals("2", next.template.id)
    }
}
