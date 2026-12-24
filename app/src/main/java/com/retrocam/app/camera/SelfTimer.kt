package com.retrocam.app.camera

/** Delay between pressing the shutter and taking the photo. */
enum class SelfTimer(val seconds: Int, val label: String) {
    OFF(0, "Timer mati"),
    SHORT(3, "Timer 3 detik"),
    LONG(10, "Timer 10 detik"),
    ;

    fun next(): SelfTimer = entries[(ordinal + 1) % entries.size]
}
