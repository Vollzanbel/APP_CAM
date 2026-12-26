package com.retrocam.app.recipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboSearchTest {

    private val search = ComboSearch(appCatalog)

    @Test
    fun `nothing typed finds everything in its order`() {
        assertEquals(appCatalog.combos, search.find("  "))
    }

    @Test
    fun `a package is found by what it is for and by its equipment`() {
        for (combo in appCatalog.combos) {
            assertTrue(combo.id, combo in search.find(combo.displayName))
            assertTrue(combo.id, combo in search.find(combo.subjects.first()))
            assertTrue(combo.id, combo in search.find(CameraNames.short(appCatalog.cameras.first { it.id == combo.cameraId })))
        }
        val night = search.find("nikon malam")
        assertTrue(night.isNotEmpty())
        for (combo in night) assertTrue(combo.id, CameraNames.brand(appCatalog.cameras.first { it.id == combo.cameraId }) == "Nikon")
    }

    @Test
    fun `the name counts most`() {
        val first = appCatalog.combos.last()
        assertEquals(first, search.find(first.displayName.uppercase()).first())
        assertEquals(emptyList<ComboSpec>(), search.find("tidakadayangbegini"))
    }

    @Test
    fun `the line under a package names its three parts`() {
        val combo = appCatalog.combos.first()
        val line = GearWords(appCatalog).line(combo.look)
        assertEquals(3, line.split(" \u00B7 ").size)
        assertEquals("", GearWords(appCatalog).line(LookIds("gone", "gone", "gone")))
    }
}
