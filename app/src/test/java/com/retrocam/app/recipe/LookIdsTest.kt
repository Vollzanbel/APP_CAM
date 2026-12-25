package com.retrocam.app.recipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookIdsTest {

    private val catalog = appCatalog

    @Test
    fun textFormGivesBackTheSameEquipment() {
        val ids = LookIds("holga_120n", "lens_plastic", "film_color")
        assertEquals(ids, LookIds.decode(ids.encode()))
    }

    @Test
    fun anythingIncompleteIsNoEquipment() {
        for (text in listOf(null, "", "a|b", "a||c", "a|b|c|d")) assertNull("$text", LookIds.decode(text))
        assertNull(LookIds.of("a", " ", "c"))
    }

    @Test
    fun everyPackageIsRecognizedByItsEquipment() {
        for (combo in catalog.combos) {
            assertEquals(combo.id, catalog.comboOf(combo.look)?.id)
            assertEquals(combo.look, catalog.available(combo.look))
        }
    }

    @Test
    fun equipmentThatNoLongerExistsIsReplaced() {
        val first = catalog.available(null)
        assertTrue(catalog.cameras.any { it.id == first.camera })
        val film = catalog.films.last().id
        assertEquals(first.copy(film = film), catalog.available(LookIds("gone", "gone", film)))
    }
}
