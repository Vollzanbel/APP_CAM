package com.retrocam.app.assistant

import kotlin.math.ceil

/** Measures how long one look takes on this phone, to say how long the others will take. */
class WorkPace {

    private var count = 0
    private var total = 0L

    fun record(millis: Long) {
        count++
        total += millis
    }

    private val average: Float get() = if (count == 0) 0f else total.toFloat() / count

    fun seconds(looks: Int): Int = ceil(average * looks / 1000f).toInt()

    /** A short break after every look, longer on slow phones, so the screen stays usable. */
    val breakMillis: Long get() = (average / 4f).toLong().coerceIn(0L, MAX_BREAK)

    /** Remaining time in words, or null while nothing was measured. */
    fun remaining(looks: Int): String? = if (count == 0 || looks <= 0) null else describe(seconds(looks))

    companion object {
        private const val MAX_BREAK = 250L

        fun describe(seconds: Int): String = when {
            seconds <= 1 -> "sekitar 1 detik"
            seconds < 60 -> "sekitar $seconds detik"
            else -> "sekitar ${(seconds + 30) / 60} menit"
        }
    }
}
