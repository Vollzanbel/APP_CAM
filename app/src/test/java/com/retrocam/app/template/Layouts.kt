package com.retrocam.app.template

import java.io.File

/** The layouts the app ships, read the way the app does it. */
internal object Layouts {

    val raw: String = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }.resolve(TemplateCatalog.PATH).readText()

    val errors = mutableListOf<String>()
    val all: List<PhotoTemplate> = TemplateCatalog.parse(raw) { errors += it }

    fun named(id: String): PhotoTemplate = all.first { it.id == id }

    /** A plain white page with nothing but photos. */
    fun page(vararg slots: TemplateSlot, width: Int = 1000, height: Int = 1000) =
        PhotoTemplate("a", "a", "a", TemplateGroup.GRID, width, height, "#FFFFFF", slots = slots.toList())
}
