package com.retrocam.app.recipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnComboTest {

    private val pack = appCatalog.combos.first()
    private val gear = LookIds(appCatalog.cameras[3].id, appCatalog.lenses[2].id, appCatalog.films[4].id)
    private val warm = ColorGrade(temperature = 0.3f, wheels = mapOf(ToneRegion.SHADOWS to WheelShift(0.1f, -0.2f, 0.3f)))
    private val soft = LookStrength.FULL.with(LookPart.ALL, 0.6f).with(LookPart.LENS, 1.25f)
    private val own = listOf(OwnCombo("Sore di teras", gear, soft, warm), OwnCombo("Rapat", gear))

    @Test
    fun `packages come back as they were kept`() {
        assertEquals(own, OwnCombos.decode(OwnCombos.encode(own)))
        assertEquals(emptyList<OwnCombo>(), OwnCombos.decode(null))
        assertEquals(emptyList<OwnCombo>(), OwnCombos.decode("{ rusak"))
    }

    @Test
    fun `a broken entry does not take the others with it`() {
        val raw = OwnCombos.encode(own).dropLast(1) + """,{"name":"Rusak"},{"name":"Kosong","look":"a|b","strength":"1"},7]"""
        assertEquals(own, OwnCombos.decode(raw))
    }

    @Test
    fun `the same name takes the place of the older one`() {
        val changed = OwnCombos.with(own, OwnCombo("SORE  di teras ", pack.look))
        assertEquals(listOf("SORE di teras", "Rapat"), changed.map { it.name })
        assertEquals(pack.look, changed.first().ids)
        assertEquals(listOf("Sore di teras", "Rapat", "Paket 1"), OwnCombos.with(own, OwnCombo("  ", gear)).map { it.name })
        assertEquals("Paket 2", OwnCombos.nextName(own + OwnCombo("paket 1", gear)))
    }

    @Test
    fun `another name never replaces a package`() {
        assertEquals(listOf("Sore di teras", "Sore di teras 2"), OwnCombos.renamed(own, own[1], "Sore di teras").map { it.name })
        assertEquals(listOf("Malam", "Rapat"), OwnCombos.renamed(own, own[0], " Malam ").map { it.name })
        assertEquals("nothing typed changes nothing", own, OwnCombos.renamed(own, own[0], "  "))
        val long = "a".repeat(40)
        val twice = OwnCombos.renamed(OwnCombos.with(own, OwnCombo(long, gear)), own[0], long)
        assertTrue(twice.all { it.name.length <= OwnCombos.NAME_LENGTH })
        assertEquals(3, twice.map { it.name }.toSet().size)
    }

    @Test
    fun `a look finds its package`() {
        fun named(ids: LookIds, strength: LookStrength = LookStrength.FULL, grade: ColorGrade = ColorGrade.NEUTRAL) = appCatalog.named(ids, strength, grade, own)
        assertEquals("Rapat", named(gear).name)
        assertTrue(named(gear).kept)
        assertEquals("Sore di teras", named(gear, soft, warm).name)
        assertTrue(named(gear, soft, warm).kept)
        // Turned up or down it is still that package, only not as it was kept.
        assertEquals("Sore di teras", named(gear, grade = warm).name)
        assertFalse(named(gear, grade = warm).kept)
        assertEquals(pack, named(pack.look).combo)
        assertTrue(named(pack.look).kept)
        assertFalse(named(pack.look, soft).kept)
        // Other colours make something else of it.
        assertNull(named(pack.look, grade = warm).name)
        assertTrue(named(pack.look, grade = warm).byHand)
    }

    @Test
    fun `a package of the app at the kept strength is the one of the user`() {
        val quiet = OwnCombo("Tipis", pack.look, soft)
        assertEquals(quiet, appCatalog.named(pack.look, soft, ColorGrade.NEUTRAL, listOf(quiet)).own)
        assertEquals(pack, appCatalog.named(pack.look, LookStrength.FULL, ColorGrade.NEUTRAL, listOf(quiet)).combo)
    }
}
