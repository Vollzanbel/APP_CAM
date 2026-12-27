package com.retrocam.app.search

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeWordsTest {

    /** A Wednesday. */
    private val today = LocalDate.of(2026, 12, 23)
    private val time = TimeWords(today)

    private fun read(text: String) = time.read(wordsOf(text), 0)

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12) = LocalDateTime.of(year, month, day, hour, 30)

    /** What [text] means has to hold for all of [yes] and for none of [no], and it has to use every word of it. */
    private fun means(text: String, yes: List<LocalDateTime>, no: List<LocalDateTime>) {
        val match = checkNotNull(read(text)) { text }
        assertEquals("$text uses all its words", wordsOf(text).size, match.length)
        for (moment in yes) assertTrue("$text is $moment", match.fits(moment))
        for (moment in no) assertTrue("$text is not $moment", !match.fits(moment))
    }

    @Test
    fun days() {
        means("hari ini", listOf(at(2026, 12, 23, 0), at(2026, 12, 23, 23)), listOf(at(2026, 12, 22, 23)))
        means("tadi", listOf(at(2026, 12, 23)), listOf(at(2026, 12, 22)))
        means("kemarin", listOf(at(2026, 12, 22)), listOf(at(2026, 12, 23), at(2026, 12, 21)))
        means("kemarin lusa", listOf(at(2026, 12, 21)), listOf(at(2026, 12, 22)))
        means("3 hari lalu", listOf(at(2026, 12, 20)), listOf(at(2026, 12, 21)))
        means("tiga hari terakhir", listOf(at(2026, 12, 21), at(2026, 12, 23)), listOf(at(2026, 12, 20)))
    }

    @Test
    fun theLastNightBelongsToTwoDays() {
        for (text in listOf("semalam", "tadi malam", "kemarin malam")) {
            means(text, listOf(at(2026, 12, 22, 19), at(2026, 12, 23, 1)), listOf(at(2026, 12, 22, 15), at(2026, 12, 23, 6), at(2026, 12, 23, 20)))
        }
    }

    @Test
    fun weeksMonthsAndYears() {
        means("minggu ini", listOf(at(2026, 12, 21), at(2026, 12, 27)), listOf(at(2026, 12, 20), at(2026, 12, 28)))
        means("minggu lalu", listOf(at(2026, 12, 14), at(2026, 12, 20)), listOf(at(2026, 12, 13), at(2026, 12, 21)))
        means("dua minggu lalu", listOf(at(2026, 12, 7), at(2026, 12, 13)), listOf(at(2026, 12, 14)))
        means("dua minggu terakhir", listOf(at(2026, 12, 10), at(2026, 12, 23)), listOf(at(2026, 12, 9)))
        means("bulan ini", listOf(at(2026, 12, 1), at(2026, 12, 31)), listOf(at(2026, 11, 30), at(2025, 12, 23)))
        means("bulan lalu", listOf(at(2026, 11, 1), at(2026, 11, 30)), listOf(at(2026, 12, 1)))
        means("sebulan lalu", listOf(at(2026, 11, 15)), listOf(at(2026, 12, 1)))
        means("bulan terakhir", listOf(at(2026, 11, 24), at(2026, 12, 23)), listOf(at(2026, 11, 23)))
        means("tahun lalu", listOf(at(2025, 1, 1), at(2025, 12, 31)), listOf(at(2026, 1, 1)))
        means("tahun ini", listOf(at(2026, 1, 1)), listOf(at(2025, 12, 31)))
    }

    @Test
    fun weekdaysAndWeekends() {
        means("senin", listOf(at(2026, 12, 21), at(2026, 6, 1)), listOf(at(2026, 12, 22)))
        means("hari minggu", listOf(at(2026, 12, 20)), listOf(at(2026, 12, 21)))
        means("minggu", listOf(at(2026, 12, 20)), listOf(at(2026, 12, 21)))
        means("rabu lalu", listOf(at(2026, 12, 16)), listOf(at(2026, 12, 23), at(2026, 12, 9)))
        means("jumat ini", listOf(at(2026, 12, 25)), listOf(at(2026, 12, 18)))
        means("jum'at lalu", listOf(at(2026, 12, 18)), listOf(at(2026, 12, 11)))
        means("akhir pekan", listOf(at(2026, 12, 19), at(2026, 5, 3)), listOf(at(2026, 12, 21)))
        means("akhir pekan lalu", listOf(at(2026, 12, 19), at(2026, 12, 20)), listOf(at(2026, 12, 13), at(2026, 12, 26)))
        means("akhir pekan ini", listOf(at(2026, 12, 26), at(2026, 12, 27)), listOf(at(2026, 12, 20)))
    }

    @Test
    fun dates() {
        means("12 desember 2026", listOf(at(2026, 12, 12)), listOf(at(2025, 12, 12), at(2026, 12, 13)))
        means("12 des", listOf(at(2026, 12, 12), at(2020, 12, 12)), listOf(at(2026, 11, 12)))
        means("desember 2025", listOf(at(2025, 12, 3)), listOf(at(2026, 12, 3)))
        means("agustus", listOf(at(2024, 8, 17), at(2026, 8, 1)), listOf(at(2026, 9, 1)))
        means("desember lalu", listOf(at(2025, 12, 3)), listOf(at(2026, 12, 3)))
        means("november lalu", listOf(at(2026, 11, 3)), listOf(at(2025, 11, 3)))
        means("2024", listOf(at(2024, 2, 29)), listOf(at(2025, 1, 1)))
        means("17/8/2025", listOf(at(2025, 8, 17)), listOf(at(2025, 8, 18)))
        means("17-8-25", listOf(at(2025, 8, 17)), listOf(at(2024, 8, 17)))
        means("2025-08-17", listOf(at(2025, 8, 17)), listOf(at(2025, 8, 18)))
    }

    @Test
    fun hoursOfTheDay() {
        means("pagi", listOf(at(2026, 1, 1, 5), at(2026, 1, 1, 9)), listOf(at(2026, 1, 1, 10), at(2026, 1, 1, 4)))
        means("siang hari", listOf(at(2026, 1, 1, 13)), listOf(at(2026, 1, 1, 15)))
        means("sore", listOf(at(2026, 1, 1, 17)), listOf(at(2026, 1, 1, 18)))
        means("malam", listOf(at(2026, 1, 1, 18), at(2026, 1, 1, 2)), listOf(at(2026, 1, 1, 6)))
        means("dini hari", listOf(at(2026, 1, 1, 3)), listOf(at(2026, 1, 1, 6)))
        means("tengah malam", listOf(at(2026, 1, 1, 23), at(2026, 1, 1, 0)), listOf(at(2026, 1, 1, 20)))
    }

    @Test
    fun otherWordsSpeakOfSomethingElse() {
        // "bulan" is the moon, and a number alone is part of a name.
        for (text in listOf("kucing", "bulan", "tahun", "hari", "akhir", "lalu", "12", "35", "400", "1950", "99 99 99", "tiga", "dua kucing", "sepeda lalu")) assertNull(text, read(text))
    }

    @Test
    fun whatMayBecomeATimeIsNotAWrongWordYet() {
        for (start in listOf("kemar", "sem", "des", "akh", "tahu", "pag")) assertTrue(start, time.begins(start))
        assertTrue(!time.begins("kuc"))
    }
}
