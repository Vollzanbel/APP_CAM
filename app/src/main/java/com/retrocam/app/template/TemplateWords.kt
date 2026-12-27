package com.retrocam.app.template

import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Lettering for the words of a layout, named after what it looks like. */
@Serializable
enum class TextFont(val label: String) {
    @SerialName("plain") PLAIN("Polos"),
    @SerialName("narrow") NARROW("Ramping"),
    @SerialName("engraved") ENGRAVED("Ukiran"),
    @SerialName("serif") SERIF("Serif"),
    @SerialName("italic") ITALIC("Serif miring"),
    @SerialName("magazine") MAGAZINE("Majalah"),
    @SerialName("poster") POSTER("Poster"),
    @SerialName("seventies") SEVENTIES("70-an"),
    @SerialName("hand") HAND("Tulisan tangan"),
    @SerialName("pen") PEN("Pulpen"),
    @SerialName("letter") LETTER("Surat"),
    @SerialName("marker") MARKER("Spidol"),
    @SerialName("typewriter") TYPEWRITER("Mesin tik"),
    @SerialName("mono") MONO("Struk"),
    @SerialName("terminal") TERMINAL("Layar lama"),
    @SerialName("invitation") INVITATION("Undangan"),

    /** Knows digits only, for a date in the corner. */
    @SerialName("digits") DIGITS("Angka jam"),
}

@Serializable
enum class TextSide(val label: String) {
    @SerialName("left") LEFT("Kiri"),
    @SerialName("center") CENTER("Tengah"),
    @SerialName("right") RIGHT("Kanan"),
}

/**
 * Words on a layout, in a box of template units. Words with a [hint] are written by the user: the hint only
 * shows what could stand there and is never saved. All others are printed as they are, with everything in
 * braces filled in by [LayoutCredit]. Words that are too long for their box get smaller.
 */
@Serializable
data class TemplateText(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val text: String = "",
    val hint: String? = null,
    val font: TextFont = TextFont.PLAIN,
    /** Size of the letters. */
    val size: Int = 40,
    val color: String = "#1A1714",
    val alpha: Float = 1f,
    val align: TextSide = TextSide.CENTER,
    val capitals: Boolean = false,
    /** Extra room between the letters, in parts of their size. */
    val spacing: Float = 0f,
    val lines: Int = 1,
    val rotation: Float = 0f,
    /** Number of the photo whose paper these words stand on; they move along with it. */
    val on: Int? = null,
) {
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f

    /** The same words with another [text], in a box as high as it needs around the same middle. */
    fun holding(text: String): TemplateText {
        val written = text.trim()
        val lines = written.count { it == '\n' } + 1
        val high = (size * LINE * lines).roundToInt()
        return copy(text = written, lines = lines, y = (centerY - high / 2f).roundToInt(), height = high)
    }

    private companion object {
        /** Height of a line, in parts of the size of its letters. */
        const val LINE = 1.25f
    }
}

/** What the line about the equipment can tell, in this order. */
enum class InfoField(val label: String) {
    CAMERA("Kamera"),
    LENS("Lensa"),
    FILM("Film"),
    COMBO("Paket"),
    EXPOSURE("Paparan"),
    DATE("Tanggal"),
    ;

    companion object {
        val USUAL: Set<InfoField> = setOf(CAMERA, LENS, FILM)
    }
}

/**
 * How the equipment is written under a photo. [usual] is the room for the camera, the lens, and the film. More to
 * tell needs [row] for one more row, or [each] for every name.
 */
@Serializable
enum class InfoStyle(val label: String, private val usual: Float, private val row: Float = 0f, private val each: Float = 0f) {
    @SerialName("line") LINE("Satu baris", 1f, row = 0.65f),
    @SerialName("stack") STACK("Dua baris", 1.9f, row = 0.65f),
    @SerialName("columns") COLUMNS("Kolom", 1.9f, row = 1.9f),
    @SerialName("bar") BAR("Kiri kanan", 1.9f),
    @SerialName("pictures") PICTURES("Bergambar", 3.6f, each = 0.4f),
    @SerialName("palette") PALETTE("Palet warna", 3.2f, row = 0.5f),
    @SerialName("museum") MUSEUM("Label museum", 3.4f),
    @SerialName("stamp") STAMP("Stempel", 3.6f, row = 0.8f),
    @SerialName("tape") TAPE("Label timbul", 2.8f, each = 0.9f),
    @SerialName("edge") EDGE("Tepi film", 1.9f, row = 0.8f),
    @SerialName("receipt") RECEIPT("Struk", 2.8f, each = 0.93f),
    ;

    /** Its height with so many [fields], compared with a single line for the usual ones. */
    fun tall(fields: Int = InfoField.USUAL.size): Float {
        val more = (fields - InfoField.USUAL.size).coerceAtLeast(0)
        return usual + each * more + if (more > 0) row else 0f
    }
}

/** The place for the names of the camera, the lens, and the film. */
@Serializable
data class TemplateInfo(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val style: InfoStyle = InfoStyle.LINE,
    val color: String = "#1A1714",
    val align: TextSide = TextSide.CENTER,
    val rotation: Float = 0f,
    /** Number of the photo whose paper it stands on. */
    val on: Int? = null,
    /** What it tells; [height] is the room for so much. */
    val fields: Set<InfoField> = InfoField.USUAL,
) {
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
}
