package com.retrocam.app.ui

import androidx.compose.runtime.saveable.Saver
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.GradePresets
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.RecipeCompositor

/** Lets the chosen equipment survive turning the phone. */
val LookIdsSaver: Saver<LookIds, String> = Saver(save = { it.encode() }, restore = LookIds::decode)

val LookStrengthSaver: Saver<LookStrength, String> = Saver(save = { it.encode() }, restore = LookStrength::decode)

val ColorGradeSaver: Saver<ColorGrade, String> = Saver(save = { GradePresets.encodeGrade(it).orEmpty() }, restore = GradePresets::decodeGrade)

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
