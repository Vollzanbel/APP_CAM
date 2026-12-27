package com.retrocam.app.template

import com.retrocam.app.recipe.HexColorParser
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/** Something on a page that can be picked. */
sealed interface PagePick {
    data class Photo(val slot: Int) : PagePick
    data class Words(val index: Int) : PagePick
    data object Info : PagePick
}

/** Turns a layout and the changes of the user into the page that is drawn: on the screen and in the saved picture alike. */
object TemplatePage {

    const val DARK_INK = "#1A1714"
    const val LIGHT_INK = "#F6F1E7"

    /** The strip for the equipment, as parts of the width: a single line, and the paper above and below it. */
    private const val STRIP_LINE = 0.045f
    private const val STRIP_ROOM = 0.05f

    /** Words this close above the equipment belong to it. */
    private const val NEAR = 24

    /** Words with less contrast than this can hardly be read. */
    private const val LEAST_CONTRAST = 2.4

    /** The [template] with its photos joined, its own words, colours, and shape. Its slots keep their numbers. */
    fun arrange(template: PhotoTemplate, edits: TemplateEdits): PhotoTemplate {
        val joined = TemplateSeams.arrange(template, edits)
        val written = joined.copy(texts = joined.texts + edits.added)
        val told = when {
            edits.info.shown == false -> written.copy(info = null)
            edits.info.shown == true && written.info == null -> withStrip(written)
            else -> written
        }
        val page = inFormat(coloured(restyled(told, edits.info), edits), (edits.format ?: template.format).aspect)
        return page.copy(slots = page.slots.mapIndexed { index, slot -> edits.of(index).printed(slot) })
    }

    /**
     * The words as they stand on the arranged [page], by their number; those taken off the page are missing.
     * Words on the paper of a photo went along with it. [liveSlot] stands upright while the camera fills it.
     */
    fun words(page: PhotoTemplate, edits: TemplateEdits, liveSlot: Int? = null): Map<Int, TemplateText> =
        page.texts.withIndex().mapNotNull { (index, text) ->
            val words = along(page, edits, liveSlot, text.on, text.centerX, text.centerY, text.width, text.height) { box, move ->
                text.copy(
                    x = box.x, y = box.y, width = box.width, height = box.height,
                    size = (text.size * move.size).roundToInt().coerceAtLeast(1),
                    rotation = text.rotation + move.turn,
                )
            }
            edits.text(index).on(words ?: text)?.let { index to it }
        }.toMap()

    /** The line about the equipment as it stands on the arranged [page]. */
    fun info(page: PhotoTemplate, edits: TemplateEdits, liveSlot: Int? = null): TemplateInfo? {
        val info = page.info ?: return null
        val there = along(page, edits, liveSlot, info.on, info.centerX, info.centerY, info.width, info.height) { box, move ->
            info.copy(x = box.x, y = box.y, width = box.width, height = box.height, rotation = info.rotation + move.turn)
        }
        return edits.info.on(there ?: info)
    }

    /** Puts a box on the paper of photo [on] where the photo went with it; null when the photo did not move. */
    private inline fun <T> along(page: PhotoTemplate, edits: TemplateEdits, liveSlot: Int?, on: Int?, x: Float, y: Float, width: Int, height: Int, put: (PageBox, PageMove) -> T): T? {
        val slot = on?.let(page.slots::getOrNull) ?: return null
        val move = (if (on == liveSlot) SlotEdit.upright(slot, page) else edits.of(on)).move
        if (move == PageMove()) return null
        val (dx, dy) = TemplateGeometry.turn((x - slot.centerX) * move.size, (y - slot.centerY) * move.size, move.turn)
        return put(move.box(slot.centerX + dx, slot.centerY + dy, width, height), move)
    }

    /** New words for the middle of the arranged [page], in an ink that can be read there. */
    fun newWords(page: PhotoTemplate, edits: TemplateEdits, text: String): TemplateText {
        val x = page.width / 2f
        val y = page.height / 2f
        val wide = (page.width * 0.8f).roundToInt()
        return TemplateText(
            x = ((page.width - wide) / 2f).roundToInt(),
            y = y.roundToInt(),
            width = wide,
            height = 1,
            font = TextFont.HAND,
            size = (page.width * 0.075f).roundToInt(),
            color = if (page.slotAt(0.5f, 0.5f, edits) != null) LIGHT_INK else inkOn(page.background),
        ).holding(text)
    }

    /** What lies on top at a place in template units: words first, then the line about the equipment, then the photos. */
    fun pickAt(page: PhotoTemplate, edits: TemplateEdits, px: Float, py: Float): PagePick? {
        wordsAt(words(page, edits), px, py)?.let { return PagePick.Words(it) }
        if (info(page, edits)?.let { onInfo(it, px, py) } == true) return PagePick.Info
        return page.slotAt(px / page.width, py / page.height, edits)?.let(PagePick::Photo)
    }

