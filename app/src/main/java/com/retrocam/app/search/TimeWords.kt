package com.retrocam.app.search

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** When a photo was taken, in the words people use for it. [today] is the day they are speaking on. */
internal class TimeWords(private val today: LocalDate) {

    class Match(val length: Int, val fits: (LocalDateTime) -> Boolean)

    /** True when somebody who writes [start] may still be about to write a time. */
    fun begins(start: String): Boolean = WORDS.any { it.startsWith(start) }

    /** The longest time that begins at place [at]; null when the words there speak of something else. */
    fun read(words: List<String>, at: Int): Match? {
        val rest = words.subList(at, words.size)
        return listOfNotNull(night(rest), day(rest), span(rest), ago(rest), weekend(rest), weekday(rest), date(rest), hours(rest)).maxByOrNull { it.length }
    }

    private fun List<String>.begins(vararg words: String) = size >= words.size && words.indices.all { this[it] == words[it] }

    private fun days(length: Int, first: LocalDate, last: LocalDate = first) = Match(length) { it.toLocalDate() in first..last }

    /** The night that is over belongs to two days. */
    private fun night(rest: List<String>): Match? {
        val length = if (rest.begins("semalam")) 1 else if (NIGHTS.any { (first, second) -> rest.begins(first, second) }) 2 else return null
        val from = today.minusDays(1).atTime(EVENING, 0)
        val to = today.atTime(DAWN, 0)
        return Match(length) { it >= from && it < to }
    }

    private fun day(rest: List<String>): Match? = when {
        rest.begins("hari", "ini") -> days(2, today)
        rest.begins("tadi") || rest.begins("barusan") -> days(1, today)
        rest.begins("kemarin", "lusa") || rest.begins("kemarin", "dulu") -> days(2, today.minusDays(2))
        rest.begins("kemarin") -> days(1, today.minusDays(1))
        else -> null
    }

    private enum class Span { DAY, WEEK, MONTH, YEAR }

    /** The calendar week, month, or year that lies [back] of the present one, and for days that very day. */
    private fun calendar(span: Span, back: Long): Pair<LocalDate, LocalDate> = when (span) {
        Span.DAY -> today.minusDays(back).let { it to it }
        Span.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(back).let { it to it.plusDays(6) }
        Span.MONTH -> today.withDayOfMonth(1).minusMonths(back).let { it to it.with(TemporalAdjusters.lastDayOfMonth()) }
        Span.YEAR -> today.withDayOfYear(1).minusYears(back).let { it to it.with(TemporalAdjusters.lastDayOfYear()) }
    }

    /** The last [count] days, weeks, months, or years up to now. */
    private fun recent(span: Span, count: Long): Pair<LocalDate, LocalDate> = when (span) {
        Span.DAY -> today.minusDays(count - 1)
        Span.WEEK -> today.minusDays(count * 7 - 1)
        Span.MONTH -> today.minusMonths(count).plusDays(1)
        Span.YEAR -> today.minusYears(count).plusDays(1)
    } to today

    private fun span(rest: List<String>): Match? {
        val span = SPANS[rest.firstOrNull()]?.takeIf { it != Span.DAY } ?: return null
        val (first, last) = when (rest.getOrNull(1)) {
            "ini" -> calendar(span, 0)
            in PAST -> calendar(span, 1)
            "terakhir" -> recent(span, 1)
            else -> return null
        }
        return days(2, first, last)
    }

    /** "3 hari lalu", "dua minggu terakhir", "sebulan lalu". */
    private fun ago(rest: List<String>): Match? {
        val one = SPANS[rest.firstOrNull()?.removePrefix("se")]?.takeIf { rest.first().startsWith("se") }
        val count = if (one != null) 1L else rest.firstOrNull()?.let { NUMBERS.indexOf(it).takeIf { place -> place >= 0 }?.plus(1L) ?: it.toLongOrNull() }?.takeIf { it in 1..99 } ?: return null
        val span = one ?: SPANS[rest.getOrNull(1)] ?: return null
        val next = if (one != null) 1 else 2
        val (first, last) = when (rest.getOrNull(next)) {
            in PAST -> calendar(span, count)
            "terakhir" -> recent(span, count)
            else -> return null
        }
        return days(next + 1, first, last)
    }

    private fun weekend(rest: List<String>): Match? {
        val length = if (rest.begins("weekend")) 1 else if (rest.begins("akhir", "pekan") || rest.begins("akhir", "minggu")) 2 else return null
        val monday = calendar(Span.WEEK, 0).first
        return when (rest.getOrNull(length)) {
            "ini" -> days(length + 1, monday.plusDays(5), monday.plusDays(6))
            in PAST -> days(length + 1, monday.minusDays(2), monday.minusDays(1))
            else -> Match(length) { it.dayOfWeek >= DayOfWeek.SATURDAY }
        }
    }

