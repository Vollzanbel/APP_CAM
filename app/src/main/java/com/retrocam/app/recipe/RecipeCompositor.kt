package com.retrocam.app.recipe

import kotlin.math.hypot

/**
 * Pure-Kotlin compositor resolving archetype inheritance and merging
 * Camera + Lens + Film into a single FinalRecipe following docs/ARCHITECTURE.md Section 7.4.
 *
 * Inheritance rule (single source of truth):
 * - Every camera inherits baseline parameters from its matching ArchetypeSpec.cameraDefaults
 *   (or neutral FALLBACK_CAMERA_DEFAULTS if no matching archetype defaults are provided).
 * - A draft camera then receives the small adjustments of the lookTags it has beyond its archetype
 *   (assets/look_tag_map.json); calibrated cameras never do, their exported numbers are final.
 * - Any non-null parameter field on CameraSpec overrides the inherited value.
 * - CameraSpec.tuningNotes (`tuning_notes`) is strictly human documentation and is NEVER read here.
 */
object RecipeCompositor {

    data class ResolvedCameraParameters(
        val aspectRatio: String,
        val whiteBalance: WhiteBalanceSpec,
        val tone: ToneSpec,
        val saturation: Float,
        val sensorNoise: SensorNoiseSpec,
        val sharpen: Float,
        val dateStamp: DateStampSpec,
        val bodyOptics: CameraBodyOpticsSpec,
        val signal: SignalSpec? = null,
        val reel: ReelSpec = ReelSpec.NONE,
        val trick: LensTrickSpec = LensTrickSpec.NONE,
    )

    val FALLBACK_CAMERA_DEFAULTS = CameraParameterDefaults(
        aspectRatio = "4:3",
        whiteBalance = WhiteBalanceSpec(temp = 0f, tint = 0f),
        tone = ToneSpec(contrast = 1.0f, highlightRolloff = 0.25f, shadowLift = 0f),
        saturation = 1.0f,
        sensorNoise = SensorNoiseSpec(amount = 0f, chroma = 0f),
        sharpen = 0f,
        dateStamp = DateStampSpec(
            available = true,
            defaultOn = false,
            format = DateStampSpec.DIGITS,
            color = "#FF8C1A",
        ),
        bodyOptics = CameraBodyOpticsSpec(),
    )

    fun resolveCamera(
        camera: CameraSpec,
        archetype: ArchetypeSpec? = null,
        lookTagMap: LookTagMapSpec? = null,
    ): ResolvedCameraParameters {
        val matched = archetype?.takeIf { it.id == camera.archetype }
        val inherited = matched?.cameraDefaults ?: FALLBACK_CAMERA_DEFAULTS
        val base = if (lookTagMap != null && camera.calibrationStatus != "calibrated") {
            LookTagMapper.applyCameraTraits(
                archetypeDefaults = inherited,
                archetypeTags = matched?.lookTags.orEmpty(),
                cameraTags = camera.lookTags,
                tagMap = lookTagMap,
            )
        } else {
            inherited
        }

        return ResolvedCameraParameters(
            aspectRatio = camera.aspectRatio ?: base.aspectRatio,
            whiteBalance = camera.whiteBalance ?: base.whiteBalance,
            tone = camera.tone ?: base.tone,
            saturation = camera.saturation ?: base.saturation,
            sensorNoise = camera.sensorNoise ?: base.sensorNoise,
            sharpen = camera.sharpen ?: base.sharpen,
            dateStamp = camera.dateStamp ?: base.dateStamp,
            bodyOptics = camera.bodyOptics ?: base.bodyOptics,
            // Belong to one model, never to a whole family of cameras.
            signal = camera.signal,
            reel = camera.reel ?: ReelSpec.NONE,
            trick = camera.trick ?: LensTrickSpec.NONE,
        )
    }

    fun compose(
        camera: CameraSpec,
        lens: LensSpec,
        film: FilmSpec,
        archetypes: Collection<ArchetypeSpec>,
        lookTagMap: LookTagMapSpec? = null,
        strength: LookStrength = LookStrength.FULL,
    ): FinalRecipe = compose(
        camera = camera,
        lens = lens,
        film = film,
        archetype = archetypes.firstOrNull { it.id == camera.archetype },
        lookTagMap = lookTagMap,
        strength = strength,
    )

    fun compose(
        camera: CameraSpec,
        lens: LensSpec,
        film: FilmSpec,
        archetype: ArchetypeSpec? = null,
        lookTagMap: LookTagMapSpec? = null,
        strength: LookStrength = LookStrength.FULL,
    ): FinalRecipe = merge(
        resolved = resolveCamera(camera = camera, archetype = archetype, lookTagMap = lookTagMap).scaled(strength.all * strength.camera),
        lens = lens.scaled(strength.all * strength.lens),
        film = film.scaled(strength.all * strength.film),
    )

