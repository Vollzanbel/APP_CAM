package com.retrocam.app.ui.pro

import com.retrocam.app.recipe.BandShift
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.CurveChannel
import com.retrocam.app.recipe.GradeSlider
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.recipe.ToneRegion
import com.retrocam.app.recipe.look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeBenchTest {

    private var time = 0L
    private val bench = GradeBench(clock = { time })

    private fun turn(slider: GradeSlider, value: Float) = bench.change(slider.name, slider.write(bench.grade, value))

    @Test
    fun `one turn of a ring is one step back`() {
        for (step in 1..10) {
            time += 16
            turn(GradeSlider.CONTRAST, step / 20f)
        }
        time += 100
        turn(GradeSlider.FADE, 0.3f)
        assertEquals(0.5f, bench.grade.contrast, 1e-4f)
        bench.undo()
        assertEquals(0f, bench.grade.fade, 0f)
        assertEquals(0.5f, bench.grade.contrast, 1e-4f)
        bench.undo()
        assertTrue(bench.grade.isNeutral)
        assertFalse(bench.canUndo)
        bench.undo()
        assertTrue(bench.grade.isNeutral)
    }

    @Test
    fun `a pause between two turns of the same ring makes two steps`() {
        turn(GradeSlider.CONTRAST, 0.2f)
        time += 5_000
        turn(GradeSlider.CONTRAST, 0.6f)
        bench.undo()
        assertEquals(0.2f, bench.grade.contrast, 1e-4f)
    }

    @Test
    fun `weaker and stronger again gives the same grade`() {
        val grade = ColorGrade(contrast = 0.4f, temperature = -0.2f).withBand(MixerBand.BLUE, BandShift(hue = 0.3f))
        bench.change("preset", grade)
        bench.changeAmount(0.25f)
        assertEquals(0.1f, bench.grade.contrast, 1e-4f)
        assertEquals(grade, bench.base)
        bench.changeAmount(1.5f)
        assertEquals(0.6f, bench.grade.contrast, 1e-4f)
        bench.changeAmount(1f)
        assertEquals(grade, bench.grade)
    }

    @Test
    fun `turning a value of a weakened grade starts from what is seen`() {
        bench.change("preset", ColorGrade(contrast = 0.4f, fade = 0.4f))
        bench.changeAmount(0.5f)
        turn(GradeSlider.CONTRAST, 0.3f)
        assertEquals(1f, bench.amount, 0f)
        assertEquals(0.3f, bench.grade.contrast, 1e-4f)
        assertEquals(0.2f, bench.grade.fade, 1e-4f)
        bench.undo()
        assertEquals(0.5f, bench.amount, 0f)
        assertEquals(0.2f, bench.grade.contrast, 1e-4f)
    }

    @Test
    fun `another look clears the bench`() {
        turn(GradeSlider.CONTRAST, 0.2f)
        bench.start(ColorGrade.NEUTRAL)
        assertTrue(bench.grade.isNeutral)
        assertFalse(bench.canUndo)
    }

    @Test
    fun `every number of the desk reads what it has written`() {
        val numbers = GradeSlider.entries.map(GradeNumbers::of) + MixerBand.entries.flatMap { GradeNumbers.of(it) } +
            ToneRegion.entries.flatMap { GradeNumbers.of(it, hue = 120f) } + CurveChannel.entries.flatMap { GradeNumbers.of(it) }
        assertEquals(numbers.size, numbers.map { it.key }.toSet().size)
        for (number in numbers) {
            assertEquals(number.key, number.rest, number.read(ColorGrade.NEUTRAL), 1e-4f)
            for (value in listOf(number.low, number.low / 2f, number.high / 2f, number.high)) {
                assertEquals(number.key, value, number.read(number.write(ColorGrade.NEUTRAL, value)), 1e-4f)
            }
            assertTrue(number.key, number.write(number.write(ColorGrade.NEUTRAL, number.high), number.rest).isNeutral)
            assertTrue(number.key, number.hint.length in 8..60)
        }
    }

    @Test
    fun `numbers are written the way a camera shows them`() {
        val exposure = GradeNumbers.of(GradeSlider.EXPOSURE)
        assertEquals("+0.5", exposure.text(0.25f))
        assertEquals("-2.0", exposure.text(-1f))
        assertEquals("0", exposure.text(0f))
        assertEquals("+35", GradeNumbers.of(GradeSlider.CONTRAST).text(0.35f))
        assertEquals("-8", GradeNumbers.of(GradeSlider.CONTRAST).text(-0.08f))
        assertEquals("35", GradeNumbers.of(GradeSlider.FADE).text(0.35f))
    }

    @Test
    fun `a wheel keeps its direction while its strength changes`() {
        val strength = GradeNumbers.of(ToneRegion.SHADOWS, hue = 200f).first()
        val blue = strength.write(ColorGrade.NEUTRAL, 0.5f)
        assertEquals(200f, checkNotNull(WheelMath.hue(blue.wheel(ToneRegion.SHADOWS))), 0.1f)
        val weaker = GradeNumbers.of(ToneRegion.SHADOWS, hue = 10f).first().write(blue, 0.2f)
        assertEquals(200f, checkNotNull(WheelMath.hue(weaker.wheel(ToneRegion.SHADOWS))), 0.1f)
        assertNull(WheelMath.hue(ColorGrade.NEUTRAL.wheel(ToneRegion.SHADOWS)))
        assertEquals("Toska", WheelMath.word(200f))
    }
}
