package com.retrocam.app.recipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CameraTraitsTest {

    private fun assetFile(relative: String): File =
        listOf(File("src/main/assets/$relative"), File("app/src/main/assets/$relative"))
            .firstOrNull { it.exists() }
            ?: error("Could not find asset $relative from ${File(".").absolutePath}")

    private fun readDir(folder: String): Map<String, String> =
        assetFile(folder).listFiles().orEmpty()
            .filter { it.extension == "json" }
            .associate { "$folder/${it.name}" to it.readText() }

    private val catalog = RecipeCatalogLoader.loadFromRaw(
        camerasRaw = readDir("cameras"),
        lensesRaw = readDir("lenses"),
        filmsRaw = readDir("films"),
        archetypesRaw = readDir("archetypes"),
        lookTagMapRaw = assetFile("look_tag_map.json").readText(),
    )
    private val tagMap = catalog.lookTagMap!!

    private fun resolve(id: String): RecipeCompositor.ResolvedCameraParameters {
        val camera = catalog.cameras.first { it.id == id }
        return RecipeCompositor.resolveCamera(
            camera = camera,
            archetype = catalog.archetypes.first { it.id == camera.archetype },
            lookTagMap = tagMap,
        )
    }

    @Test
    fun everyCatalogLookTag_isReviewedInTagMap() {
        assertTrue("Unexpected load errors: ${catalog.loadErrors}", catalog.loadErrors.isEmpty())
        val unknown = catalog.cameras
            .flatMap { it.lookTags }
            .filterNot { LookTagMapper.isKnownTag(it, tagMap) }
            .distinct()
        assertTrue("lookTags missing from look_tag_map.json: $unknown", unknown.isEmpty())
    }

    @Test
    fun cameras_doNotCollapseIntoTheLooksOfTheirArchetypes() {
        val looks = catalog.cameras.map { resolve(it.id) }.toSet()
        assertTrue("Only ${looks.size} distinct camera looks", looks.size >= CAMERA_COUNT - 10)
    }

    @Test
    fun resolvedCameras_stayInValidRangesAndCloseToTheirArchetype() {
        for (camera in catalog.cameras) {
            val base = catalog.archetypes.first { it.id == camera.archetype }.cameraDefaults!!
            val r = resolve(camera.id)
            assertTrue(camera.id, r.tone.contrast in 0.5f..2.0f)
            assertTrue(camera.id, r.tone.highlightRolloff in 0f..1f)
            assertTrue(camera.id, r.tone.shadowLift in 0f..0.4f)
            assertTrue(camera.id, r.sharpen in 0f..1f)
            assertEquals(camera.id, base.tone.contrast, r.tone.contrast, 0.30f)
            assertEquals(camera.id, base.whiteBalance.temp, r.whiteBalance.temp, 0.15f)
        }
    }

    @Test
    fun representativeCamera_keepsExactArchetypeLook() {
        // SD1000 only lists its archetype's own traits plus a neutral flash tag.
        val base = catalog.archetypes.first { it.id == "ccd_compact_2000s" }.cameraDefaults!!
        val sd1000 = resolve("canon_powershot_sd1000")
        assertEquals(base.tone, sd1000.tone)
        assertEquals(base.saturation, sd1000.saturation, 0f)
        assertEquals(base.bodyOptics, sd1000.bodyOptics)
    }

    @Test
    fun monochromeCameras_renderBlackAndWhiteOnlyWhereNative() {
        val monochrome = catalog.cameras.map { it.id }.filter { resolve(it).saturation == 0f }.toSet()
        assertEquals(
            setOf(
                "ilford_hp5_plus_single_use_camera",
                "ilford_xp2_super_single_use_camera",
                "nintendo_game_boy_camera",
                "leica_m_monochrom",
                "connectix_quickcam",
            ),
            monochrome,
        )
    }

    @Test
    fun nativeFrameFormats_overrideArchetypeRatio() {
        val expected = mapOf(
            "leica_m9" to "3:2",
            "sigma_dp1_merrill" to "3:2",
            "lomo_lc_a" to "3:2",
            "lomography_la_sardina" to "3:2",
            "camp_snap_camera" to "4:3",
            "polaroid_spectra" to "4:3",
            "fujifilm_instax_wide_300" to "3:2",
            "fujifilm_instax_square_sq6" to "1:1",
            "mamiya_7" to "4:3",
            "pentax_67" to "4:3",
            "holga_120n" to "1:1",
            "hasselblad_500c_m" to "1:1",
            "hasselblad_xpan" to "19:7",
            "lomography_lomokino" to "14:5",
            "fujifilm_x_half" to "3:4",
            "fujifilm_gw690" to "3:2",
            "sony_venice" to "12:5",
            "graflex_speed_graphic" to "5:4",
        )
        for ((id, ratio) in expected) assertEquals(id, ratio, resolve(id).aspectRatio)
    }

    @Test
    fun calibratedCameraAndExplicitOverrides_winOverTraits() {
        val camera = catalog.cameras.first { it.id == "canon_powershot_g9" }
        val archetype = catalog.archetypes.first { it.id == camera.archetype }

        val calibrated = camera.copy(calibrationStatus = "calibrated")
        assertEquals(
            RecipeCompositor.resolveCamera(calibrated, archetype),
            RecipeCompositor.resolveCamera(calibrated, archetype, tagMap),
        )

        val overridden = RecipeCompositor.resolveCamera(camera.copy(sharpen = 0.77f), archetype, tagMap)
        assertEquals(0.77f, overridden.sharpen, 0f)
    }

    @Test
    fun recalibratedArchetype_carriesOverToDraftCameras() {
        val camera = catalog.cameras.first { it.id == "canon_powershot_g9" }
        val archetype = catalog.archetypes.first { it.id == camera.archetype }
        val defaults = archetype.cameraDefaults!!
        val warmer = archetype.copy(
            cameraDefaults = defaults.copy(
                whiteBalance = defaults.whiteBalance.copy(temp = defaults.whiteBalance.temp + 0.10f),
            ),
        )
        val before = RecipeCompositor.resolveCamera(camera, archetype, tagMap)
        val after = RecipeCompositor.resolveCamera(camera, warmer, tagMap)
        assertEquals(before.whiteBalance.temp + 0.10f, after.whiteBalance.temp, 0.011f)
    }

    @Test
    fun brokenTagMap_isReportedAndSkippedWithoutLosingCameras() {
        val broken = RecipeCatalogLoader.loadFromRaw(
            camerasRaw = readDir("cameras"),
            lensesRaw = readDir("lenses"),
            filmsRaw = readDir("films"),
            archetypesRaw = readDir("archetypes"),
            lookTagMapRaw = "{ not json",
        )
        assertNull(broken.lookTagMap)
        assertEquals(CAMERA_COUNT, broken.cameras.size)
        assertNotNull(broken.loadErrors.firstOrNull { it.assetPath == RecipeCatalogLoader.LOOK_TAG_MAP_PATH })
    }
}
