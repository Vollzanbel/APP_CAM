package com.retrocam.app.recipe

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WhiteBalanceSpec(
    val temp: Float,
    val tint: Float,
)

@Serializable
data class ToneSpec(
    val contrast: Float,
    val highlightRolloff: Float,
    val shadowLift: Float,
)

@Serializable
data class SensorNoiseSpec(
    val amount: Float,
    val chroma: Float,
)

@Serializable
data class DateStampSpec(
    val available: Boolean,
    val defaultOn: Boolean,
    val format: String,
    val color: String,
) {
    companion object {
        /** Digits burnt in by the lamps in the back of a film camera. */
        const val DIGITS = "yy MM dd"

        /** Date and time as a video recorder writes them. */
        const val RECORDER = "recorder"

        val FORMATS = setOf(DIGITS, RECORDER)
    }
}

@Serializable
data class CameraBodyOpticsSpec(
    val softness: Float = 0f,
    val vignetteStrength: Float = 0f,
    val bloomIntensity: Float = 0f,
    val chromaticAberration: Float = 0f,
    val lightLeakIntensity: Float = 0f,
    /** Curved lines of a lens that cannot be taken off, as [DistortionSpec.k1]. */
    val distortion: Float = 0f,
    val flare: Float = 0f,
)

/**
 * A picture made of few points: early sensors, tape, and small screens. The look is drawn on a canvas of
 * that size first and enlarged afterwards. Everything but [lines] runs from 0 to 1.
 */
@Serializable
data class SignalSpec(
    /** Points along the short side of the picture. */
    val lines: Int,
    /** 0 lets the points melt into each other, 1 shows them as squares. */
    val edge: Float = 0f,
    /** Colours that smear to the right, as on tape. */
    val bleed: Float = 0f,
    /** Rows that do not start exactly below each other. */
    val jitter: Float = 0f,
    /** Noise, streaks, and the torn rows at the lower edge of a tape that was played often. */
    val wear: Float = 0f,
    /** Dark gaps between the rows of a tube. */
    val scan: Float = 0f,
    /** Shadow beside strong edges, from sharpening in the recorder. */
    val ringing: Float = 0f,
    /** Blocks from strong compression. */
    val blocks: Float = 0f,
    /** The only tones there are, from dark to light; empty for all colours. */
    val tones: List<String> = emptyList(),
    /** Pattern of points between two tones. */
    val dither: Float = 0f,
    /** How much of [tones] is used; the strength of the look sets it. */
    val toned: Float = 1f,
) {
    companion object {
        /** Coarser is no picture any more, finer cannot be told from all points. */
        val LINES = 48..1440
        const val MOST_TONES = 8
    }
}

/**
 * What happens to a film on its way through a camera and a projector, each from 0 to 1. It moves in the
 * live picture and in a video, and stands still in a photo.
 */
@Serializable
data class ReelSpec(
    /** The picture wanders in the gate. */
    val weave: Float = 0f,
    val flicker: Float = 0f,
    val dust: Float = 0f,
    val scratches: Float = 0f,
    /** Rounded corners of the gate: their radius as a part of the short side. */
    val gate: Float = 0f,
) {
    val isNone: Boolean get() = this == NONE

    companion object {
        val NONE = ReelSpec()
    }
}

@Serializable
data class CameraParameterDefaults(
    val aspectRatio: String,
    val whiteBalance: WhiteBalanceSpec,
    val tone: ToneSpec,
    val saturation: Float,
    val sensorNoise: SensorNoiseSpec,
    val sharpen: Float,
    val dateStamp: DateStampSpec,
    val bodyOptics: CameraBodyOpticsSpec = CameraBodyOpticsSpec(),
)

@Serializable
data class CameraSpec(
    val schemaVersion: Int,
    val id: String,
    val brand: String,
    val model: String,
    val aliases: List<String> = emptyList(),
    val displayName: String,
    val inspiredBy: String = "",
    val era: String,
    val category: String,
    val archetype: String,
    val lookTags: List<String> = emptyList(),
    val confidenceLook: String,
    val confidenceSpecs: String,
    val sources: List<String>,
    val calibrationStatus: String,
    val iconType: String,
    val icon: String = "",
    val aspectRatio: String? = null,
    val whiteBalance: WhiteBalanceSpec? = null,
    val tone: ToneSpec? = null,
    val saturation: Float? = null,
    val sensorNoise: SensorNoiseSpec? = null,
    val sharpen: Float? = null,
    val dateStamp: DateStampSpec? = null,
    val bodyOptics: CameraBodyOpticsSpec? = null,
    val signal: SignalSpec? = null,
    val reel: ReelSpec? = null,
    /** What the lens of the camera itself does beyond drawing sharply. */
    val trick: LensTrickSpec? = null,
    val notes: String = "",
    @SerialName("tuning_notes")
    val tuningNotes: String = "",
)

