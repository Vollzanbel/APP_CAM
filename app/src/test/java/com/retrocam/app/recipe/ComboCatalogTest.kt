package com.retrocam.app.recipe

import com.retrocam.app.assistant.Readings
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
        assertEquals(COUNT, catalog.combos.size)
        assertEquals(COUNT, catalog.combos.map { it.displayName }.toSet().size)
        assertEquals("every package shows another camera", COUNT, catalog.combos.map { it.cameraId }.toSet().size)
    }

    @Test
    fun everyLensAndEveryFilmHasAPackage() {
        assertEquals(emptyList<String>(), appCatalog.lenses.map { it.id } - appCatalog.combos.map { it.lensId }.toSet())
        assertEquals(emptyList<String>(), appCatalog.films.map { it.id } - appCatalog.combos.map { it.filmId }.toSet())
    }

    @Test
    fun theGroupsStandInOrderAndNoneIsNearlyEmpty() {
        val groups = appCatalog.combos.map { it.group }
        assertEquals(groups.sortedBy { it.ordinal }, groups)
        for (group in ComboGroup.entries) assertTrue(group.label, groups.count { it == group } >= 5)
    }

    @Test
    fun textsAreShortAndProfessional() {
        for (combo in appCatalog.combos) {
            assertTrue(combo.id, combo.displayName.length <= 22)
            assertTrue(combo.id, combo.suitedFor.length <= 52 && !combo.suitedFor.endsWith("."))
            assertTrue(combo.id, combo.result.length <= 72 && combo.result.endsWith("."))
            assertTrue(combo.id, combo.steps.size in 2..3 && combo.steps.all { it.length <= 72 && it.endsWith(".") })
            assertTrue(combo.id, combo.avoid.let { it == null || it.length <= 46 && it.endsWith(".") })
            val text = (listOfNotNull(combo.displayName, combo.suitedFor, combo.result, combo.avoid) + combo.steps).joinToString(" ").lowercase()
            for (word in listOf("mainan", "lofi", "lo-fi", "murahan", "simulasi")) assertFalse(combo.id, word in text)
        }
    }

    /** A word the recognition does not know would never lead to the package. */
    @Test
    fun theRecognitionKnowsEverySubject() {
        val known = Readings.vocabulary.things.map { it.word }.toSet()
        for (combo in appCatalog.combos) {
            assertEquals(combo.id, emptyList<String>(), combo.subjects - known)
            assertTrue(combo.id, combo.subjects.size >= 2 && combo.subjects.distinct() == combo.subjects)
        }
    }

    @Test
    fun aComboWithAMissingPartIsSkippedAndReported() {
        val first = appCatalog.combos.first()
        val catalog = load(combosRaw.replaceFirst("\"${first.filmId}\"", "\"film_tidak_ada\""))
        assertEquals(COUNT - 1, catalog.combos.size)
        assertEquals(1, catalog.loadErrors.size)
        assertTrue(catalog.loadErrors.single().message.contains("film_tidak_ada"))
        assertEquals(1, load("{ rusak").loadErrors.size)
    }

    @Test
    fun settingsNoCameraHasAreReported() {
        val usual = ShootingSetup()
        assertEquals(null, usual.problem)
        for (setup in listOf(usual.copy(zoom = 0f), usual.copy(zoom = Float.NaN), usual.copy(light = 4f), usual.copy(timer = 5))) assertTrue("$setup", setup.problem != null)
    }

    @Test
    fun aPackageIsFoundByAllThreeParts() {
        for (combo in appCatalog.combos) assertEquals(combo.id, appCatalog.comboOf(combo.look)?.id)
        val first = appCatalog.combos.first()
        assertEquals(null, appCatalog.comboOf(first.look.copy(film = "gone")))
    }

    private companion object {
        const val COUNT = 131
    }
}
