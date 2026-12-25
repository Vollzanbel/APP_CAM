package com.retrocam.app.recipe

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ready-made camera + lens + film for people who do not want to choose the parts themselves. */
@Serializable
data class ComboSpec(
    val id: String,
    val displayName: String,
    /** Situations it is good for, in plain words. */
    val suitedFor: String,
    val cameraId: String,
    val lensId: String,
    val filmId: String,
    val tip: String,
) {
    fun matches(cameraId: String?, lensId: String?, filmId: String?): Boolean =
        this.cameraId == cameraId && this.lensId == lensId && this.filmId == filmId
}

@Serializable
data class ComboBundle(val schemaVersion: Int, val combos: List<ComboSpec>)

object ComboCatalog {

    const val PATH = "combos.json"
    const val CURRENT_SCHEMA_VERSION = 1

    private val json = Json { ignoreUnknownKeys = false }

    /** Combos whose parts all exist; the others are reported in [errors] and skipped. */
    fun parse(
        raw: String,
        cameraIds: Set<String>,
        lensIds: Set<String>,
        filmIds: Set<String>,
        errors: MutableList<RecipeLoadError>,
    ): List<ComboSpec> {
        val bundle = try {
            json.decodeFromString(ComboBundle.serializer(), raw)
        } catch (t: Throwable) {
            errors += RecipeLoadError(PATH, t.message ?: t::class.simpleName.orEmpty())
            return emptyList()
        }
        if (bundle.schemaVersion != CURRENT_SCHEMA_VERSION) {
            errors += RecipeLoadError(PATH, "combos.schemaVersion must be $CURRENT_SCHEMA_VERSION")
            return emptyList()
        }
        val valid = linkedMapOf<String, ComboSpec>()
        for (combo in bundle.combos) {
            val problems = buildList {
                if (combo.id.isBlank() || combo.id in valid) add("combo.id must be unique and not blank")
                if (combo.displayName.isBlank() || combo.suitedFor.isBlank()) add("combo texts must not be blank")
                if (combo.cameraId !in cameraIds) add("unknown camera ${combo.cameraId}")
                if (combo.lensId !in lensIds) add("unknown lens ${combo.lensId}")
                if (combo.filmId !in filmIds) add("unknown film ${combo.filmId}")
            }
            if (problems.isEmpty()) {
                valid[combo.id] = combo
            } else {
                errors += RecipeLoadError("$PATH#${combo.id}", problems.joinToString("; "))
            }
        }
        return valid.values.toList()
    }
}
