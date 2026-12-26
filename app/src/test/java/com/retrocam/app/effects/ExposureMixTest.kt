package com.retrocam.app.effects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposureMixTest {

    private val lights = listOf(0f, 0.02f, 0.18f, 0.5f, 0.83f, 1f)

    private fun ExposureMix.all(vararg exposures: Float): Float =
        exposures.drop(1).foldIndexed(exposures[0]) { place, film, now -> blend(film, now, ExposureMix.share(place + 1)) }

    @Test
    fun theSameLightTwiceStaysWhatItIs() {
        for (light in lights) for (mix in listOf(ExposureMix.EVEN, ExposureMix.LIGHTER, ExposureMix.DARKER)) {
            assertEquals("$mix $light", light, mix.all(light, light, light), 1e-4f)
        }
    }

    @Test
    fun itDoesNotMatterWhichPhotoCameFirst() {
        for (mix in ExposureMix.entries) for (a in lights) for (b in lights) for (c in lights) {
            assertEquals("$mix $a $b $c", mix.all(a, b, c), mix.all(c, a, b), 2e-3f)
        }
    }

    @Test
    fun blackLeavesTheOtherPhotoAloneWhereLightAddsUp() {
        for (light in lights) for (mix in listOf(ExposureMix.ADD, ExposureMix.LIGHTER)) {
            assertEquals("$mix $light", light, mix.all(light, 0f), 1e-4f)
            assertEquals("$mix $light", light, mix.all(0f, light), 1e-4f)
        }
    }

    @Test
    fun addingLightNeverDarkensAndNeverGoesBeyondWhite() {
        for (a in lights) for (b in lights) {
            val both = ExposureMix.ADD.all(a, b)
            assertTrue("$a $b $both", both <= 1f + 1e-4f && both >= maxOf(a, b) - 1e-4f)
        }
    }

    @Test
    fun evenExposuresShareTheLight() {
        // Half of the light of white is much brighter to the eye than the middle between black and white.
        val half = ExposureMix.EVEN.all(1f, 0f)
        assertTrue("$half", half in 0.70f..0.78f)
        val third = ExposureMix.EVEN.all(1f, 0f, 0f)
        assertTrue("$third", third < half && third > 0.5f)
        assertEquals(third, ExposureMix.EVEN.all(0f, 0f, 1f), 1e-3f)
    }

    @Test
    fun everyWayIsReachedAndExplained() {
        var mix = ExposureMix.EVEN
        val seen = generateSequence { mix.also { mix = it.next() } }.take(ExposureMix.entries.size).toSet()
        assertEquals(ExposureMix.entries.toSet(), seen)
        assertEquals(ExposureMix.EVEN, mix)
        assertEquals(ExposureMix.entries.size, ExposureMix.entries.map { it.label }.toSet().size)
        assertTrue(ExposureMix.entries.all { it.about.length in 20..110 })
    }
}
