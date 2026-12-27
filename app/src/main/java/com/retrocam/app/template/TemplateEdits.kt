package com.retrocam.app.template

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** Where the user put something: its way in template units, its size, and an extra turn in degrees. */
@Serializable
data class PageMove(val x: Float = 0f, val y: Float = 0f, val size: Float = 1f, val turn: Float = 0f) {

    /** What the fingers did on top. The middle of the thing, designed at [homeX] and [homeY], always stays on the [page]. */
    fun by(dx: Float, dy: Float, sizeBy: Float, turnBy: Float, homeX: Float, homeY: Float, page: PhotoTemplate, sizes: ClosedFloatingPointRange<Float>) = PageMove(
        x = (x + dx).coerceIn(-homeX, page.width - homeX),
        y = (y + dy).coerceIn(-homeY, page.height - homeY),
        size = (size * sizeBy).coerceIn(sizes),
        turn = turn + turnBy,
    )

    /** The box of a thing designed with its middle at [homeX] and [homeY]. */
    internal fun box(homeX: Float, homeY: Float, width: Int, height: Int): PageBox {
        val wide = (width * size).roundToInt()
        val high = (height * size).roundToInt()
        return PageBox((homeX + x - wide / 2f).roundToInt(), (homeY + y - high / 2f).roundToInt(), wide, high)
    }
}

internal data class PageBox(val x: Int, val y: Int, val width: Int, val height: Int)

/** What the user changed about one photo of a layout. */
@Serializable
data class SlotEdit(
    /** Enlargement of the photo inside its frame; 1 just fills it. */
    val zoom: Float = 1f,
    /** Shift of the photo inside its frame, in frame widths and heights. */
    val shiftX: Float = 0f,
    val shiftY: Float = 0f,
    /** Where the whole frame went. */
    val move: PageMove = PageMove(),
    /** Another print than the designed one, and how much brighter it is. */
    val tone: SlotTone? = null,
    val light: Float = 1f,
) {
    /**
     * Moves the photo behind its frame. [spareX] and [spareY] tell how many times wider and higher than the
     * frame a photo is that just fills it. Where nothing is spare, dragging enlarges the photo just enough to
     * keep the frame filled.
     */
    fun shifted(dx: Float, dy: Float, zoomBy: Float, spareX: Float = 1f, spareY: Float = 1f): SlotEdit {
        val mostX = max(MAX_SHIFT, (spareX - 1f) / 2f)
        val mostY = max(MAX_SHIFT, (spareY - 1f) / 2f)
        val x = (shiftX + dx).coerceIn(-mostX, mostX)
        val y = (shiftY + dy).coerceIn(-mostY, mostY)
        if (zoomBy < 1f) {
            // Making it smaller pulls the photo back to the middle instead of leaving a gap.
            val smaller = (zoom * zoomBy).coerceIn(1f, MAX_ZOOM)
            val roomX = (smaller * spareX - 1f) / 2f
            val roomY = (smaller * spareY - 1f) / 2f
            // Adding zero turns a minus zero into a plain one, so an undone edit equals no edit.
            return copy(zoom = smaller, shiftX = x.coerceIn(-roomX, roomX) + 0f, shiftY = y.coerceIn(-roomY, roomY) + 0f)
        }
        val needed = max((1f + 2f * abs(x)) / spareX, (1f + 2f * abs(y)) / spareY)
        return copy(zoom = (zoom * zoomBy).coerceIn(1f, MAX_ZOOM).coerceAtLeast(needed), shiftX = x + 0f, shiftY = y + 0f)
    }

    /** Moves, resizes, and turns the frame. */
    fun moved(slot: TemplateSlot, page: PhotoTemplate, dx: Float, dy: Float, sizeBy: Float, turnBy: Float): SlotEdit =
        copy(move = move.by(dx, dy, sizeBy, turnBy, slot.centerX, slot.centerY, page, SIZES))

    internal fun printed(slot: TemplateSlot): TemplateSlot = if (tone == null && light == 1f) slot else slot.copy(tone = tone ?: slot.tone, light = slot.light * light)

    companion object {
        const val MAX_ZOOM = 4f
        const val MAX_SHIFT = 0.5f
        val SIZES = 0.5f..2f
        val LIGHTS = 0.5f..1.6f

        /**
         * How a [slot] stands while the camera fills it: upright, because the picture of the camera cannot be turned,
         * and all of it on the [page], because that picture cannot be cut off either.
         */
        fun upright(slot: TemplateSlot, page: PhotoTemplate): SlotEdit {
            val size = minOf(1f, page.width.toFloat() / slot.width, page.height.toFloat() / slot.height)
            fun shift(middle: Float, length: Int, room: Int): Float {
                val half = (length * size / 2f).coerceAtMost(room / 2f)
                return middle.coerceIn(half, room - half) - middle
            }
            return SlotEdit(
                move = PageMove(
                    x = shift(slot.centerX, slot.width, page.width),
                    y = shift(slot.centerY, slot.height, page.height),
                    size = size,
                    turn = 0f - slot.rotation,
                ),
            )
        }
    }
}

