package com.retrocam.app.recipe

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboCatalogTest {

    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
    private val combosRaw = File(assets, ComboCatalog.PATH).readText()

    private fun load(combos: String): RecipeCatalog {
        fun raw(folder: String): Map<String, String> = File(assets, folder).listFiles().orEmpty()
            .filter { it.extension == "json" }
            .associate { "$folder/${it.name}" to it.readText() }
        return RecipeCatalogLoader.loadFromRaw(
            raw("cameras"), raw("lenses"), raw("films"), raw("archetypes"), combosRaw = combos,
        )
    }

    @Test
    fun everyShippedComboLoadsAndIsDifferent() {
        val catalog = load(combosRaw)
        assertTrue(catalog.loadErrors.toString(), catalog.loadErrors.isEmpty())
        assertEquals(16, catalog.combos.size)
        assertEquals(16, catalog.combos.map { it.displayName }.toSet().size)
        assertEquals(16, catalog.combos.map { Triple(it.cameraId, it.lensId, it.filmId) }.toSet().size)
    }

    @Test
    fun textsAreShortAndProfessional() {
        for (combo in load(combosRaw).combos) {
            assertTrue(combo.id, combo.displayName.length <= 22)
            assertTrue(combo.id, combo.suitedFor.length <= 52)
            assertTrue(combo.id, combo.tip.endsWith("."))
            val text = "${combo.displayName} ${combo.suitedFor} ${combo.tip}".lowercase()
            for (word in listOf("mainan", "lofi", "lo-fi", "murahan")) assertFalse(combo.id, word in text)
        }
    }

    @Test
    fun aComboWithAMissingPartIsSkippedAndReported() {
        val catalog = load(combosRaw.replaceFirst("film_linen_400", "film_tidak_ada"))
        assertEquals(15, catalog.combos.size)
        assertEquals(1, catalog.loadErrors.size)
        assertTrue(catalog.loadErrors.single().message.contains("film_tidak_ada"))
        assertEquals(1, load("{ rusak").loadErrors.size)
    }

    @Test
    fun matches_needsAllThreeParts() {
        val combo = load(combosRaw).combos.first()
        assertTrue(combo.matches(combo.cameraId, combo.lensId, combo.filmId))
        assertFalse(combo.matches(combo.cameraId, combo.lensId, "film_netral"))
    }
}
