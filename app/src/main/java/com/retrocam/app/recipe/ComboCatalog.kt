package com.retrocam.app.recipe

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What somebody wants to photograph; the assistant looks for looks made for it. */
@Serializable
enum class StyleGoal(val label: String) {
    @SerialName("portrait") PORTRAIT("Potret"),
    @SerialName("landscape") LANDSCAPE("Pemandangan"),
    @SerialName("night") NIGHT("Malam"),
    @SerialName("food") FOOD("Makanan"),
    @SerialName("object") OBJECT("Benda & mainan"),
    @SerialName("indoor") INDOOR("Ruangan"),
    @SerialName("street") STREET("Jalanan"),
    @SerialName("party") PARTY("Acara"),
    @SerialName("monochrome") MONOCHROME("Hitam putih"),
    @SerialName("retro") RETRO("Kenangan lama"),
}

/** Average brightness of a scene, from 0 (black) to 1 (white), that a look was made for. */
@Serializable
data class LightRange(val from: Float, val to: Float)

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
    /** What it is made for, the most important one first. */
    val goals: List<StyleGoal>,
    val light: LightRange,
    /** Strong colours or contrast that do not flatter skin. */
    val avoidFaces: Boolean = false,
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
                if (combo.goals.isEmpty() || combo.goals.distinct() != combo.goals) add("combo.goals must be different and not empty")
                if (combo.light.from !in 0f..1f || combo.light.to !in 0f..1f || combo.light.from >= combo.light.to) {
                    add("combo.light must be a range within 0..1")
                }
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
