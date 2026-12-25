package com.retrocam.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.FavoriteCategory
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.GradePresets
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.RecipeCompositor
import com.retrocam.app.recipe.SavedLook
import com.retrocam.app.recipe.available
import com.retrocam.app.recipe.comboOf
import com.retrocam.app.recipe.look
import com.retrocam.app.ui.pro.GradeBench

/**
 * The look of one picture while it is being chosen: equipment, strength, and the colours worked on by hand
 * on the [bench]. What was put together by hand is remembered while packages are tried.
 */
@Stable
class LookState private constructor(private val catalog: RecipeCatalog, start: SavedLook, val bench: GradeBench) {

    constructor(catalog: RecipeCatalog, start: SavedLook) : this(catalog, start, GradeBench(start.grade))

    var ids: LookIds by mutableStateOf(catalog.available(start.ids))
        private set
    var strength: LookStrength by mutableStateOf(start.strength)

    private var own by mutableStateOf(catalog.available(start.ownIds) to start.ownGrade)

    /** A package with other colours is not that package any more. */
    private val byHand: Boolean get() = !bench.grade.isNeutral || catalog.comboOf(ids) == null

    /** Other equipment; the colour work stays on top of it. */
    fun equip(next: LookIds) {
        if (byHand) own = ids to bench.grade
        ids = catalog.available(next)
    }

    /** A whole look at once: a package, or what an earlier photo was made with. */
    fun take(next: LookIds, grade: ColorGrade = ColorGrade.NEUTRAL) {
        equip(next)
        bench.start(grade)
    }

    /** Brings back what was put together by hand before a package was chosen. */
    fun takeOwn() {
        if (!byHand) take(own.first, own.second)
    }

    fun saved(): SavedLook {
        val (ownIds, ownGrade) = if (byHand) ids to bench.grade else own
        return SavedLook(ids, strength, bench.grade, ownIds, ownGrade)
    }

    /** The same for the screens, which only know what is chosen and how to change it. */
    fun choice(favorites: FavoriteIds, onFavorite: (FavoriteCategory, String) -> Unit) = LookChoice(
        catalog = catalog,
        camera = catalog.cameras.firstOrNull { it.id == ids.camera },
        lens = catalog.lenses.firstOrNull { it.id == ids.lens },
        film = catalog.films.firstOrNull { it.id == ids.film },
        strength = strength,
        grade = bench.grade,
        favorites = favorites,
        onCamera = { equip(ids.copy(camera = it.id)) },
        onLens = { equip(ids.copy(lens = it.id)) },
        onFilm = { equip(ids.copy(film = it.id)) },
        onCombo = { take(it.look) },
        onOwn = { takeOwn() },
        onStrength = { strength = it },
        onFavorite = onFavorite,
    )

    companion object {
        /** Keeps the look and the steps on the bench when the phone is turned. */
        fun saver(catalog: RecipeCatalog): Saver<LookState, List<String>> = Saver(
            save = { state ->
                val look = state.saved()
                listOf(look.ids?.encode().orEmpty(), look.strength.encode(), look.ownIds?.encode().orEmpty(), GradePresets.encodeGrade(look.ownGrade).orEmpty()) + state.bench.save()
            },
            restore = { kept ->
                val (ids, strength, ownIds, ownGrade) = kept
                LookState(
                    catalog = catalog,
                    start = SavedLook(
                        ids = LookIds.decode(ids),
                        strength = LookStrength.decode(strength),
                        ownIds = LookIds.decode(ownIds),
                        ownGrade = GradePresets.decodeGrade(ownGrade),
                    ),
                    bench = GradeBench.restore(kept.drop(4)),
                )
            },
        )
    }
}

/** What the equipment comes down to at its chosen strength, with the colours worked on by hand unless [graded] is off. */
fun LookChoice.recipe(graded: Boolean = true): FinalRecipe {
    val look = equipmentRecipe()
    return if (graded) grade.applyTo(look) else look
}

private fun LookChoice.equipmentRecipe(): FinalRecipe {
    if (camera == null || lens == null || film == null) return FinalRecipe.NEUTRAL
    return RecipeCompositor.compose(
        camera = camera,
        lens = lens,
        film = film,
        archetypes = catalog.archetypes,
        lookTagMap = catalog.lookTagMap,
        strength = strength,
    )
}
