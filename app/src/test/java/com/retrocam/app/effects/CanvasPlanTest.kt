package com.retrocam.app.effects

import com.retrocam.app.recipe.SignalSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasPlanTest {

    private val tape = SignalSpec(lines = 240, bleed = 0.5f)

    @Test
    fun `the lines count along the short side`() {
        val wide = CanvasPlan.of(tape, 4f / 3f, 1440)
        assertEquals(320 to 240, wide.width to wide.height)
        val tall = CanvasPlan.of(tape, 3f / 4f, 1440)
        assertEquals(240 to 320, tall.width to tall.height)
    }

    @Test
    fun `a finer picture is read more often for each point`() {
        assertEquals(1, CanvasPlan.of(tape, 1f, 240).steps)
        assertEquals(3, CanvasPlan.of(tape, 1f, 1080).steps)
        assertEquals(8, CanvasPlan.of(tape, 1f, 3000).steps)
        assertEquals("never more than the chip can take", 16, CanvasPlan.of(tape.copy(lines = 48), 1f, 9000).steps)
    }

    @Test
    fun `only the steps that a signal needs are done`() {
        fun stages(signal: SignalSpec) = CanvasPlan.of(signal, 1f, 1080).stages
        assertEquals(emptyList<Int>(), stages(SignalSpec(lines = 480)))
        assertEquals(listOf(CanvasPlan.TAPE), stages(tape))
        assertEquals(listOf(CanvasPlan.TAPE), stages(SignalSpec(lines = 112, tones = listOf("#000000", "#FFFFFF"))))
        assertEquals("one tone is no choice", emptyList<Int>(), stages(SignalSpec(lines = 112, tones = listOf("#000000"))))
        assertEquals(listOf(CanvasPlan.PACK, CanvasPlan.UNPACK), stages(SignalSpec(lines = 480, blocks = 0.4f)))
        assertEquals(listOf(CanvasPlan.TAPE, CanvasPlan.PACK, CanvasPlan.UNPACK), stages(tape.copy(blocks = 0.4f)))
    }

    @Test
    fun `tape is disturbed anew thirty times in a second and once in a photo`() {
        val plan = CanvasPlan.of(tape, 1f, 1080)
        fun live(seconds: Float) = plan.moment(FrameRenderParams.forStreamFrame(0, seconds, RenderQuality.VIDEO))
        assertEquals(live(1.001f), live(1.02f))
        assertNotEquals(live(1.001f), live(1.04f))
        assertTrue("small enough for a shader after hours", live(20_000f) in 0..2047)
        assertEquals(plan.moment(FrameRenderParams.forPhoto(marks = -5)), plan.moment(FrameRenderParams.forPhoto(marks = -5)))
        assertTrue(plan.moment(FrameRenderParams.forPhoto(marks = Int.MIN_VALUE)) in 0..2047)
    }

    @Test
    fun `the light of lamps is worked out alike for screen and photo`() {
        assertEquals(270 to 360, GlowPlan.size(270, 0.75f))
        assertEquals(360 to 270, GlowPlan.size(270, 4f / 3f))
        assertEquals("short rays still get enough readings", 8, GlowPlan.taps(0.01f))
        assertEquals("and long ones not too many", 140, GlowPlan.taps(9f))
        assertEquals(Math.PI.toFloat() / 2f, GlowPlan.angle(90f), 1e-6f)
    }
}
