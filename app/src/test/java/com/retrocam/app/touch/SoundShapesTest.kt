package com.retrocam.app.touch

import com.retrocam.app.ui.kit.Feel
import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundShapesTest {

    @Test
    fun sounds_areShortAudibleAndEndQuietly() {
        for (feel in Feel.entries) {
            val samples = SoundShapes.of(feel)
            val loudest = samples.maxOf { abs(it.toInt()) }
            assertTrue("$feel is heard", loudest > 3_000)
            assertTrue("$feel is not harsh", loudest < 22_000)
            assertTrue("$feel is short", samples.size < SoundShapes.SAMPLE_RATE / 2)
            assertTrue("$feel ends without a crack", abs(samples.last().toInt()) < 40)
            assertArrayEquals("$feel is the same every time", samples, SoundShapes.of(feel))
        }
    }

    @Test
    fun heavyPartsSoundDeeperThanSmallLines() {
        assertTrue(crossings(Feel.LAND) < crossings(Feel.TICK) * 0.5f)
        assertTrue(crossings(Feel.STOP) < crossings(Feel.RELEASE) * 0.7f)
    }

    /** How often the wave changes its sign per second, a rough measure of its pitch. */
    private fun crossings(feel: Feel): Float {
        val samples = SoundShapes.of(feel).take(SoundShapes.SAMPLE_RATE / 90)
        return samples.zipWithNext().count { (a, b) -> (a < 0) != (b < 0) }.toFloat()
    }
}
