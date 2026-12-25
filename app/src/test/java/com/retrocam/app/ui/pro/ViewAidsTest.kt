package com.retrocam.app.ui.pro

import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.GradeSlider
import com.retrocam.app.recipe.ToneRegion
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewAidsTest {

    @Test
    fun `a histogram counts every channel for itself`() {
        val pixels = IntArray(1_000) { if (it < 500) 0xFFFF0000.toInt() else 0xFF000000.toInt() + (it % 256) * 0x010101 }
        val histogram = Histogram.of(pixels)
        assertEquals(Histogram.BINS, histogram.luma.size)
        assertEquals(1f, histogram.red.last(), 0f)
        assertEquals(1f, histogram.green.first(), 0f)
        assertTrue(histogram.blue.all { it in 0f..1f })
        assertEquals(0f, Histogram.of(IntArray(500) { 0xFFFF0000.toInt() }).green.last(), 0f)
    }

    @Test
    fun `one plain tone does not flatten the rest`() {
        // Nine tenths of the picture are a white wall.
        val pixels = IntArray(6_400) { if (it < 5_760) 0xFFF8F8F8.toInt() else (it % 64 * 4).let { v -> 0xFF000000.toInt() + v * 0x010101 } }
        assertTrue(Histogram.of(pixels).luma[20] > 0.8f)
    }

    @Test
    fun `lost parts are counted at both ends`() {
        val pixels = IntArray(100) { if (it < 10) 0xFF000000.toInt() else if (it < 30) 0xFFFFFFFF.toInt() else 0xFF808080.toInt() }
        val histogram = Histogram.of(pixels)
        assertEquals(0.1f, histogram.lostDark, 1e-4f)
        assertEquals(0.2f, histogram.lostBright, 1e-4f)
        assertEquals(0f, Histogram.of(IntArray(0)).lostBright, 0f)
    }

    @Test
    fun `the level knows how the phone is held`() {
        assertEquals(0f, lean(0f, 9.81f, 0f, 0), 0.01f)
        // Turned clockwise the left side of the phone points up.
        assertEquals(10f, lean(-1.7034f, 9.661f, 0f, 0), 0.05f)
        // On its side, with the screen turned along: straight again.
        assertEquals(0f, lean(9.81f, 0f, 0f, 90), 0.01f)
        assertEquals(0f, lean(-9.81f, 0f, 0f, 270), 0.01f)
        // On its side with a locked screen: straight, but upright on the screen.
        assertEquals(90f, lean(-9.81f, 0f, 0f, 0), 0.01f)
        assertEquals(0f, LevelMath.error(90f), 0.01f)
        assertEquals(-3f, LevelMath.error(87f), 0.01f)
        assertNull(LevelMath.lean(0.5f, 0.5f, 9.7f, 0))
    }

    @Test
    fun `the level is calm but follows a turn`() {
        var shown: Float? = null
        repeat(40) { shown = LevelMath.smooth(shown, if (it % 2 == 0) 0.4f else -0.4f) }
        assertEquals(0f, checkNotNull(shown), 0.15f)
        repeat(20) { shown = LevelMath.smooth(shown, 178f) }
        assertEquals(178f, checkNotNull(shown), 1.5f)
        assertTrue(kotlin.math.abs(LevelMath.smooth(179f, -179f)) > 178f)
    }

    private fun lean(x: Float, y: Float, z: Float, display: Int) = checkNotNull(LevelMath.lean(x, y, z, display))

    @Test
    fun `aids on the picture never hide each other`() {
        val aids = ViewAids(zebra = ZebraLevel.LATE, peaking = PeakingMode.AUTO)
        assertEquals(0.95f, aids.assist(false, 0.5f, 0.5f).zebra)
        assertFalse(aids.assist(manualFocus = false, 0.5f, 0.5f).peaking)
        assertTrue(aids.assist(manualFocus = true, 0.5f, 0.5f).peaking)
        val zones = aids.copy(falseColour = true).assist(manualFocus = true, 0.5f, 0.5f)
        assertNull(zones.zebra)
        assertFalse(zones.peaking)
        assertTrue(zones.falseColour)
        assertFalse(ViewAids(peaking = PeakingMode.ON, grid = GridKind.THIRDS).any)
        assertTrue(ViewAids(level = true).any)
    }

    @Test
    fun `the desk remembers every page`() {
        val desk = DeskState()
        desk.tab = DeskTab.CURVES
        desk.choose(DeskTab.CURVES, "RED_2")
        desk.choose(DeskTab.LIGHT, GradeSlider.FADE.name)
        desk.channel = CurveChannel.RED
        desk.point(ToneRegion.ALL, 400f)
        assertEquals(40f, desk.direction(ToneRegion.ALL), 0.01f)
        val restored = DeskState.restore(desk.save())
        assertEquals(DeskTab.CURVES, restored.tab)
        assertEquals("RED_2", restored.field(DeskTab.CURVES))
        assertEquals(GradeSlider.FADE.name, restored.field(DeskTab.LIGHT))
        assertEquals(CurveChannel.RED, restored.channel)
    }
}
