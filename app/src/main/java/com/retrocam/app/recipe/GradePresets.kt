package com.retrocam.app.recipe

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** A named [ColorGrade]: one that came with the app, or one the user saved. */
@Serializable
data class GradePreset(val id: String, val name: String, val about: String = "", val grade: ColorGrade = ColorGrade.NEUTRAL)

@Serializable
private data class GradePresetFile(val schemaVersion: Int = 1, val presets: List<GradePreset> = emptyList())

object GradePresets {
    const val PATH = "grade_presets.json"
    const val NAME_LENGTH = 24

    private val json = Json { ignoreUnknownKeys = true }
    private val list = ListSerializer(GradePreset.serializer())

    /** The presets of the app; values outside their range are brought back into it. */
    fun parse(raw: String): List<GradePreset> = json.decodeFromString<GradePresetFile>(raw).presets.map { it.copy(grade = it.grade.safe()) }

    fun encode(presets: List<GradePreset>): String = json.encodeToString(list, presets)

    fun decode(raw: String?): List<GradePreset> =
        raw?.let { runCatching { json.decodeFromString(list, it) }.getOrNull() }.orEmpty().map { it.copy(grade = it.grade.safe()) }

    fun encodeGrade(grade: ColorGrade): String? = if (grade.isNeutral) null else json.encodeToString(ColorGrade.serializer(), grade)

    fun decodeGrade(raw: String?): ColorGrade =
        raw?.let { runCatching { json.decodeFromString(ColorGrade.serializer(), it).safe() }.getOrNull() } ?: ColorGrade.NEUTRAL

    /** A free name for the next preset of the user: "Warna 1", "Warna 2", and so on. */
    fun nextName(own: List<GradePreset>): String = generateSequence(1) { it + 1 }.map { "Warna $it" }.first { name -> own.none { it.name == name } }

    /** [own] with [grade] under [name]; the same name replaces the older one. */
    fun with(own: List<GradePreset>, name: String, grade: ColorGrade): List<GradePreset> {
        val clean = name.trim().take(NAME_LENGTH).ifEmpty { nextName(own) }
        return own.filter { !it.name.equals(clean, ignoreCase = true) } + GradePreset(id = "own_" + clean.lowercase().replace(Regex("[^a-z0-9]+"), "_"), name = clean, grade = grade)
    }
}
