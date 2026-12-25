package com.retrocam.app.recipe

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** Eight families of colours, each around one [hue] of the OkLCh colour circle. */
@Serializable
enum class MixerBand(val label: String, val hue: Float) {
    RED("Merah", 29f),
    ORANGE("Oranye", 58f),
    YELLOW("Kuning", 105f),
    GREEN("Hijau", 145f),
    AQUA("Toska", 195f),
    BLUE("Biru", 255f),
    PURPLE("Ungu", 300f),
    MAGENTA("Magenta", 342f),
    ;

    companion object {
        /** The family a colour with this hue belongs to most. */
        fun nearest(hue: Float): MixerBand = entries.minBy { band ->
            val away = abs(hue - band.hue).mod(360f)
            minOf(away, 360f - away)
        }
    }
}

/** What happens to one family of colours; every value runs from -1 to 1. */
@Serializable
data class BandShift(val hue: Float = 0f, val saturation: Float = 0f, val luminance: Float = 0f) {
    val isNeutral: Boolean get() = hue == 0f && saturation == 0f && luminance == 0f
}

/** The part of the picture a colour wheel works on. */
@Serializable
enum class ToneRegion(val label: String) {
    SHADOWS("Gelap"),
    MIDTONES("Tengah"),
    HIGHLIGHTS("Terang"),
    ALL("Semua"),
}

/** Colour pushed into one [ToneRegion]: a point inside the unit circle, and how much brighter it gets. */
@Serializable
data class WheelShift(val x: Float = 0f, val y: Float = 0f, val luminance: Float = 0f) {
    val isNeutral: Boolean get() = x == 0f && y == 0f && luminance == 0f
}

@Serializable
enum class CurveChannel(val label: String) {
    MASTER("RGB"),
    RED("Merah"),
    GREEN("Hijau"),
    BLUE("Biru"),
}

/**
 * Colour work done by hand on top of a look. Everything is neutral at 0 and runs from -1 to 1 unless
 * noted otherwise, so any grade can be weakened with [scaled]. Pure Kotlin: how it is drawn is up to the
 * effects package.
 */
