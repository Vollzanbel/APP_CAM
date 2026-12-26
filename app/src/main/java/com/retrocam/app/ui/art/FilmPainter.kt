package com.retrocam.app.ui.art

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.retrocam.app.recipe.FilmSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** How a film comes out of its box. */
internal enum class FilmForm { CARTRIDGE, REEL, PRINT, PACK }

/** What a film looks like. */
internal data class FilmLook(
    val label: Color,
    val band: Color,
    /** Sky, leaves, skin, and red as this film draws them. */
    val swatches: List<Color>,
    val mono: Boolean,
    val none: Boolean,
    val form: FilmForm = FilmForm.CARTRIDGE,
) {
    companion object {
        fun of(film: FilmSpec, swatches: List<Color>): FilmLook {
            val mono = film.grade.saturation < 0.05f
            // The film's own rendering of skin, sky, and leaves makes the label; every film gets its own.
            val pick = swatches[film.id.hashCode().mod(swatches.size)]
            return FilmLook(
                label = if (mono) Color(0xFF2B2C2F) else pick,
                band = if (mono) Color(0xFFD9D8D4) else Color(0xFFF1ECE0),
                swatches = swatches,
                mono = mono,
                none = film.id == "film_netral",
                form = when {
                    film.archetype == "cinema_film" -> FilmForm.REEL
                    film.archetype == "historic_print" -> FilmForm.PRINT
                    "kupas" in film.id -> FilmForm.PACK
                    else -> FilmForm.CARTRIDGE
                },
            )
        }
    }
}

internal class FilmPainter(private val pen: StudioPen, private val look: FilmLook) {

    fun paint() = with(pen) {
        when {
            look.none -> {
                ground(16f, 24.4f, 27f)
                emptySpool()
            }
            look.form == FilmForm.REEL -> reel()
            look.form == FilmForm.PRINT -> print()
            look.form == FilmForm.PACK -> pack()
            else -> cartridge()
        }
    }

    private fun StudioPen.cartridge() {
        ground(16f, 24.4f, 27f)
        // Tongue of the film with its holes.
        box(20f, 6.6f, 12.6f, 13.4f, 0.4f, falling(Leader, 6.6f, 13.4f))
        for (i in 0..5) {
            box(21.6f + i * 1.8f, 7.4f, 1.0f, 1.3f, 0.25f, Color(0xFF0B0A09))
            box(21.6f + i * 1.8f, 17.9f, 1.0f, 1.3f, 0.25f, Color(0xFF0B0A09))
        }
        for ((i, color) in look.swatches.withIndex()) box(22f + i * 2.55f, 9.6f, 2.1f, 7.4f, 0.2f, falling(color, 9.6f, 7.4f))
        // Spool, caps, and the wrapped can.
        metal(11.4f, 1.4f, 5.2f, 3f, 0.5f, Ink)
        box(12.6f, 0.9f, 2.8f, 1f, 0.3f, Steel)
        can(look.label, 4.6f, 19f)
        box(6f, 8.4f, 16f, 5.4f, 0f, cylinder(look.band))
        box(6f, 17.4f, 16f, 1.0f, 0f, cylinder(look.band.copy(alpha = 0.85f)))
        for (i in 0..3) box(8.2f + i * 1.0f, 9.7f, 0.45f, 2.8f, 0f, Color.Black.copy(alpha = 0.75f - i * 0.08f))
        box(13.2f, 9.8f, 5.6f, 1.1f, 0f, Color.Black.copy(alpha = 0.7f))
        box(13.2f, 11.6f, 3.6f, 0.7f, 0f, Color.Black.copy(alpha = 0.45f))
        cap(3.4f)
        cap(21.8f)
    }

    /** A color with light from above. */
    private fun StudioPen.falling(color: Color, top: Float, height: Float): Brush =
        Brush.verticalGradient(listOf(color.lit(0.14f), color, color.shaded(0.35f)), startY = y(top), endY = y(top + height))

    private fun StudioPen.can(color: Color, top: Float, height: Float) = box(6f, top, 16f, height, 0.4f, cylinder(color))