/** What the user changed about some words. Null keeps what the layout has. */
@Serializable
data class TextEdit(
    /** What was written instead; empty words bring the hint back. */
    val text: String? = null,
    val font: TextFont? = null,
    val color: String? = null,
    val align: TextSide? = null,
    val move: PageMove = PageMove(),
    val hidden: Boolean = false,
) {
    /** What stands there, or null while nobody has written anything. */
    val written: String? get() = text?.takeIf { it.isNotBlank() }

    /** [words] with these changes; the box moves and grows with them. Null when they were taken off the page. */
    fun on(words: TemplateText): TemplateText? {
        if (hidden) return null
        if (this == NONE) return words
        val box = move.box(words.centerX, words.centerY, words.width, words.height)
        val written = written
        return words.copy(
            x = box.x,
            y = box.y,
            width = box.width,
            height = box.height,
            text = written ?: words.text,
            hint = if (written == null) words.hint else null,
            font = font ?: words.font,
            size = (words.size * move.size).roundToInt().coerceAtLeast(1),
            color = color ?: words.color,
            align = align ?: words.align,
            // Capitals and wide letters belong to the lettering the layout chose.
            capitals = words.capitals && font == null,
            spacing = if (font == null) words.spacing else 0f,
            lines = if (written == null) words.lines else max(words.lines, written.count { it == '\n' } + 1),
            rotation = words.rotation + move.turn,
        )
    }

    fun moved(words: TemplateText, page: PhotoTemplate, dx: Float, dy: Float, sizeBy: Float, turnBy: Float): TextEdit =
        copy(move = move.by(dx, dy, sizeBy, turnBy, words.centerX, words.centerY, page, SIZES))

    companion object {
        private val NONE = TextEdit()
        val SIZES = 0.4f..3f
    }
}

/** What the user changed about the names of the camera, the lens, and the film. */
@Serializable
data class InfoEdit(
    /** Null keeps what the layout has. A layout without them gets a strip of its own below the photos. */
    val shown: Boolean? = null,
    val style: InfoStyle? = null,
    val fields: Set<InfoField>? = null,
    val color: String? = null,
    val move: PageMove = PageMove(),
) {
    /** [info] where the user put it. */
    fun on(info: TemplateInfo): TemplateInfo {
        if (move == PageMove()) return info
        val box = move.box(info.centerX, info.centerY, info.width, info.height)
        return info.copy(x = box.x, y = box.y, width = box.width, height = box.height, rotation = info.rotation + move.turn)
    }

    fun moved(info: TemplateInfo, page: PhotoTemplate, dx: Float, dy: Float, sizeBy: Float, turnBy: Float): InfoEdit =
        copy(move = move.by(dx, dy, sizeBy, turnBy, info.centerX, info.centerY, page, SIZES))

    companion object {
        val SIZES = 0.5f..2f
    }
}

/** Shape of the finished picture; everything but the own one adds paper at two sides. */
enum class PageFormat(val label: String, val aspect: Float?) {
    OWN("Asli", null),
    STORY("9:16", 9f / 16f),
    PORTRAIT("4:5", 4f / 5f),
    CLASSIC("3:4", 3f / 4f),
    SQUARE("1:1", 1f),
}

