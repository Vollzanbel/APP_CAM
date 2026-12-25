package com.retrocam.app

/** Only for the experiments: one part of the drawing that is left out. */
object Off {
    @Volatile var what = ""
    fun has(part: String) = part == what
}
