package com.retrocam.app.recipe

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookIdsTest {

    private val catalog: RecipeCatalog by lazy {
        fun raw(folder: String) = File("src/main/assets/$folder").listFiles().orEmpty()
            .filter { it.extension == "json" }.associate { "$folder/${it.name}" to it.readText() }
        RecipeCatalogLoader.loadFromRaw(
            raw("cameras"), raw("lenses"), raw("films"), raw("archetypes"),
            File("src/main/assets/look_tag_map.json").readText(),
            File("src/main/assets/combos.json").readText(),
        )
    }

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
