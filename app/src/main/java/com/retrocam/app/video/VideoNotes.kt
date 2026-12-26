package com.retrocam.app.video

import com.retrocam.app.storage.RecipeExifMetadata
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What is written in a video besides the picture and the sound: its look, and how it was recorded. */
@Serializable
data class VideoNotes(
    val version: Int = 1,
    val look: RecipeExifMetadata? = null,
    val order: VideoOrder? = null,
    /** The theme it was made with. */
    val theme: String? = null,
) {
    /**
     * An MP4 file is a row of boxes, each with its length and a name of four letters. One with the name "uuid" is free
     * for everybody; players pass over it. So the notes go to the very end of the finished file.
     */
    fun box(): ByteArray {
        val text = json.encodeToString(serializer(), this).toByteArray()
        return ByteBuffer.allocate(HEAD + ID_LENGTH + text.size)
            .putInt(HEAD + ID_LENGTH + text.size).putInt(FREE_BOX)
            .putLong(ID.mostSignificantBits).putLong(ID.leastSignificantBits)
            .put(text).array()
    }

    companion object {
        private const val HEAD = 8
        private const val ID_LENGTH = 16
        private const val LONGEST_TEXT = 1 shl 20
        private const val FREE_BOX = 0x75756964 // "uuid"
        private val ID = UUID.fromString("5a7e0c5a-51d3-4c0b-9d0e-3b1f0a6c2d17")

        private val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
        }

        /** Writes [notes] behind everything that is in the file already. */
        fun append(file: FileChannel, notes: VideoNotes) {
            file.position(file.size())
            val box = ByteBuffer.wrap(notes.box())
            while (box.hasRemaining()) file.write(box)
        }

        /** The notes of a video, or null for one without any. Reads no more than the heads of the boxes. */
        fun read(file: FileChannel): VideoNotes? = try {
            var at = 0L
            var found: VideoNotes? = null
            while (found == null && at + HEAD <= file.size()) {
                val head = file.bytes(at, HEAD)
                val length = when (val short = head.getInt().toLong() and 0xFFFFFFFFL) {
                    // Zero means until the end, and one that the real length follows in eight bytes.
                    0L -> file.size() - at
                    1L -> file.bytes(at + HEAD, 8).getLong()
                    else -> short
                }
                if (length < HEAD) break
                val text = length - HEAD - ID_LENGTH
                if (head.getInt() == FREE_BOX && text in 1..LONGEST_TEXT) {
                    val id = file.bytes(at + HEAD, ID_LENGTH)
                    if (UUID(id.getLong(), id.getLong()) == ID) found = parse(String(file.bytes(at + HEAD + ID_LENGTH, text.toInt()).array()))
                }
                at += length
            }
            found
        } catch (_: IOException) {
            null
        }

        private fun parse(text: String): VideoNotes? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()

        private fun FileChannel.bytes(at: Long, count: Int): ByteBuffer {
            val bytes = ByteBuffer.allocate(count)
            while (bytes.hasRemaining()) if (read(bytes, at + bytes.position()) < 0) throw IOException("The file ends too early")
            bytes.flip()
            return bytes
        }
    }
}
