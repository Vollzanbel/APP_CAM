package com.retrocam.app.recipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookStrengthTest {

    private val camera = CameraSpec(
        schemaVersion = 2, id = "c", brand = "B", model = "M", displayName = "B M", era = "1990s", category = "film",
        archetype = "x", confidenceLook = "low", confidenceSpecs = "low", sources = emptyList(), calibrationStatus = "draft",
        iconType = "slr_film", aspectRatio = "3:2",
        whiteBalance = WhiteBalanceSpec(0.2f, -0.1f), tone = ToneSpec(1.2f, 0.4f, 0.1f), saturation = 0.8f,
        sensorNoise = SensorNoiseSpec(0.1f, 0.3f), sharpen = 0.2f,
        dateStamp = DateStampSpec(available = true, defaultOn = true, format = "yy MM dd", color = "#FF8C1A"),
        bodyOptics = CameraBodyOpticsSpec(0.1f, 0.2f, 0.1f, 0.1f, 0.3f),
    )
    private val lens = LensSpec(
        schemaVersion = 1, id = "l", displayName = "L", icon = "", focalLengthEquiv = 35, softness = 0.1f,
        bloom = BloomSpec(0.2f, 0.7f, 0.02f), vignette = VignetteSpec(0.3f, 0.8f), distortion = DistortionSpec(-0.2f),
        chromaticAberration = 0.2f, flare = 0.3f, notes = "",
    )
    private val film = FilmSpec(
        schemaVersion = 1, id = "f", displayName = "F", archetype = "x", confidenceLook = "low", confidenceSpecs = "low",
        sources = emptyList(), calibrationStatus = "draft", icon = "",
        grade = FilmGradeSpec(0.1f, 0.05f, 0f, 1.3f, 0.05f, "#FFEEDD", "#112233", 0.3f),
        grain = GrainSpec(0.3f, 0.002f, 0.5f), halation = HalationSpec(0.2f, "#FF6A3D"), notes = "",
    )

    private fun compose(strength: LookStrength) = RecipeCompositor.compose(camera, lens, film, archetype = null, strength = strength)

    @Test
    fun fullStrengthIsTheLookAsItWasMade() {
        assertEquals(RecipeCompositor.compose(camera, lens, film), compose(LookStrength.FULL))
    }

    @Test
    fun zeroLeavesThePictureAlone() {
        val none = compose(LookStrength(all = 0f))
        val neutral = FinalRecipe.NEUTRAL
        assertEquals(neutral.temp, none.temp, 0f)
        assertEquals(neutral.tint, none.tint, 0f)
        assertEquals(neutral.contrast, none.contrast, 0f)
        assertEquals(neutral.saturation, none.saturation, 0f)
        assertEquals(neutral.tintStrength, none.tintStrength, 0f)
        for (value in listOf(none.highlightRolloff, none.shadowLift, none.blackLift, none.softness, none.bloomIntensity, none.vignetteStrength, none.distortionK1, none.chromaticAberration, none.flare, none.combinedNoiseAmount, none.sharpen, none.halationIntensity, none.lightLeakIntensity)) {
            assertEquals(0f, value, 0f)
        }
        // The shape of the picture and the date are not part of the effect.
        assertEquals("3:2", none.aspectRatio)
        assertTrue(none.dateStampEnabled)
    }

    @Test
    fun halfOfBlackAndWhiteKeepsHalfOfTheColor() {
        val half = compose(LookStrength(camera = 0f, film = 0.5f))
        assertEquals(0.5f, half.saturation, 1e-5f)
        assertEquals(1.15f, half.contrast, 1e-5f)
    }

    @Test
    fun partsWorkOnTheirOwn() {
        val full = compose(LookStrength.FULL)
        val noLens = compose(LookStrength(lens = 0f))
        assertEquals(0f, noLens.distortionK1, 0f)
        assertEquals(0f, noLens.flare, 0f)
        assertEquals(full.temp, noLens.temp, 0f)
        assertEquals(full.combinedNoiseAmount, noLens.combinedNoiseAmount, 0f)
        assertEquals(camera.bodyOptics!!.softness, noLens.softness, 1e-6f)
    }

    @Test
    fun moreThanFullStaysInRange() {
        val most = compose(LookStrength(1.5f, 1.5f, 1.5f, 1.5f))
        assertEquals(0f, most.saturation, 0f)
        assertTrue(most.contrast in 0.5f..2f)
        assertTrue(most.vignetteStrength in 0f..1f)
        assertTrue(most.distortionK1 in -0.5f..0.5f)
        assertTrue(most.vignetteStrength > compose(LookStrength.FULL).vignetteStrength)
    }

    @Test
    fun remembersPercentages() {
        val strength = LookStrength(all = 0.7f, camera = 1f, lens = 0.35f, film = 1.5f)
        assertEquals("70,100,35,150", strength.encode())
        assertEquals(strength, LookStrength.decode(strength.encode()))
        for (broken in listOf(null, "", "1,2", "a,b,c,d")) assertEquals(LookStrength.FULL, LookStrength.decode(broken))
        assertEquals(1.5f, LookStrength.decode("900,100,100,100").all, 0f)
        assertEquals(1f, LookStrength.FULL.with(LookPart.LENS, Float.NaN).lens, 0f)
    }

    @Test
    fun wordsFollowTheAmount() {
        assertEquals(listOf("Mati", "Tipis", "Sedang", "Penuh", "Kuat"), listOf(0, 25, 70, 100, 130).map(LookStrength::word))
    }
}
