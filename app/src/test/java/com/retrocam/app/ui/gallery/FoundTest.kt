package com.retrocam.app.ui.gallery

import com.retrocam.app.storage.GalleryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoundTest {

    private fun entry(id: Long) = GalleryEntry(mediaId = id, isVideo = false, addedSeconds = id, changedSeconds = id)

    @Test
    fun everyPhotoHasItsPlaceBelowTheTitles() {
        val found = Found(sure = listOf(entry(9), entry(7)), maybe = listOf(entry(8)))
        assertEquals(listOf(1, 2, 4), found.all.map { found.placeOf(it.mediaId) })
        assertNull(found.placeOf(1))
        assertEquals("without anything sure there is only one title", 1, Found(maybe = listOf(entry(8))).placeOf(8))
    }

    @Test
    fun aDeletedPhotoLeavesBothParts() {
        val found = Found(sure = listOf(entry(9), entry(7)), maybe = listOf(entry(8)))
        // Its file may have been written anew since it was found.
        assertEquals(listOf(9L, 8L), found.without(entry(7).copy(changedSeconds = 70)).all.map { it.mediaId })
        assertEquals(listOf(9L, 7L), found.without(entry(8)).all.map { it.mediaId })
    }

    @Test
    fun theWaitIsToldInWords() {
        assertEquals(Learning("Membaca isi foto, 1 dari 140", 0f), Learning.of("Membaca isi foto", 0, 140))
        assertEquals(Learning("Membaca isi foto, 71 dari 140, sekitar 2 menit", 0.5f), Learning.of("Membaca isi foto", 70, 140, "sekitar 2 menit"))
    }
}
