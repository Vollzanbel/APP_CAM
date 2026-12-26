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

/** The chapters of the list of packages, in the order in which they are shown. */
@Serializable
enum class ComboGroup(val label: String) {
    @SerialName("people") PEOPLE("Potret"),
    @SerialName("family") FAMILY("Keluarga"),
    @SerialName("animals") ANIMALS("Hewan"),
    @SerialName("food") FOOD("Makanan"),
    @SerialName("street") STREET("Jalanan"),
    @SerialName("night") NIGHT("Malam"),
    @SerialName("nature") NATURE("Alam"),
    @SerialName("travel") TRAVEL("Perjalanan"),
    @SerialName("party") PARTY("Acara"),
    @SerialName("objects") OBJECTS("Benda"),
    @SerialName("buildings") BUILDINGS("Bangunan"),
    @SerialName("mono") MONO("Hitam putih"),
    @SerialName("cinema") CINEMA("Sinema"),
    @SerialName("era") ERA("Zaman"),
    @SerialName("experiment") EXPERIMENT("Eksperimen"),
}

/** What the flash does for a package. */
@Serializable
enum class FlashUse(val label: String) {
    @SerialName("off") OFF("Flash mati"),
    @SerialName("auto") AUTO("Flash otomatis"),
    @SerialName("on") ON("Flash nyala"),
}

/** How the camera is best set for a package. It is offered, never forced on anybody. */
@Serializable
data class ShootingSetup(
    val flash: FlashUse = FlashUse.OFF,
    val zoom: Float = 1f,
    /** By how many stops the photo gets brighter or darker. */
    val light: Float = 0f,
    /** Whether the date is stamped on the photo; null leaves that as it is. */
    val stamp: Boolean? = null,
    /** Seconds between the shutter and the photo, one of [TIMERS]. */
    val timer: Int = 0,
) {
    internal val problem: String?
        get() = when {
            zoom !in 0.5f..10f -> "combo.setup.zoom must be within 0.5..10"
            light !in -3f..3f -> "combo.setup.light must be within -3..3"
            timer !in TIMERS -> "combo.setup.timer must be one of $TIMERS"
            else -> null
        }

    companion object {
        val TIMERS = listOf(0, 3, 10)
    }
}

/** Average brightness of a scene, from 0 (black) to 1 (white), that a look was made for. */
@Serializable
data class LightRange(val from: Float, val to: Float)

/** Ready-made camera + lens + film for people who do not want to choose the parts themselves. */
@Serializable
data class ComboSpec(
    val id: String,
    val displayName: String,
    val group: ComboGroup,
    /** Situations it is good for, in plain words. */
    val suitedFor: String,
    /** What the photo comes to look like. */
    val result: String,
    val cameraId: String,
    val lensId: String,
    val filmId: String,
    /** How to photograph with it, in the order of doing it. */
    val steps: List<String>,
    /** Where it does not turn out well. */
    val avoid: String? = null,
    val setup: ShootingSetup = ShootingSetup(),
    /** What it is made for, the most important one first. */
    val goals: List<StyleGoal>,
    /** Words of the recognition for what it is made to photograph. */
    val subjects: List<String> = emptyList(),
    val light: LightRange,
    /** Strong colours or contrast that do not flatter skin. */
    val avoidFaces: Boolean = false,
)

@Serializable
data class ComboBundle(val schemaVersion: Int, val combos: List<ComboSpec>)

object ComboCatalog {

    const val PATH = "combos.json"
    const val CURRENT_SCHEMA_VERSION = 2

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
                val texts = listOf(combo.displayName, combo.suitedFor, combo.result) + combo.steps + listOfNotNull(combo.avoid) + combo.subjects
                if (texts.any { it.isBlank() }) add("combo texts must not be blank")
                if (combo.steps.isEmpty()) add("combo.steps must not be empty")
                combo.setup.problem?.let(::add)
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
