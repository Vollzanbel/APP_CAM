package com.retrocam.app.template

import com.retrocam.app.recipe.HexColorParser
import kotlin.math.abs
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

/** Outline of a photo or of a decoration. [open] ones are lines drawn by hand and enclose nothing. */
@Serializable
enum class TemplateForm(val open: Boolean = false) {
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
    @SerialName("heart") HEART,
    @SerialName("star") STAR,

    /** Star with four long points, as light makes it. */
    @SerialName("spark") SPARK,

    /** Many short points, like a price tag in a shop. */
    @SerialName("burst") BURST,
    @SerialName("hexagon") HEXAGON,

    /** Bulging sides, like the screen of an old television. */
    @SerialName("tube") TUBE,

    /** Upper and lower edge run in waves. */
    @SerialName("wave") WAVE,

    /** Small bows all around. */
    @SerialName("scallop") SCALLOP,

    /** Teeth of a postage stamp. */
    @SerialName("stamp") STAMP,

    /** A bite on the left and on the right, where a ticket is torn off. */
    @SerialName("ticket") TICKET,

    /** Strip with the jagged ends of tape. */
    @SerialName("tape") TAPE,

    /** Bars of a barcode, which fill the rectangle. */
    @SerialName("barcode") BARCODE,

    /** Triangle that holds the upper left corner of a photo in an album; turned, it holds the others. */
    @SerialName("corner") CORNER,
    @SerialName("circled") CIRCLED(open = true),
    @SerialName("underline") UNDERLINE(open = true),
    @SerialName("arrow") ARROW(open = true),
    @SerialName("cross") CROSS(open = true),
    @SerialName("clip") CLIP(open = true),
}

/** Paper around a photo, like the border of an instant print. It lies outside the photo itself. */
@Serializable
data class SlotFrame(
    val color: String,
    val side: Int,
    val top: Int = side,
    val bottom: Int = side,
    val shadow: Boolean = true,
    /** Outline of the paper; null for that of the photo. */
    val form: TemplateForm? = null,
    val corner: Int = 0,
)

/** How the colours of a photo are printed. */
@Serializable
enum class SlotTone {
    @SerialName("colour") COLOUR,

    /** Black and white. */
    @SerialName("mono") MONO,
    @SerialName("sepia") SEPIA,
}

/** How a photo lies on the one below it. */
@Serializable
enum class SlotBlend {
    @SerialName("cover") COVER,

    /** Light adds up, as on film that was exposed twice. */
    @SerialName("screen") SCREEN,
    @SerialName("multiply") MULTIPLY,
}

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
    val tone: SlotTone = SlotTone.COLOUR,
    val blend: SlotBlend = SlotBlend.COVER,
    /** Width of a soft edge, as a part of the way to the middle. Sides on the border of the page stay sharp. */
    val feather: Float = 0f,
    /** Brightness of the print; two photos on one piece of film each get only a part of the light. */
    val light: Float = 1f,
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
    /** Thickness of the outline; 0 fills the shape. */
    val line: Int = 0,
    /** Fades from the middle to its edge. */
    val soft: Boolean = false,
    val shadow: Boolean = false,
    /** Number of the photo this lies on or under; it moves along with it. */
    val on: Int? = null,
)

/** What a layout looks like; the names are the pages of the list. */
@Serializable
enum class TemplateGroup(val label: String, val about: String) {
    @SerialName("own") OWN("Milik saya", "Susunan yang Anda simpan sendiri."),
    @SerialName("credit") CREDIT("Keterangan", "Foto dengan tulisan sendiri, lalu nama kamera, lensa, dan filmnya."),
    @SerialName("grid") GRID("Rapi", "Beberapa foto yang tersusun lurus."),
    @SerialName("blend") BLEND("Menyatu", "Foto yang melebur satu sama lain."),
    @SerialName("instant") INSTANT("Instan", "Bingkai putih seperti foto yang keluar dari kameranya."),
    @SerialName("film") FILM("Film", "Potongan film, lembar kontak, dan bingkai slide."),
    @SerialName("booth") BOOTH("Bilik foto", "Lembaran dari bilik foto untuk berpose bergantian."),
    @SerialName("magazine") MAGAZINE("Majalah", "Sampul, koran, poster, dan halaman buku."),
    @SerialName("scrapbook") SCRAPBOOK("Buku tempel", "Kertas sobek, selotip, prangko, dan tiket."),
    @SerialName("screen") SCREEN("Layar", "Jendela komputer, televisi, dan layar kamera lama."),
    @SerialName("shape") SHAPE("Bentuk", "Foto di dalam hati, bunga, lengkung, dan bentuk lain."),
    @SerialName("story") STORY("Cerita", "Setinggi layar HP, untuk satu cerita yang utuh."),
}

