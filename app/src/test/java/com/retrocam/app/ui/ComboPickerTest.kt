package com.retrocam.app.ui

import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.ComboGroup
import com.retrocam.app.recipe.ComboSearch
import com.retrocam.app.recipe.FavoriteIds
import com.retrocam.app.recipe.FlashUse
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.ShootingSetup
import com.retrocam.app.recipe.appCatalog
import com.retrocam.app.recipe.look
import com.retrocam.app.recipe.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboPickerTest {

    private val combos = appCatalog.combos
    private val search = ComboSearch(appCatalog)
    private val own = listOf(
        OwnCombo("Kopi tiap pagi", combos[3].look),
        OwnCombo("Sore di teras", combos[0].look, LookStrength.FULL.with(LookPart.ALL, 0.6f)),
    )

    private fun lines(own: List<OwnCombo> = emptyList(), liked: Set<String> = emptySet(), tab: String? = null, query: String = "") =
        ComboLine.of(search, own, FavoriteIds(comboIds = liked), tab, query)

    private fun ready(lines: List<ComboLine>) = lines.filterIsInstance<ComboLine.Ready>().map { it.combo }

    @Test
    fun everyPackageIsListedOnceUnderItsGroup() {
        val lines = lines(own)
        assertEquals("a list with the same key twice crashes", lines.size, lines.map { it.key }.toSet().size)
        assertEquals(combos.toSet(), ready(lines).toSet())
        assertEquals(combos.size, ready(lines).size)
        assertEquals(ComboGroup.entries.map { it.label }, lines.filterIsInstance<ComboLine.Title>().map { it.text })
        assertEquals("the own ones come before all others", listOf(ComboLine.ByHand.key) + own.map { "own ${it.name}" }, lines.take(3).map { it.key })
    }

    @Test
    fun favouritesMoveToTheTopAndAreNotListedTwice() {
        val liked = combos.last()
        val lines = lines(liked = setOf(liked.id))
        assertEquals("Favorit", (lines[1] as ComboLine.Title).text)
        assertEquals(liked, (lines[2] as ComboLine.Ready).combo)
        assertEquals(combos.size, ready(lines).size)
        val inGroup = ready(lines(liked = setOf(liked.id), tab = liked.group.label))
        assertEquals(liked, inGroup.first())
    }

    @Test
    fun aTabShowsOnlyWhatBelongsThere() {
        for (group in ComboGroup.entries) {
            val inGroup = ready(lines(own, tab = group.label))
            assertTrue(group.label, inGroup.isNotEmpty() && inGroup.all { it.group == group })
        }
        assertEquals(own.map { "own ${it.name}" }, lines(own, tab = ComboLine.MINE).drop(1).map { it.key })
        assertEquals("somebody new is told how to get one", listOf(ComboLine.ByHand, ComboLine.NoneYet), lines(tab = ComboLine.MINE))
    }

    @Test
    fun whoeverSearchesGetsTheBestAnswerFirst() {
        val found = lines(own, query = "kopi")
        assertEquals("own Kopi tiap pagi", found.first().key)
        assertTrue(found.none { it is ComboLine.Title || it is ComboLine.ByHand })
        assertEquals(search.find("kopi"), ready(found))
        assertTrue(lines(own, query = "tidakadayangbegini").isEmpty())
        assertTrue(lines(tab = ComboLine.MINE, query = "tidakadayangbegini").isEmpty())
    }

    @Test
    fun theLookInUseIsFoundInTheList() {
        val keys = lines(own).map { it.key }
        val looks = combos.map { it.look } + combos.first().look.copy(film = "film_netral", lens = "lens_bawaan")
        for (ids in looks) for (strength in listOf(LookStrength.FULL, LookStrength.FULL.with(LookPart.ALL, 0.6f))) {
            assertTrue("$ids", ComboLine.keyOf(appCatalog.named(ids, strength, ColorGrade.NEUTRAL, own)) in keys)
        }
        assertEquals("own Sore di teras", ComboLine.keyOf(appCatalog.named(own[1].ids, own[1].strength, ColorGrade.NEUTRAL, own)))
    }

    @Test
    fun theSettingsAreToldInFewWords() {
        assertEquals(listOf("Flash mati", "Zoom 1x"), ShootingSetup().words())
        assertEquals(
            listOf("Flash nyala", "Zoom 1.5x", "Cahaya +0.3", "Timer 10 detik", "Cap tanggal nyala"),
            ShootingSetup(FlashUse.ON, zoom = 1.5f, light = 0.3f, stamp = true, timer = 10).words(),
        )
        assertEquals("a lamp that stays on films", "Lampu nyala", ShootingSetup(FlashUse.ON).words(films = true).first())
        assertEquals("nothing flashes by itself while filming", "Lampu mati", ShootingSetup(FlashUse.AUTO).words(films = true).first())
    }
}
