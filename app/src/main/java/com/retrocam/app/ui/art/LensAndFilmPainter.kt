package com.retrocam.app.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.LensSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What a lens looks like from the front. */
internal data class LensLook(val barrel: Color, val coating: Color, val glass: Float, val dome: Boolean, val stripe: Color?, val plain: Boolean) {
    companion object {
        private val coats = listOf(VioletCoat, BlueCoat, AmberCoat, GreenCoat, MagentaCoat)

        fun of(lens: LensSpec): LensLook = LensLook(
            barrel = when {
                "plastik" in lens.id -> Color(0xFF34363A)
                "lawas" in lens.id || "vintage" in lens.id -> Color(0xFFB9BCC0)
                lens.flare > 0.15f -> Color(0xFF8F8674)
                else -> Color(0xFF3A3C41)
            },
            coating = coats[(lens.focalLengthEquiv * 7 + (lens.flare * 10).toInt()).mod(coats.size)],
            glass = if (lens.distortion.k1 <= -0.3f) 0.80f else (0.46f + 0.55f * lens.bloom.intensity).coerceAtMost(0.72f),
            dome = lens.distortion.k1 <= -0.3f,
            stripe = when {
                lens.focalLengthEquiv >= 85 -> Color(0xFFB9402E)
                lens.focalLengthEquiv in 45..55 && lens.bloom.intensity > 0.2f -> Color(0xFFE0B23C)
                lens.focalLengthEquiv in 20..24 -> Color(0xFF3F77B5)
                else -> null
            },
            plain = lens.id == "lens_bawaan",
        )
    }
}

internal class LensPainter(private val pen: StudioPen, private val look: LensLook) {

    fun paint() = with(pen) {
        val cx = 18f
        val cy = 12.8f
        val r = 11.6f
        ground(cx, 24.6f, 22f)
        lens(cx, cy, r, look.barrel, look.coating, glass = look.glass)
        // Ribs of the focusing ring.
        for (i in 0 until 60) {
            val a = (i * 2 * PI / 60).toFloat()
            line(cx + r * 0.90f * cos(a), cy + r * 0.90f * sin(a), cx + r * 0.985f * cos(a), cy + r * 0.985f * sin(a), 0.16f, Color.Black.copy(alpha = 0.45f))
        }
        look.stripe?.let { ring(cx, cy, r * 0.845f, r * 0.035f, it) }
        if (look.plain) {
            // The built-in lens has no scale; a cap with a groove tells it apart.
            ring(cx, cy, r * 0.62f, r * 0.02f, Color.White.copy(alpha = 0.25f))
            return@with
        }
        // Engraved scale around the front.
        val first = if (look.dome) 0.83f else 0.76f
        if (fine) for (i in 0 until 40) {
            if (i % 10 in 7..9) continue
            val a = (i * 2 * PI / 40 - PI / 2).toFloat()
            val long = if (i % 5 == 0) 0.05f else 0.028f
            line(cx + r * first * cos(a), cy + r * first * sin(a), cx + r * (first + long) * cos(a), cy + r * (first + long) * sin(a), 0.14f, Color.White.copy(alpha = 0.55f))
        }
        if (!look.dome) blades(cx, cy, r * look.glass * 0.42f)
    }

    /** The opening between the blades of the diaphragm. */
    private fun blades(cx: Float, cy: Float, radius: Float) = with(pen) {
        val path = Path().apply {
            for (i in 0 until 7) {
                val a = (i * 2 * PI / 7 - PI / 2).toFloat()
                val px = x(cx + radius * cos(a))
                val py = y(cy + radius * sin(a))
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        scope.drawPath(path, Brush.radialGradient(listOf(Color(0xFF000000), look.coating.shaded(0.82f)), center = at(cx, cy), radius = long(radius)))
    }
}

/** What a film cartridge looks like. */
internal data class FilmLook(val label: Color, val band: Color, val swatches: List<Color>, val mono: Boolean, val none: Boolean) {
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
            )
        }
    }
}

internal class FilmPainter(private val pen: StudioPen, private val look: FilmLook) {

    fun paint() = with(pen) {
        ground(16f, 24.4f, 27f)
        if (look.none) {
            emptySpool()
            return@with
        }
        // Tongue of the film with its holes.
        val leader = Color(0xFF3A2A24)
        box(20f, 6.6f, 12.6f, 13.4f, 0.4f, Brush.verticalGradient(listOf(leader.lit(0.18f), leader, leader.shaded(0.35f)), startY = y(6.6f), endY = y(20f)))
        for (i in 0..5) {
            box(21.6f + i * 1.8f, 7.4f, 1.0f, 1.3f, 0.25f, Color(0xFF0B0A09))
            box(21.6f + i * 1.8f, 17.9f, 1.0f, 1.3f, 0.25f, Color(0xFF0B0A09))
        }
        for ((i, color) in look.swatches.withIndex()) {
            box(22f + i * 2.55f, 9.6f, 2.1f, 7.4f, 0.2f, Brush.verticalGradient(listOf(color.lit(0.12f), color, color.shaded(0.35f)), startY = y(9.6f), endY = y(17f)))
        }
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

    /** No film in the camera: only the bare spool. */
    private fun StudioPen.emptySpool() {
        metal(14.6f, 3.6f, 6.8f, 18f, 0.6f, Color(0xFF3B3D42))
        for (i in 0..4) line(15.6f + i * 1.2f, 6.4f, 15.6f + i * 1.2f, 19f, 0.16f, Color.White.copy(alpha = 0.10f))
        for (top in listOf(3.2f, 20.4f)) metal(10.6f, top, 14.8f, 2.0f, 0.8f, Color(0xFF5A5D63))
        metal(16f, 1.4f, 4f, 2.2f, 0.4f, Color(0xFF2B2C30))
    }
}
