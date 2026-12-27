package com.retrocam.app.template

import com.retrocam.app.recipe.OwnNames
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray

/** A layout of the user, and the changes that still belong to the photos on it. */
data class OwnLayout(val template: PhotoTemplate, val edits: TemplateEdits)

/**
 * Layouts the user made out of others. Every change to a page goes into a [PhotoTemplate] like those of the app,
 * so nothing that works with layouts has to know where one comes from.
 */
object OwnLayouts {

    const val NAME_LENGTH = 24

    val names = OwnNames<PhotoTemplate>("Susunan", NAME_LENGTH, { it.displayName }, { layout, name -> layout.copy(displayName = name) })

    private val json = Json { ignoreUnknownKeys = true }
    private val list = ListSerializer(PhotoTemplate.serializer())

    fun encode(own: List<PhotoTemplate>): String = json.encodeToString(list, own)

    /** Whatever can still be read; a broken entry does not take the others with it. */
    fun decode(raw: String?): List<PhotoTemplate> =
        raw?.let { runCatching { json.parseToJsonElement(it).jsonArray }.getOrNull() }.orEmpty()
            .mapNotNull { runCatching { json.decodeFromJsonElement(PhotoTemplate.serializer(), it) }.getOrNull() }
            .filter { it.group == TemplateGroup.OWN && TemplateCatalog.validate(it).isEmpty() }
            .distinctBy { it.id }

    /**
     * The [template] with all [edits] as a layout of its own under a new [id]. What belongs to the photos stays a
     * change: how they lie in their frames, how bright they are, and what was written about them.
     */
    fun from(template: PhotoTemplate, edits: TemplateEdits, name: String, id: String): OwnLayout {
        // The paper around the page comes last, so it must not be part of what later changes start from.
        val page = TemplatePage.arrange(template, edits.copy(format = PageFormat.OWN))
        val words = TemplatePage.words(page, edits).toSortedMap().filterValues { it.hint != null || it.text.isNotBlank() }
        val order = edits.drawOrder(template)
        val own = page.copy(
            id = id,
            displayName = name,
            description = if (template.group == TemplateGroup.OWN) template.description else "Dibuat dari ${template.displayName}.",
            group = TemplateGroup.OWN,
            slots = page.slots.mapIndexed { index, slot ->
                val designed = template.slots[index]
                // The line between two joined photos gives them their places.
                (if (template.seam == null) slot.after(edits.of(index).move) else designed.copy(tone = slot.tone)).copy(light = designed.light)
            },
            shapes = page.shapes.flatMap { shape -> shape.on?.let { shape.after(page.slots[it], edits.of(it).move) } ?: listOf(shape) },
            texts = words.map { (index, text) ->
                // A place for words of the user is empty again.
                template.texts.getOrNull(index)?.takeIf { it.hint != null }?.let { text.copy(text = "", hint = it.hint, lines = it.lines) } ?: text
            },
            info = TemplatePage.info(page, edits),
            seam = page.seam?.copy(style = edits.seam ?: page.seam.style, height = (template.seam?.height ?: template.height).takeIf { it != page.height }),
            format = edits.format ?: template.format,
            lifted = if (order == template.slots.indices.toList()) emptyList() else (template.lifted - edits.lifted.toSet() + edits.lifted).filter { it in template.slots.indices },
        )
        val left = TemplateEdits(
            slots = edits.slots.mapValues { (_, edit) -> edit.copy(move = PageMove(), tone = null) }.filterValues { it != SlotEdit() },
            texts = words.keys.withIndex()
                .mapNotNull { (place, index) -> edits.text(index).written?.takeIf { own.texts[place].hint != null }?.let { place to TextEdit(text = it) } }
                .toMap(),
            waiting = edits.waiting,
        )
        return OwnLayout(own, left)
    }

    private fun TemplateSlot.after(move: PageMove): TemplateSlot {
        if (move == PageMove()) return this
        val box = move.box(centerX, centerY, width, height)
        return copy(
            x = box.x, y = box.y, width = max(1, box.width), height = max(1, box.height),
            corner = corner.by(move),
            rotation = turned(rotation, move),
            frame = frame?.run { copy(side = side.by(move), top = top.by(move), bottom = bottom.by(move), corner = corner.by(move)) },
        )
    }

    /** A decoration that went along with the photo in [slot]. Repeated ones no longer lie in a straight line of whole units. */
    private fun TemplateShape.after(slot: TemplateSlot, move: PageMove): List<TemplateShape> {
        if (move == PageMove()) return listOf(this)
        return List(count) { i ->
            val middleX = x + i * stepX + width / 2f - slot.centerX
            val middleY = y + i * stepY + height / 2f - slot.centerY
            val (dx, dy) = TemplateGeometry.turn(middleX * move.size, middleY * move.size, move.turn)
            val box = move.box(slot.centerX + dx, slot.centerY + dy, width, height)
            copy(
                x = box.x, y = box.y, width = max(1, box.width), height = max(1, box.height),
                corner = corner.by(move),
                count = 1, stepX = 0, stepY = 0,
                rotation = turned(rotation, move),
                line = if (line == 0) 0 else max(1, line.by(move)),
            )
        }
    }

    private fun Int.by(move: PageMove): Int = (this * move.size).roundToInt()

    /** Two fingers can turn something round and round; half a turn to each side says the same. */
    private fun turned(rotation: Float, move: PageMove): Float = (rotation + move.turn).let { it - 360f * round(it / 360f) }
}
