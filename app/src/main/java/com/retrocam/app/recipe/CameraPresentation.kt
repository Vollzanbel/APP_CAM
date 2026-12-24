package com.retrocam.app.recipe

/** Picker groups in plain words; every catalog `iconType` belongs to exactly one group. */
enum class CameraGroup(val label: String, val iconTypes: Set<String>) {
    DIGITAL("Digital", setOf("compact_digital")),
    FILM("Film 35mm", setOf("compact_film", "slr_film", "half_frame")),
    INSTANT("Instan", setOf("instant")),
    PHONE("Ponsel", setOf("camera_phone")),
    TOY("Mainan & sekali pakai", setOf("toy_lens", "disposable")),
    MEDIUM_FORMAT("Format medium", setOf("medium_format")),
    CAMCORDER("Camcorder", setOf("camcorder")),
    ;

    fun contains(camera: CameraSpec): Boolean = camera.iconType in iconTypes
}

/** Short names for tight UI space. The full catalog name stays searchable and unchanged. */
object CameraNames {

    /** Drops regional aliases: "Canon IXY Digital 900 IS / PowerShot SD800 IS" -> "Canon IXY Digital 900 IS". */
    fun short(camera: CameraSpec): String =
        camera.displayName.substringBefore(" (").substringBefore(" / ").trim().ifEmpty { camera.displayName }

    /** Brand without ownership notes: "Contax (Kyocera)" -> "Contax". */
    fun brand(camera: CameraSpec): String =
        camera.brand.substringBefore(" (").substringBefore(" / ").trim().ifEmpty { camera.brand }

    /** Short name without the brand, unless only a bare number would be left ("Pentax 67"). */
    fun model(camera: CameraSpec): String {
        val name = short(camera)
        val prefix = brand(camera) + " "
        if (!name.startsWith(prefix, ignoreCase = true)) return name
        val rest = name.substring(prefix.length).trim()
        return if (rest.any { it.isLetter() }) rest else name
    }
}