/** Texture or pattern of the page. */
@Serializable
enum class PaperKind(val label: String) {
    @SerialName("plain") PLAIN("Polos"),
    @SerialName("grain") GRAIN("Kertas"),
    @SerialName("kraft") KRAFT("Kertas kasar"),
    @SerialName("linen") LINEN("Kain linen"),
    @SerialName("grid") GRID("Kotak-kotak"),
    @SerialName("lines") LINES("Bergaris"),
    @SerialName("dots") DOTS("Titik"),
    @SerialName("check") CHECK("Papan catur"),
    @SerialName("stripes") STRIPES("Garis tebal"),
}

/** [color] of the pattern, or null for a shade of the background; [size] is the distance from one mark to the next. */
@Serializable
data class TemplatePaper(val kind: PaperKind = PaperKind.PLAIN, val color: String? = null, val size: Int = 60)

/** Layout for one or more photos on one picture. Everything is measured in units of [width] x [height]. */
@Serializable
data class PhotoTemplate(
    val id: String,
    val displayName: String,
    val description: String,
    val group: TemplateGroup,
    val width: Int,
    val height: Int,
    val background: String,
    /** The background runs from [background] at the top to this colour at the bottom. */
    val backgroundEnd: String? = null,
    val paper: TemplatePaper = TemplatePaper(),
    /** Number of the photo that also fills the page, large and blurred. */
    val backdrop: Int? = null,
    val slots: List<TemplateSlot>,
    val shapes: List<TemplateShape> = emptyList(),
    val texts: List<TemplateText> = emptyList(),
    val info: TemplateInfo? = null,
    /** For two photos that fill the picture; the slots then only shape the camera picture. */
    val seam: TemplateSeam? = null,
    /** Shape of the finished picture; paper is added to the page until it has it. */
    val format: PageFormat = PageFormat.OWN,
    /** Photos that lie above all others, whatever their number is; the last one lies on top. */
    val lifted: List<Int> = emptyList(),
) {
    val aspect: Float get() = width.toFloat() / height

    /** Numbers of the words the user writes; the first one is the caption. */
    val captions: List<Int> get() = texts.indices.filter { texts[it].hint != null }

    /** Photos lying loose on the page; moving them around suits these more than shifting their content. */
    val loose: Boolean get() = slots.any { it.rotation != 0f || it.frame != null }

    /** Topmost photo at a position given as fractions of the picture, or null beside the photos. */
    fun slotAt(u: Float, v: Float, edits: TemplateEdits = TemplateEdits()): Int? =
        edits.drawOrder(this).lastOrNull { index ->
            TemplateGeometry.contains(slots[index], edits.of(index), u * width, v * height)
        }
}

@Serializable
data class TemplateBundle(val schemaVersion: Int, val templates: List<PhotoTemplate>)

object TemplateCatalog {

    const val PATH = "templates.json"
    const val CURRENT_SCHEMA_VERSION = 4
    const val MAX_PHOTOS = 9

    private const val MAX_ROTATION = 20f
    private const val MOST_SIZE = 4000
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

