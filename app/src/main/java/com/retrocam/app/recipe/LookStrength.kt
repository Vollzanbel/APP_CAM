package com.retrocam.app.recipe

import kotlin.math.pow
import kotlin.math.roundToInt

/** The parts of a look whose strength can be set. */
enum class LookPart(val label: String) {
    ALL("Semua"),
    CAMERA("Kamera"),
    LENS("Lensa"),
    FILM("Film"),
}

/**
 * How strongly the chosen equipment shapes the picture: 0 leaves it untouched, 1 is the look as it was
 * made, and more exaggerates it. [all] works on top of the three parts.
 */
data class LookStrength(
    val all: Float = 1f,
    val camera: Float = 1f,
    val lens: Float = 1f,
    val film: Float = 1f,
) {
    fun of(part: LookPart): Float = when (part) {
        LookPart.ALL -> all
        LookPart.CAMERA -> camera
        LookPart.LENS -> lens
        LookPart.FILM -> film
    }

    fun with(part: LookPart, value: Float): LookStrength {
        val safe = if (value.isFinite()) value.coerceIn(0f, MAX) else 1f
        return when (part) {
            LookPart.ALL -> copy(all = safe)
            LookPart.CAMERA -> copy(camera = safe)
            LookPart.LENS -> copy(lens = safe)
            LookPart.FILM -> copy(film = safe)
        }
    }

    fun percent(part: LookPart): Int = (of(part) * 100f).roundToInt()

    /** The same as far as anybody can see. */
    fun looksLike(other: LookStrength): Boolean = LookPart.entries.all { percent(it) == other.percent(it) }

    fun encode(): String = LookPart.entries.joinToString(",") { percent(it).toString() }

    companion object {
        const val MAX = 1.5f
        val FULL = LookStrength()

        fun decode(text: String?): LookStrength {
            val values = text?.split(",")?.map { it.trim().toIntOrNull() ?: return FULL } ?: return FULL
            if (values.size != LookPart.entries.size) return FULL
            return LookPart.entries.fold(FULL) { strength, part -> strength.with(part, values[part.ordinal] / 100f) }
        }

        /** One word for how much of a look is left. */
        fun word(percent: Int): String = when {
            percent <= 0 -> "Mati"
            percent < 40 -> "Tipis"
            percent < 90 -> "Sedang"
            percent <= 110 -> "Penuh"
            else -> "Kuat"
        }
    }
}

/** [value] moved towards or away from [neutral], which is what it means to leave the picture alone. */
private fun around(neutral: Float, value: Float, by: Float): Float = neutral + (value - neutral) * by

internal fun RecipeCompositor.ResolvedCameraParameters.scaled(by: Float): RecipeCompositor.ResolvedCameraParameters {
    if (by == 1f) return this
    return copy(
        whiteBalance = WhiteBalanceSpec(temp = whiteBalance.temp * by, tint = whiteBalance.tint * by),
        tone = ToneSpec(
            contrast = around(1f, tone.contrast, by),
            highlightRolloff = tone.highlightRolloff * by,
            shadowLift = tone.shadowLift * by,
        ),
        saturation = around(1f, saturation, by).coerceAtLeast(0f),
        sensorNoise = SensorNoiseSpec(amount = sensorNoise.amount * by, chroma = sensorNoise.chroma * by),
        sharpen = sharpen * by,
        bodyOptics = CameraBodyOpticsSpec(
            softness = bodyOptics.softness * by,
            vignetteStrength = bodyOptics.vignetteStrength * by,
            bloomIntensity = bodyOptics.bloomIntensity * by,
            chromaticAberration = bodyOptics.chromaticAberration * by,
            lightLeakIntensity = bodyOptics.lightLeakIntensity * by,
            distortion = bodyOptics.distortion * by,
            flare = bodyOptics.flare * by,
        ),
        signal = signal?.scaled(by),
        reel = reel.scaled(by),
        trick = trick.scaled(by),
    )
}

/** Fewer points for more of the look, until nobody can count them any more. */
internal fun SignalSpec.scaled(by: Float): SignalSpec? {
    if (by <= 0f) return null
    return copy(
        lines = (lines * (ALL_LINES / lines).pow(1f - by)).roundToInt().coerceIn(SignalSpec.LINES),
        edge = (edge * by).coerceIn(0f, 1f),
        bleed = (bleed * by).coerceIn(0f, 1f),
        jitter = (jitter * by).coerceIn(0f, 1f),
        wear = (wear * by).coerceIn(0f, 1f),
        scan = (scan * by).coerceIn(0f, 1f),
        ringing = (ringing * by).coerceIn(0f, 1f),
        blocks = (blocks * by).coerceIn(0f, 1f),
        toned = (toned * by).coerceIn(0f, 1f),
    )
}

internal fun ReelSpec.scaled(by: Float): ReelSpec = if (isNone) this else ReelSpec(
    weave = (weave * by).coerceIn(0f, 1f),
    flicker = (flicker * by).coerceIn(0f, 1f),
    dust = (dust * by).coerceIn(0f, 1f),
    scratches = (scratches * by).coerceIn(0f, 1f),
    gate = (gate * by).coerceIn(0f, 0.5f),
)

internal fun LensTrickSpec.scaled(by: Float): LensTrickSpec = if (isNone) this else copy(
    rayStrength = (rayStrength * by).coerceIn(0f, 1f),
    mist = (mist * by).coerceIn(0f, 1f),
    swirl = (swirl * by).coerceIn(0f, 1f),
    miniature = (miniature * by).coerceIn(0f, 1f),
    prism = (prism * by).coerceIn(0f, 1f),
    reeded = (reeded * by).coerceIn(0f, 1f),
    circle = (circle * by).coerceIn(0f, 1f),
)

/** A picture with this many points on its short side looks like one with all of them. */
private const val ALL_LINES = 2000f

internal fun LensSpec.scaled(by: Float): LensSpec {
    if (by == 1f) return this
    return copy(
        softness = softness * by,
        bloom = bloom.copy(intensity = bloom.intensity * by),
        vignette = vignette.copy(strength = vignette.strength * by),
        distortion = DistortionSpec(k1 = distortion.k1 * by),
        chromaticAberration = chromaticAberration * by,
        flare = flare * by,
        trick = trick.scaled(by),
    )
}

internal fun FilmSpec.scaled(by: Float): FilmSpec {
    if (by == 1f) return this
    return copy(
        grade = grade.copy(
            temp = grade.temp * by,
            tint = grade.tint * by,
            saturation = around(1f, grade.saturation, by).coerceAtLeast(0f),
            contrast = around(1f, grade.contrast, by),
            blackLift = grade.blackLift * by,
            tintStrength = grade.tintStrength * by,
            dyed = grade.dyed * by,
        ),
        grain = grain.copy(amount = grain.amount * by),
        halation = halation.copy(intensity = halation.intensity * by),
    )
}
