package com.retrocam.app.recipe

/** One camera, lens, and film, known by their ids. */
data class LookIds(val camera: String, val lens: String, val film: String) {

    fun encode(): String = listOf(camera, lens, film).joinToString(SEPARATOR)

    companion object {
        private const val SEPARATOR = "|"

        fun of(camera: String?, lens: String?, film: String?): LookIds? =
            if (camera.isNullOrBlank() || lens.isNullOrBlank() || film.isNullOrBlank()) null else LookIds(camera, lens, film)

        fun decode(text: String?): LookIds? {
            val parts = text?.split(SEPARATOR)?.takeIf { it.size == 3 } ?: return null
            return of(parts[0], parts[1], parts[2])
        }
    }
}

val ComboSpec.look: LookIds get() = LookIds(cameraId, lensId, filmId)

/** [ids] limited to what this catalog has; whatever is missing becomes the first entry. */
fun RecipeCatalog.available(ids: LookIds?): LookIds = LookIds(
    camera = ids?.camera?.takeIf { id -> cameras.any { it.id == id } } ?: cameras.firstOrNull()?.id.orEmpty(),
    lens = ids?.lens?.takeIf { id -> lenses.any { it.id == id } } ?: lenses.firstOrNull()?.id.orEmpty(),
    film = ids?.film?.takeIf { id -> films.any { it.id == id } } ?: films.firstOrNull()?.id.orEmpty(),
)

/** The package that consists of exactly this equipment, if there is one. */
fun RecipeCatalog.comboOf(ids: LookIds): ComboSpec? = combos.firstOrNull { it.look == ids }

/** A look as it is kept: equipment, strength, and the colours worked on by hand. */
data class SavedLook(
    val ids: LookIds?,
    val strength: LookStrength = LookStrength.FULL,
    val grade: ColorGrade = ColorGrade.NEUTRAL,
    /** The last look put together by hand; trying a package does not replace it. */
    val ownIds: LookIds? = ids,
    val ownGrade: ColorGrade = grade,
)
