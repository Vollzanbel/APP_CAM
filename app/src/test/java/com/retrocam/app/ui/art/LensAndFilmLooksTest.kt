package com.retrocam.app.ui.art

import com.retrocam.app.recipe.appCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LensAndFilmLooksTest {

    @Test
    fun lensesLookDifferentFromEachOther() {
        val same = appCatalog.lenses.groupBy { LensLook.of(it) }.filterValues { it.size > 1 }
        assertEquals(emptyList<List<String>>(), same.values.map { lenses -> lenses.map { it.id } })
    }

    @Test
    fun whatALensDoesCanBeSeenInItsPicture() {
        for (lens in appCatalog.lenses) {
            val look = LensLook.of(lens)
            // Dark corners alone need no sign: the rim of the glass shows them.
            val special = lens.softness >= 0.95f || !lens.trick.copy(circle = 0f).isNone
            assertEquals(lens.id, special, look.mark != LensMark.NONE)
        }
    }

    @Test
    fun everyKindOfFilmHasItsOwnForm() {
        val forms = appCatalog.films.groupBy { FilmLook.of(it, listOf(BlueCoat, GreenCoat, AmberCoat, MagentaCoat)).form }
        assertEquals(FilmForm.entries.toSet(), forms.keys)
        assertTrue(forms.getValue(FilmForm.REEL).all { it.archetype == "cinema_film" })
        assertTrue(forms.getValue(FilmForm.PRINT).all { it.archetype == "historic_print" })
    }
}
