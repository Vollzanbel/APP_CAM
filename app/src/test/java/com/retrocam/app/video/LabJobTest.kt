package com.retrocam.app.video

import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.appCatalog
import com.retrocam.app.recipe.look
import com.retrocam.app.recipe.recipe
import com.retrocam.app.storage.RecipeExifMetadata
import com.retrocam.app.storage.recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LabJobTest {

    private val catalog = appCatalog
    private val combo = catalog.combos.first()
    private val look = RecipeExifMetadata.fromSpecs(
        catalog.cameras.first { it.id == combo.cameraId },
        catalog.lenses.first { it.id == combo.lensId },
        catalog.films.first { it.id == combo.filmId },
        LookStrength(all = 0.6f),
    )!!

    @Test
    fun `a job survives the end of the app`() {
        val job = LabJob(
            source = "file:///data/user/0/com.retrocam.app/files/developing/roll.mp4",
            work = LabOrder(
                order = VideoOrder(rate = 240, speed = 0.125f, shape = VideoShape.SCOPE, bars = true),
                heldUpright = false,
                heldDegrees = 90,
                mirror = true,
                fromUs = 1_000_000L,
                untilUs = 9_000_000L,
                sound = SoundSettings(gain = -6, lowCut = true),
                dateStamp = true,
                day = 261226,
                notes = VideoNotes(look = look, order = VideoOrder(rate = 240), theme = "gerak_lambat"),
            ),
            isRecording = true,
        )
        assertEquals(job, LabJob.decode(job.encode()))
        val short = LabJob("content://media/external/video/media/7", LabOrder(VideoOrder()), isRecording = false)
        assertEquals(short, LabJob.decode(short.encode()))
    }

    @Test
    fun `what is no job is not taken for one`() {
        for (text in listOf("", "{}", "{\"source\":\"a\"")) assertThrows(text, Exception::class.java) { LabJob.decode(text) }
    }

    @Test
    fun `the notes of a video lead to the look it was chosen with`() {
        val expected = catalog.recipe(combo.look, LookStrength(all = 0.6f))
        assertEquals(expected, look.recipe(catalog))
        assertNotEquals("the strength counts", catalog.recipe(combo.look), look.recipe(catalog))
        assertNull("equipment that has left the collection", look.copy(cameraId = "gone").recipe(catalog))
        assertNull(catalog.recipe(combo.look.copy(film = "gone")))
    }
}
