package com.retrocam.app.effects

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorderStampTest {

    @Test
    fun `time and date are written like on a tape`() {
        assertEquals(listOf("PM  8:15", "DEC 26 1998"), RecorderStamp.rows(StampTime(981226, 20 * 60 + 15)))
        assertEquals(listOf("AM 12:05", "JAN  1 2026"), RecorderStamp.rows(StampTime(260101, 5)))
        assertEquals(listOf("PM 12:00", "FEB 29 2024"), RecorderStamp.rows(StampTime(240229, 12 * 60)))
        assertEquals("nobody knows the time of an old scan", listOf("", "JUL  4 1987"), RecorderStamp.rows(StampTime(870704)))
    }

    @Test
    fun `every letter that can appear has its points`() {
        for (month in 1..12) for (minute in listOf(0, 63, 754, 1439)) {
            val time = StampTime(260000 + month * 100 + 28, minute)
            val letters = RecorderStamp.letters(time)
            RecorderStamp.rows(time).forEachIndexed { row, text ->
                assertTrue(text, text.length <= RecorderStamp.ROW)
                text.forEachIndexed { place, letter ->
                    val at = (row * RecorderStamp.ROW + place) * 2
                    assertEquals("$text: $letter", letter != ' ', letters[at] or letters[at + 1] != 0)
                }
            }
        }
    }

    @Test
    fun `the shader finds the points where they were packed`() {
        // The first letter of the lower row is the D of DEC: a straight left side and a round right one.
        val letters = RecorderStamp.letters(StampTime(981226))
        val at = RecorderStamp.ROW * 2
        fun point(x: Int, y: Int): Boolean {
            val part = if (y < 4) letters[at] else letters[at + 1]
            val line = if (y < 4) 3 - y else 6 - y
            return part shr (line * 5 + 4 - x) and 1 == 1
        }
        val drawn = (0..6).joinToString("\n") { y -> (0..4).joinToString("") { x -> if (point(x, y)) "#" else "." } }
        assertEquals("###..\n#..#.\n#...#\n#...#\n#...#\n#..#.\n###..", drawn)
    }

    @Test
    fun `a moment becomes the local day and minute`() {
        val time = Calendar.getInstance().apply { set(2024, Calendar.FEBRUARY, 29, 18, 7, 33) }
        assertEquals(StampTime(240229, 18 * 60 + 7), StampTime.of(time.timeInMillis))
    }
}