    /** Number of the topmost words at a place in template units; [reach] forgives a finger that is a little beside. */
    fun wordsAt(words: Map<Int, TemplateText>, px: Float, py: Float, reach: Float = 16f): Int? =
        words.entries.lastOrNull { (_, text) -> within(text.centerX, text.centerY, text.width, text.height, text.rotation, px, py, reach) }?.key

    fun onInfo(info: TemplateInfo, px: Float, py: Float, reach: Float = 16f): Boolean =
        within(info.centerX, info.centerY, info.width, info.height, info.rotation, px, py, reach)

    private fun within(centerX: Float, centerY: Float, width: Int, height: Int, rotation: Float, px: Float, py: Float, reach: Float): Boolean {
        val (x, y) = TemplateGeometry.turn(px - centerX, py - centerY, -rotation)
        return x in -(width / 2f + reach)..(width / 2f + reach) && y in -(height / 2f + reach)..(height / 2f + reach)
    }

    /**
     * A style that needs more room than the designed one makes the page longer, and so does more to tell. Over a photo there is nothing to
     * push away but the words above, so it reaches further up instead. A smaller one beside something else leaves
     * the page as long as that needs it.
     */
    private fun restyled(template: PhotoTemplate, edit: InfoEdit): PhotoTemplate {
        val info = template.info ?: return template
        val style = edit.style ?: info.style
        val fields = edit.fields ?: info.fields
        val room = style.tall(fields.size)
        val designed = info.style.tall(info.fields.size)
        val height = (info.height * room / designed).roundToInt().coerceIn(24, template.width / 3)
        val grow = height - info.height
        if (style == info.style && (room == designed || (room > designed && grow <= 0))) return template.copy(info = info.copy(fields = fields))
        val new = info.copy(style = style, height = height, fields = fields)
        val end = info.y + info.height
        val holder = info.on?.let(template.slots::getOrNull)
        val overPhoto = template.slots.any { TemplateGeometry.contains(it.copy(frame = null), SlotEdit(), info.centerX, info.centerY) }
        fun beside(y: Int, height: Int) = y < end - NEAR && y + height > info.y + NEAR
        val alone = template.texts.none { beside(it.y, it.height) } && template.slots.none { it !== holder && beside(it.y, it.height) }
        return when {
            info.rotation != 0f && holder == null -> template.copy(info = new.around(info.centerX, info.centerY, template))
            overPhoto -> {
                val low = info.centerY > template.height / 2f
                fun above(text: TemplateText) = low && text.on == info.on && text.y > template.height / 3 && text.y + text.height <= info.y + NEAR
                template.copy(info = if (low) new.copy(y = info.y - grow) else new, texts = template.texts.map { if (above(it)) it.copy(y = it.y - grow) else it })
            }
            grow < 0 && !alone -> template.copy(info = new.around(info.centerX, info.centerY, template))
            else -> template.copy(
                height = template.height + grow,
                info = new,
                slots = template.slots.map { slot ->
                    when {
                        // The paper of an instant print gets longer with what is written on it.
                        slot === holder && slot.frame != null -> slot.copy(frame = slot.frame.copy(bottom = max(0, slot.frame.bottom + grow)))
                        slot.y >= end - NEAR -> slot.copy(y = slot.y + grow)
                        else -> slot
                    }
                },
                shapes = template.shapes.map { shape ->
                    when {
                        shape.y >= end - NEAR -> shape.copy(y = shape.y + grow)
                        // Sheets that lie under the words grow with them.
                        shape.y < info.y && shape.y + shape.height >= end && shape.stepY == 0 && !shape.form.open -> shape.copy(height = shape.height + grow)
                        else -> shape
                    }
                },
                texts = template.texts.map { if (it.y >= end - NEAR) it.copy(y = it.y + grow) else it },
            )
        }
    }

    /** With its middle at a place, or as close to it as the whole of it stays on the [page]. */
    private fun TemplateInfo.around(middleX: Float, middleY: Float, page: PhotoTemplate): TemplateInfo {
        val (ax, ay) = TemplateGeometry.turn(width / 2f, height / 2f, rotation)
        val (bx, by) = TemplateGeometry.turn(width / 2f, -height / 2f, rotation)
        val wide = max(abs(ax), abs(bx)).coerceAtMost(page.width / 2f)
        val high = max(abs(ay), abs(by)).coerceAtMost(page.height / 2f)
        return copy(
            x = (middleX.coerceIn(wide, page.width - wide) - width / 2f).roundToInt(),
            y = (middleY.coerceIn(high, page.height - high) - height / 2f).roundToInt(),
        )
    }

