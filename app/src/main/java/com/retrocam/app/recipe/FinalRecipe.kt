package com.retrocam.app.recipe

/**
 * Merged output of Camera + Lens + Film passed into EffectEngine and CaptureProcessor.
 * Pure Kotlin: knows nothing about GL, Android, JSON, or UI.
 */
data class FinalRecipe(
    // Color grade & tone (active in M2/M3 shader)
    val temp: Float = 0f,
    val tint: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val highlightRolloff: Float = 0f,
    val shadowLift: Float = 0f,
    val blackLift: Float = 0f,
    val highlightTintHex: String = "#FFFFFF",
    val shadowTintHex: String = "#000000",
    val tintStrength: Float = 0f,
    // Geometry, optics, film texture, and overlay fields (locked in M3 compositor, rendered in M4)
    val aspectRatio: String = "4:3",
    val softness: Float = 0f,
    val bloomIntensity: Float = 0f,
    val bloomThreshold: Float = 0.8f,
    val bloomRadius: Float = 0f,
    val vignetteStrength: Float = 0f,
    val vignetteRadius: Float = 0.85f,
    val distortionK1: Float = 0f,
    val chromaticAberration: Float = 0f,
    val flare: Float = 0f,
    val combinedNoiseAmount: Float = 0f,
    val sensorNoiseChroma: Float = 0f,
    val sharpen: Float = 0f,
    val grainSize: Float = 0.001f,
    val grainRoughness: Float = 0.5f,
    val grainColor: Float = 0f,
    val halationIntensity: Float = 0f,
    val halationColorHex: String = "#FF6A3D",
    val lut: String? = null,
    val dateStampAvailable: Boolean = false,
    val dateStampDefaultOn: Boolean = false,
    val dateStampEnabled: Boolean = false,
    val dateStampIntensity: Float = 0.90f,
    val dateStampFormat: String = DateStampSpec.DIGITS,
    val dateStampColorHex: String = "#FF8C1A",
    val lightLeakIntensity: Float = 0f,
    val lightLeakSeed: Float = 0.25f,
    /** Colours worked on by hand; drawn through a colour table together with the look. */
    val grade: ColorGrade = ColorGrade.NEUTRAL,
    /** Contrast of shapes and textures, -1 to 1. */
    val clarity: Float = 0f,
    /** Families of colours the film draws differently, and how deep its strong colours are. */
    val dyes: Map<MixerBand, DyeShift> = emptyMap(),
    val density: Float = 0f,
    /** Part of [dyes] and [density] that is used. */
    val dyed: Float = 1f,
    val trick: LensTrickSpec = LensTrickSpec.NONE,
    /** Null for a picture with all its points. */
    val signal: SignalSpec? = null,
    val reel: ReelSpec = ReelSpec.NONE,
) {
    /** Everything that melts away, or stands out from its surroundings, is measured against a very soft copy of the picture. */
    val needsSoftCopy: Boolean get() = clarity != 0f || trick.mist > 0f || trick.swirl > 0f || trick.miniature > 0f

    /** Colours the shader cannot work out by itself are looked up in a table. */
    val needsTable: Boolean get() = !grade.isNeutral || hasDyes

    val hasDyes: Boolean get() = dyed > 0f && (dyes.isNotEmpty() || density != 0f)

    /** Only what decides how a colour turns out, so two looks with the same colours can share a table. */
    fun colours(): FinalRecipe = FinalRecipe(
        temp = temp,
        tint = tint,
        contrast = contrast,
        saturation = saturation,
        highlightRolloff = highlightRolloff,
        shadowLift = shadowLift,
        blackLift = blackLift,
        highlightTintHex = highlightTintHex,
        shadowTintHex = shadowTintHex,
        tintStrength = tintStrength,
        grade = grade,
        dyes = dyes,
        density = density,
        dyed = dyed,
    )

    companion object {
        val NEUTRAL = FinalRecipe()
    }
}
