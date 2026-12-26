package com.retrocam.app.recipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CameraPresentationTest {

    private val catalog: RecipeCatalog = run {
        val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        fun raw(folder: String): Map<String, String> = File(assets, folder).listFiles().orEmpty()
            .filter { it.extension == "json" }
            .associate { "$folder/${it.name}" to it.readText() }
        RecipeCatalogLoader.loadFromRaw(raw("cameras"), raw("lenses"), raw("films"), raw("archetypes"))
    }

    private fun named(displayName: String, brand: String): CameraSpec =
        catalog.cameras.first().copy(displayName = displayName, brand = brand)

    @Test
    fun short_dropsRegionalAliasesButKeepsSlashInsideAName() {
        assertEquals(
            "Canon IXY Digital 900 IS",
            CameraNames.short(named("Canon IXY Digital 900 IS / PowerShot SD800 IS / Digital IXUS 850 IS", "Canon")),
        )
        assertEquals("PowerShot SD1000", CameraNames.short(named("PowerShot SD1000 (Digital IXUS 70)", "Canon")))
        assertEquals("Hasselblad 500C/M", CameraNames.short(named("Hasselblad 500C/M", "Hasselblad")))
    }

    @Test
    fun model_dropsTheBrandUnlessOnlyANumberIsLeft() {
        assertEquals("AE-1", CameraNames.model(named("Canon AE-1", "Canon")))
        assertEquals("Pentax 67", CameraNames.model(named("Pentax 67", "Pentax")))
        assertEquals("T2", CameraNames.model(named("Contax T2", "Contax (Kyocera)")))
    }

    @Test
    fun everyCatalogCameraHasAUsableNameAndExactlyOneGroup() {
        assertEquals(CAMERA_COUNT, catalog.cameras.size)
        for (camera in catalog.cameras) {
            assertTrue(camera.id, CameraNames.short(camera).isNotBlank())
            assertTrue(camera.id, CameraNames.model(camera).any { it.isLetterOrDigit() })
            assertTrue(camera.id, CameraNames.brand(camera).isNotBlank())
            assertEquals(camera.id, 1, CameraGroup.entries.count { it.contains(camera) })
        }
    }

    @Test
    fun shortNamesStayUnique() {
        val duplicates = catalog.cameras.groupBy(CameraNames::short).filterValues { it.size > 1 }
        assertEquals(emptySet<String>(), duplicates.keys)
    }

    @Test
    fun everyCameraHasADescriptionThatSetsItApart() {
        for (camera in catalog.cameras) {
            assertTrue(camera.id, CameraNotes.kind(camera).orEmpty().isNotBlank())
            assertTrue(camera.id, CameraNotes.traits(camera).isNotEmpty())
        }
        // The kinds alone would give only as many different texts as there are archetypes.
        assertTrue(catalog.cameras.map(CameraNotes::describe).distinct().size >= CAMERA_COUNT / 2)
    }

    @Test
    fun decade_readsTheCatalogTimes() {
        val camera = catalog.cameras.first()
        assertEquals("1990-an", CameraNotes.decade(camera.copy(era = "1990s")))
        assertEquals("1980-an", CameraNotes.decade(camera.copy(era = "1980s-present")))
        assertEquals(null, CameraNotes.decade(camera.copy(era = "unspecified")))
    }

    @Test
    fun everyGroupHasCameras() {
        for (group in CameraGroup.entries) {
            assertTrue(group.name, catalog.cameras.any(group::contains))
        }
    }

    @Test
    fun everyLensButTheNeutralOneSaysWhatItIsFor() {
        for (lens in catalog.lenses) {
            assertEquals(lens.id, lens.id == RecipeCatalogLoader.NEUTRAL_LENS_ID, lens.group == null)
        }
        for (group in LensGroup.entries) {
            assertTrue(group.name, catalog.lenses.count(group::contains) >= 3)
        }
        // The list goes through the groups one after the other, the camera's own lens first.
        val order = catalog.lenses.mapNotNull { it.group }
        assertEquals(order.sorted(), order)
        assertEquals(RecipeCatalogLoader.NEUTRAL_LENS_ID, catalog.lenses.first().id)
    }

    @Test
    fun everyFilmButTheNeutralOneHasExactlyOneGroup() {
        for (film in catalog.films) {
            val expected = if (film.id == RecipeCatalogLoader.NEUTRAL_FILM_ID) 0 else 1
            assertEquals(film.id, expected, FilmGroup.entries.count { it.contains(film) })
        }
        for (group in FilmGroup.entries) {
            assertTrue(group.name, catalog.films.any(group::contains))
        }
    }
}
