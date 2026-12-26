package com.retrocam.app.effects

import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.recipe.RgbColor
import com.retrocam.app.recipe.SignalSpec
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Tells the main shader everything about a look. The live picture, a video and a photo all go through here.
 * [tableSteps] is the size of the bound colour table, 0 to draw the look without one; [canvas] is set when the
 * picture is drawn with few points.
 */
internal fun ShaderValues.look(
    recipe: FinalRecipe,
    frame: FrameRenderParams,
    aspect: Float,
    tableSteps: Int = 0,
    help: PreviewAssist = PreviewAssist.OFF,
    canvas: CanvasPlan? = null,
) {
    number("uImageAspect", aspect.coerceAtLeast(0.01f))
    number("uGradeCubeSize", tableSteps.toFloat())
    number("uClarity", recipe.clarity)
    whole("uAssist", help.flags)
    number("uZebraLevel", help.zebra ?: 1f)
    triple("uAssistColor", 1f, 0.27f, 0.12f)
    pair("uPoint", if (canvas == null) 0f else 1f / canvas.width, if (canvas == null) 0f else 1f / canvas.height)
    whole("uPointSteps", canvas?.steps ?: 1)

    number("uDistortionK1", recipe.distortionK1)
    number("uSoftness", recipe.softness)
    number("uChromaticAberration", recipe.chromaticAberration)
    number("uBloomIntensity", recipe.bloomIntensity)
    number("uBloomThreshold", recipe.bloomThreshold)
    number("uBloomRadius", recipe.bloomRadius)
    number("uHalationIntensity", recipe.halationIntensity)
    colour("uHalationColor", recipe.halationColorHex, RgbColor(1f, 0.416f, 0.239f))
    number("uFlare", recipe.flare)
    number("uVignetteStrength", recipe.vignetteStrength)
    number("uVignetteRadius", recipe.vignetteRadius)

    val trick = recipe.trick
    number("uReeded", trick.reeded)
    number("uSwirl", trick.swirl)
    number("uMiniature", trick.miniature)
    number("uPrism", trick.prism)
    number("uCircle", trick.circle)
    number("uGlow", if (trick.glows) 1f else 0f)
    number("uMist", trick.mist)

    number("uSharpen", recipe.sharpen)
    number("uTemp", recipe.temp)
    number("uTint", recipe.tint)
    number("uContrast", recipe.contrast)
    number("uSaturation", recipe.saturation)
    number("uHighlightRolloff", recipe.highlightRolloff)
    number("uShadowLift", recipe.shadowLift)
    number("uBlackLift", recipe.blackLift)
    colour("uHighlightTint", recipe.highlightTintHex, RgbColor(1f, 1f, 1f))
    colour("uShadowTint", recipe.shadowTintHex, RgbColor(0f, 0f, 0f))
    number("uTintStrength", recipe.tintStrength)

    number("uGrainAmount", recipe.combinedNoiseAmount)
    number("uGrainChroma", maxOf(recipe.sensorNoiseChroma, recipe.grainColor))
    number("uGrainSize", recipe.grainSize)
    number("uGrainRoughness", recipe.grainRoughness)

    val motion = ReelMotion.of(recipe.reel, frame)
    triple("uWeave", motion.x, motion.y, motion.cut)
    number("uFlicker", motion.light)
    number("uReelStep", motion.step.toFloat())
    number("uDust", recipe.reel.dust)
    number("uScratches", recipe.reel.scratches)
    number("uGate", recipe.reel.gate)

    number("uLightLeakIntensity", recipe.lightLeakIntensity)
    number("uLightLeakSeed", recipe.lightLeakSeed)

    number("uDateStampIntensity", if (recipe.dateStampEnabled) recipe.dateStampIntensity else 0f)
    if (recipe.dateStampEnabled) {
        val time = frame.taken ?: StampTime.of(System.currentTimeMillis())
        val recorder = recipe.dateStampFormat == RecorderStamp.FORMAT
        whole("uStampStyle", if (recorder) 1 else 0)
        colour("uDateStampColor", recipe.dateStampColorHex, RgbColor(1f, 0.549f, 0.102f))
        val (year, month, day) = OverlayMath.splitDateYmd(time.day)
        wholes("uDateParts", year, month, day)
        if (recorder) wholePairs("uStampLetters", RecorderStamp.letters(time))
    }

    number("uTimeSec", frame.timeSec)
    whole("uFrameIndex", frame.frameIndex)
    number("uGrainSeed", frame.grainSeed)
    whole("uQualityLevel", frame.quality.uniformValue)
}