    /** Light on a standing can: bright left of the middle, dark on both sides. */
    private fun StudioPen.cylinder(color: Color): Brush = Brush.horizontalGradient(
        0f to color.shaded(0.62f), 0.12f to color.shaded(0.22f), 0.30f to color.lit(0.34f), 0.46f to color, 0.78f to color.shaded(0.34f), 1f to color.shaded(0.72f),
        startX = x(6f), endX = x(22f),
    )

    private fun StudioPen.cap(top: Float) {
        box(5.3f, top, 17.4f, 2.2f, 0.6f, Brush.horizontalGradient(
            0f to Color(0xFF4A4C50), 0.14f to Color(0xFF9FA3A8), 0.30f to Color(0xFFF3F4F5), 0.46f to Color(0xFFB4B8BC), 0.80f to Color(0xFF6E7277), 1f to Color(0xFF33353A),
            startX = x(5.3f), endX = x(22.7f),
        ))
        line(5.6f, top + 2.1f, 22.4f, top + 2.1f, 0.18f, Color.Black.copy(alpha = 0.55f))
    }

    /** Motion picture film: a reel with a strip of frames hanging out. */
    private fun StudioPen.reel() {
        ground(17f, 24.6f, 32f)
        box(11f, 16.6f, 23.6f, 7.2f, 0.3f, falling(Leader, 16.6f, 7.2f))
        for (i in 0..9) {
            box(19.6f + i * 1.5f, 17.0f, 0.8f, 0.8f, 0.2f, Color(0xFF0B0A09))
            box(19.6f + i * 1.5f, 22.6f, 0.8f, 0.8f, 0.2f, Color(0xFF0B0A09))
        }
        for ((i, color) in look.swatches.withIndex()) box(20.0f + i * 3.62f, 18.3f, 3.3f, 3.8f, 0.15f, falling(color, 18.3f, 3.8f))

        val cx = 11.8f
        val cy = 12.4f
        val r = 10.9f
        scope.drawCircle(
            Brush.radialGradient(0.82f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent, center = at(cx + 0.3f, cy + 0.6f), radius = long(r * 1.12f)),
            long(r * 1.12f), at(cx + 0.3f, cy + 0.6f),
        )
        scope.drawCircle(
            Brush.linearGradient(
                0f to Steel.lit(0.70f), 0.32f to Steel.lit(0.12f), 0.62f to Steel.shaded(0.22f), 1f to Steel.shaded(0.56f),
                start = at(cx - r * 0.6f, cy - r), end = at(cx + r * 0.6f, cy + r),
            ),
            long(r), at(cx, cy),
        )
        ring(cx, cy, r * 0.965f, 0.22f, Color.White.copy(alpha = 0.40f))
        ring(cx, cy, r * 0.90f, 0.16f, Color.Black.copy(alpha = 0.35f))
        // The wound film shows through the openings of the reel.
        for (i in 0 until 5) {
            val a = ((i * 72f - 90f) * PI / 180).toFloat()
            val hx = cx + r * 0.57f * cos(a)
            val hy = cy + r * 0.57f * sin(a)
            dot(hx, hy, r * 0.275f, Color(0xFF1B1310))
            ring(hx, hy, r * 0.275f, 0.2f, Color.Black.copy(alpha = 0.55f))
            scope.drawCircle(
                Brush.linearGradient(listOf(Leader.lit(0.24f).copy(alpha = 0.8f), Color.Transparent), start = at(hx, hy - r * 0.26f), end = at(hx, hy + r * 0.12f)),
                long(r * 0.24f), at(hx, hy),
            )
        }
        dot(cx, cy, r * 0.235f, look.label.shaded(0.25f))
        dot(cx, cy, r * 0.205f, look.label)
        dot(cx, cy, r * 0.075f, Color(0xFF0B0A09))
    }

    /** A photograph from the first century of photography, in the colors of its process. */
    private fun StudioPen.print() {
        ground(18f, 24.0f, 32f)
        scope.rotate(-6f, at(18f, 13f)) { box(4.6f, 3.4f, 26.6f, 19f, 0.4f, Color(0xFFB9AC92)) }
        paper(4.4f, 3.0f, 27.2f, 19.6f)
        landscape(5.9f, 4.5f, 24.2f, 16.6f)
    }

