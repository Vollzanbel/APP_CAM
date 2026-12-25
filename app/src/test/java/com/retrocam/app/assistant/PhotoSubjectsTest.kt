package com.retrocam.app.assistant

import com.retrocam.app.recipe.StyleGoal
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoSubjectsTest {

    private val raw = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        .resolve(SubjectCatalog.PATH).readText()
    private val catalog = SubjectCatalog.parse(raw)

    private fun find(vararg labels: Pair<String, Float>) = catalog.find(labels.map { PhotoLabel(it.first, it.second) })

    @Test
    fun namesBecomeSubjects_theClearestFirst() {
        val found = find("Room" to 0.6f, "Toy" to 0.9f, "Superhero" to 0.7f, "Cool" to 0.99f)
        assertEquals(listOf("toy", "room"), found.map { it.subject.id })
        assertEquals("the best name counts, not the last one", 0.9f, found.first().confidence, 1e-6f)
        assertEquals(90, found.first().percent)
    }

    @Test
    fun guessesAndUnknownNamesAreLeftOut() {
        assertTrue(find("Beach" to 0.35f, "Fun" to 0.95f).isEmpty())
        assertTrue(find().isEmpty())
    }

    @Test
    fun namesWithTwoMeanings_followWhatElseIsThere() {
        // Names and numbers as the recognition gave them for a cat, a bookshop, and a shop with figures.
        val cat = find("Cat" to 1f, "Pet" to 0.97f, "Ear" to 0.80f, "Eyelash" to 0.72f, "Fur" to 0.68f)
        assertEquals(listOf("animal"), cat.map { it.subject.id })
        val bookshop = find("Building" to 0.82f, "Shelf" to 0.77f, "Food" to 0.56f, "Toy" to 0.52f, "Room" to 0.35f)
        assertEquals("room", bookshop.first().subject.id)
        assertTrue(bookshop.none { it.subject.id == "city" })
        val figures = find("Product" to 0.87f, "Building" to 0.71f, "Toy" to 0.69f, "Food" to 0.58f)
        assertEquals("toy", figures.first().subject.id)

        assertEquals("a real person next to a cat stays", listOf("animal", "person"), find("Cat" to 0.95f, "Smile" to 0.8f, "Ear" to 0.9f).map { it.subject.id })
        assertEquals("ears alone still mean a person", listOf("person"), find("Ear" to 0.8f).map { it.subject.id })
        assertEquals("a faint chair does not turn a street into a room", "city", find("Building" to 0.95f, "Chair" to 0.55f).first().subject.id)
    }

    @Test
    fun contentPurposesAllHaveASubject() {
        val covered = catalog.subjects.flatMap { it.goals.keys }.toSet()
        val measured = setOf(StyleGoal.MONOCHROME, StyleGoal.RETRO)
        assertEquals(StyleGoal.entries.toSet() - measured, covered - measured)
    }

    @Test
    fun brokenFilesAreRefused() {
        val twice = """{"schemaVersion":1,"subjects":[
            {"id":"a","name":"A","goals":{"food":1},"labels":{"Cup":1}},
            {"id":"b","name":"B","goals":{"food":1},"labels":{"Cup":1}}]}"""
        assertTrue(runCatching { SubjectCatalog.parse(twice) }.isFailure)
        assertTrue(runCatching { SubjectCatalog.parse(raw.replaceFirst("[\"room\", \"toy\"]", "[\"kamar\"]")) }.isFailure)
        assertTrue(runCatching { SubjectCatalog.parse(raw.replaceFirst("\"schemaVersion\": 1", "\"schemaVersion\": 9")) }.isFailure)
    }

    @Test
    fun pace_describesTheTimeLeft() {
        val pace = WorkPace()
        assertNull(pace.remaining(5))
        assertEquals(0L, pace.breakMillis)
        pace.record(400)
        pace.record(600)
        assertEquals(7, pace.seconds(13))
        assertEquals("sekitar 7 detik", pace.remaining(13))
        assertNull(pace.remaining(0))
        assertEquals(125L, pace.breakMillis)
        pace.record(20_000)
        assertEquals("a slow phone still gets short breaks", 250L, pace.breakMillis)
        assertEquals("sekitar 2 menit", WorkPace.describe(110))
    }
}
