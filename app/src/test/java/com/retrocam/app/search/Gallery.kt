package com.retrocam.app.search

import com.retrocam.app.assistant.OwnThing
import com.retrocam.app.assistant.OwnThings
import com.retrocam.app.assistant.PictureReader
import com.retrocam.app.assistant.Readings
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.appCatalog
import java.time.LocalDate
import java.time.LocalDateTime

/** Photos as the search sees them, made from words. */
internal object Gallery {

    /** A Wednesday. */
    val today: LocalDate = LocalDate.of(2026, 12, 23)

    private val reader = PictureReader(Readings.vocabulary)

    fun camera(name: String) = appCatalog.cameras.first { it.displayName == name }.id
    fun lens(name: String) = appCatalog.lenses.first { it.displayName == name }.id
    fun film(name: String) = appCatalog.films.first { it.displayName == name }.id

    fun look(camera: String = "Nikon FM2", lens: String = "Bawaan Kamera", film: String = "Tanpa Film") = LookIds(camera(camera), lens(lens), film(film))

    /** [areas] names what lies in each square of the picture; a photo without [things] has still been looked at. */
    fun sight(
        vararg things: Pair<String, Float>,
        colours: Map<ColourName, Float> = emptyMap(),
        direction: FloatArray = Readings.pointing(900),
        near: FloatArray? = null,
        areas: (Int, Int) -> String = { _, _ -> "Tembok" },
    ): Sight = Sight.of(
        reader,
        Readings.of(*things, direction = direction, areas = areas),
        near?.let { Readings.of(direction = it) },
        FloatArray(ColourName.entries.size) { colours[ColourName.entries[it]] ?: 0f },
    )

    fun photo(
        id: Long,
        sight: Sight? = sight(),
        taken: LocalDateTime = today.atTime(12, 0),
        look: LookIds? = look(),
        theme: String? = null,
        exposures: Int = 1,
        isVideo: Boolean = false,
    ) = Searched(id, isVideo, taken, PhotoNote(id, 1L, look, theme, exposures, sight))

    /** A photo of these things, taken today at noon. */
    fun of(id: Long, vararg things: Pair<String, Float>) = photo(id, sight(*things))

    fun search(own: List<OwnCombo> = emptyList(), vararg lessons: OwnThing) = PhotoSearch(Readings.vocabulary, appCatalog, themes, own, OwnThings(lessons.toList()))

    private val themes by lazy {
        com.retrocam.app.video.VideoThemes.parse(
            java.io.File("src/main/assets/" + com.retrocam.app.video.VideoThemes.PATH).readText(),
            appCatalog.cameras.map { it.id }.toSet(), appCatalog.lenses.map { it.id }.toSet(), appCatalog.films.map { it.id }.toSet(),
        ) { }
    }

    fun theme(name: String) = themes.first { it.displayName == name }.id
}
