package com.retrocam.app.recipe

import java.io.File

/** Everything the app ships, read from its assets the way the app does it. */
val appCatalog: RecipeCatalog by lazy {
    fun raw(folder: String) = File("src/main/assets/$folder").listFiles().orEmpty()
        .filter { it.extension == "json" }.associate { "$folder/${it.name}" to it.readText() }
    RecipeCatalogLoader.loadFromRaw(
        raw("cameras"), raw("lenses"), raw("films"), raw("archetypes"),
        File("src/main/assets/look_tag_map.json").readText(),
        File("src/main/assets/combos.json").readText(),
    )
}

/** How many cameras the app comes with; every test that counts them uses this number. */
internal const val CAMERA_COUNT = 173
