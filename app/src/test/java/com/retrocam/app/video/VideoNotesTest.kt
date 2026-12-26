package com.retrocam.app.video

import com.retrocam.app.storage.RecipeExifMetadata
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoNotesTest {

    private val notes = VideoNotes(
        look = RecipeExifMetadata(cameraId = "kamera_a", lensId = "lensa_b", filmId = "film_c", recipeVersion = "c1.l1.f1"),
        order = VideoOrder(rate = 24, shape = VideoShape.SCOPE),
        theme = "sinematik",
    )

    private fun box(name: String, content: ByteArray): ByteArray =
        ByteBuffer.allocate(8 + content.size).putInt(8 + content.size).put(name.toByteArray()).put(content).array()

    private fun <T> file(content: ByteArray, work: (RandomAccessFile) -> T): T {
        val file = File.createTempFile("notes", ".mp4")
        try {
            file.writeBytes(content)
            return RandomAccessFile(file, "rw").use(work)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `notes behind a video are found again and the video stays untouched`() {
        val video = box("ftyp", ByteArray(12)) + box("mdat", ByteArray(5_000) { it.toByte() }) + box("moov", ByteArray(300))
        file(video) { file ->
            VideoNotes.append(file.channel, notes)
            assertEquals(notes, VideoNotes.read(file.channel))
            val start = ByteArray(video.size)
            file.seek(0)
            file.readFully(start)
            assertArrayEquals(video, start)
        }
    }

    @Test
    fun `a long box with its length in eight bytes is passed over`() {
        val content = ByteArray(100)
        val long = ByteBuffer.allocate(16 + content.size).putInt(1).put("mdat".toByteArray()).putLong(16L + content.size).put(content).array()
        file(box("ftyp", ByteArray(4)) + long) { file ->
            VideoNotes.append(file.channel, notes)
            assertEquals(notes, VideoNotes.read(file.channel))
        }
    }

    @Test
    fun `the free boxes of others and broken files give no notes`() {
        assertNull(file(box("ftyp", ByteArray(8)) + box("uuid", ByteArray(40))) { VideoNotes.read(it.channel) })
        assertNull(file(ByteArray(0)) { VideoNotes.read(it.channel) })
        assertNull(file(ByteArray(64)) { VideoNotes.read(it.channel) })
        assertNull(file(box("mdat", ByteArray(50)).copyOf(20)) { VideoNotes.read(it.channel) })
        val broken = VideoNotes(theme = "x").box().also { it[it.size - 1] = 0 }
        assertNull(file(broken) { VideoNotes.read(it.channel) })
    }

    @Test
    fun `values of a later version do not get in the way`() {
        val box = notes.box()
        val text = String(box, 24, box.size - 24).replace("\"1080\"", "\"9000\"").replace("{\"look\"", "{\"new\":5,\"look\"").toByteArray()
        val later = ByteBuffer.allocate(24 + text.size).put(box, 0, 24).putInt(0, 24 + text.size).also { it.position(24) }.put(text).array()
        assertEquals("sinematik", file(later) { VideoNotes.read(it.channel) }?.theme)
    }
}
