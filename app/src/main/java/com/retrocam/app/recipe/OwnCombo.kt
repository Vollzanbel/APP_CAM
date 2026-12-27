package com.retrocam.app.recipe

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray

/** A whole look the user keeps under a name: equipment, how strongly it works, and the colours worked on by hand. */
data class OwnCombo(
    val name: String,
    val ids: LookIds,
    val strength: LookStrength = LookStrength.FULL,
    val grade: ColorGrade = ColorGrade.NEUTRAL,
)

/** The packages of the user as a list and as text. */
object OwnCombos {

    const val NAME_LENGTH = 22

    @Serializable
    private data class Stored(val name: String, val look: String, val strength: String, val grade: ColorGrade = ColorGrade.NEUTRAL)

    private val names = OwnNames<OwnCombo>("Paket", NAME_LENGTH, { it.name }, { combo, name -> combo.copy(name = name) })
    private val json = Json { ignoreUnknownKeys = true }
    private val list = ListSerializer(Stored.serializer())

    fun encode(combos: List<OwnCombo>): String =
        json.encodeToString(list, combos.map { Stored(it.name, it.ids.encode(), it.strength.encode(), it.grade) })

    /** Whatever can still be read; a broken entry does not take the others with it. */
    fun decode(raw: String?): List<OwnCombo> {
        val entries = raw?.let { runCatching { json.parseToJsonElement(it).jsonArray }.getOrNull() }.orEmpty()
        return entries.mapNotNull { entry ->
            val stored = runCatching { json.decodeFromJsonElement(Stored.serializer(), entry) }.getOrNull() ?: return@mapNotNull null
            val ids = LookIds.decode(stored.look) ?: return@mapNotNull null
            OwnCombo(names.tidy(stored.name).ifEmpty { return@mapNotNull null }, ids, LookStrength.decode(stored.strength), stored.grade.safe())
        }.distinctBy { it.name.lowercase() }
    }

    fun nextName(own: List<OwnCombo>): String = names.next(own)

    /** [own] with [combo], which takes the place of one with the same name. */
    fun with(own: List<OwnCombo>, combo: OwnCombo): List<OwnCombo> = names.with(own, combo)

    /** [combo] under another [name]. */
    fun renamed(own: List<OwnCombo>, combo: OwnCombo, name: String): List<OwnCombo> = names.renamed(own, combo, name)
}

/** What the look in use is called. */
data class NamedLook(
    val own: OwnCombo? = null,
    val combo: ComboSpec? = null,
    /** Exactly this look, with its strength, can be had again with one tap. */
    val kept: Boolean = false,
) {
    val name: String? get() = own?.name ?: combo?.displayName

    /** Put together by the user, and not kept as a package. */
    val byHand: Boolean get() = own == null && combo == null
}

/** Finds the package a look belongs to. Another strength does not make another package of it, other colours do. */
fun RecipeCatalog.named(ids: LookIds, strength: LookStrength, grade: ColorGrade, own: List<OwnCombo>): NamedLook {
    val same = own.filter { it.ids == ids && it.grade == grade }
    same.firstOrNull { it.strength.looksLike(strength) }?.let { return NamedLook(own = it, kept = true) }
    val combo = if (grade.isNeutral) comboOf(ids) else null
    return if (combo != null) NamedLook(combo = combo, kept = strength.looksLike(LookStrength.FULL)) else NamedLook(own = same.firstOrNull())
}