/** All changes to one filled layout; empty means exactly as designed, and so does every null. */
@Serializable
data class TemplateEdits(
    val slots: Map<Int, SlotEdit> = emptyMap(),
    /** Colour behind the photos, or null for the designed one. */
    val background: String? = null,
    val paper: PaperKind? = null,
    /** The first photo, large and blurred, behind everything; null as designed. */
    val backdrop: Boolean? = null,
    /** Changes to the words, counted through those of the layout and then the [added] ones. */
    val texts: Map<Int, TextEdit> = emptyMap(),
    val added: List<TemplateText> = emptyList(),
    /** Words written for another layout that have no place on this one. */
    val waiting: List<String> = emptyList(),
    val info: InfoEdit = InfoEdit(),
    val format: PageFormat? = null,
    /** Photos the user picked up, the last one on top. */
    val lifted: List<Int> = emptyList(),
    /** How two joined photos meet, and how far their line was moved in template units. */
    val seam: SeamStyle? = null,
    val seamShift: Float = 0f,
) {
    fun of(slot: Int): SlotEdit = slots[slot] ?: SlotEdit()

    fun with(slot: Int, edit: SlotEdit): TemplateEdits = copy(slots = slots + (slot to edit))

    fun text(index: Int): TextEdit = texts[index] ?: TextEdit()

    fun withText(index: Int, edit: TextEdit): TemplateEdits = copy(texts = texts + (index to edit))

    /** Puts [words] on the page in addition to those of the layout; they get the number behind all others. */
    fun withAdded(words: TemplateText): TemplateEdits = copy(added = added + words)

    /** Writes [text] in place of the words with a number. Nothing brings the hint of the layout back. */
    fun written(template: PhotoTemplate, index: Int, text: String): TemplateEdits {
        val place = index - template.texts.size
        if (place !in added.indices) return withText(index, text(index).copy(text = text.trim(), hidden = false))
        return copy(added = added.mapIndexed { i, words -> if (i == place) words.holding(text) else words })
    }

    /** Takes added words off the page again; those of the layout itself can only be hidden. */
    fun withoutAdded(template: PhotoTemplate, index: Int): TemplateEdits {
        val place = index - template.texts.size
        if (place !in added.indices) return this
        return copy(
            added = added.filterIndexed { i, _ -> i != place },
            texts = texts.filterKeys { it != index }.mapKeys { (key, _) -> if (key > index) key - 1 else key },
        )
    }

    /**
     * What stays when the photos move on to another layout: everything the user wrote, how the photos are
     * printed, and what is told about them. The rest belongs to the layout it was made for. Words that find no
     * place wait for the next layout.
     */
    fun carried(from: PhotoTemplate, to: PhotoTemplate): TemplateEdits {
        val words = from.captions.map { text(it).written } + waiting
        // As long as every word finds its own place again, an empty one stays empty.
        val sorted = if (words.drop(to.captions.size).all { it == null }) words else words.filterNotNull()
        val wide = to.width.toFloat() / from.width
        val high = to.height.toFloat() / from.height
        val own = to.captions.zip(sorted).mapNotNull { (place, text) -> text?.let { place to TextEdit(text = it) } }
        val others = texts.filterKeys { it >= from.texts.size }.map { (index, edit) ->
            index - from.texts.size + to.texts.size to edit.copy(move = edit.move.copy(x = edit.move.x * wide, y = edit.move.y * high))
        }
        return TemplateEdits(
            slots = slots.mapValues { (_, edit) -> SlotEdit(tone = edit.tone, light = edit.light) }.filterValues { it != SlotEdit() },
            texts = (own + others).toMap(),
            added = added.map { it.scaled(wide, high) },
            waiting = sorted.drop(to.captions.size).filterNotNull(),
            info = InfoEdit(shown = info.shown, fields = info.fields),
            format = format,
            seam = seam,
        )
    }

    /** As the layout was designed, apart from what the user wrote. */
    fun asDesigned(): TemplateEdits = TemplateEdits(
        texts = texts.filterValues { it.written != null }.mapValues { (_, edit) -> TextEdit(text = edit.text) },
        added = added,
        waiting = waiting,
        info = InfoEdit(fields = info.fields),
    )

    /**
     * What stays for the next photos on the same layout: how it looks, but nothing that belonged to the old
     * photos. Their frames stand in their places again, because the camera cannot go along with a moved one.
     */
    fun forNext(template: PhotoTemplate): TemplateEdits = copy(
        slots = slots.mapValues { (_, edit) -> SlotEdit(tone = edit.tone) }.filterValues { it != SlotEdit() },
        texts = texts.filterKeys { it < template.texts.size }.mapValues { (_, edit) -> edit.copy(text = null) }.filterValues { it != TextEdit() },
        added = emptyList(),
        waiting = emptyList(),
        lifted = emptyList(),
    )

    private fun TemplateText.scaled(wide: Float, high: Float): TemplateText {
        val box = PageMove(size = wide).box(centerX * wide, centerY * high, width, height)
        return copy(x = box.x, y = box.y, width = box.width, height = box.height, size = (size * wide).roundToInt().coerceAtLeast(1))
    }

    fun onTop(slot: Int): TemplateEdits = if (lifted.lastOrNull() == slot) this else copy(lifted = lifted - slot + slot)

    /** The numbers of the photos on the [page] from the bottom to the top. */
    fun drawOrder(page: PhotoTemplate): List<Int> {
        val top = (page.lifted - lifted.toSet() + lifted).filter { it in page.slots.indices }
        return page.slots.indices.filterNot { it in top } + top
    }

    /** A new or swapped photo starts centred again, while its frame stays where the user put it. */
    fun withoutShift(slot: Int): TemplateEdits {
        val edit = slots[slot] ?: return this
        return with(slot, SlotEdit(move = edit.move))
    }
}
