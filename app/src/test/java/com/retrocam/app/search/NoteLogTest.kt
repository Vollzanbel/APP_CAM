package com.retrocam.app.search

import com.retrocam.app.assistant.Readings
import com.retrocam.app.recipe.LookIds
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NoteLogTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "deep/notes.bin") }
    private val look = LookIds("camera", "lens", "film")

    private fun note(id: Long, changed: Long = 5L) = PhotoNote(
        id, changed, look, "tema", 3,
        Gallery.sight("Kucing" to 0.9f, "Sofa" to 0.4f, colours = mapOf(ColourName.RED to 0.3f), direction = Readings.pointing(4), near = Readings.pointing(7)),
    )

    @Test
    fun everythingComesBackAsItWas() {
        assertTrue("nothing is there yet", NoteLog(file, "a").load { true }.isEmpty())
        NoteLog(file, "a").run {
            add(note(1))
            add(PhotoNote(2, 6L))
            add(PhotoNote(3, 7L, sight = Sight.NOTHING))
        }
        val notes = NoteLog(file, "a").load { true }
        assertEquals(setOf(1L, 2L, 3L), notes.keys)
        val first = notes.getValue(1)
        assertEquals(5L, first.changedSeconds)
        assertEquals(look, first.look)
        assertEquals("tema", first.theme)
        assertEquals(3, first.exposures)
        val sight = first.sight!!
        assertEquals(0.9f, sight.things[Readings.placeOf("Kucing")], 0.003f)
        assertEquals("a cat is an animal", 0.9f, sight.things[Readings.placeOf("Hewan")], 0.003f)
        assertEquals(0f, sight.things[Readings.placeOf("Anjing")], 0f)
        assertEquals(0.3f, sight.colours[ColourName.RED.ordinal], 0.003f)
        assertEquals(1, sight.areas.size)
        assertEquals("the whole picture and its main thing", 2, sight.directions.size)
        assertArrayEquals(note(1).sight!!.directions[1], sight.directions[1])
        val second = notes.getValue(2)
        assertNull("nobody has looked at it", second.sight)
        assertNull(second.look)
        assertNull(second.theme)
        assertEquals("it cannot be looked at", 0, notes.getValue(3).sight!!.directions.size)
    }

    @Test
    fun theLastNoteAboutAPhotoCounts_andOnlyPhotosThatAreStillThere() {
        val log = NoteLog(file, "a")
        log.add(note(1, changed = 5))
        log.add(note(2))
        log.add(note(1, changed = 9))
        val notes = log.load { it == 1L }
        assertEquals(setOf(1L), notes.keys)
        assertEquals(9L, notes.getValue(1).changedSeconds)
    }

    @Test
    fun anInterruptionCostsOnlyTheLastNote() {
        val log = NoteLog(file, "a")
        log.add(note(1))
        val whole = file.length()
        log.add(note(2))
        file.writeBytes(file.readBytes().copyOf((file.length() - 7).toInt()))
        assertEquals(setOf(1L), log.load { true }.keys)
        assertEquals("the broken end is gone", whole, file.length())
        log.add(note(3))
        assertEquals("and what comes later can be read", setOf(1L, 3L), log.load { true }.keys)
        assertFalse(File(file.path + ".new").exists())
    }

    @Test
    fun aDamagedNoteIsNotBelieved() {
        val log = NoteLog(file, "a")
        log.add(note(1))
        val whole = file.length().toInt()
        log.add(note(2))
        file.writeBytes(file.readBytes().also { it[whole + 40] = (it[whole + 40] + 1).toByte() })
        assertEquals(setOf(1L), log.load { true }.keys)
        file.writeText("something else")
        assertTrue(log.load { true }.isEmpty())
        assertFalse("a file that is not ours is begun anew", file.exists())
    }

    @Test
    fun anotherModelBeginsAnew() {
        NoteLog(file, "a").add(note(1))
        val other = NoteLog(file, "b")
        assertTrue(other.load { true }.isEmpty())
        other.add(note(2))
        assertEquals(setOf(2L), other.load { true }.keys)
        assertTrue(NoteLog(file, "a").load { true }.isEmpty())
    }

    @Test
    fun oldNotesDoNotPileUp() {
        val log = NoteLog(file, "a")
        repeat(260) { log.add(PhotoNote(1, it.toLong())) }
        val before = file.length()
        assertEquals(259L, log.load { true }.getValue(1).changedSeconds)
        assertTrue("$before to ${file.length()}", file.length() < before / 100)
        assertEquals(259L, log.load { true }.getValue(1).changedSeconds)
    }
}