    private fun weekday(rest: List<String>): Match? {
        val start = if (rest.begins("hari")) 1 else 0
        val day = WEEKDAYS[rest.getOrNull(start)] ?: return null
        return when (rest.getOrNull(start + 1)) {
            "ini" -> days(start + 2, calendar(Span.WEEK, 0).first.plusDays(day.ordinal.toLong()))
            in PAST -> days(start + 2, today.with(TemporalAdjusters.previous(day)))
            else -> Match(start + 1) { it.dayOfWeek == day }
        }
    }

    private fun date(rest: List<String>): Match? {
        val numbers = rest.take(3).map { it.toIntOrNull() ?: -1 }
        if (numbers.size == 3 && numbers.all { it >= 0 }) {
            val (a, b, c) = numbers
            val year = if (a > 99) a else if (c > 99) c else 2000 + c
            val day = if (a > 99) c else a
            runCatching { LocalDate.of(year, b, day) }.getOrNull()?.let { return days(3, it) }
        }
        val day = numbers.firstOrNull()?.takeIf { it in 1..31 && MONTHS[rest.getOrNull(1)] != null }
        val start = if (day == null) 0 else 1
        val month = MONTHS[rest.getOrNull(start)]
        val year = rest.getOrNull(if (month == null) start else start + 1)?.toIntOrNull()?.takeIf { it in FIRST_YEAR..today.year + 1 }
        return when {
            month != null && day != null -> Match(if (year == null) 2 else 3) { it.dayOfMonth == day && it.monthValue == month && (year == null || it.year == year) }
            month != null && year != null -> Match(2) { it.monthValue == month && it.year == year }
            month != null && rest.getOrNull(1) in PAST -> {
                val first = today.withDayOfMonth(1).minusMonths(1).let { last -> last.minusMonths(((last.monthValue - month + 12) % 12).toLong()) }
                days(2, first, first.with(TemporalAdjusters.lastDayOfMonth()))
            }
            month != null -> Match(1) { it.monthValue == month }
            year != null -> Match(1) { it.year == year }
            else -> null
        }
    }

    private fun hours(rest: List<String>): Match? {
        if (rest.begins("dini", "hari")) return Match(2) { it.hour < DAWN + 1 }
        if (rest.begins("tengah", "malam")) return Match(2) { it.hour >= 23 || it.hour < 3 }
        val length = if (rest.getOrNull(1) == "hari") 2 else 1
        return when (rest.firstOrNull()) {
            "subuh" -> Match(length) { it.hour in DAWN..5 }
            "pagi" -> Match(length) { it.hour in 5..9 }
            "siang" -> Match(length) { it.hour in 10..14 }
            "sore" -> Match(length) { it.hour in 15 until EVENING }
            "malam" -> Match(length) { it.hour >= EVENING || it.hour < DAWN }
            else -> null
        }
    }

    companion object {
        private const val EVENING = 18
        private const val DAWN = 4
        private const val FIRST_YEAR = 2000

        private val PAST = setOf("lalu", "kemarin")
        private val NIGHTS = listOf("tadi" to "malam", "malam" to "tadi", "kemarin" to "malam", "malam" to "kemarin")
        private val SPANS = mapOf("hari" to Span.DAY, "minggu" to Span.WEEK, "pekan" to Span.WEEK, "bulan" to Span.MONTH, "tahun" to Span.YEAR)
        private val NUMBERS = listOf("satu", "dua", "tiga", "empat", "lima", "enam", "tujuh", "delapan", "sembilan", "sepuluh")
        private val WEEKDAYS = listOf("senin", "selasa", "rabu", "kamis", "jumat", "sabtu", "minggu").zip(DayOfWeek.entries).toMap() + ("ahad" to DayOfWeek.SUNDAY)

        /** Every month in full, the way the index writes it. */
        val MONTH_NAMES = listOf("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember")
        private val MONTHS = MONTH_NAMES.flatMapIndexed { place, name -> listOf(name.lowercase() to place + 1, name.lowercase().take(3) to place + 1) }.toMap() + mapOf("agt" to 8, "ags" to 8, "sept" to 9)
        private val WORDS = SPANS.keys + WEEKDAYS.keys + MONTHS.keys + NUMBERS +
            listOf("kemarin", "tadi", "semalam", "seminggu", "sepekan", "sebulan", "setahun", "lalu", "terakhir", "akhir", "weekend", "subuh", "dini", "tengah", "pagi", "siang", "sore", "malam")
    }
}
