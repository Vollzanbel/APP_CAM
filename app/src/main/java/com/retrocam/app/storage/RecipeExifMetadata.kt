package com.retrocam.app.storage

import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.recipe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Serializable recipe metadata written into JPEG EXIF UserComment so GalleryScreen
 * can display "Camera - Lens - Film" labels and photos remain reproducible across schema changes.
 */
@Serializable
data class RecipeExifMetadata(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val cameraId: String,
    val lensId: String,
    val filmId: String,
    val recipeVersion: String,
    val cameraSchemaVersion: Int = 0,
    val lensSchemaVersion: Int = 0,
    val filmSchemaVersion: Int = 0,
    /** See [LookStrength.encode]; null for a look at its normal strength. */
    val strength: String? = null,
    /** Colours worked on by hand; null when there were none. */
    val grade: ColorGrade? = null,
    /** How many exposures lie over each other in the photo; null for one, as almost always. */
    val exposures: Int? = null,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION: Int = 4
        const val FALLBACK_NO_METADATA_LABEL: String = "Tanpa metadata resep"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

        fun fromSpecs(
            camera: CameraSpec?,
            lens: LensSpec?,
            film: FilmSpec?,
            strength: LookStrength = LookStrength.FULL,
            grade: ColorGrade = ColorGrade.NEUTRAL,
        ): RecipeExifMetadata? {
            if (camera == null || lens == null || film == null) return null
            val versionTag = "c${camera.schemaVersion}.l${lens.schemaVersion}.f${film.schemaVersion}"
            return RecipeExifMetadata(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                cameraId = camera.id,
                lensId = lens.id,
                filmId = film.id,
                recipeVersion = versionTag,
                cameraSchemaVersion = camera.schemaVersion,
                lensSchemaVersion = lens.schemaVersion,
                filmSchemaVersion = film.schemaVersion,
                strength = strength.takeIf { it != LookStrength.FULL }?.encode(),
                grade = grade.takeIf { !it.isNeutral },
            )
        }

        fun encode(metadata: RecipeExifMetadata): String {
            return json.encodeToString(serializer(), metadata)
        }

        /**
         * Safely decodes an EXIF UserComment string. Handles missing values, NUL padding,
         * EXIF charset prefixes (e.g. "ASCII\0\0\0"), and non-RetroCam comments without crashing.
         */
        fun decode(rawUserComment: String?): RecipeExifMetadata? {
            if (rawUserComment.isNullOrBlank()) return null
            val cleaned = rawUserComment.replace("\u0000", "").trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            val payload = cleaned.substring(start, end + 1)
            val parsed = runCatching {
                json.decodeFromString(serializer(), payload)
            }.getOrNull() ?: return null

            if (parsed.schemaVersion < 1) return null
            if (parsed.cameraId.isBlank() || parsed.lensId.isBlank() || parsed.filmId.isBlank()) {
                return null
            }
            return parsed.copy(grade = parsed.grade?.safe()?.takeIf { !it.isNeutral })
        }

        /**
         * Formats "Kamera - Lensa - Film" using display names from the active catalog,
         * falling back to raw IDs for unknown/older recipes and a safe placeholder when absent.
         */
        fun formatDisplayLabel(
            metadata: RecipeExifMetadata?,
            catalog: RecipeCatalog,
        ): String {
            if (metadata == null) return FALLBACK_NO_METADATA_LABEL
            val cameraName = catalog.cameras.firstOrNull { it.id == metadata.cameraId }?.displayName
                ?: metadata.cameraId
            val lensName = catalog.lenses.firstOrNull { it.id == metadata.lensId }?.displayName
                ?: metadata.lensId
            val filmName = catalog.films.firstOrNull { it.id == metadata.filmId }?.displayName
                ?: metadata.filmId
            return "$cameraName - $lensName - $filmName"
        }
    }
}

/** The same look again; null when a part of its equipment has left the collection. */
fun RecipeExifMetadata.recipe(catalog: RecipeCatalog): FinalRecipe? =
    catalog.recipe(LookIds(cameraId, lensId, filmId), LookStrength.decode(strength), grade?.safe() ?: ColorGrade.NEUTRAL)
