package com.retrocam.app.ui.pro

import com.retrocam.app.effects.PreviewAssist

/** From which brightness on stripes run over the picture, because hardly any detail is left there. */
enum class ZebraLevel(val label: String, val level: Float?) {
    OFF("Mati", null),
    EARLY("90%", 0.90f),
    LATE("95%", 0.95f),
    LAST("100%", 0.992f),
}

/** Coloured edges on everything that is sharp. */
enum class PeakingMode(val label: String) {
    OFF("Mati"),

    /** Only while the focus is set by hand. */
    AUTO("Otomatis"),
    ON("Nyala"),
}

/** Enlarges the live picture, never the photo. */
enum class Magnifier(val label: String, val factor: Float) {
    OFF("1x", 1f),
    CLOSE("2.5x", 2.5f),
    CLOSER("4x", 4f),
}

/** Lines that help to arrange a picture. */
enum class GridKind(val label: String) {
    THIRDS("Sepertiga"),
    SQUARES("Kotak"),
    GOLDEN("Emas"),
    DIAGONALS("Diagonal"),
    CENTRE("Tengah"),
}

/** Everything the page with the tools can switch on. What is worth keeping lives in the settings. */
data class ViewAids(
    val histogram: Boolean = false,
    val level: Boolean = false,
    val zebra: ZebraLevel = ZebraLevel.OFF,
    val peaking: PeakingMode = PeakingMode.AUTO,
    /** Null shows no lines. */
    val grid: GridKind? = null,
    /** Lasts only until the camera is left. */
    val falseColour: Boolean = false,
    val magnifier: Magnifier = Magnifier.OFF,
) {
    val any: Boolean get() = this != ViewAids(peaking = peaking, grid = grid)

    /** What the engine draws over the picture; the enlarged part lies around [centerX] and [centerY]. */
    fun assist(manualFocus: Boolean, centerX: Float, centerY: Float) = PreviewAssist(
        // The zones of the false colours already show what is too bright.
        zebra = zebra.level.takeIf { !falseColour },
        peaking = !falseColour && (peaking == PeakingMode.ON || peaking == PeakingMode.AUTO && manualFocus),
        falseColour = falseColour,
        magnify = magnifier.factor,
        centerX = centerX,
        centerY = centerY,
    )
}
