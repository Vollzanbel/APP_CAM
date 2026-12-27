package com.retrocam.app.template

import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.named
import com.retrocam.app.storage.RecipeExifMetadata
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a photo of a layout lies, and what is known about it. */
@Serializable
data class PhotoFacts(
    /** Address of the full photo. */
    val source: String,
    /** The look the app gave it; null for photos made elsewhere. */
    val look: RecipeExifMetadata? = null,
    /** The camera the file names, for photos made elsewhere. */
    val device: String? = null,
    val shot: ShotInfo = ShotInfo(),
    /** Milliseconds since 1970; 0 when nobody knows. */
    val takenAt: Long = 0L,
) {
    /** [own] are the packages of the user, whose names count as much as those of the app. */
    fun credit(catalog: RecipeCatalog, own: List<OwnCombo> = emptyList()): PhotoCredit {
        val look = look ?: return PhotoCredit(camera = device, exposure = shot.describe().ifEmpty { null }, takenAt = takenAt)
        val ids = LookIds(look.cameraId, look.lensId, look.filmId)
        val named = catalog.named(ids, LookStrength.decode(look.strength), look.grade ?: ColorGrade.NEUTRAL, own)
        return PhotoCredit.of(catalog, ids, shot, takenAt, combo = named.name)
    }
}

/** A layout that is not finished yet, as it waits for the next start of the app. */
@Serializable
data class KeptLayout(
    val template: String,
    val photos: Map<Int, PhotoFacts> = emptyMap(),
    val edits: TemplateEdits = TemplateEdits(),
    /** A layout the user made, because it may be deleted from the list in the meantime. */
    val own: PhotoTemplate? = null,
    val version: Int = VERSION,
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        /** Goes up when the changes to a layout can no longer be read as they were written. */
        private const val VERSION = 1
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }

        /** Null for anything that cannot be read any more; a new layout is then started. */
        fun decode(text: String?): KeptLayout? = runCatching { json.decodeFromString(serializer(), text.orEmpty()) }.getOrNull()?.takeIf { it.version == VERSION }
    }
}
