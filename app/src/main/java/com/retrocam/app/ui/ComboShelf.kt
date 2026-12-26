package com.retrocam.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.OwnCombos

/** The packages the user made. The camera and both editors share one shelf; every change of it goes to [onSave]. */
@Stable
class ComboShelf(start: List<OwnCombo> = emptyList(), private val onSave: (List<OwnCombo>) -> Unit = {}) {

    var combos: List<OwnCombo> by mutableStateOf(start)
        private set

    fun keep(combo: OwnCombo) = change(OwnCombos.with(combos, combo))

    fun rename(combo: OwnCombo, name: String) = change(OwnCombos.renamed(combos, combo, name))

    fun remove(combo: OwnCombo) = change(combos - combo)

    private fun change(next: List<OwnCombo>) {
        if (next == combos) return
        combos = next
        onSave(next)
    }
}
