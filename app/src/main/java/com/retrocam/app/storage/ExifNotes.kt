package com.retrocam.app.storage

import com.retrocam.app.camera.ShotInfo
import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.TreeMap
import kotlin.math.roundToLong

/**
 * What is written into every photo besides the picture: when and how it was taken, and the recipe of its
 * look. Android's own class rounds short times (1/4000 becomes 1/5000) and copies the whole file once more,
 * so the notes are put together here and go out with the picture.
 */
class ExifNotes(
    /** Local time as "2026:12:26 14:05:09", the way EXIF wants it. */
    private val time: String,
    /** Distance of that time to the world time, like "+07:00". */
    private val offset: String,
    private val shot: ShotInfo = ShotInfo(),
    private val comment: String? = null,
) {

    /** The part of a JPEG file that carries the notes, with its marker and length. Belongs right behind the first two bytes. */
    fun segment(): ByteArray {
        val details = Directory().apply {
            shot.shutterNs?.takeIf { it > 0L }?.let { rational(EXPOSURE_TIME, time(it)) }
            shot.aperture?.takeIf { it > 0f }?.let { rational(F_NUMBER, tenths(it)) }
            shot.iso?.takeIf { it > 0 }?.let { short(ISO, it.coerceAtMost(65_535)) }
            bytes(VERSION, UNDEFINED, "0231".toByteArray())
            text(TIME_TAKEN, time)
            text(TIME_WRITTEN, time)
            text(OFFSET, offset)
            text(OFFSET_TAKEN, offset)
            shot.focalLength?.takeIf { it > 0f }?.let { rational(FOCAL_LENGTH, (it * 100f).roundToLong() to 100L) }
            comment?.let { bytes(USER_COMMENT, UNDEFINED, ASCII + plain(it).toByteArray()) }
            short(COLOUR_SPACE, 1)
            shot.focalLength35?.takeIf { it > 0 }?.let { short(FOCAL_LENGTH_35, it) }
        }
        val main = Directory().apply {
            short(ORIENTATION, 1)
            text(SOFTWARE, "RetroCam")
            text(TIME, time)
            long(DETAILS, 0L)
        }
        val start = 8L
        main.long(DETAILS, start + main.size)
        val tiff = ByteBuffer.allocate((start + main.size + details.size).toInt())
        tiff.put("MM".toByteArray()).putShort(42).putInt(start.toInt())
        main.write(tiff, start)
        details.write(tiff, start + main.size)

        val length = 2 + HEADER.size + tiff.capacity()
        require(length <= 0xFFFF) { "Catatan foto terlalu panjang" }
        return ByteBuffer.allocate(2 + length).putShort(0xFFE1.toShort()).putShort(length.toShort()).put(HEADER).put(tiff.array()).array()
    }

    /** One list of entries. Numbers have their most significant byte first. */
    private class Directory {
        private class Entry(val type: Int, val count: Int, val data: ByteArray)

        // The entries have to be in the order of their numbers.
        private val entries = TreeMap<Int, Entry>()

        val size: Long get() = 2L + entries.size * 12L + 4L + entries.values.sumOf { it.outside() }

        fun short(tag: Int, value: Int) = put(tag, SHORT, 1, ByteBuffer.allocate(2).putShort(value.toShort()))
        fun long(tag: Int, value: Long) = put(tag, LONG, 1, ByteBuffer.allocate(4).putInt(value.toInt()))
        fun rational(tag: Int, value: Pair<Long, Long>) = put(tag, RATIONAL, 1, ByteBuffer.allocate(8).putInt(value.first.toInt()).putInt(value.second.toInt()))
        fun text(tag: Int, value: String) = bytes(tag, TEXT, value.toByteArray(Charsets.US_ASCII) + 0)
        fun bytes(tag: Int, type: Int, value: ByteArray) = put(tag, type, value.size, ByteBuffer.wrap(value))

        private fun put(tag: Int, type: Int, count: Int, data: ByteBuffer) {
            entries[tag] = Entry(type, count, data.array())
        }

        /** Room behind the list for what does not fit into the four bytes of an entry; always even. */
        private fun Entry.outside(): Long = if (data.size <= 4) 0L else data.size + data.size % 2L

        fun write(into: ByteBuffer, start: Long) {
            var place = start + 2 + entries.size * 12 + 4
            into.putShort(entries.size.toShort())
            for ((tag, entry) in entries) {
                into.putShort(tag.toShort()).putShort(entry.type.toShort()).putInt(entry.count)
                if (entry.data.size <= 4) {
                    into.put(entry.data.copyOf(4))
                } else {
                    into.putInt(place.toInt())
                    place += entry.outside()
                }
            }
            into.putInt(0)
            for (entry in entries.values) if (entry.data.size > 4) into.put(entry.data.copyOf(entry.outside().toInt()))
        }
    }

    companion object {
        private const val TEXT = 2
        private const val SHORT = 3
        private const val LONG = 4
        private const val RATIONAL = 5
        private const val UNDEFINED = 7

        private const val ORIENTATION = 0x0112
        private const val SOFTWARE = 0x0131
        private const val TIME = 0x0132
        private const val DETAILS = 0x8769
        private const val EXPOSURE_TIME = 0x829A
        private const val F_NUMBER = 0x829D
        private const val ISO = 0x8827
        private const val VERSION = 0x9000
        private const val TIME_TAKEN = 0x9003
        private const val TIME_WRITTEN = 0x9004
        private const val OFFSET = 0x9010
        private const val OFFSET_TAKEN = 0x9011
        private const val FOCAL_LENGTH = 0x920A
        private const val USER_COMMENT = 0x9286
        private const val COLOUR_SPACE = 0xA001
        private const val FOCAL_LENGTH_35 = 0xA405

        private val HEADER = "Exif\u0000\u0000".toByteArray()
        private val ASCII = "ASCII\u0000\u0000\u0000".toByteArray()

        /** A time as photographers write it, one over something; from a third of a second on in milliseconds. */
        private fun time(ns: Long): Pair<Long, Long> =
            if (ns < 300_000_000L) 1L to (1e9 / ns).roundToLong().coerceAtLeast(1L) else (ns / 1e6).roundToLong() to 1_000L

        private fun tenths(value: Float): Pair<Long, Long> = (value * 100f).roundToLong() to 100L

        /** The comment is JSON, which can write every letter with plain ones. */
        private fun plain(text: String): String = buildString {
            for (letter in text) if (letter.code < 128) append(letter) else append("\\u%04x".format(letter.code))
        }
    }
}

/** Passes a JPEG file on and slips [notes] in behind its first two bytes. */
internal class NotesInserter(private val out: OutputStream, private val notes: ByteArray) : OutputStream() {
    private var passed = 0

    override fun write(value: Int) {
        out.write(value)
        if (++passed == JPEG_START) out.write(notes)
    }

    override fun write(bytes: ByteArray, from: Int, count: Int) {
        var at = from
        var left = count
        while (passed < JPEG_START && left > 0) {
            write(bytes[at++].toInt())
            left--
        }
        if (left > 0) out.write(bytes, at, left)
    }

    override fun flush() = out.flush()
    override fun close() = out.close()

    private companion object {
        const val JPEG_START = 2
    }
}
