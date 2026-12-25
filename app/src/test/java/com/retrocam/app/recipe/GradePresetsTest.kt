package com.retrocam.app.recipe

import com.retrocam.app.storage.RecipeExifMetadata
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradePresetsTest {

    private val presets = GradePresets.parse(File("src/main/assets/${GradePresets.PATH}").readText())

    @Test
    fun `every preset of the app says what it is for and changes something`() {
        assertTrue(presets.size >= 20)
        assertEquals(presets.size, presets.map { it.id }.toSet().size)
        assertEquals(presets.size, presets.map { it.name }.toSet().size)
        for (preset in presets) {
            assertFalse(preset.id, preset.grade.isNeutral)
            assertTrue(preset.id, preset.about.length in 20..90 && preset.about.endsWith("."))
            assertTrue(preset.id, preset.name.length <= GradePresets.NAME_LENGTH)
        }
    }

    @Test
    fun `no value in the file was out of range`() {
        val raw = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .parseToJsonElement(File("src/main/assets/${GradePresets.PATH}").readText()).toString()
        for (preset in presets) assertEquals(preset.id, preset.grade, preset.grade.safe())
        assertTrue(Regex("-?[0-9]+\\.[0-9]+").findAll(raw).all { it.value.toFloat() in -1f..1f })
    }

    @Test
    fun `own presets are named kept and replaced`() {
        val first = GradePresets.with(emptyList(), "  ", ColorGrade(exposure = 0.2f))
        assertEquals("Warna 1", first.single().name)
        assertEquals("Warna 2", GradePresets.nextName(first))
        val second = GradePresets.with(first, "Kopi sore", ColorGrade(fade = 0.3f))
        val changed = GradePresets.with(second, "kopi sore", ColorGrade(fade = 0.6f))
        assertEquals(2, changed.size)
        assertEquals(0.6f, changed.last().grade.fade, 0f)
        assertEquals(changed, GradePresets.decode(GradePresets.encode(changed)))
        assertTrue(GradePresets.decode("rusak").isEmpty())
        assertTrue(GradePresets.decodeGrade(null).isNeutral)
        assertNull(GradePresets.encodeGrade(ColorGrade.NEUTRAL))
    }

    @Test
    fun `a photo remembers the colour work`() {
        val grade = presets.first().grade
        val metadata = RecipeExifMetadata(cameraId = "a", lensId = "b", filmId = "c", recipeVersion = "x", grade = grade)
        assertEquals(grade, RecipeExifMetadata.decode(RecipeExifMetadata.encode(metadata))?.grade)
        assertNull(RecipeExifMetadata.decode(RecipeExifMetadata.encode(metadata.copy(grade = null)))?.grade)
        val old = "{\"schemaVersion\":2,\"cameraId\":\"a\",\"lensId\":\"b\",\"filmId\":\"c\",\"recipeVersion\":\"x\"}"
        assertNull(RecipeExifMetadata.decode(old)?.grade)
    }
}
