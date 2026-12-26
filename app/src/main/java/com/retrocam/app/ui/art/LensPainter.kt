package com.retrocam.app.ui.art

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.recipe.LensGroup
import com.retrocam.app.recipe.LensSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What can be seen from the front of a lens that does more than draw sharply. */
internal enum class LensMark { NONE, STAR, STREAK, MIST, SWIRL, TOWN, PRISM, GROOVES, PINHOLE, SINGLE }

/** What a lens looks like from the front. */
internal data class LensLook(
    val barrel: Color,
    val coating: Color,
    val glass: Float,
    val dome: Boolean,
    val stripe: Color?,
    val plain: Boolean,
    val mark: LensMark = LensMark.NONE,
    /** A thin ring to screw in front of a lens, without a scale of its own. */
    val filter: Boolean = false,
    /** Points of the star, and how far it is turned in degrees. */
    val rays: Int = 0,
    val turn: Float = 0f,
    val light: Color = Color.White,
    /** How dense the haze of a mist filter is, 0 to 1. */
    val haze: Float = 0f,
) {
    companion object {
        private val coats = listOf(VioletCoat, BlueCoat, AmberCoat, GreenCoat, MagentaCoat)
        private val Brass = Color(0xFFB08D4A)
        private val screwedOn = setOf(LensMark.STAR, LensMark.MIST, LensMark.PRISM, LensMark.GROOVES)

        fun of(lens: LensSpec): LensLook {
            val mark = markOf(lens)
            val filter = lens.group == LensGroup.FILTER && mark in screwedOn
            val dome = lens.distortion.k1 <= -0.3f
            val light = HexColorParser.parseOrDefault(lens.trick.rayColor).let { Color(it.r, it.g, it.b) }
            return LensLook(
                barrel = when {
                    filter -> Color(0xFF9A9EA3)
                    mark == LensMark.SWIRL || mark == LensMark.SINGLE -> Brass
                    "plastik" in lens.id -> Color(0xFF34363A)
                    "lawas" in lens.id || "vintage" in lens.id -> Color(0xFFB9BCC0)
                    lens.flare > 0.15f -> Color(0xFF8F8674)
                    else -> Color(0xFF3A3C41)
                },
                coating = when (mark) {
                    LensMark.STREAK -> light
                    LensMark.SINGLE -> Color(0xFF9FB4BE)
                    else -> coats[(lens.focalLengthEquiv * 7 + (lens.flare * 10).toInt()).mod(coats.size)]
                },
                glass = when {
                    lens.trick.circle > 0.5f -> 0.90f
                    dome -> 0.80f
                    filter || (mark != LensMark.NONE && mark != LensMark.STAR) -> 0.76f
                    else -> (0.46f + 0.55f * lens.bloom.intensity).coerceAtMost(0.72f)
                },
                dome = dome,
                stripe = when {
                    filter || mark == LensMark.SWIRL || mark == LensMark.SINGLE -> null
                    lens.focalLengthEquiv >= 85 -> Color(0xFFB9402E)
                    lens.focalLengthEquiv in 45..55 && lens.bloom.intensity > 0.2f -> Color(0xFFE0B23C)
                    lens.focalLengthEquiv in 20..24 -> Color(0xFF3F77B5)
                    else -> null
                },
                plain = lens.id == "lens_bawaan",
                mark = mark,
                filter = filter,
                rays = lens.trick.rays,
                turn = lens.trick.rayAngle,
                light = light,
                haze = lens.trick.mist,
            )
        }

        private fun markOf(lens: LensSpec): LensMark = with(lens.trick) {
            when {
                prism > 0f -> LensMark.PRISM
                reeded > 0f -> LensMark.GROOVES
                miniature > 0f -> LensMark.TOWN
                rays == 2 -> LensMark.STREAK
                rays > 2 -> LensMark.STAR
                lens.softness >= 0.95f -> LensMark.PINHOLE
                swirl > 0.6f -> LensMark.SWIRL
                swirl > 0f && mist > 0f -> LensMark.SINGLE
                mist > 0f -> LensMark.MIST
                else -> LensMark.NONE
            }
        }
    }
}

internal class LensPainter(private val pen: StudioPen, private val look: LensLook) {

    fun paint() = with(pen) {
        ground(CX, 24.6f, 22f)
        when (look.mark) {
            LensMark.PINHOLE -> pinhole()
            LensMark.STREAK -> anamorphic()
            else -> {
                lens(CX, CY, R, look.barrel, look.coating, glass = look.glass)
                ribs()
                when (look.mark) {
                    LensMark.STAR -> {
                        if (!look.filter) front(open = false)
                        star()
                    }
                    LensMark.MIST -> mist()
                    LensMark.SWIRL -> swirl()
                    LensMark.TOWN -> tinyTown()
                    LensMark.PRISM -> facets()
                    LensMark.GROOVES -> grooves()
                    LensMark.SINGLE -> crescent()
                    else -> front(open = true)
                }
            }
        }
    }