    /** Film to peel apart: the flat pack with its paper tab, and a finished picture. */
    private fun StudioPen.pack() {
        ground(18f, 24.4f, 32f)
        box(8.4f, 20.4f, 5.6f, 3.4f, 0.2f, Color(0xFFE9E1CF))
        plastic(3.2f, 3.0f, 16f, 18.6f, 0.8f, Color(0xFF303236))
        box(3.2f, 7.4f, 16f, 5.6f, 0f, falling(look.label, 7.4f, 5.6f))
        box(4.6f, 9.2f, 6.6f, 0.9f, 0f, Color.Black.copy(alpha = 0.55f))
        box(4.6f, 10.8f, 4.0f, 0.7f, 0f, Color.Black.copy(alpha = 0.35f))
        scope.rotate(6f, at(24f, 13f)) {
            paper(16.2f, 3.8f, 16.4f, 18.6f)
            landscape(17.4f, 5.0f, 14f, 13.6f)
        }
    }

    private fun StudioPen.paper(left: Float, top: Float, width: Float, height: Float) {
        box(left + 0.25f, top + 0.35f, width, height, 0.4f, Color.Black.copy(alpha = 0.35f))
        box(left, top, width, height, 0.4f, Brush.verticalGradient(listOf(Color(0xFFF4EEDF), Color(0xFFE3D9C2)), startY = y(top), endY = y(top + height)))
    }

    /** A meadow with a house, painted with the colors of the film. */
    private fun StudioPen.landscape(left: Float, top: Float, width: Float, height: Float) {
        val (sky, leaves, skin, red) = look.swatches
        fun px(part: Float) = left + part * width
        fun py(part: Float) = top + part * height
        scope.clipRect(x(left), y(top), x(left + width), y(top + height)) {
            box(left, top, width, height, 0f, Brush.verticalGradient(listOf(sky, sky.lit(0.45f)), startY = y(top), endY = y(py(0.7f))))
            dot(px(0.78f), py(0.25f), height * 0.10f, skin.lit(0.55f))
            scope.drawPath(shape(px(0f), py(0.62f), px(0.22f), py(0.40f), px(0.44f), py(0.60f), px(0.70f), py(0.36f), px(1f), py(0.62f), px(1f), py(1f), px(0f), py(1f)), lerp(leaves, sky, 0.45f))
            scope.drawPath(shape(px(0f), py(0.66f), px(0.40f), py(0.58f), px(1f), py(0.70f), px(1f), py(1f), px(0f), py(1f)), leaves)
            box(px(0.22f), py(0.52f), width * 0.20f, height * 0.24f, 0f, skin)
            box(px(0.35f), py(0.52f), width * 0.07f, height * 0.24f, 0f, skin.shaded(0.25f))
            scope.drawPath(shape(px(0.18f), py(0.54f), px(0.32f), py(0.36f), px(0.46f), py(0.54f)), red)
            scope.drawPath(shape(px(0f), py(0.84f), px(0.55f), py(0.78f), px(1f), py(0.90f), px(1f), py(1f), px(0f), py(1f)), leaves.shaded(0.35f))
        }
    }

    /** No film in the camera: only the bare spool. */
    private fun StudioPen.emptySpool() {
        metal(14.6f, 3.6f, 6.8f, 18f, 0.6f, Color(0xFF3B3D42))
        for (i in 0..4) line(15.6f + i * 1.2f, 6.4f, 15.6f + i * 1.2f, 19f, 0.16f, Color.White.copy(alpha = 0.10f))
        for (top in listOf(3.2f, 20.4f)) metal(10.6f, top, 14.8f, 2.0f, 0.8f, Color(0xFF5A5D63))
        metal(16f, 1.4f, 4f, 2.2f, 0.4f, Color(0xFF2B2C30))
    }

    private companion object {
        /** The brown base of undeveloped film. */
        val Leader = Color(0xFF3A2A24)
    }
}
