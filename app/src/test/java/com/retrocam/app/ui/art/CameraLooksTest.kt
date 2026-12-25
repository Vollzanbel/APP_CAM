package com.retrocam.app.ui.art

import com.retrocam.app.recipe.RecipeCatalogLoader
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraLooksTest {

    @Test
    fun everyCameraHasItsOwnPicture() {
        fun raw(folder: String) = File("src/main/assets/$folder").listFiles().orEmpty()
            .filter { it.extension == "json" }.associate { "$folder/${it.name}" to it.readText() }
        val catalog = RecipeCatalogLoader.loadFromRaw(raw("cameras"), raw("lenses"), raw("films"), raw("archetypes"))
        val missing = catalog.cameras.map { it.id }.filterNot { it in CameraLooks.known }
        assertEquals("cameras drawn only by their type", emptyList<String>(), missing)
        assertEquals("pictures without a camera", emptyList<String>(), (CameraLooks.known - catalog.cameras.map { it.id }.toSet()).toList())
    }
}
