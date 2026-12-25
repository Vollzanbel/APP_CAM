package com.retrocam.app.camera

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhitePointTest {

    @Test
    fun lightHasTheColourOfTheTables() {
        // Standard light A, D50 and D65 of the CIE.
        for ((kelvin, x, y) in listOf(Triple(2_856, 0.4476f, 0.4074f), Triple(5_003, 0.3457f, 0.3585f), Triple(6_504, 0.3127f, 0.3290f))) {
            val light = LightColour.xy(kelvin)
            assertEquals("x at $kelvin K", x, light.first, 0.003f)
            assertEquals("y at $kelvin K", y, light.second, 0.003f)
        }
    }

    @Test
    fun aSensorThatSeesLikeAScreenNeedsNothingInDaylight() {
        val daylight = screenSensor.gains(6_504)
        assertEquals(1f, daylight.red / daylight.green, 0.02f)
        assertEquals(1f, daylight.blue / daylight.green, 0.02f)
        // Light of a bulb on a screen: linear 1.845, 0.826, 0.233.
        val bulb = screenSensor.gains(2_856)
        assertEquals(0.826f / 1.845f, bulb.red / bulb.green, 0.02f)
        assertEquals(0.826f / 0.233f, bulb.blue / bulb.green, 0.12f)
    }

    @Test
    fun theTemperatureIsFoundAgain() {
        for (sensor in listOf(screenSensor, twoLights)) {
            for (kelvin in 2_000..10_000 step 250) {
                val found = sensor.kelvin(sensor.gains(kelvin))
                assertTrue("$kelvin K was read as $found K", abs(1e6f / found - 1e6f / kelvin) < 2f)
            }
        }
    }

    @Test
    fun aHigherNumberAlwaysMakesThePictureWarmer() {
        for (sensor in listOf(screenSensor, twoLights)) {
            val warmth = KelvinScale.lines.map { sensor.gains(it).let { gains -> gains.red / gains.blue } }
            for ((before, after) in warmth.zipWithNext()) assertTrue("$before then $after", after > before)
        }
    }

    @Test
    fun noColourIsEverLowered() {
        for (kelvin in KelvinScale.lines) {
            val gains = twoLights.gains(kelvin)
            assertEquals(1f, minOf(gains.red, gains.green, gains.blue), 1e-4f)
        }
    }

    @Test
    fun numbersWithoutSenseAreNotUsed() {
        assertTrue(screenSensor.isPlausible)
        assertTrue(twoLights.isPlausible)
        assertFalse("never filled in", WhitePoint(WhitePoint.Calibration(6_500, FloatArray(9))).isPlausible)
        val swapped = FloatArray(9) { XYZ_TO_SCREEN[(2 - it / 3) * 3 + it % 3] }
        assertFalse("red and blue mixed up", WhitePoint(WhitePoint.Calibration(6_500, swapped)).isPlausible)
        assertNull(WhitePoint.kelvinOfLight(0))
        assertEquals(6_500, WhitePoint.kelvinOfLight(21))
    }

    @Test
    fun matricesAreMultipliedInTheRightOrder() {
        val turn = floatArrayOf(0f, 1f, 0f, 0f, 0f, 1f, 1f, 0f, 0f)
        val numbers = FloatArray(9) { it + 1f }
        assertTrue(floatArrayOf(4f, 5f, 6f, 7f, 8f, 9f, 1f, 2f, 3f).contentEquals(WhitePoint.product(turn, numbers)))
    }

    @Test
    fun theRingHasRoundNumbersAndEvenSteps() {
        assertEquals(0f, KelvinScale.place(KelvinScale.MIN), 1e-4f)
        for (kelvin in KelvinScale.lines) assertEquals(kelvin, KelvinScale.at(KelvinScale.place(kelvin)))
        val places = KelvinScale.lines.map(KelvinScale::place)
        assertEquals(places.sorted(), places)
        assertTrue(places.all { it in KelvinScale.places })
        val shown = (0..160).map { KelvinScale.at(it / 2f) }
        assertEquals("never jumps back", shown.sorted(), shown)
        assertTrue(shown.all { it % (if (it < 4_000) 10 else 50) == 0 })
        assertEquals(KelvinScale.MAX, KelvinScale.at(500f))
    }

    companion object {
        /** From CIE XYZ to the linear colours of a screen (sRGB). */
        private val XYZ_TO_SCREEN = floatArrayOf(3.2406f, -1.5372f, -0.4986f, -0.9689f, 1.8758f, 0.0415f, 0.0557f, -0.2040f, 1.0570f)

        /** A sensor that sees exactly the colours of a screen; its white lies at 6500 K. */
        val screenSensor = WhitePoint(WhitePoint.Calibration(6_500, XYZ_TO_SCREEN))

        /** Close to real phones: broad filters, and a slightly different matrix for each of the two lights. */
        private val twoLights = WhitePoint(
            WhitePoint.Calibration(2_856, floatArrayOf(0.92f, -0.31f, -0.11f, -0.42f, 1.32f, 0.11f, -0.07f, 0.23f, 0.52f)),
            WhitePoint.Calibration(6_504, floatArrayOf(0.84f, -0.27f, -0.09f, -0.45f, 1.30f, 0.17f, -0.10f, 0.24f, 0.55f)),
        )
    }
}
