package com.retrocam.app.template

import com.retrocam.app.recipe.HexColorParser
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Place for one photo, in template units. */
@Serializable
data class TemplateSlot(val x: Int, val y: Int, val width: Int, val height: Int, val corner: Int = 0) {
    val aspect: Float get() = width.toFloat() / height

    fun contains(px: Float, py: Float): Boolean = px >= x && px < x + width && py >= y && py < y + height

    fun overlaps(other: TemplateSlot): Boolean =
        x < other.x + other.width && other.x < x + width && y < other.y + other.height && other.y < y + height
}

/** Plain rectangle, repeated [count] times; [front] ones lie on top of the photos (tape, for example). */
@Serializable
data class TemplateShape(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val color: String,
    val alpha: Float = 1f,
    val corner: Int = 0,
    val count: Int = 1,
    val stepX: Int = 0,
    val stepY: Int = 0,
    val front: Boolean = false,
)

@Serializable
enum class TemplateFont {
    @SerialName("sans") SANS,
    @SerialName("serif") SERIF,
    @SerialName("mono") MONO,
    @SerialName("hand") HAND,
}

@Serializable
enum class TemplateAlign {
    @SerialName("start") START,
    @SerialName("center") CENTER,
}

/** One line of text; [DATE] becomes the day the picture is put together. */
@Serializable
data class TemplateText(
    val text: String,
    val x: Int,
    val y: Int,
    val size: Int,
    val color: String,
    val font: TemplateFont = TemplateFont.SANS,
    val bold: Boolean = false,
    val align: TemplateAlign = TemplateAlign.START,
) {
    /** Room for this line in template units, up to the nearer edge of the picture. */
    fun roomIn(templateWidth: Int): Int = when (align) {
        TemplateAlign.START -> templateWidth - x - EDGE_MARGIN
        TemplateAlign.CENTER -> 2 * (minOf(x, templateWidth - x) - EDGE_MARGIN)
    }

    companion object {
        const val DATE = "{date}"
        private const val EDGE_MARGIN = 40
    }
}

/** Layout for several photos on one picture. Everything is measured in units of [width] x [height]. */
@Serializable
data class PhotoTemplate(
    val id: String,
    val displayName: String,
    val description: String,
    val width: Int,
    val height: Int,
    val background: String,
    val slots: List<TemplateSlot>,
    val shapes: List<TemplateShape> = emptyList(),
    val texts: List<TemplateText> = emptyList(),
) {
    val aspect: Float get() = width.toFloat() / height

    /** Same layout with other words, in the order of [texts]; missing ones stay as they are. */
    fun withTexts(words: List<String>): PhotoTemplate =
        copy(texts = texts.mapIndexed { index, line -> line.copy(text = words.getOrNull(index) ?: line.text) })

    /** Slot at a position given as fractions of the picture, or null between the photos. */
    fun slotAt(u: Float, v: Float): Int? =
        slots.indexOfFirst { it.contains(u * width, v * height) }.takeIf { it >= 0 }
}

@Serializable
data class TemplateBundle(val schemaVersion: Int, val templates: List<PhotoTemplate>)

object TemplateCatalog {

    const val PATH = "templates.json"
    const val CURRENT_SCHEMA_VERSION = 1

    private val json = Json { ignoreUnknownKeys = false }

    /** Valid templates; broken ones are left out and described through [onError]. */
    fun parse(raw: String, onError: (String) -> Unit = {}): List<PhotoTemplate> {
        val bundle = try {
            json.decodeFromString(TemplateBundle.serializer(), raw)
        } catch (t: Throwable) {
            onError(t.message ?: t::class.simpleName.orEmpty())
            return emptyList()
        }
        if (bundle.schemaVersion != CURRENT_SCHEMA_VERSION) {
            onError("templates.schemaVersion must be $CURRENT_SCHEMA_VERSION")
            return emptyList()
        }
        return bundle.templates.distinctBy { it.id }.filter { template ->
            val problems = validate(template)
            if (problems.isNotEmpty()) onError("${template.id}: ${problems.joinToString("; ")}")
            problems.isEmpty()
        }
    }

    fun validate(template: PhotoTemplate): List<String> = buildList {
        if (template.width <= 0 || template.height <= 0) add("size must be positive")
        if (template.slots.isEmpty()) add("needs at least one photo")
        for ((index, slot) in template.slots.withIndex()) {
            val inside = slot.x >= 0 && slot.y >= 0 &&
                slot.x + slot.width <= template.width && slot.y + slot.height <= template.height
            if (!inside || slot.width <= 0 || slot.height <= 0) add("photo $index lies outside the picture")
            if (template.slots.drop(index + 1).any(slot::overlaps)) add("photo $index overlaps another one")
        }
        val colors = listOf(template.background) + template.shapes.map { it.color } + template.texts.map { it.color }
        for (color in colors.filterNot(HexColorParser::isValidHex)) add("bad color $color")
        if (template.shapes.any { it.count !in 1..100 || it.alpha !in 0f..1f }) add("bad shape")
    }
}
