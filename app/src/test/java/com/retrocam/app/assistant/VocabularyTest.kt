package com.retrocam.app.assistant

import com.retrocam.app.recipe.StyleGoal
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VocabularyTest {

    private val vocabulary = Readings.vocabulary

    @Test
    fun wordsBelongToTheListsTheModelWasMadeFrom() {
        val lists = listOf(File("tools/ai"), File("../tools/ai")).first { it.isDirectory }
        val text = listOf("things.txt", "areas.txt").joinToString("") { lists.resolve(it).readText().replace("\r\n", "\n") }
        val sum = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals("make the model again after changing its lists", sum.take(16), vocabulary.words)
    }

    @Test
    fun manyThings_eachWithAWordOfItsOwn() {
        assertTrue(vocabulary.things.size > 900)
        assertTrue(vocabulary.things.all { it.word.isNotBlank() && it.word.first().isUpperCase() && it.word.length <= 28 })
        // What people asked for first.
        for (word in listOf("Air", "Tembok", "Langit", "Mobil", "Jalan raya", "Bangunan", "Makanan", "Kucing", "Motor", "Kopi")) Readings.placeOf(word)
        for (word in listOf("Langit", "Air", "Tembok", "Jalan", "Bangunan", "Benda")) assertTrue(word, vocabulary.areas.any { it.word == word })
    }

    @Test
    fun narrowWordsKnowTheirBroaderOnes() {
        val persian = Readings.placeOf("Kucing persia")
        assertEquals(listOf("Kucing", "Hewan"), vocabulary.above[persian].map { vocabulary.things[it].word })
    }

    @Test
    fun everyKindIsUsed_andEveryPurposeOfTheContentHasOne() {
        for (group in vocabulary.groups.indices) assertTrue(vocabulary.groups[group].id, vocabulary.things.any { it.group == group })
        val covered = vocabulary.groups.flatMap { it.goals.keys }.toSet()
        assertEquals("light and colour are measured", StyleGoal.entries.toSet() - StyleGoal.MONOCHROME - StyleGoal.RETRO, covered)
        assertTrue(vocabulary.groups.all { group -> group.goals.values.all { it > 0f && it <= 1f } })
    }

    @Test
    fun rulesOnlyNameKindsThatExist() {
        val ids = vocabulary.groups.map { it.id }.toSet()
        val used = AreaMap.WEIGHTS.keys + PictureReader.SEEN_CLOSER + PictureReader.THINGS_IN.keys + PictureReader.THINGS_IN.values.flatten()
        assertEquals(emptySet<String>(), used - ids)
        assertEquals(ids, SubjectKind.entries.map { it.id }.toSet())
        assertEquals(emptySet<String>(), PurposeGuess.SIGNS - vocabulary.things.map { it.word }.toSet())
    }

    @Test
    fun brokenFilesAreRefused() {
        fun refused(broken: String) = assertTrue(runCatching { Vocabulary.parse(broken) }.isFailure)
        refused(Readings.raw.replaceFirst("\"schemaVersion\": 1", "\"schemaVersion\": 9"))
        refused(Readings.raw.replaceFirst("\"word\": \"Kucing\"", "\"word\": \"Anjing\""))
        refused(Readings.raw.replaceFirst("\"id\": \"animal\"", "\"id\": \"person\""))
        val cat = Readings.placeOf("Kucing")
        val animal = vocabulary.things[Readings.placeOf("Hewan")]
        val line = "{\"word\": \"Hewan\", \"group\": ${animal.group}, \"broader\": -1"
        assertTrue(line in Readings.raw)
        refused(Readings.raw.replace(line, line.replace("-1", "$cat")))
    }
}
