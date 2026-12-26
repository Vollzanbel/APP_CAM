package com.retrocam.app.assistant

import com.retrocam.app.recipe.StyleGoal
import com.retrocam.app.recipe.StyleGoal.INDOOR
import com.retrocam.app.recipe.StyleGoal.LANDSCAPE
import com.retrocam.app.recipe.StyleGoal.OBJECT
import com.retrocam.app.recipe.StyleGoal.PARTY
import com.retrocam.app.recipe.StyleGoal.PORTRAIT
import com.retrocam.app.recipe.StyleGoal.STREET
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the model said about real photos of Open Images, kept as numbers: how sure each kind is, and how much it covers. */
class PurposeGuessTest {

    private class Photo(val what: String, val purpose: StyleGoal, val brightness: Float, val kinds: String, val signs: String = "")

    private val photos = listOf(
        Photo("painted knights on a table", OBJECT, 0.63f, "person 91 4, animal 61 1, food 7 5, nature 33 4, vehicle 16 4, furniture 18 15, electronic 39 2, toy 99 0, clothing 51 3, art 86 0, tool 90 22, surface 43 31", "Wajah 48, Figur 82, Miniatur 65, Patung 32"),
        Photo("a life-size superhero in a shop", OBJECT, 0.48f, "person 98 17, animal 41 1, building 26 3, room 46 1, furniture 11 9, toy 99 0, clothing 98 21, text 62 0, art 94 0, tool 13 18, surface 35 20", "Wajah 87, Figur 71, Tokoh kartun 81, Pahlawan super 99, Patung 52"),
        Photo("a boy dressed up as a superhero", PORTRAIT, 0.18f, "person 99 56, animal 79 1, furniture 58 6, electronic 5 2, toy 99 0, clothing 99 10, tool 13 4, surface 50 18", "Wajah 99, Pahlawan super 99"),
        Photo("a model plane on the ground", OBJECT, 0.68f, "nature 6 18, water 1 2, sky 7 13, road 2 6, vehicle 98 26, furniture 8 2, toy 98 0, clothing 6 2, art 54 0, tool 13 6, surface 45 20", "Miniatur 86, Mobil mainan 84"),
        Photo("a motorcycle on a road, with its rider", STREET, 0.24f, "person 99 2, plant 65 9, nature 28 5, road 95 62, vehicle 99 10, clothing 92 0, sport 96 0, surface 40 8, light 59 0"),
        Photo("a waterfall between trees", LANDSCAPE, 0.37f, "plant 99 79, nature 99 9, water 95 10"),
        Photo("a clock tower before a wide sky", STREET, 0.68f, "sky 99 82, building 99 16, road 43 0, furniture 96 0, art 32 0, surface 43 1"),
        Photo("a beach with birds, a boat, and two people far away", LANDSCAPE, 0.64f, "person 98 1, animal 99 1, nature 82 13, water 99 41, sky 80 39, vehicle 99 3, clothing 33 0, sport 56 0"),
        Photo("a dog in the snow", OBJECT, 0.56f, "animal 99 27, plant 92 33, nature 91 35"),
        Photo("a mosquito on an arm", OBJECT, 0.78f, "person 53 7, animal 99 5, food 7 4, plant 6 11, nature 5 20, water 1 8, sky 6 5, furniture 2 17, clothing 9 4, surface 10 9, shot 99 0", "Jarak dekat 99"),
        Photo("a guitar on a window sill", OBJECT, 0.49f, "road 0 3, furniture 29 52, clothing 9 2, art 99 0, tool 20 2, surface 84 37"),
        Photo("a shoe on white", OBJECT, 0.93f, "person 6 16, food 6 2, nature 5 2, sky 5 19, furniture 6 9, clothing 95 23, tool 9 2, sport 16 2, surface 67 20"),
        Photo("a bedroom with a toy on the shelf", INDOOR, 0.76f, "building 62 0, room 98 0, furniture 99 41, toy 76 0, clothing 65 6, text 37 0, surface 76 51"),
        Photo("an empty restaurant with its lamps on", INDOOR, 0.31f, "food 34 0, plant 59 0, building 98 0, room 99 11, furniture 99 49, electronic 61 1, text 49 0, tool 86 2, surface 97 35, light 94 0, shot 43 0"),
        Photo("the shelves of a library", INDOOR, 0.37f, "building 95 2, room 99 4, furniture 99 11, electronic 6 2, text 81 0, tool 7 60, surface 43 16"),
        Photo("a Christmas tree in a room", PARTY, 0.51f, "food 23 6, plant 99 29, furniture 65 15, clothing 9 2, text 34 0, art 39 0, tool 6 2, event 99 0, surface 69 42, light 88 0"),
    )

    private fun read(photo: Photo): PictureReading {
        val kinds = photo.kinds.split(", ").map { it.split(' ') }
        val signs = photo.signs.split(", ").filter { it.isNotEmpty() }.associate { it.substringBeforeLast(' ') to it.substringAfterLast(' ').toInt() / 100f }
        return Readings.kinds(*kinds.map { it[0] to it[1].toInt() / 100f }.toTypedArray(), covers = kinds.associate { it[0] to it[2].toInt() / 100f }, signs = signs)
    }

    @Test
    fun realPhotos_getThePurposeAPersonWouldName() {
        for (photo in photos) {
            val goals = PurposeGuess.of(read(photo), photo.brightness)
            assertEquals("${photo.what}: $goals", photo.purpose, goals.maxBy { it.value }.key)
        }
    }

    @Test
    fun everyValueStaysInItsRange() {
        val everything = SubjectKind.entries.associate { it.id to 1f }
        for (brightness in listOf(0f, 0.4f, 1f)) for (reading in photos.map(::read) + Readings.kinds(*everything.toList().toTypedArray(), covers = everything)) {
            assertTrue(PurposeGuess.of(reading, brightness).values.all { it in 0f..1.05f })
        }
    }

    @Test
    fun nothingSeen_leavesThePurposeToLightAndColour() {
        assertTrue(PurposeGuess.of(Readings.kinds(covers = emptyMap()), 0.5f).values.all { it < 0.05f })
    }
}