    private fun merge(resolved: ResolvedCameraParameters, lens: LensSpec, film: FilmSpec): FinalRecipe {

        val temp = (resolved.whiteBalance.temp + film.grade.temp).coerceIn(-1f, 1f)
        val tint = (resolved.whiteBalance.tint + film.grade.tint).coerceIn(-1f, 1f)
        val contrast = (resolved.tone.contrast * film.grade.contrast).coerceIn(0.5f, 2.0f)
        val saturation = (resolved.saturation * film.grade.saturation).coerceIn(0f, 2.5f)
        val shadowLift = resolved.tone.shadowLift.coerceIn(0f, 0.4f)
        val blackLift = film.grade.blackLift.coerceIn(0f, 0.3f)
        val combinedNoise = hypot(film.grain.amount, resolved.sensorNoise.amount).coerceIn(0f, 1f)

        val softness = (resolved.bodyOptics.softness + lens.softness).coerceIn(0f, 1f)
        val bloomIntensity = (resolved.bodyOptics.bloomIntensity + lens.bloom.intensity).coerceIn(0f, 1f)
        val vignetteStrength = (resolved.bodyOptics.vignetteStrength + lens.vignette.strength).coerceIn(0f, 1f)
        val chromaticAberration = (resolved.bodyOptics.chromaticAberration + lens.chromaticAberration).coerceIn(0f, 1f)
        val lightLeakIntensity = resolved.bodyOptics.lightLeakIntensity.coerceIn(0f, 1f)

        return FinalRecipe(
            temp = temp,
            tint = tint,
            contrast = contrast,
            saturation = saturation,
            highlightRolloff = resolved.tone.highlightRolloff.coerceIn(0f, 1f),
            shadowLift = shadowLift,
            blackLift = blackLift,
            highlightTintHex = film.grade.highlightTint,
            shadowTintHex = film.grade.shadowTint,
            tintStrength = film.grade.tintStrength.coerceIn(0f, 1f),
            aspectRatio = resolved.aspectRatio,
            softness = softness,
            bloomIntensity = bloomIntensity,
            bloomThreshold = lens.bloom.threshold.coerceIn(0f, 1f),
            bloomRadius = lens.bloom.radius.coerceIn(0f, 0.1f),
            vignetteStrength = vignetteStrength,
            vignetteRadius = lens.vignette.radius.coerceIn(0.1f, 1.5f),
            distortionK1 = (resolved.bodyOptics.distortion + lens.distortion.k1).coerceIn(-0.5f, 0.5f),
            chromaticAberration = chromaticAberration,
            flare = (resolved.bodyOptics.flare + lens.flare).coerceIn(0f, 1f),
            combinedNoiseAmount = combinedNoise,
            sensorNoiseChroma = resolved.sensorNoise.chroma.coerceIn(0f, 1f),
            sharpen = resolved.sharpen.coerceIn(0f, 1f),
            grainSize = film.grain.size.coerceIn(0.0001f, 0.02f),
            grainRoughness = film.grain.roughness.coerceIn(0f, 1f),
            grainColor = film.grain.color.coerceIn(0f, 1f),
            halationIntensity = film.halation.intensity.coerceIn(0f, 1f),
            halationColorHex = film.halation.color,
            lut = film.lut,
            dateStampAvailable = resolved.dateStamp.available,
            dateStampDefaultOn = resolved.dateStamp.defaultOn,
            dateStampEnabled = resolved.dateStamp.available && resolved.dateStamp.defaultOn,
            dateStampFormat = resolved.dateStamp.format,
            dateStampColorHex = resolved.dateStamp.color,
            lightLeakIntensity = lightLeakIntensity,
            dyes = film.grade.dyes,
            density = film.grade.density.coerceIn(0f, 1f),
            dyed = film.grade.dyed.coerceIn(0f, LookStrength.MAX),
            trick = both(resolved.trick, lens.trick),
            signal = resolved.signal,
            reel = resolved.reel,
        )
    }

    /** Two pieces of glass behind each other: every effect as strong as the stronger of the two; stars come from the one that has them. */
    private fun both(body: LensTrickSpec, lens: LensTrickSpec): LensTrickSpec {
        if (body.isNone) return lens
        if (lens.isNone) return body
        val star = if (lens.rayStrength >= body.rayStrength) lens else body
        return star.copy(
            mist = maxOf(body.mist, lens.mist),
            swirl = maxOf(body.swirl, lens.swirl),
            miniature = maxOf(body.miniature, lens.miniature),
            prism = maxOf(body.prism, lens.prism),
            reeded = maxOf(body.reeded, lens.reeded),
            circle = maxOf(body.circle, lens.circle),
        )
    }
}
