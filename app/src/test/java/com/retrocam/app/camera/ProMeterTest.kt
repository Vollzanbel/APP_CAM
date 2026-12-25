package com.retrocam.app.camera

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProMeterTest {

    /** A phone brightens the dark parts of a picture and holds back the bright ones, like this curve. */
    private fun screen(light: Double) = (1.0 - exp(-light)).toFloat()

    private fun taught(brightness: Float, ev: Float = 0f) = ProMeter().apply { repeat(30) { learn(brightness, ev) } }

    @Test
    fun whatTheCameraChoseIsTheMiddle() {
        assertEquals(0f, taught(0.24f).stops(0.24f), 0.02f)
        assertEquals(1f, taught(0.24f).stops(0.48f), 0.02f)
        assertEquals(-2f, taught(0.24f).stops(0.06f), 0.02f)
        assertEquals("a brighter picture was asked for", 0f, taught(0.36f, ev = 1f).stops(0.18f), 0.02f)
        assertEquals("a black wall must not become the middle", taught(0.05f).stops(0.05f), taught(0.001f).stops(0.05f), 0.001f)
    }

    @Test
    fun theOtherValueFollowsTheLight() {
        for (scene in listOf(0.02, 0.2, 5.0, 40.0)) {
            val meter = taught(0.2f)
            var light = 1.0
            var last = 0f
            var turns = 0
            repeat(40) {
                val now = screen(light * scene)
                val next = meter.correct(light, now, ev = 0f) ?: return@repeat
                val step = log2(next / light).toFloat()
                if (step * last < 0f) turns++
                last = step
                light = next
            }
            val left = abs(log2(screen(light * scene) / 0.2f))
            assertTrue("scene $scene ends $left stops away", left < 0.13f)
            assertTrue("scene $scene swings $turns times", turns <= 1)
        }
    }

    @Test
    fun aRightPictureIsLeftAlone() {
        val meter = taught(0.2f)
        assertNull(meter.correct(100.0, 0.205f, ev = 0f))
        assertNull(meter.correct(100.0, 0.4f, ev = 1f))
        assertTrue(checkNotNull(meter.correct(100.0, 0.2f, ev = 1f)) > 100.0)
        assertEquals("the whole way at once", 400.0, meter.wanted(100.0, 0.05f, ev = 0f), 12.0)
    }

    @Test
    fun theNeedleIsCalmButNotLate() {
        val meter = taught(0.2f)
        meter.stops(0.2f)
        assertTrue("a flicker is damped", meter.stops(0.24f) < 0.2f)
        assertEquals("a new scene is shown at once", 2f, meter.stops(0.8f), 0.05f)
    }

    @Test
    fun theMiddleOfThePictureCountsMore() {
        fun picture(white: (Int, Int) -> Boolean) = ProMeter.brightness(IntArray(24 * 24) { if (white(it % 24, it / 24)) -1 else 0xFF000000.toInt() }, 24, 24)
        assertEquals(1f, picture { _, _ -> true }, 0.001f)
        assertEquals(0f, picture { _, _ -> false }, 0.001f)
        val middle = picture { x, y -> x in 6..17 && y in 6..17 }
        val corners = picture { x, y -> (x < 6 || x > 17) && (y < 6 || y > 17) }
        assertTrue("$middle against $corners", middle > corners * 1.4f)
        val grey = ProMeter.brightness(IntArray(100) { 0xFF767676.toInt() }, 10, 10)
        assertEquals("a middle grey on the screen is 18 % of the light", 0.18f, grey, 0.005f)
    }
}