    /** Ribs of the focusing ring, or the knurled edge of a filter. */
    private fun StudioPen.ribs() {
        for (i in 0 until 60) {
            val a = (i * 2 * PI / 60).toFloat()
            line(CX + R * 0.90f * cos(a), CY + R * 0.90f * sin(a), CX + R * 0.985f * cos(a), CY + R * 0.985f * sin(a), 0.16f, Color.Black.copy(alpha = 0.45f))
        }
    }

    private fun StudioPen.front(open: Boolean) {
        look.stripe?.let { ring(CX, CY, R * 0.845f, R * 0.035f, it) }
        if (look.plain) {
            // The built-in lens has no scale; a cap with a groove tells it apart.
            ring(CX, CY, R * 0.62f, R * 0.02f, Color.White.copy(alpha = 0.25f))
            return
        }
        // Engraved scale around the front.
        val first = if (look.dome) 0.83f else 0.76f
        if (fine && look.glass < 0.85f) for (i in 0 until 40) {
            if (i % 10 in 7..9) continue
            val a = (i * 2 * PI / 40 - PI / 2).toFloat()
            val long = if (i % 5 == 0) 0.05f else 0.028f
            line(CX + R * first * cos(a), CY + R * first * sin(a), CX + R * (first + long) * cos(a), CY + R * (first + long) * sin(a), 0.14f, Color.White.copy(alpha = 0.55f))
        }
        if (!look.dome && open) blades(R * look.glass * 0.42f)
    }

    /** The opening between the blades of the diaphragm. */
    private fun StudioPen.blades(radius: Float) {
        val path = Path().apply {
            for (i in 0 until 7) {
                val a = (i * 2 * PI / 7 - PI / 2).toFloat()
                val px = x(CX + radius * cos(a))
                val py = y(CY + radius * sin(a))
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        scope.drawPath(path, Brush.radialGradient(listOf(Color(0xFF000000), look.coating.shaded(0.82f)), center = at(CX, CY), radius = long(radius)))
    }

    /** A lamp as the lens or the filter draws it. */
    private fun StudioPen.star() {
        val middle = at(CX, CY)
        val reach = R * if (look.rays > 8) 0.62f else 0.80f
        for (i in 0 until look.rays) {
            val a = ((i * 360f / look.rays + look.turn) * PI / 180).toFloat()
            val end = at(CX + reach * cos(a), CY + reach * sin(a))
            scope.drawLine(
                Brush.linearGradient(listOf(look.light, look.light.copy(alpha = 0f)), start = middle, end = end),
                middle, end, long(if (look.rays > 8) 0.26f else 0.46f), StrokeCap.Round,
            )
        }
        lamp(R * 0.24f)
    }

    private fun StudioPen.lamp(radius: Float) = scope.drawCircle(
        Brush.radialGradient(0f to Color.White, 0.35f to look.light.copy(alpha = 0.85f), 1f to look.light.copy(alpha = 0f), center = at(CX, CY), radius = long(radius)),
        long(radius), at(CX, CY),
    )

    private fun StudioPen.mist() {
        val radius = R * look.glass
        fun white(part: Float) = Color.White.copy(alpha = part)
        scope.drawCircle(
            Brush.radialGradient(
                0f to white(0.30f + 0.55f * look.haze), 0.55f to white(0.16f + 0.42f * look.haze), 1f to white(0.08f + 0.26f * look.haze),
                center = at(CX, CY), radius = long(radius),
            ),
            long(radius), at(CX, CY),
        )
    }

    /** The background turns around the middle. */
    private fun StudioPen.swirl() {
        for ((row, part) in listOf(0.40f, 0.60f, 0.78f, 0.94f).withIndex()) {
            val radius = R * look.glass * part
            val pieces = 5 + row
            val step = 360f / pieces
            for (i in 0 until pieces) scope.drawArc(
                color = look.coating.lit(0.62f).copy(alpha = 0.62f),
                startAngle = i * step + row * 23f,
                sweepAngle = step * 0.52f,
                useCenter = false,
                topLeft = at(CX - radius, CY - radius),
                size = Size(long(2 * radius), long(2 * radius)),
                style = Stroke(long(0.55f), cap = StrokeCap.Round),
            )
        }
    }

    /** Only the band with the houses is sharp. */
    private fun StudioPen.tinyTown() = inGlass {
        box(CX - R, CY - R, 2 * R, R + 1.6f, 0f, Color(0xFFA9C7DA))
        box(CX - R, CY + 1.6f, 2 * R, R, 0f, Color(0xFF7D9A64))
        val houses = listOf(Triple(-7.4f, 2.4f, 0xFFE0C27A), Triple(-4.6f, 4.2f, 0xFFC9584A), Triple(-1.6f, 3.0f, 0xFFEDE6D6), Triple(1.5f, 5.0f, 0xFF6F86A6), Triple(4.6f, 2.8f, 0xFFD98A4A))
        for ((at, high, color) in houses) {
            box(CX + at, CY + 1.8f - high, 2.7f, high, 0.1f, Color(color))
            box(CX + at + 1.7f, CY + 1.8f - high, 1.0f, high, 0.1f, Color.Black.copy(alpha = 0.22f))
        }
        val blur = Color(0xFFF3F1EA)
        drawRect(Brush.verticalGradient(
            0f to blur.copy(alpha = 0.9f), 0.30f to blur.copy(alpha = 0.25f), 0.42f to Color.Transparent, 0.62f to Color.Transparent, 0.74f to blur.copy(alpha = 0.30f), 1f to blur.copy(alpha = 0.9f),
            startY = y(CY - R * look.glass), endY = y(CY + R * look.glass),
        ), at(CX - R, CY - R), Size(long(2 * R), long(2 * R)))
    }

    /** A cut glass that shows the subject several times. */
    private fun StudioPen.facets() {
        val outer = R * look.glass
        val inner = outer * 0.46f
        fun corner(radius: Float, step: Int): Pair<Float, Float> {
            val a = ((step * 60f - 90f) * PI / 180).toFloat()
            return CX + radius * cos(a) to CY + radius * sin(a)
        }
        inGlass {
            for ((i, tint) in listOf(0xFFE4574F, 0xFFE9A23B, 0xFFD7D05A, 0xFF5BB56A, 0xFF4F8FD6, 0xFF9A63D9).withIndex()) {
                val (ax, ay) = corner(inner, i)
                val (bx, by) = corner(outer * 1.3f, i)
                val (cx, cy) = corner(outer * 1.3f, i + 1)
                val (dx, dy) = corner(inner, i + 1)
                drawPath(shape(ax, ay, bx, by, cx, cy, dx, dy), Color(tint).copy(alpha = 0.50f))
                line(ax, ay, bx, by, 0.2f, Color.White.copy(alpha = 0.6f))
                line(ax, ay, dx, dy, 0.2f, Color.White.copy(alpha = 0.6f))
            }
        }
    }

    /** Glass with upright ribs. */
    private fun StudioPen.grooves() = inGlass {
        val step = R * 0.19f
        var px = CX - R * 0.76f
        while (px < CX + R) {
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.White.copy(alpha = 0.62f), 0.30f to Color.White.copy(alpha = 0.14f), 0.65f to Color.Black.copy(alpha = 0.20f), 1f to Color.Black.copy(alpha = 0.60f),
                    startX = x(px), endX = x(px + step),
                ),
                at(px, CY - R), Size(long(step), long(2 * R)),
            )
            px += step
        }
    }

