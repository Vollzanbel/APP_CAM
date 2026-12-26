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
import com.retrocam.app.recipe.SavedLook
import com.retrocam.app.recipe.available
import com.retrocam.app.recipe.look
import com.retrocam.app.recipe.named
import com.retrocam.app.recipe.recipe
import com.retrocam.app.ui.pro.GradeBench

/**
 * The look of one picture while it is being chosen: equipment, strength, and the colours worked on by hand
 * on the [bench]. What was put together by hand is remembered while packages are tried, and so is the strength
 * the user likes while a package of their own brings another one.
 */
@Stable
class LookState private constructor(private val catalog: RecipeCatalog, start: SavedLook, private val shelf: ComboShelf, val bench: GradeBench) {

    constructor(catalog: RecipeCatalog, start: SavedLook, shelf: ComboShelf = ComboShelf()) : this(catalog, start, shelf, GradeBench(start.grade))

    var ids: LookIds by mutableStateOf(catalog.available(start.ids))
        private set
    var strength: LookStrength by mutableStateOf(start.strength)
        private set

    /** Null while [strength] is the one the user likes. */
    private var usualStrength by mutableStateOf(start.usualStrength)
    private var own by mutableStateOf(catalog.available(start.ownIds) to start.ownGrade)

    private val byHand: Boolean get() = catalog.named(ids, strength, bench.grade, shelf.combos).byHand

    /** Whatever is turned by hand is how the user likes it from now on. */
    fun strengthen(next: LookStrength) {
        strength = next
        usualStrength = null
    }

    /** Other equipment; the colour work stays on top of it. */
    fun equip(next: LookIds) {
        if (byHand) own = ids to bench.grade
        ids = catalog.available(next)
    }

    /**
     * A whole look at once: a package, or what an earlier photo was made with. One that brings its own [strength]
     * keeps it to itself: the next look gets the usual one again.
     */
    fun take(next: LookIds, grade: ColorGrade = ColorGrade.NEUTRAL, strength: LookStrength? = null) {
        equip(next)
        bench.start(grade)
        val usual = usualStrength ?: this.strength
        this.strength = strength ?: usual
        usualStrength = usual.takeIf { strength != null }
    }

    /** Brings back what was put together by hand before a package was chosen. */
    fun takeOwn() {
        if (!byHand) take(own.first, own.second)
    }

    fun saved(): SavedLook {
        val (ownIds, ownGrade) = if (byHand) ids to bench.grade else own
        return SavedLook(ids, strength, bench.grade, ownIds, ownGrade, usualStrength)
    }

    /** The same for the screens, which only know what is chosen and how to change it. */
    fun choice(favorites: FavoriteIds, onFavorite: (FavoriteCategory, String) -> Unit) = LookChoice(
        catalog = catalog,
        camera = catalog.cameras.firstOrNull { it.id == ids.camera },
        lens = catalog.lenses.firstOrNull { it.id == ids.lens },
        film = catalog.films.firstOrNull { it.id == ids.film },
        strength = strength,
        grade = bench.grade,
        shelf = shelf,
        ownLook = if (byHand) ids else own.first,
        favorites = favorites,
        onCamera = { equip(ids.copy(camera = it.id)) },
        onLens = { equip(ids.copy(lens = it.id)) },
        onFilm = { equip(ids.copy(film = it.id)) },
        onCombo = { take(it.look) },
        onOwnCombo = { take(it.ids, it.grade, it.strength) },
        onTake = { ids, grade -> take(ids, grade) },
        onOwn = { takeOwn() },
        onStrength = { strengthen(it) },
        onFavorite = onFavorite,
    )

    companion object {
        /** Keeps the look and the steps on the bench when the phone is turned. */
        fun saver(catalog: RecipeCatalog, shelf: ComboShelf = ComboShelf()): Saver<LookState, List<String>> = Saver(
            save = { state ->
                val look = state.saved()
                listOf(
                    look.ids?.encode().orEmpty(),
                    look.strength.encode(),
                    look.ownIds?.encode().orEmpty(),
                    GradePresets.encodeGrade(look.ownGrade).orEmpty(),
                    look.usualStrength?.encode().orEmpty(),
                ) + state.bench.save()
            },
            restore = { kept ->
                val (ids, strength, ownIds, ownGrade, usual) = kept
                LookState(
                    catalog = catalog,
                    start = SavedLook(
                        ids = LookIds.decode(ids),
                        strength = LookStrength.decode(strength),
                        ownIds = LookIds.decode(ownIds),
                        ownGrade = GradePresets.decodeGrade(ownGrade),
                        usualStrength = usual.ifEmpty { null }?.let(LookStrength::decode),
                    ),
                    shelf = shelf,
                    bench = GradeBench.restore(kept.drop(5)),
                )
            },
        )
    }
}

/** What the equipment comes down to at its chosen strength, with the colours worked on by hand unless [graded] is off. */
fun LookChoice.recipe(graded: Boolean = true): FinalRecipe {
    val colours = if (graded) grade else ColorGrade.NEUTRAL
    return ids?.let { catalog.recipe(it, strength, colours) } ?: colours.applyTo(FinalRecipe.NEUTRAL)
}
