package com.retrocam.app.search

import com.retrocam.app.recipe.LookIds
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32

/**
 * Keeps the [PhotoNote]s in one file. A new note is added at the end, and the last one about a photo counts.
 * Everything in it can be found out again, so a file that cannot be used is simply begun anew.
 */
class NoteLog(private val file: File, model: String) {

    /** Another [model] knows other things in another order, so its notes are of no use. */
    private val head = "RetroCam notes 1 $model\n".toByteArray()

    /** The notes about all photos that are still there. */
    fun load(exists: (Long) -> Boolean): Map<Long, PhotoNote> {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return emptyMap()
        if (bytes.size < head.size || !bytes.copyOf(head.size).contentEquals(head)) {
            file.delete()
            return emptyMap()
        }
        val rest = ByteBuffer.wrap(bytes)
        rest.position(head.size)
        val all = generateSequence { next(rest) }.toList()
        val kept = all.associateBy { it.mediaId }.filterKeys(exists)
        if (rest.hasRemaining() || all.size > kept.size * 2 + SPARE) runCatching { replace(kept.values) }
        return kept
    }

    /** Null at the end, and where the phone was switched off in the middle of a note. */
    private fun next(rest: ByteBuffer): PhotoNote? {
        if (rest.remaining() < FRAME) return null
        rest.mark()
        val length = rest.getInt()
        val sum = rest.getInt()
        if (length !in 1..rest.remaining() || sumOf(rest.array(), rest.position(), length) != sum) {
            rest.reset()
            return null
        }
        val note = read(DataInputStream(ByteArrayInputStream(rest.array(), rest.position(), length)))
        rest.position(rest.position() + length)
        return note
    }

    fun add(note: PhotoNote) {
        file.parentFile?.mkdirs()
        if (file.exists()) file.appendBytes(record(note)) else file.writeBytes(head + record(note))
    }

    /** Written beside it first, so that an interruption never leaves half a file. */
    private fun replace(notes: Collection<PhotoNote>) {
        val fresh = File(file.path + ".new")
        fresh.outputStream().buffered().use { out ->
            out.write(head)
            for (note in notes) out.write(record(note))
        }
        Files.move(fresh.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    private fun record(note: PhotoNote): ByteArray {
        val body = ByteArrayOutputStream().also { write(note, DataOutputStream(it)) }.toByteArray()
        return ByteBuffer.allocate(FRAME + body.size).putInt(body.size).putInt(sumOf(body, 0, body.size)).put(body).array()
    }

    private fun sumOf(bytes: ByteArray, start: Int, length: Int): Int = CRC32().apply { update(bytes, start, length) }.value.toInt()

    private fun write(note: PhotoNote, out: DataOutputStream) {
        out.writeLong(note.mediaId)
        out.writeLong(note.changedSeconds)
        out.writeUTF(note.look?.encode().orEmpty())
        out.writeUTF(note.theme.orEmpty())
        out.writeByte(note.exposures)
        val sight = note.sight
        out.writeBoolean(sight != null)
        if (sight == null) return
        for (marks in listOf(sight.things, sight.groups, sight.areas, sight.colours)) {
            out.writeShort(marks.size)
            marks.places.forEach { out.writeShort(it.toInt()) }
            out.write(marks.sureness)
        }
        out.writeByte(sight.directions.size)
        for (direction in sight.directions) {
            out.writeShort(direction.size)
            out.write(direction)
        }
    }

    private fun read(from: DataInputStream): PhotoNote {
        fun bytes(size: Int) = ByteArray(size).also(from::readFully)
        fun marks(): Marks {
            val size = from.readUnsignedShort()
            return Marks(ShortArray(size) { from.readShort() }, bytes(size))
        }
        return PhotoNote(
            mediaId = from.readLong(),
            changedSeconds = from.readLong(),
            look = LookIds.decode(from.readUTF()),
            theme = from.readUTF().ifEmpty { null },
            exposures = from.readByte().toInt(),
            sight = if (from.readBoolean()) Sight(marks(), marks(), marks(), marks(), List(from.readByte().toInt()) { bytes(from.readUnsignedShort()) }) else null,
        )
    }

    private companion object {
        /** Length and checksum in front of every note. */
        const val FRAME = 8
        const val SPARE = 200
    }
}