    /** What is wrong with a [template]. In a [free] one of the user, photos and words may reach over the edge of the page. */
    fun validate(template: PhotoTemplate, free: Boolean = template.group == TemplateGroup.OWN): List<String> = buildList {
        if (template.width <= 0 || template.height <= 0) add("size must be positive")
        if (template.slots.size !in 1..MAX_PHOTOS) add("needs one to $MAX_PHOTOS photos")
        if (template.backdrop != null && template.backdrop !in template.slots.indices) add("the backdrop is no photo")
        for ((index, slot) in template.slots.withIndex()) {
            // The live camera is shown upright in the slot, so the unturned slot has to fit.
            val inside = slot.x >= 0 && slot.y >= 0 &&
                slot.x + slot.width <= template.width && slot.y + slot.height <= template.height
            if (slot.width <= 0 || slot.height <= 0 || !(inside || free)) add("photo $index lies outside the picture")
            if (abs(slot.rotation) > MAX_ROTATION && !free) add("photo $index is turned too far")
            val polygon = slot.points.size >= 6 && slot.points.size % 2 == 0 && slot.points.all { it in 0f..1f }
            if ((slot.form == TemplateForm.POLYGON) != polygon) add("photo $index has bad points")
            if (slot.form.open || slot.form == TemplateForm.BARCODE) add("photo $index needs a closed form")
            if (slot.feather !in 0f..1f) add("photo $index has a bad edge")
            if (slot.light !in 0.2f..2f) add("photo $index is printed too dark or too bright")
        }
        for ((index, text) in template.texts.withIndex()) {
            if (!free && !holds(template, text.x, text.y, text.width, text.height, text.rotation)) add("text $index lies outside the picture")
            if (text.text.isBlank() == (text.hint == null)) add("text $index needs either words or a hint")
            if (text.on != null && text.on !in template.slots.indices) add("text $index stands on no photo")
            if (text.size !in (if (free) 1..MOST_SIZE else 8..text.height) || text.lines !in 1..12 || text.alpha !in 0f..1f || abs(text.spacing) > 1f) add("text $index has a bad size")
        }
        template.info?.let { info ->
            val room = holds(template, info.x, info.y, info.width, info.height, info.rotation) && info.height >= 24
            if (info.width <= 0 || info.height <= 0 || !(room || free)) add("the equipment has no room")
            if (info.on != null && info.on !in template.slots.indices) add("the equipment stands on no photo")
        }
        val seam = template.seam
        if (seam != null) {
            val across = TemplateSeams.across(template, seam)
            val share = TemplateSeams.MIN_SHARE
            if (template.slots.size != 2) add("a seam needs two photos")
            // Half a unit, because a moved line stands on whole units again.
            if (listOf(seam.from, seam.to).any { it.toFloat() !in across * share - 0.5f..across * (1f - share) + 0.5f }) add("the seam lies too far out")
        }
        val colors = listOfNotNull(template.background, template.backgroundEnd, template.paper.color, template.info?.color) + template.shapes.map { it.color } +
            template.slots.mapNotNull { it.frame?.color } + template.texts.map { it.color }
        for (color in colors.filterNot(HexColorParser::isValidHex)) add("bad color $color")
        if (template.lifted.any { it !in template.slots.indices }) add("a photo that is not there lies on top")
        for ((index, shape) in template.shapes.withIndex()) {
            if (shape.count !in 1..100 || shape.alpha !in 0f..1f || shape.form == TemplateForm.POLYGON || shape.line < 0) add("shape $index is wrong")
            if (shape.form.open && shape.line == 0) add("shape $index is a line without thickness")
            if (shape.on != null && shape.on !in template.slots.indices) add("shape $index lies on no photo")
        }
        if (template.paper.size < 8) add("the pattern is too fine")
    }

    /** True when a box fits on the page as it stands there after it was turned. */
    private fun holds(template: PhotoTemplate, x: Int, y: Int, width: Int, height: Int, rotation: Float): Boolean {
        if (width <= 0 || height <= 0) return false
        val (ax, ay) = TemplateGeometry.turn(width / 2f, height / 2f, rotation)
        val (bx, by) = TemplateGeometry.turn(width / 2f, -height / 2f, rotation)
        val wide = maxOf(abs(ax), abs(bx))
        val high = maxOf(abs(ay), abs(by))
        val centerX = x + width / 2f
        val centerY = y + height / 2f
        // Half a unit, because a half can end up on either side.
        return centerX - wide >= -0.5f && centerY - high >= -0.5f && centerX + wide <= template.width + 0.5f && centerY + high <= template.height + 0.5f
    }
}
