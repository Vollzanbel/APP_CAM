package com.retrocam.app.template

import com.retrocam.app.recipe.HexColorParser
import kotlin.math.abs
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

/** Outline of a photo or of a decoration. */
@Serializable
enum class TemplateForm {
    @SerialName("rect") RECT,
    @SerialName("oval") OVAL,

    /** Straight sides with a half circle on top. */
    @SerialName("arch") ARCH,
    @SerialName("blob") BLOB,
    @SerialName("flower") FLOWER,

    /** Rectangle with the uneven edge of torn paper. */
    @SerialName("torn") TORN,

    /** Free corners, given in `points`. */
    @SerialName("polygon") POLYGON,
}

/** Paper around a photo, like the border of an instant print. It lies outside the photo itself. */
@Serializable
data class SlotFrame(
    val color: String,
    val side: Int,
    val top: Int = side,
    val bottom: Int = side,
    val shadow: Boolean = true,
)

/**
 * Place for one photo, in template units. [rotation] turns it clockwise around its middle; later slots
 * lie on top of earlier ones. [points] are the corners of a polygon as fractions of the slot: x, y, x, y...
 */
@Serializable
data class TemplateSlot(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val corner: Int = 0,
    val rotation: Float = 0f,
    val form: TemplateForm = TemplateForm.RECT,
    val points: List<Float> = emptyList(),
    val frame: SlotFrame? = null,
    /** Set by [TemplateSeams] only. */
    @Transient val fade: SlotFade? = null,
) {
    val aspect: Float get() = width.toFloat() / height
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
}

/** Plain decoration, repeated [count] times; [front] ones lie on top of the photos (tape, for example). */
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
    val rotation: Float = 0f,
    val form: TemplateForm = TemplateForm.RECT,
)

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
    /** For two photos that fill the picture; the slots then only shape the camera picture. */
    val seam: TemplateSeam? = null,
) {
    val aspect: Float get() = width.toFloat() / height

    /** Photos lying loose on the page; moving them around suits these more than shifting their content. */
    val loose: Boolean get() = slots.any { it.rotation != 0f || it.frame != null }

    /** Topmost photo at a position given as fractions of the picture, or null beside the photos. */
    fun slotAt(u: Float, v: Float, edits: TemplateEdits = TemplateEdits()): Int? =
        edits.drawOrder(slots.size).lastOrNull { index ->
            TemplateGeometry.contains(slots[index], edits.of(index), u * width, v * height)
        }
}

@Serializable
data class TemplateBundle(val schemaVersion: Int, val templates: List<PhotoTemplate>)

object TemplateCatalog {

    const val PATH = "templates.json"
    const val CURRENT_SCHEMA_VERSION = 2

    private const val MAX_ROTATION = 20f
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
            // The live camera is shown upright in the slot, so the unturned slot has to fit.
            val inside = slot.x >= 0 && slot.y >= 0 &&
                slot.x + slot.width <= template.width && slot.y + slot.height <= template.height
            if (!inside || slot.width <= 0 || slot.height <= 0) add("photo $index lies outside the picture")
            if (abs(slot.rotation) > MAX_ROTATION) add("photo $index is turned too far")
            val polygon = slot.points.size >= 6 && slot.points.size % 2 == 0 && slot.points.all { it in 0f..1f }
            if ((slot.form == TemplateForm.POLYGON) != polygon) add("photo $index has bad points")
        }
        val seam = template.seam
        if (seam != null) {
            val across = TemplateSeams.across(template, seam)
            val share = TemplateSeams.MIN_SHARE
            if (template.slots.size != 2) add("a seam needs two photos")
            if (listOf(seam.from, seam.to).any { it.toFloat() !in across * share..across * (1f - share) }) add("the seam lies too far out")
        }
        val colors = listOf(template.background) + template.shapes.map { it.color } +
            template.slots.mapNotNull { it.frame?.color }
        for (color in colors.filterNot(HexColorParser::isValidHex)) add("bad color $color")
        if (template.shapes.any { it.count !in 1..100 || it.alpha !in 0f..1f || it.form == TemplateForm.POLYGON }) {
            add("bad shape")
        }
    }
}
