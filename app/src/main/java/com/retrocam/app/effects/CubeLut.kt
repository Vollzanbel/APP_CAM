package com.retrocam.app.effects

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * A colour table as photo and film programs exchange it (.cube). [values] holds three numbers per
 * colour, with red changing fastest.
 */
class CubeLut(
    val title: String,
    val size: Int,
    private val values: FloatArray,
    private val low: FloatArray = floatArrayOf(0f, 0f, 0f),
    private val high: FloatArray = floatArrayOf(1f, 1f, 1f),
) {
    init {
        require(size in 2..MAX_SIZE && values.size == size * size * size * 3) { "Ukuran tabel warnanya tidak cocok" }
    }

    /** Replaces the three values of [rgb] by [amount] parts of what the table says. */
    fun mix(rgb: FloatArray, amount: Float) {
        if (amount <= 0f) return
        val r = place(rgb[0], 0)
        val g = place(rgb[1], 1)
        val b = place(rgb[2], 2)
        val r0 = r.toInt().coerceAtMost(size - 2)
        val g0 = g.toInt().coerceAtMost(size - 2)
        val b0 = b.toInt().coerceAtMost(size - 2)
        val fr = r - r0
        val fg = g - g0
        val fb = b - b0
        val start = ((b0 * size + g0) * size + r0) * 3
        val down = size * 3
        val deep = size * size * 3
        for (c in 0..2) {
            val at = start + c
            val near = line(at, fr) + (line(at + down, fr) - line(at, fr)) * fg
            val far = line(at + deep, fr) + (line(at + deep + down, fr) - line(at + deep, fr)) * fg
            rgb[c] += (near + (far - near) * fb - rgb[c]) * amount
        }
    }

    private fun line(at: Int, part: Float): Float = values[at] + (values[at + 3] - values[at]) * part

    private fun place(value: Float, channel: Int): Float =
        ((value - low[channel]) / (high[channel] - low[channel])).coerceIn(0f, 1f) * (size - 1)

    /** Own short form of the file: quick to read again. */
    fun write(output: OutputStream) = DataOutputStream(output.buffered()).run {
        writeInt(MARK)
        writeUTF(title)
        writeInt(size)
        (low + high).forEach(::writeFloat)
        values.forEach { writeShort(((it.coerceIn(-1f, 3f) + 1f) * 16383.75f).toInt()) }
        flush()
    }

    companion object {
        const val MAX_SIZE = 65
        private const val MARK = 0x52434C31
        private const val FROM_CURVES = 33

        fun read(input: InputStream): CubeLut = DataInputStream(input.buffered()).run {
            require(readInt() == MARK) { "Bukan tabel warna" }
            val title = readUTF()
            val size = readInt()
            require(size in 2..MAX_SIZE) { "Ukuran tabel warnanya tidak cocok" }
            val ends = FloatArray(6) { readFloat() }
            val values = FloatArray(size * size * size * 3) { readUnsignedShort() / 16383.75f - 1f }
            CubeLut(title, size, values, ends.copyOfRange(0, 3), ends.copyOfRange(3, 6))
        }

        /** Reads a .cube file; the message of an [IllegalArgumentException] says in plain words what is wrong with it. */
        fun parse(lines: Sequence<String>, fallbackTitle: String): CubeLut {
            var title = fallbackTitle
            var size = 0
            var curves = 0
            val low = floatArrayOf(0f, 0f, 0f)
            val high = floatArrayOf(1f, 1f, 1f)
            var values = FloatArray(0)
            var count = 0
            for (raw in lines) {
                val line = raw.trim().trimStart('\uFEFF')
                if (line.isEmpty() || line.startsWith("#")) continue
                val words = line.split(' ', '\t').filter { it.isNotEmpty() }
                when (words[0].uppercase()) {
                    "TITLE" -> title = line.substringAfter(words[0]).trim().trim('"').ifBlank { fallbackTitle }
                    "LUT_3D_SIZE" -> {
                        size = words.getOrNull(1)?.toIntOrNull() ?: 0
                        require(size in 2..MAX_SIZE) { "Tabel warna ini terlalu besar (paling besar $MAX_SIZE)" }
                        values = FloatArray(size * size * size * 3)
                    }
                    "LUT_1D_SIZE" -> {
                        curves = words.getOrNull(1)?.toIntOrNull() ?: 0
                        require(curves in 2..65536) { "Tabel warna ini tidak bisa dibaca" }
                        values = FloatArray(curves * 3)
                    }
                    "DOMAIN_MIN" -> ends(words, low)
                    "DOMAIN_MAX" -> ends(words, high)
                    "LUT_3D_INPUT_RANGE", "LUT_1D_INPUT_RANGE" -> {
                        val from = words.getOrNull(1)?.toFloatOrNull()
                        val to = words.getOrNull(2)?.toFloatOrNull()
                        if (from != null && to != null && to > from) {
                            low.fill(from)
                            high.fill(to)
                        }
                    }
                    else -> {
                        val numbers = words.mapNotNull { it.toFloatOrNull() }
                        if (numbers.size < 3 || count + 3 > values.size) {
                            require(numbers.size < 3 || values.isNotEmpty()) { "Berkas ini bukan tabel warna .cube" }
                            continue
                        }
                        for (i in 0..2) values[count++] = numbers[i].let { if (it.isFinite()) it else 0f }
                    }
                }
            }
            require(values.isNotEmpty() && count == values.size) { "Berkas ini bukan tabel warna .cube yang lengkap" }
            require((0..2).all { high[it] > low[it] }) { "Tabel warna ini tidak bisa dibaca" }
            return if (curves > 0) fromCurves(title, curves, values, low, high) else CubeLut(title, size, values, low, high)
        }

        private fun ends(words: List<String>, into: FloatArray) {
            for (i in 0..2) words.getOrNull(i + 1)?.toFloatOrNull()?.let { into[i] = it }
        }

        /** A file with only one curve per channel, spread out to a full table. */
        private fun fromCurves(title: String, length: Int, curves: FloatArray, low: FloatArray, high: FloatArray): CubeLut {
            val n = FROM_CURVES
            fun at(channel: Int, step: Int): Float {
                val place = step / (n - 1f) * (length - 1)
                val i = place.toInt().coerceAtMost(length - 2)
                val from = curves[i * 3 + channel]
                return from + (curves[(i + 1) * 3 + channel] - from) * (place - i)
            }
            val values = FloatArray(n * n * n * 3)
            var next = 0
            for (b in 0 until n) for (g in 0 until n) for (r in 0 until n) {
                values[next++] = at(0, r)
                values[next++] = at(1, g)
                values[next++] = at(2, b)
            }
            return CubeLut(title, n, values, low, high)
        }
    }
}

/** A colour table the user brought into the app: [id] is what a grade keeps, [name] what is shown. */
data class LutEntry(val id: String, val name: String)
