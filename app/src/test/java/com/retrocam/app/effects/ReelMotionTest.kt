package com.retrocam.app.effects

import com.retrocam.app.recipe.ReelSpec
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelMotionTest {

    private val reel = ReelSpec(weave = 1f, flicker = 1f, dust = 0.5f, scratches = 0.5f)

    private fun live(seconds: Float) = FrameRenderParams.forStreamFrame(0, seconds, RenderQuality.VIDEO)

    @Test
    fun `without a reel nothing moves`() {
        assertEquals(ReelMotion(), ReelMotion.of(ReelSpec.NONE, live(3f)))
    }

    @Test
    fun `the film never shows its edge`() {
        val states = (0 until 3000).map { ReelMotion.of(reel, live(it / 60f)) }
        // The cut takes away half of it at each side.
        assertTrue(states.all { abs(it.x) <= it.cut / 2f && abs(it.y) <= it.cut / 2f })
        assertTrue("it does move", states.maxOf { it.y } > 0.003f && states.minOf { it.y } < -0.003f)
        assertTrue("the light changes a little, never much", states.all { abs(it.light) <= 0.086f } && states.maxOf { it.light } > 0.04f)
    }

    @Test
    fun `dust changes with every picture of the film`() {
        assertEquals(ReelMotion.of(reel, live(2.01f)).step, ReelMotion.of(reel, live(2.04f)).step)
        assertNotEquals(ReelMotion.of(reel, live(2.01f)).step, ReelMotion.of(reel, live(2.10f)).step)
        assertTrue(ReelMotion.of(reel, live(50_000f)).step in 0..4095)
    }

    @Test
    fun `a photo stands still and keeps its dust when it is opened again`() {
        val first = ReelMotion.of(reel, FrameRenderParams.forPhoto(marks = 12_345))
        assertEquals(0f, first.x, 0f)
        assertEquals(0f, first.light, 0f)
        assertEquals(first, ReelMotion.of(reel, FrameRenderParams.forPhoto(marks = 12_345)))
        assertNotEquals(first.step, ReelMotion.of(reel, FrameRenderParams.forPhoto(marks = 54_321)).step)
        assertTrue(ReelMotion.of(reel, FrameRenderParams.forPhoto(marks = -7)).step >= 0)
    }
}