@Serializable
data class CameraCatalogBundle(
    val schemaVersion: Int,
    val cameras: List<CameraSpec>,
)

@Serializable
data class BloomSpec(
    val intensity: Float,
    val threshold: Float,
    val radius: Float,
)

@Serializable
data class VignetteSpec(
    val strength: Float,
    val radius: Float,
)

@Serializable
data class DistortionSpec(
    val k1: Float,
)

/**
 * Glass that does more than draw sharply: filters in front of a lens, and lenses loved for a fault. All
 * strengths run from 0 to 1.
 */
@Serializable
data class LensTrickSpec(
    /** Points of the stars around lamps; 2 draws one line from side to side. */
    val rays: Int = 0,
    val rayStrength: Float = 0f,
    /** Length of a ray as a part of the short side. */
    val rayLength: Float = 0.3f,
    /** Degrees the star is turned. */
    val rayAngle: Float = 0f,
    val rayColor: String = "#FFFFFF",
    /** Haze around everything bright, and softer contrasts. */
    val mist: Float = 0f,
    /** The background turns around the middle. */
    val swirl: Float = 0f,
    /** Only a band across the picture stays sharp, as on photos of models. */
    val miniature: Float = 0f,
    /** The subject repeats towards the sides. */
    val prism: Float = 0f,
    /** Upright grooves break the picture into strips. */
    val reeded: Float = 0f,
    /** The lens draws only a disc and leaves the corners black. */
    val circle: Float = 0f,
) {
    val isNone: Boolean get() = this == NONE

    /** Light spreads far beyond the lamp it comes from. */
    val glows: Boolean get() = (rays > 1 && rayStrength > 0f) || mist > 0f

    companion object {
        val NONE = LensTrickSpec()
    }
}

@Serializable
data class LensSpec(
    val schemaVersion: Int,
    val id: String,
    val displayName: String,
    val icon: String,
    /** Only the camera's own lens has none. */
    val group: LensGroup? = null,
    val focalLengthEquiv: Int,
    val softness: Float,
    val bloom: BloomSpec,
    val vignette: VignetteSpec,
    val distortion: DistortionSpec,
    val chromaticAberration: Float,
    val flare: Float,
    val trick: LensTrickSpec = LensTrickSpec.NONE,
    val notes: String,
)

/** How a film draws one family of colours. */
@Serializable
data class DyeShift(
    /** Degrees around the colour circle; more than half a turn where the family beside it needs it to get there the same way. */
    val turn: Float = 0f,
    /** 0 takes the colour away, 1 keeps it, up to 3 for much more of it. */
    val strength: Float = 1f,
    /** Brighter above 0, darker below, -1 to 1. */
    val light: Float = 0f,
)

@Serializable
data class FilmGradeSpec(
    val temp: Float,
    val tint: Float,
    val saturation: Float,
    val contrast: Float,
    val blackLift: Float,
    val highlightTint: String,
    val shadowTint: String,
    val tintStrength: Float,
    /** Families of colours this film draws differently from the eye. */
    val dyes: Map<MixerBand, DyeShift> = emptyMap(),
    /** Strong colours become deeper instead of brighter, as with layers of dye. */
    val density: Float = 0f,
    /** How much of [dyes] and [density] is used; the strength of the look sets it. */
    val dyed: Float = 1f,
)

@Serializable
data class GrainSpec(
    val amount: Float,
    val size: Float,
    val roughness: Float,
    /** 0 for grains of silver or dye clouds, up to 1 for a mosaic of coloured grains. */
    val color: Float = 0f,
)

@Serializable
data class HalationSpec(
    val intensity: Float,
    val color: String,
)

@Serializable
data class FilmSpec(
    val schemaVersion: Int,
    val id: String,
    val displayName: String,
    val archetype: String,
    val confidenceLook: String,
    val confidenceSpecs: String,
    val sources: List<String>,
    val calibrationStatus: String,
    val icon: String,
    val lut: String? = null,
    val grade: FilmGradeSpec,
    val grain: GrainSpec,
    val halation: HalationSpec,
    val notes: String,
)

@Serializable
data class ArchetypeSpec(
    val schemaVersion: Int,
    val id: String,
    val displayName: String,
    val era: String,
    val summary: String,
    val typicalTraits: List<String>,
    val calibrationStatus: String = "draft",
    val lookTags: List<String> = emptyList(),
    val cameraDefaults: CameraParameterDefaults? = null,
)

data class RecipeLoadError(
    val assetPath: String,
    val message: String,
)

data class RecipeCatalog(
    val cameras: List<CameraSpec>,
    val lenses: List<LensSpec>,
    val films: List<FilmSpec>,
    val archetypes: List<ArchetypeSpec>,
    val loadErrors: List<RecipeLoadError>,
    val loadTimeMs: Long = 0L,
    val lookTagMap: LookTagMapSpec? = null,
    val combos: List<ComboSpec> = emptyList(),
)