    /** One piece of clear glass, without a diaphragm in front of it. */
    private fun StudioPen.crescent() {
        val radius = R * look.glass * 0.84f
        scope.drawArc(
            color = Color.White.copy(alpha = 0.38f), startAngle = 150f, sweepAngle = 110f, useCenter = false,
            topLeft = at(CX - radius, CY - radius), size = Size(long(2 * radius), long(2 * radius)), style = Stroke(long(0.9f), cap = StrokeCap.Round),
        )
    }

    /** Cylindrical glass looks like an upright oval, and lamps become a line. */
    private fun StudioPen.anamorphic() {
        lens(CX, CY, R, look.barrel, look.coating, glass = 0.02f, front = Color(0xFF0E0E10))
        ribs()
        scope.scale(0.68f, 1f, at(CX, CY)) { glass(CX, CY, R * 0.74f, look.coating) }
        fun beam(half: Float, width: Float, color: Color) = scope.drawLine(
            Brush.horizontalGradient(0f to color.copy(alpha = 0f), 0.5f to color, 1f to color.copy(alpha = 0f), startX = x(CX - half), endX = x(CX + half)),
            at(CX - half, CY), at(CX + half, CY), long(width),
        )
        beam(16.5f, 1.3f, look.light.copy(alpha = 0.75f))
        beam(13f, 0.4f, Color.White)
        lamp(R * 0.20f)
    }

    /** A cap with a sheet of brass and a tiny hole. */
    private fun StudioPen.pinhole() {
        lens(CX, CY, R, look.barrel, look.coating, glass = 0.02f, front = Color(0xFF26272A))
        ribs()
        val brass = Color(0xFFC7A254)
        dot(CX, CY, R * 0.80f, Color(0xFF1B1C1E))
        scope.drawCircle(
            Brush.linearGradient(listOf(brass.lit(0.55f), brass, brass.shaded(0.45f)), start = at(CX - 3f, CY - 4f), end = at(CX + 3f, CY + 4f)),
            long(R * 0.36f), at(CX, CY),
        )
        ring(CX, CY, R * 0.36f, 0.22f, Color.Black.copy(alpha = 0.6f))
        for (i in 0 until 4) {
            val a = (i * PI / 2 + PI / 4).toFloat()
            dot(CX + R * 0.58f * cos(a), CY + R * 0.58f * sin(a), R * 0.05f, Color(0xFF85888D))
        }
        dot(CX, CY, R * 0.055f, Color.Black)
    }

    private fun StudioPen.inGlass(draw: DrawScope.() -> Unit) {
        val glass = Path().apply { addOval(Rect(center = at(CX, CY), radius = long(R * look.glass))) }
        scope.clipPath(glass) { draw() }
    }

    private companion object {
        /** Middle and size of a lens in the shared field. */
        const val CX = 18f
        const val CY = 12.8f
        const val R = 11.6f
    }
}