@Serializable
data class ColorGrade(
    // Light
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    /** 0 to 1. */
    val fade: Float = 0f,
    // Colour
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val vibrance: Float = 0f,
    val saturation: Float = 0f,
    val mixer: Map<MixerBand, BandShift> = emptyMap(),
    val wheels: Map<ToneRegion, WheelShift> = emptyMap(),
    /** Moves the border between shadows and highlights for the wheels. */
    val balance: Float = 0f,
    /** Heights of the curve at [CURVE_POINTS] places from black to white; a missing channel is a straight line. */
    val curves: Map<CurveChannel, List<Float>> = emptyMap(),
    // Detail: changes what the look already has; -1 removes it, 1 adds a lot.
    val clarity: Float = 0f,
    val sharpen: Float = 0f,
    val softness: Float = 0f,
    val grain: Float = 0f,
    val grainSize: Float = 0f,
    val vignette: Float = 0f,
    val bloom: Float = 0f,
    val halation: Float = 0f,
    val aberration: Float = 0f,
    val flare: Float = 0f,
    val leak: Float = 0f,
    /** Name of an imported colour table, and how much of it is used (0 to 1). */
    val lut: String? = null,
    val lutAmount: Float = 1f,
) {
    val isNeutral: Boolean get() = this == NEUTRAL

    /** The part that changes colours; the rest only changes how the picture is drawn. */
    fun colours(): ColorGrade = copy(
        clarity = 0f, sharpen = 0f, softness = 0f, grain = 0f, grainSize = 0f, vignette = 0f,
        bloom = 0f, halation = 0f, aberration = 0f, flare = 0f, leak = 0f,
    )

    fun band(band: MixerBand): BandShift = mixer[band] ?: BandShift()

    fun withBand(band: MixerBand, shift: BandShift): ColorGrade {
        val safe = BandShift(shift.hue.signed(), shift.saturation.signed(), shift.luminance.signed())
        return copy(mixer = if (safe.isNeutral) mixer - band else mixer + (band to safe))
    }

    fun wheel(region: ToneRegion): WheelShift = wheels[region] ?: WheelShift()

    fun withWheel(region: ToneRegion, shift: WheelShift): ColorGrade {
        val x = shift.x.signed()
        val y = shift.y.signed()
        val length = kotlin.math.hypot(x, y).coerceAtLeast(1f)
        val safe = WheelShift(x / length, y / length, shift.luminance.signed())
        return copy(wheels = if (safe.isNeutral) wheels - region else wheels + (region to safe))
    }

    fun curve(channel: CurveChannel): List<Float> = curves[channel]?.takeIf { it.size == CURVE_POINTS } ?: STRAIGHT

    fun withCurve(channel: CurveChannel, heights: List<Float>): ColorGrade {
        val safe = List(CURVE_POINTS) { place -> heights.getOrElse(place) { STRAIGHT[place] }.let { if (it.isFinite()) it.coerceIn(0f, 1f) else STRAIGHT[place] } }
        return copy(curves = if (safe.indices.all { abs(safe[it] - STRAIGHT[it]) < 0.001f }) curves - channel else curves + (channel to safe))
    }

    /** Less or more of the whole grade: 0 is neutral, 1 is as set. */
    fun scaled(amount: Float): ColorGrade {
        if (amount == 1f) return this
        if (amount <= 0f) return NEUTRAL
        fun of(value: Float) = (value * amount).signed()
        var result = GradeSlider.entries.fold(NEUTRAL) { grade, slider -> slider.write(grade, slider.read(this) * amount) }
        for ((band, shift) in mixer) result = result.withBand(band, BandShift(of(shift.hue), of(shift.saturation), of(shift.luminance)))
        for ((region, shift) in wheels) result = result.withWheel(region, WheelShift(shift.x * amount, shift.y * amount, shift.luminance * amount))
        for ((channel, heights) in curves) {
            result = result.withCurve(channel, heights.mapIndexed { place, height -> STRAIGHT.getOrElse(place) { height }.let { it + (height - it) * amount } })
        }
        return if (lut == null) result else result.copy(lut = lut, lutAmount = (lutAmount * amount).coerceIn(0f, 1f))
    }

    /** Brings values from a file or another version into their ranges. */
    fun safe(): ColorGrade {
        var result = GradeSlider.entries.fold(NEUTRAL) { grade, slider -> slider.write(grade, slider.read(this)) }
        for ((band, shift) in mixer) result = result.withBand(band, shift)
        for ((region, shift) in wheels) result = result.withWheel(region, shift)
        for ((channel, heights) in curves) result = result.withCurve(channel, heights)
        val table = lut?.takeIf { it.isNotBlank() } ?: return result
        return result.copy(lut = table, lutAmount = if (lutAmount.isFinite()) lutAmount.coerceIn(0f, 1f) else 1f)
    }

    /** [recipe] with the details of this grade worked in; its colours go along for the colour table. */
    fun applyTo(recipe: FinalRecipe): FinalRecipe {
        if (isNeutral) return recipe
        return recipe.copy(
            grade = colours(),
            clarity = clarity,
            sharpen = moved(recipe.sharpen, sharpen, most = 1f),
            softness = moved(recipe.softness, softness, most = 0.9f),
            combinedNoiseAmount = moved(recipe.combinedNoiseAmount, grain, most = 0.85f),
            grainSize = if (grainSize < 0f) recipe.grainSize * (1f + 0.55f * grainSize) else recipe.grainSize * (1f + 1.6f * grainSize),
            vignetteStrength = moved(recipe.vignetteStrength, vignette, most = 0.95f),
            bloomIntensity = moved(recipe.bloomIntensity, bloom, most = 0.9f),
            // A lens without any glow has no useful size for it.
            bloomRadius = if (bloom > 0f || halation > 0f) maxOf(recipe.bloomRadius, 0.016f) else recipe.bloomRadius,
            halationIntensity = moved(recipe.halationIntensity, halation, most = 0.9f),
            chromaticAberration = moved(recipe.chromaticAberration, aberration, most = 0.9f),
            flare = moved(recipe.flare, flare, most = 0.9f),
            lightLeakIntensity = moved(recipe.lightLeakIntensity, leak, most = 0.9f),
        )
    }

    companion object {
        const val CURVE_POINTS = 5
        val STRAIGHT: List<Float> = List(CURVE_POINTS) { it / (CURVE_POINTS - 1f) }
        val NEUTRAL = ColorGrade()

        /** Below zero a value the look already has fades out, above it moves towards [most]. */
        private fun moved(value: Float, by: Float, most: Float): Float =
            if (by < 0f) value * (1f + by) else value + (most - value).coerceAtLeast(0f) * by
    }
}

internal fun Float.signed(): Float = if (isFinite()) coerceIn(-1f, 1f) else 0f

/** The pages of the colour desk. */
enum class GradeTab(val label: String) {
    LIGHT("Cahaya"),
    COLOR("Warna"),
    MIXER("Campuran"),
    WHEELS("Roda"),
    CURVES("Kurva"),
    DETAIL("Detail"),
    LUT("LUT"),
    PRESETS("Simpanan"),
    ;

    /** [grade] with everything on this page back at zero. */
    fun reset(grade: ColorGrade): ColorGrade = when (this) {
        LIGHT, COLOR, DETAIL -> GradeSlider.entries.filter { it.tab == this }.fold(grade) { next, slider -> slider.write(next, 0f) }
        MIXER -> grade.copy(mixer = emptyMap())
        WHEELS -> grade.copy(wheels = emptyMap(), balance = 0f)
        CURVES -> grade.copy(curves = emptyMap())
        LUT -> grade.copy(lut = null, lutAmount = 1f)
        PRESETS -> ColorGrade.NEUTRAL
    }