/** For the canvas of [signal] on its way to the finished picture of [width] by [height] points. */
internal fun ShaderValues.signal(signal: SignalSpec, plan: CanvasPlan, stage: Int, frame: FrameRenderParams, width: Int, height: Int) {
    whole("uStage", stage)
    pair("uSize", plan.width.toFloat(), plan.height.toFloat())
    number("uBleed", signal.bleed)
    number("uJitter", signal.jitter)
    number("uWear", signal.wear)
    number("uRinging", signal.ringing)
    number("uBlocks", signal.blocks)
    number("uDither", signal.dither)
    number("uToned", signal.toned)
    whole("uToneCount", signal.tones.size.coerceAtMost(SignalSpec.MOST_TONES))
    if (signal.tones.isNotEmpty()) {
        triples("uTones", signal.tones.take(SignalSpec.MOST_TONES).flatMap { hex -> HexColorParser.parseOrDefault(hex, RgbColor(0f, 0f, 0f)).let { listOf(it.r, it.g, it.b) } }.toFloatArray())
    }
    number("uMoment", plan.moment(frame).toFloat())
    number("uEdge", signal.edge)
    number("uScan", signal.scan)
    pair("uOutPerPoint", width.toFloat() / plan.width, height.toFloat() / plan.height)
}

private fun ShaderValues.colour(name: String, hex: String, otherwise: RgbColor) {
    val c = HexColorParser.parseOrDefault(hex, otherwise)
    triple(name, c.r, c.g, c.b)
}

/** The canvas of a picture with few points. */
internal data class CanvasPlan(
    val width: Int,
    val height: Int,
    /** Readings along each side of a point, so that nothing of the finer picture is missed. */
    val steps: Int,
    /** What happens on the canvas before it is enlarged, in this order. */
    val stages: List<Int>,
) {
    /** Tape has another disturbance in every picture, and there are 30 of them in a second. */
    fun moment(frame: FrameRenderParams): Int =
        (if (frame.quality == RenderQuality.PHOTO) frame.marks else (frame.timeSec * TAPE_PICTURES).toInt()).mod(AGAIN)

    companion object {
        const val TAPE = 0
        const val PACK = 1
        const val UNPACK = 2
        const val ENLARGE = 3
        private const val TAPE_PICTURES = 30
        private const val AGAIN = 2048
        private const val MOST_STEPS = 16

        /** [finest] is how many points the picture itself has along its short side. */
        fun of(signal: SignalSpec, aspect: Float, finest: Int): CanvasPlan {
            val safe = aspect.coerceIn(0.1f, 10f)
            val long = (signal.lines * if (safe >= 1f) safe else 1f / safe).roundToInt()
            val taped = signal.bleed > 0f || signal.jitter > 0f || signal.wear > 0f || signal.ringing > 0f || (signal.tones.size > 1 && signal.toned > 0f)
            return CanvasPlan(
                width = if (safe >= 1f) long else signal.lines,
                height = if (safe >= 1f) signal.lines else long,
                // One reading takes in two points of the finer picture.
                steps = ceil(finest / signal.lines.toFloat() / 1.6f).toInt().coerceIn(1, MOST_STEPS),
                stages = (if (taped) listOf(TAPE) else emptyList()) + if (signal.blocks > 0f) listOf(PACK, UNPACK) else emptyList(),
            )
        }
    }
}

/** How the light around lamps is worked out; the same for screen and photo, so both shine alike. */
internal object GlowPlan {
    const val LAMPS = 270
    const val WIDE = 68

    /** Degrees of the recipe as the shader counts them. */
    fun angle(degrees: Float): Float = (degrees * PI / 180.0).toFloat()

    /** Readings along a ray: close enough together that a small lamp makes a line and not a row of dots. */
    fun taps(length: Float): Int = ceil(length * LAMPS / 2.1f).toInt().coerceIn(8, 140)

    /** Width and height of a map whose short side has [short] points. */
    fun size(short: Int, aspect: Float): Pair<Int, Int> {
        val safe = aspect.coerceIn(0.1f, 10f)
        return if (safe >= 1f) (short * safe).roundToInt() to short else short to (short / safe).roundToInt()
    }
}
