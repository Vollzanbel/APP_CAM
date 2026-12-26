package com.retrocam.app.camera

import kotlin.math.ceil

/**
 * What a press on the shutter sets off: how many seconds the phone waits, how many photos it takes by itself, and how
 * many seconds lie between the starts of two of them.
 */
data class SelfTimer(
    val delay: Int = 0,
    val photos: Int = 1,
    val pause: Int = 5,
    /** In a layout: goes on by itself until every place has its photo. */
    val fills: Boolean = false,
) {
    /** How many photos follow the first one. */
    fun more(use: TimerUse, emptyPlaces: Int = 0): Int = when (use) {
        TimerUse.PHOTOS -> photos - 1
        TimerUse.LAYOUT -> if (fills) (emptyPlaces - 1).coerceAtLeast(0) else 0
        else -> 0
    }

    /** What happens after the press, in one or two sentences. */
    fun words(use: TimerUse): String {
        val first = if (delay == 0) "" else "Yang pertama $delay detik setelah tombol ditekan. "
        return when {
            use == TimerUse.VIDEO -> if (delay == 0) "Rekaman mulai begitu tombol merah ditekan." else "Rekaman mulai $delay detik setelah tombol merah ditekan."
            use == TimerUse.PHOTOS && photos > 1 -> "HP memotret sendiri $photos kali, satu foto setiap $pause detik. ${first}Tekan tombol rana lagi untuk berhenti."
            use == TimerUse.LAYOUT && fills -> "HP mengisi semua kotak sendiri, satu foto setiap $pause detik, seperti bilik foto. ${first}Tekan tombol rana lagi untuk berhenti."
            delay == 0 -> "Foto diambil begitu tombol rana ditekan."
            else -> "Foto diambil $delay detik setelah tombol rana ditekan."
        }
    }

    /** The tiny value beside the icon; null while the timer does nothing. */
    fun badge(use: TimerUse, places: Int = 0): String? = when {
        use == TimerUse.PHOTOS && photos > 1 -> "${photos}x"
        use == TimerUse.LAYOUT && fills && places > 1 -> "${places}x"
        delay > 0 -> "$delay"
        else -> null
    }

    companion object {
        val OFF = SelfTimer()
        val DELAYS = listOf(0, 3, 5, 10)
        val PHOTOS = listOf(1, 3, 5, 10, 20, 50)
        val PAUSES = listOf(3, 5, 10, 30, 60)
    }
}

/** What the timer can do where it is used. */
enum class TimerUse { PHOTOS, LAYOUT, VIDEO, EXPOSURES }

/** Photos the phone takes by itself: photo [number] of [total] is counted down or being taken. */
data class PhotoSeries(val number: Int, val total: Int) {
    val isLast: Boolean get() = number >= total

    fun next(): PhotoSeries? = if (isLast) null else copy(number = number + 1)

    companion object {
        fun of(more: Int): PhotoSeries? = if (more > 0) PhotoSeries(1, more + 1) else null

        /** Whole seconds until the next photo, [passedMs] after the last one was started. A slow photo delays the next, but never cuts it. */
        fun wait(pause: Int, passedMs: Long): Int = ceil((pause * 1000L - passedMs) / 1000.0).toInt().coerceIn(1, pause)
    }
}