    fun changes(grade: ColorGrade): Boolean = reset(grade) != grade
}

/** Every value of a grade that is a single number, so screens can show them all in the same way. */
enum class GradeSlider(
    val tab: GradeTab,
    val label: String,
    val hint: String,
    /** Runs from 0 to 1 instead of -1 to 1. */
    val oneSided: Boolean = false,
    val read: (ColorGrade) -> Float,
    private val put: (ColorGrade, Float) -> ColorGrade,
) {
    EXPOSURE(GradeTab.LIGHT, "Eksposur", "Terang seluruh gambar", read = { it.exposure }, put = { g, v -> g.copy(exposure = v) }),
    CONTRAST(GradeTab.LIGHT, "Kontras", "Jarak antara gelap dan terang", read = { it.contrast }, put = { g, v -> g.copy(contrast = v) }),
    HIGHLIGHTS(GradeTab.LIGHT, "Sorotan", "Bagian terang, misalnya awan", read = { it.highlights }, put = { g, v -> g.copy(highlights = v) }),
    SHADOWS(GradeTab.LIGHT, "Bayangan", "Bagian gelap", read = { it.shadows }, put = { g, v -> g.copy(shadows = v) }),
    WHITES(GradeTab.LIGHT, "Putih", "Titik paling terang", read = { it.whites }, put = { g, v -> g.copy(whites = v) }),
    BLACKS(GradeTab.LIGHT, "Hitam", "Titik paling gelap", read = { it.blacks }, put = { g, v -> g.copy(blacks = v) }),
    FADE(GradeTab.LIGHT, "Pudar", "Hitam terangkat seperti foto lama", oneSided = true, read = { it.fade }, put = { g, v -> g.copy(fade = v) }),

    TEMPERATURE(GradeTab.COLOR, "Suhu", "Sejuk ke hangat", read = { it.temperature }, put = { g, v -> g.copy(temperature = v) }),
    TINT(GradeTab.COLOR, "Rona", "Hijau ke merah muda", read = { it.tint }, put = { g, v -> g.copy(tint = v) }),
    VIBRANCE(GradeTab.COLOR, "Getar", "Menguatkan warna yang pucat, kulit dijaga", read = { it.vibrance }, put = { g, v -> g.copy(vibrance = v) }),
    SATURATION(GradeTab.COLOR, "Saturasi", "Kekuatan semua warna", read = { it.saturation }, put = { g, v -> g.copy(saturation = v) }),

    BALANCE(GradeTab.WHEELS, "Imbang", "Batas antara gelap dan terang", read = { it.balance }, put = { g, v -> g.copy(balance = v) }),

    CLARITY(GradeTab.DETAIL, "Kejernihan", "Kontras pada bentuk dan tekstur", read = { it.clarity }, put = { g, v -> g.copy(clarity = v) }),
    SHARPEN(GradeTab.DETAIL, "Tajam", "Ketegasan garis halus", read = { it.sharpen }, put = { g, v -> g.copy(sharpen = v) }),
    SOFTNESS(GradeTab.DETAIL, "Lembut", "Kelembutan lensa", read = { it.softness }, put = { g, v -> g.copy(softness = v) }),
    GRAIN(GradeTab.DETAIL, "Butiran", "Butiran film", read = { it.grain }, put = { g, v -> g.copy(grain = v) }),
    GRAIN_SIZE(GradeTab.DETAIL, "Ukuran butir", "Halus ke kasar", read = { it.grainSize }, put = { g, v -> g.copy(grainSize = v) }),
    VIGNETTE(GradeTab.DETAIL, "Sudut gelap", "Tepi gambar menggelap", read = { it.vignette }, put = { g, v -> g.copy(vignette = v) }),
    BLOOM(GradeTab.DETAIL, "Pendar", "Cahaya menyebar di sekitar lampu", read = { it.bloom }, put = { g, v -> g.copy(bloom = v) }),
    HALATION(GradeTab.DETAIL, "Halasi", "Pendar merah khas film", read = { it.halation }, put = { g, v -> g.copy(halation = v) }),
    ABERRATION(GradeTab.DETAIL, "Tepi warna", "Garis warna di tepi benda", read = { it.aberration }, put = { g, v -> g.copy(aberration = v) }),
    FLARE(GradeTab.DETAIL, "Suar", "Pantulan cahaya di dalam lensa", read = { it.flare }, put = { g, v -> g.copy(flare = v) }),
    LEAK(GradeTab.DETAIL, "Bocor cahaya", "Cahaya masuk dari celah badan kamera", read = { it.leak }, put = { g, v -> g.copy(leak = v) }),
    ;

    fun write(grade: ColorGrade, value: Float): ColorGrade =
        put(grade, if (oneSided) value.signed().coerceAtLeast(0f) else value.signed())

    companion object {
        fun of(tab: GradeTab): List<GradeSlider> = entries.filter { it.tab == tab }
    }
}