    /** Adds a strip of paper below the photos, with the equipment in the middle of what is free there. */
    private fun withStrip(template: PhotoTemplate): PhotoTemplate {
        val words = (template.width * STRIP_LINE * InfoStyle.COLUMNS.tall()).roundToInt()
        val strip = words + (template.width * STRIP_ROOM * 2f).roundToInt()
        val height = template.height + strip
        val lowest = template.slots.maxOf { TemplateSnap.bounds(it, SlotEdit()).bottom }.roundToInt().coerceIn(0, template.height)
        val side = template.slots.minOf { it.x }.coerceIn((template.width * 0.05f).roundToInt(), template.width / 8)
        // A page that is mostly empty at its foot needs no place in the middle of the emptiness.
        val from = max(lowest, template.height - strip)
        return template.copy(
            height = height,
            info = TemplateInfo(
                x = side,
                y = from + (height - from - words) / 2,
                width = template.width - 2 * side,
                height = words,
                style = InfoStyle.COLUMNS,
                color = inkOn(template.backgroundEnd ?: template.background),
            ),
        )
    }

    /** A new page colour takes the designed one with it, and turns words around that could not be read on it any more. */
    private fun coloured(template: PhotoTemplate, edits: TemplateEdits): PhotoTemplate {
        val color = edits.background
        val page = template.copy(
            info = template.info?.let { it.copy(color = edits.info.color ?: it.color) },
            background = color ?: template.background,
            backgroundEnd = if (color == null) template.backgroundEnd else null,
            paper = when {
                edits.paper != null -> template.paper.copy(kind = edits.paper, color = template.paper.color.takeIf { color == null && edits.paper == template.paper.kind })
                color != null -> template.paper.copy(color = null)
                else -> template.paper
            },
            backdrop = if (edits.backdrop ?: (template.backdrop != null && color == null)) template.backdrop ?: 0 else null,
        )
        if (color == null) return page
        fun readable(ink: String, x: Float, y: Float) = if (covered(template, edits, x, y) || contrast(ink, color) >= LEAST_CONTRAST) ink else inkOn(color)
        return page.copy(
            texts = page.texts.map { it.copy(color = readable(it.color, it.centerX, it.centerY)) },
            info = page.info?.let { it.copy(color = readable(it.color, it.centerX, it.centerY)) },
        )
    }

    /** True where the page itself cannot be seen, because a photo or a label lies on it. */
    private fun covered(template: PhotoTemplate, edits: TemplateEdits, x: Float, y: Float): Boolean =
        template.slots.withIndex().any { (index, slot) -> TemplateGeometry.contains(slot, edits.of(index), x, y) } ||
            template.shapes.any { shape ->
                shape.line == 0 && !shape.soft && shape.alpha > 0.5f &&
                    within(shape.x + shape.width / 2f, shape.y + shape.height / 2f, shape.width, shape.height, shape.rotation, x, y, reach = 0f)
            }

    private fun inFormat(template: PhotoTemplate, aspect: Float?): PhotoTemplate {
        if (aspect == null) return template
        val width = max(template.width, (template.height * aspect).roundToInt())
        val height = max(template.height, (template.width / aspect).roundToInt())
        val dx = (width - template.width) / 2
        val dy = (height - template.height) / 2
        if (dx == 0 && dy == 0) return template
        return template.copy(
            width = width,
            height = height,
            slots = template.slots.map { it.copy(x = it.x + dx, y = it.y + dy) },
            shapes = template.shapes.map { it.copy(x = it.x + dx, y = it.y + dy) },
            texts = template.texts.map { it.copy(x = it.x + dx, y = it.y + dy) },
            info = template.info?.let { it.copy(x = it.x + dx, y = it.y + dy) },
            seam = template.seam?.let { seam -> (if (seam.vertical) dx else dy).let { seam.copy(from = seam.from + it, to = seam.to + it) } },
        )
    }

    fun inkOn(background: String): String = if (contrast(DARK_INK, background) >= contrast(LIGHT_INK, background)) DARK_INK else LIGHT_INK

    /** Contrast of two colours as the web guidelines count it: 1 for the same colour, 21 for black on white. */
    fun contrast(first: String, second: String): Double {
        val a = light(first)
        val b = light(second)
        return (max(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun light(hex: String): Double {
        val color = HexColorParser.parseOrDefault(hex)
        fun linear(part: Float): Double = if (part <= 0.04045f) part / 12.92 else ((part + 0.055) / 1.055).pow(2.4)
        return 0.2126 * linear(color.r) + 0.7152 * linear(color.g) + 0.0722 * linear(color.b)
    }
}
