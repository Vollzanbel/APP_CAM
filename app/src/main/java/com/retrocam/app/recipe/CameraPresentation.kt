package com.retrocam.app.recipe

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Picker groups in plain words; every catalog `iconType` belongs to exactly one group. */
enum class CameraGroup(val label: String, val iconTypes: Set<String>) {
    DIGITAL("Digital", setOf("compact_digital")),
    DIGITAL_SLR("SLR digital", setOf("slr_digital")),
    FILM("Film 35mm", setOf("compact_film", "slr_film", "half_frame", "panoramic")),
    INSTANT("Instan", setOf("instant")),
    CINEMA("Sinema", setOf("cine_film", "cinema_digital")),
    CAMCORDER("Camcorder", setOf("camcorder", "action_cam")),
    PHONE("Ponsel", setOf("camera_phone")),
    PLASTIC("Plastik & sekali pakai", setOf("toy_lens", "disposable")),
    MEDIUM_FORMAT("Format medium & besar", setOf("medium_format", "large_format")),
    ;

    fun contains(camera: CameraSpec): Boolean = camera.iconType in iconTypes
}

/** What a lens is for. The file of a lens says it, because its numbers do not: a filter fits any focal length. */
@Serializable
enum class LensGroup(val label: String) {
    @SerialName("wide")
    WIDE("Lebar"),

    @SerialName("normal")
    NORMAL("Normal"),

    @SerialName("portrait")
    PORTRAIT("Potret"),

    @SerialName("old")
    OLD("Lawas"),

    @SerialName("filter")
    FILTER("Sinema & filter"),
    ;

    fun contains(lens: LensSpec): Boolean = lens.group == this
}

/** Film groups in plain words; "no film" belongs to none of them and is listed under all films only. */
enum class FilmGroup(val label: String, val archetypes: Set<String>) {
    WARM("Hangat", setOf("warm_golden_film")),
    PORTRAIT("Potret", setOf("soft_portrait_pastel")),
    VIVID("Cerah", setOf("vivid_daylight_coastal")),
    NIGHT("Malam", setOf("night_tungsten_cinema")),
    CINEMA("Sinema", setOf("cinema_film")),
    MONOCHROME("Hitam putih", setOf("monochrome_bw")),
    HISTORIC("Cetak kuno", setOf("historic_print")),
    EXPERIMENTAL("Eksperimen", setOf("experimental_altered")),
    ;

    fun contains(film: FilmSpec): Boolean = film.archetype in archetypes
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
