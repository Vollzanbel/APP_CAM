package com.retrocam.app.recipe

import java.util.Locale

/** Finds packages by their name, their purpose, their equipment, and what they are made to photograph. */
class ComboSearch(catalog: RecipeCatalog) {

    private class Entry(val combo: ComboSpec, val name: String, val text: String)

    val gear = GearWords(catalog)

    private val entries: List<Entry> = catalog.combos.map { combo ->
        val words = listOf(combo.displayName, combo.suitedFor, combo.result, combo.group.label, gear.of(combo.look)) + combo.goals.map { it.label } + combo.subjects
        Entry(combo, combo.displayName.lowercase(Locale.ROOT), words.joinToString("\n").lowercase(Locale.ROOT))
    }

    /** The packages every word of [query] fits; those that carry the words in their name come first. */
    fun find(query: String): List<ComboSpec> {
        val words = wordsOf(query)
        val (byName, others) = entries.filter { entry -> words.all { it in entry.text } }.partition { entry -> words.all { it in entry.name } }
        return (byName + others).map { it.combo }
    }

    /** Whether every one of [words] fits a package of the user, which only has a name and its equipment. */
    fun fits(own: OwnCombo, words: List<String>): Boolean {
        val text = (own.name + "\n" + gear.of(own.ids)).lowercase(Locale.ROOT)
        return words.all { it in text }
    }

    companion object {
        fun wordsOf(query: String): List<String> = query.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
    }
}

/** The names of a camera, a lens, and a film. */
class GearWords(catalog: RecipeCatalog) {

    private val cameras = catalog.cameras.associateBy { it.id }
    private val lenses = catalog.lenses.associateBy { it.id }
    private val films = catalog.films.associateBy { it.id }

    /** Everything somebody could look for. */
    fun of(ids: LookIds): String = (cameras[ids.camera]?.let { listOf(it.displayName, CameraNames.brand(it), CameraNames.model(it)) + it.aliases }.orEmpty() + short(ids)).joinToString("\n")

    /** One line under a package. */
    fun line(ids: LookIds): String = short(ids).joinToString(" \u00B7 ")

    private fun short(ids: LookIds): List<String> =
        listOfNotNull(cameras[ids.camera]?.let(CameraNames::short), lenses[ids.lens]?.displayName, films[ids.film]?.displayName)
}
