package com.retrocam.app.ui

import androidx.compose.runtime.saveable.SaverScope
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.SavedLook
import com.retrocam.app.recipe.appCatalog
import com.retrocam.app.recipe.available
import com.retrocam.app.recipe.comboOf
import com.retrocam.app.recipe.look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookStateTest {

    private val catalog = appCatalog
    private val pack = catalog.combos[2]
    private val warm = ColorGrade(temperature = 0.3f)

    /** Not a package. */
    private val byHand = catalog.cameras.map { LookIds(it.id, catalog.lenses[1].id, catalog.films[1].id) }.first { catalog.comboOf(it) == null }

    private val soft = LookStrength.FULL.with(LookPart.ALL, 0.4f)
    private val usual = LookStrength.FULL.with(LookPart.ALL, 0.8f)

    private fun state(ids: LookIds = byHand, grade: ColorGrade = ColorGrade.NEUTRAL, shelf: ComboShelf = ComboShelf()) = LookState(catalog, SavedLook(ids, grade = grade), shelf)
    private fun LookState.choice() = choice(FavoriteIds()) { _, _ -> }

    @Test
    fun `a package brings its own colours and the look made by hand can come back`() {
        val state = state(grade = warm)
        state.choice().onCombo(pack)
        assertEquals(pack.look, state.ids)
        assertTrue(state.bench.grade.isNeutral)
        assertEquals(pack, state.choice().named.combo)
        state.choice().onOwn()
        assertEquals(byHand, state.ids)
        assertEquals(warm, state.bench.grade)
        assertNull(state.choice().named.combo)
    }

    @Test
    fun `other equipment keeps the colour work`() {
        val state = state(grade = warm)
        val other = catalog.cameras.last()
        state.choice().onCamera(other)
        assertEquals(byHand.copy(camera = other.id), state.ids)
        assertEquals(warm, state.bench.grade)
    }

    @Test
    fun `a package with other colours counts as made by hand, until the change is taken back`() {
        val state = state()
        state.choice().onCombo(pack)
        state.bench.change("x", warm)
        assertNull(state.choice().named.combo)
        assertEquals(pack.look, state.saved().ownIds)
        assertEquals(warm, state.saved().ownGrade)
        state.bench.undo()
        assertEquals(pack, state.choice().named.combo)
        assertEquals(byHand, state.saved().ownIds)
    }

    @Test
    fun `one package after another keeps the look made by hand`() {
        val state = state()
        repeat(3) { state.choice().onCombo(pack) }
        assertEquals(byHand, state.saved().ownIds)
        state.choice().onOwn()
        state.choice().onOwn()
        assertEquals(byHand, state.ids)
    }

    @Test
    fun `turning the phone keeps the look and every step back`() {
        val state = state()
        state.strengthen(LookStrength.FULL.with(LookPart.ALL, 0.6f))
        state.bench.change("x", warm)
        state.bench.change("y", warm.copy(contrast = 0.2f))
        val scope = SaverScope { true }
        val saver = LookState.saver(catalog)
        val kept = checkNotNull(with(saver) { scope.save(state) })
        val back = checkNotNull(saver.restore(kept))
        assertEquals(state.saved(), back.saved())
        back.bench.undo()
        assertEquals(warm, back.bench.grade)
        back.bench.undo()
        assertTrue(back.bench.grade.isNeutral)
        assertFalse(back.bench.canUndo)
    }

    @Test
    fun `a package of the user brings its own strength, and the usual one comes back with the next look`() {
        val state = state()
        state.choice().onStrength(usual)
        state.choice().onOwnCombo(OwnCombo("Sore", byHand, soft, warm))
        assertEquals(soft, state.strength)
        assertEquals(warm, state.bench.grade)
        // The phone is turned in between.
        val saver = LookState.saver(catalog)
        val back = checkNotNull(saver.restore(checkNotNull(with(saver) { SaverScope { true }.save(state) })))
        for (now in listOf(state, back)) {
            now.choice().onCombo(pack)
            assertEquals(usual, now.strength)
        }
    }

    @Test
    fun `a strength that was turned by hand stays with the next look`() {
        val state = state()
        state.choice().onOwnCombo(OwnCombo("Sore", byHand, soft))
        state.choice().onStrength(usual)
        state.choice().onCombo(pack)
        assertEquals(usual, state.strength)
    }

    @Test
    fun `what is kept as a package is no longer made by hand, until it is removed again`() {
        val shelf = ComboShelf()
        val state = state(grade = warm, shelf = shelf)
        assertTrue(state.choice().named.byHand)
        assertEquals("Paket 1", state.choice().suggestedName)
        state.choice().keep("Sore di teras")
        assertEquals("Sore di teras", state.choice().named.name)
        assertTrue(state.choice().named.kept)
        state.choice().onStrength(soft)
        assertEquals("the same package, only weaker", "Sore di teras", state.choice().named.name)
        assertFalse(state.choice().named.kept)
        shelf.remove(shelf.combos.single())
        assertTrue(state.choice().named.byHand)
    }

    @Test
    fun `a package of the app that was turned down gets a name of its own`() {
        val state = state()
        state.choice().onCombo(pack)
        state.choice().onStrength(soft)
        val name = state.choice().suggestedName
        assertTrue(name, name.endsWith(" saya") && name != pack.displayName)
        state.choice().keep(name)
        assertEquals(name, state.choice().named.name)
        state.choice().onStrength(LookStrength.FULL)
        assertEquals(pack, state.choice().named.combo)
    }

    @Test
    fun `equipment that is gone is replaced`() {
        assertEquals(catalog.available(null).copy(lens = byHand.lens), state(LookIds("gone", byHand.lens, "gone")).ids)
    }
}
