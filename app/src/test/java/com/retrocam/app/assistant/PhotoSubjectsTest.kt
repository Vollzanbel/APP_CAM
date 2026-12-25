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
    fun thingsAreNamedInIndonesian() {
        for (subject in catalog.subjects) assertEquals(subject.id, subject.labels.keys, subject.words.keys)
        val things = catalog.things(listOf(PhotoLabel("Car", 0.9f), PhotoLabel("Sneakers", 0.8f), PhotoLabel("Shoe", 0.7f), PhotoLabel("Bag", 0.4f)))
        assertEquals("the same word appears once, a guess not at all", listOf("Mobil", "Sepatu"), things.map { it.word })
        assertEquals(80, things[1].percent)
        val cat = catalog.things(listOf(PhotoLabel("Cat", 1f), PhotoLabel("Ear", 0.8f), PhotoLabel("Eyelash", 0.72f)))
        assertEquals("the ears of the cat are not a person", listOf("Kucing"), cat.map { it.word })
    }

    @Test
    fun steadyLabels_doNotFlicker() {
        val steady = SteadyLabels()
        assertEquals("the first picture counts in full", 0.9f, steady.add(listOf(PhotoLabel("Cat", 0.9f))).single().confidence, 1e-6f)
        assertEquals("missing once is not gone", 0.36f, steady.add(emptyList()).single().confidence, 1e-4f)
        assertTrue("gone after a while", steady.add(emptyList()).isEmpty())
    }

    @Test
    fun tally_countsWhatTheUserSaid() {
        var tally = AccuracyTally().add("Hewan", true).add("Hewan", false).add("Ruangan", true)
        assertEquals(67, tally.percent)
        assertNull("one mistake says nothing yet", tally.weakest)
        tally = tally.add("Hewan", false)
        assertEquals("Hewan", tally.weakest)
        assertEquals("changing the mind leaves no trace", tally, tally.add("Kota", false).remove("Kota", false))
        assertEquals(0, AccuracyTally().remove("Kota", true).total)
    }

    @Test
    fun contentPurposesAllHaveASubject() {
        val covered = catalog.subjects.flatMap { it.goals.keys }.toSet()
        val measured = setOf(StyleGoal.MONOCHROME, StyleGoal.RETRO)
        assertEquals(StyleGoal.entries.toSet() - measured, covered - measured)
    }

    @Test
    fun brokenFilesAreRefused() {
        val twice = """{"schemaVersion":2,"subjects":[
            {"id":"a","name":"A","goals":{"food":1},"labels":{"Cup":1}},
            {"id":"b","name":"B","goals":{"food":1},"labels":{"Cup":1}}]}"""
        assertTrue(runCatching { SubjectCatalog.parse(twice) }.isFailure)
        assertTrue(runCatching { SubjectCatalog.parse(raw.replaceFirst("[\"room\", \"toy\"]", "[\"kamar\"]")) }.isFailure)
        assertTrue(runCatching { SubjectCatalog.parse(raw.replaceFirst("\"schemaVersion\": 2", "\"schemaVersion\": 9")) }.isFailure)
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
