package com.retrocam.app.effects

import com.retrocam.app.recipe.DateStampSpec
import java.util.Calendar
import kotlinx.serialization.Serializable

/** What the stamp in a picture shows. */
@Serializable
data class StampTime(
    /** The day as yymmdd. */
    val day: Int,
    /** Minutes since midnight; null when nobody knows. */
    val minute: Int? = null,
) {
    companion object {
        fun of(epochMillis: Long): StampTime {
            val time = Calendar.getInstance().apply { timeInMillis = epochMillis }
            return StampTime(
                day = OverlayMath.encodeDateYmd(time.get(Calendar.YEAR), time.get(Calendar.MONTH) + 1, time.get(Calendar.DAY_OF_MONTH)),
                minute = time.get(Calendar.HOUR_OF_DAY) * 60 + time.get(Calendar.MINUTE),
            )
        }
    }
}

/**
 * Time and date the way a video recorder writes them, as points for the shader: two rows of [ROW] letters, each of
 * 5 by 7 points and packed into two numbers, the upper four rows of points and the lower three.
 */
internal object RecorderStamp {

    /** Value of the format in the camera files that asks for these letters. */
    const val FORMAT = DateStampSpec.RECORDER
    const val ROW = 13
    private val MONTHS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")

    /** "PM  8:15" above "DEC 26 1998"; without a known time the upper row stays empty. */
    fun rows(time: StampTime): List<String> {
        val (year, month, day) = OverlayMath.splitDateYmd(time.day)
        val date = "${MONTHS[(month - 1).coerceIn(0, 11)]} ${day.toString().padStart(2)} ${if (year >= 70) 1900 + year else 2000 + year}"
        val clock = time.minute?.let {
            val hour = it / 60 % 24
            "${if (hour < 12) "AM" else "PM"} ${((hour + 11) % 12 + 1).toString().padStart(2)}:${(it % 60).toString().padStart(2, '0')}"
        }
        return listOf(clock.orEmpty(), date)
    }

    fun letters(time: StampTime): IntArray {
        val result = IntArray(ROW * 2 * 2)
        rows(time).forEachIndexed { row, text ->
            text.take(ROW).forEachIndexed { place, letter ->
                val points = GLYPHS[letter] ?: return@forEachIndexed
                val at = (row * ROW + place) * 2
                result[at] = points.take(4).fold(0) { bits, line -> bits shl 5 or line }
                result[at + 1] = points.drop(4).fold(0) { bits, line -> bits shl 5 or line }
            }
        }
        return result
    }

    /** Seven rows of five points; the leftmost one is worth 16. */
    private val GLYPHS: Map<Char, List<Int>> = mapOf(
        '0' to listOf(14, 17, 19, 21, 25, 17, 14),
        '1' to listOf(4, 12, 4, 4, 4, 4, 14),
        '2' to listOf(14, 17, 1, 2, 4, 8, 31),
        '3' to listOf(31, 2, 4, 2, 1, 17, 14),
        '4' to listOf(2, 6, 10, 18, 31, 2, 2),
        '5' to listOf(31, 16, 30, 1, 1, 17, 14),
        '6' to listOf(6, 8, 16, 30, 17, 17, 14),
        '7' to listOf(31, 1, 2, 4, 8, 8, 8),
        '8' to listOf(14, 17, 17, 14, 17, 17, 14),
        '9' to listOf(14, 17, 17, 15, 1, 2, 12),
        ':' to listOf(0, 4, 4, 0, 4, 4, 0),
        'A' to listOf(14, 17, 17, 31, 17, 17, 17),
        'B' to listOf(30, 17, 17, 30, 17, 17, 30),
        'C' to listOf(14, 17, 16, 16, 16, 17, 14),
        'D' to listOf(28, 18, 17, 17, 17, 18, 28),
        'E' to listOf(31, 16, 16, 30, 16, 16, 31),
        'F' to listOf(31, 16, 16, 30, 16, 16, 16),
        'G' to listOf(14, 17, 16, 23, 17, 17, 15),
        'J' to listOf(7, 2, 2, 2, 2, 18, 12),
        'L' to listOf(16, 16, 16, 16, 16, 16, 31),
        'M' to listOf(17, 27, 21, 21, 17, 17, 17),
        'N' to listOf(17, 17, 25, 21, 19, 17, 17),
        'O' to listOf(14, 17, 17, 17, 17, 17, 14),
        'P' to listOf(30, 17, 17, 30, 16, 16, 16),
        'R' to listOf(30, 17, 17, 30, 20, 18, 17),
        'S' to listOf(15, 16, 16, 14, 1, 1, 30),
        'T' to listOf(31, 4, 4, 4, 4, 4, 4),
        'U' to listOf(17, 17, 17, 17, 17, 17, 14),
        'V' to listOf(17, 17, 17, 17, 17, 10, 4),
        'Y' to listOf(17, 17, 17, 10, 4, 4, 4),
    )
}
