package com.retrocam.app.storage

import com.retrocam.app.camera.ShotInfo
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExifNotesTest {

    private val shot = ShotInfo(iso = 640, shutterNs = 250_000L, aperture = 1.79f, focalLength = 6.81f, focalLength35 = 24)
    private fun notes(shot: ShotInfo = this.shot, comment: String? = """{"cameraId":"canon","name":"Kaf\u00e9"}""") =
        ExifNotes("2026:12:26 14:05:09", "+07:00", shot, comment).segment()

    /** Reads the notes back the way other programs do; positions count from the letters MM. */
    private class Reader(segment: ByteArray) {
        val bytes: ByteBuffer = ByteBuffer.wrap(segment.copyOfRange(10, segment.size))

        class Entry(val type: Int, val count: Int, val at: Int)

        fun entries(start: Int): Map<Int, Entry> {
            val found = LinkedHashMap<Int, Entry>()
            for (place in 0 until bytes.getShort(start)) {
                val at = start + 2 + place * 12
                val type = bytes.getShort(at + 2).toInt()
                val count = bytes.getInt(at + 4)
                val size = count * mapOf(2 to 1, 3 to 2, 4 to 4, 5 to 8, 7 to 1).getValue(type)
                val data = if (size <= 4) at + 8 else bytes.getInt(at + 8)
                assertTrue("lies inside the notes", data + size <= bytes.capacity())
                assertEquals("starts at an even place", 0, data % 2)
                found[bytes.getShort(at).toInt() and 0xFFFF] = Entry(type, count, data)
            }
            assertEquals("the entries are in order", found.keys.sorted(), found.keys.toList())
            return found
        }

        fun text(entry: Entry) = String(bytes.array(), entry.at, entry.count)
        fun fraction(entry: Entry) = bytes.getInt(entry.at) to bytes.getInt(entry.at + 4)
        fun number(entry: Entry) = if (entry.type == 3) bytes.getShort(entry.at).toInt() else bytes.getInt(entry.at)
    }

    @Test
    fun otherProgramsFindEverything() {
        val segment = notes()
        assertEquals(0xFFE1.toShort(), ByteBuffer.wrap(segment).getShort(0))
        assertEquals("the length counts itself, but not the marker", segment.size - 2, ByteBuffer.wrap(segment).getShort(2).toInt() and 0xFFFF)
        assertEquals("Exif\u0000\u0000", String(segment, 4, 6))

        val reader = Reader(segment)
        assertEquals("MM", String(reader.bytes.array(), 0, 2))
        val main = reader.entries(reader.bytes.getInt(4))
        assertEquals("RetroCam\u0000", reader.text(main.getValue(0x0131)))
        assertEquals(1, reader.number(main.getValue(0x0112)))

        val details = reader.entries(reader.number(main.getValue(0x8769)))
        assertEquals("a very short time stays exact", 1 to 4_000, reader.fraction(details.getValue(0x829A)))
        assertEquals(179 to 100, reader.fraction(details.getValue(0x829D)))
        assertEquals(640, reader.number(details.getValue(0x8827)))
        assertEquals(681 to 100, reader.fraction(details.getValue(0x920A)))
        assertEquals(24, reader.number(details.getValue(0xA405)))
        assertEquals("2026:12:26 14:05:09\u0000", reader.text(details.getValue(0x9003)))
        assertEquals("+07:00\u0000", reader.text(details.getValue(0x9011)))
        val comment = reader.text(details.getValue(0x9286))
        assertTrue(comment.startsWith("ASCII\u0000\u0000\u0000{"))
        assertTrue("other letters are written with plain ones", "Kaf\\u00e9" in comment)
    }

    @Test
    fun theRecipeSurvives() {
        val recipe = RecipeExifMetadata(cameraId = "canon_ae1", lensId = "normal", filmId = "gold", recipeVersion = "c1")
        val reader = Reader(notes(comment = RecipeExifMetadata.encode(recipe)))
        val details = reader.entries(reader.number(reader.entries(8).getValue(0x8769)))
        assertEquals(recipe, RecipeExifMetadata.decode(reader.text(details.getValue(0x9286))))
    }

    @Test
    fun slowTimesAreWrittenInMilliseconds() {
        fun time(ns: Long): Pair<Int, Int> {
            val reader = Reader(notes(ShotInfo(shutterNs = ns)))
            return reader.fraction(reader.entries(reader.number(reader.entries(8).getValue(0x8769))).getValue(0x829A))
        }
        assertEquals(1 to 125, time(8_000_000L))
        assertEquals("a measured time that is not quite round", 1 to 60, time(16_649_000L))
        assertEquals(2_500 to 1_000, time(2_500_000_000L))
    }

    @Test
    fun unknownValuesAreNotInvented() {
        val reader = Reader(notes(ShotInfo(), comment = null))
        val details = reader.entries(reader.number(reader.entries(8).getValue(0x8769)))
        for (tag in listOf(0x829A, 0x829D, 0x8827, 0x920A, 0x9286, 0xA405)) assertFalse(tag in details)
        assertTrue("the date is always known", 0x9003 in details)
    }

    @Test
    fun theNotesSlipInBehindTheStartOfThePicture() {
        val picture = ByteArray(40) { it.toByte() }
        val notes = byteArrayOf(100, 101, 102)
        val wanted = picture.copyOfRange(0, 2) + notes + picture.copyOfRange(2, 40)
        for (portion in listOf(1, 2, 3, 16, 40)) {
            val file = ByteArrayOutputStream()
            NotesInserter(file, notes).use { out -> for (from in 0 until 40 step portion) out.write(picture, from, minOf(portion, 40 - from)) }
            assertArrayEquals("in portions of $portion", wanted, file.toByteArray())
        }
    }
}
