package com.retrocam.app.ui.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import kotlin.math.min

internal fun Color.lit(part: Float): Color = lerp(this, Color.White, part)
internal fun Color.shaded(part: Float): Color = lerp(this, Color.Black, part)

/**
 * Draws equipment as it looks in a small studio: one soft lamp above on the left, a dark room behind.
 * All measures are in a field of [WIDTH] by [HEIGHT] units that is centered in the available space.
 */
internal class StudioPen(val scope: DrawScope) {
    private val unit = min(scope.size.width / WIDTH, scope.size.height / HEIGHT)
    private val left = (scope.size.width - WIDTH * unit) / 2f
    private val top = (scope.size.height - HEIGHT * unit) / 2f

    /** Fine details only make tiny pictures dirty. */
    val fine = unit > 1.9f

    fun x(value: Float) = left + value * unit
    fun y(value: Float) = top + value * unit
    fun at(x: Float, y: Float) = Offset(x(x), y(y))
    fun long(value: Float) = value * unit

    /** Shadow on the table. */
    fun ground(cx: Float, y: Float, width: Float) {
        scope.drawOval(
            brush = Brush.radialGradient(
                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                center = at(cx, y),
                radius = long(width / 2f),
            ),
            topLeft = at(cx - width / 2f, y - 1.3f),
            size = Size(long(width), long(2.6f)),
        )
    }

    fun box(x: Float, y: Float, w: Float, h: Float, corner: Float, brush: Brush) =
        scope.drawRoundRect(brush, at(x, y), Size(long(w), long(h)), CornerRadius(long(corner)))

    fun box(x: Float, y: Float, w: Float, h: Float, corner: Float, color: Color) =
        scope.drawRoundRect(color, at(x, y), Size(long(w), long(h)), CornerRadius(long(corner)))

    private fun down(y: Float, h: Float, vararg stops: Pair<Float, Color>) =
        Brush.verticalGradient(*stops, startY = y(y), endY = y(y + h))

    /** Rolled metal: a bright upper edge, a soft reflection, a dark foot. */
    fun metal(x: Float, y: Float, w: Float, h: Float, corner: Float, color: Color) {
        box(
            x, y, w, h, corner,
            down(y, h, 0f to color.lit(0.55f), 0.10f to color.lit(0.22f), 0.42f to color, 0.60f to color.shaded(0.10f), 1f to color.shaded(0.42f)),
        )
        rim(x, y, w, h, corner, 0.45f)
    }

    /** Painted or moulded housing, less shiny than [metal]. */
    fun plastic(x: Float, y: Float, w: Float, h: Float, corner: Float, color: Color) {
        box(x, y, w, h, corner, down(y, h, 0f to color.lit(0.30f), 0.14f to color.lit(0.08f), 0.55f to color, 1f to color.shaded(0.38f)))
        rim(x, y, w, h, corner, 0.26f)
    }

    /** Leather or rubber: matt, with a grain when there is room for it. */
    fun skin(x: Float, y: Float, w: Float, h: Float, corner: Float, color: Color) {
        box(x, y, w, h, corner, down(y, h, 0f to color.shaded(0.30f), 0.12f to color.lit(0.05f), 1f to color.shaded(0.30f)))
        if (!fine) return
        val shape = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(x(x), y(y), x(x + w), y(y + h), CornerRadius(long(corner)))) }
        scope.clipPath(shape) {
            var row = 0
            var py = y + 0.45f
            while (py < y + h) {
                var px = x + 0.3f + (if (row % 2 == 0) 0f else 0.42f)
                while (px < x + w) {
                    scope.drawCircle(color.lit(0.16f).copy(alpha = 0.55f), long(0.15f), at(px, py))
                    px += 0.84f
                }
                py += 0.62f
                row++
            }
        }
    }

    /** Thin light along the upper edge, which keeps black cameras visible in front of a black wall. */
    fun rim(x: Float, y: Float, w: Float, h: Float, corner: Float, strength: Float) = scope.drawRoundRect(
        brush = down(y, h, 0f to Color.White.copy(alpha = strength), 0.25f to Color.White.copy(alpha = strength * 0.25f), 0.7f to Color.Transparent),
        topLeft = at(x + 0.08f, y + 0.08f),
        size = Size(long(w - 0.16f), long(h - 0.16f)),
        cornerRadius = CornerRadius(long(corner)),
        style = Stroke(long(0.16f)),
    )

    fun shape(vararg points: Float): Path = Path().apply {
        moveTo(x(points[0]), y(points[1]))
        for (i in 2 until points.size step 2) lineTo(x(points[i]), y(points[i + 1]))
        close()
    }

    /** A side of a body that is not a rectangle, lit like [plastic]. */
    fun side(color: Color, topY: Float, height: Float, path: Path, shine: Float = 0.30f) {
        scope.drawPath(path, down(topY, height, 0f to color.lit(shine), 0.16f to color.lit(shine * 0.3f), 0.55f to color, 1f to color.shaded(0.40f)))
        scope.drawPath(path, down(topY, height, 0f to Color.White.copy(alpha = 0.32f), 0.3f to Color.White.copy(alpha = 0.08f), 0.7f to Color.Transparent), style = Stroke(long(0.16f)))
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Color) =
        scope.drawLine(color, at(x1, y1), at(x2, y2), long(width))

    fun dot(cx: Float, cy: Float, radius: Float, color: Color) = scope.drawCircle(color, long(radius), at(cx, cy))

    fun ring(cx: Float, cy: Float, radius: Float, width: Float, color: Color) =
        scope.drawCircle(color, long(radius), at(cx, cy), style = Stroke(long(width)))

    /** Wheel on top of a body, seen from the side. */
    fun knob(x: Float, y: Float, w: Float, h: Float, color: Color) {
        metal(x, y, w, h, 0.35f, color)
        if (!fine) return
        var px = x + 0.45f
        while (px < x + w - 0.2f) {
            line(px, y + 0.35f, px, y + h - 0.2f, 0.12f, Color.Black.copy(alpha = 0.45f))
            px += 0.42f
        }
    }

    /** Glass of a finder: dark, with a violet reflection. */
    fun window(x: Float, y: Float, w: Float, h: Float, frame: Color = Color(0xFF0B0B0C)) {
        box(x, y, w, h, 0.35f, frame)
        val gap = 0.32f
        box(
            x + gap, y + gap, w - 2 * gap, h - 2 * gap, 0.2f,
            Brush.linearGradient(listOf(Color(0xFF7C8FB4), Color(0xFF2A3148), Color(0xFF12141E)), start = at(x, y), end = at(x + w, y + h)),
        )
    }

    /** Flash window with the fine ribs of its lens. */
    fun flash(x: Float, y: Float, w: Float, h: Float) {
        box(x, y, w, h, 0.4f, Color(0xFF55565A))
        box(x + 0.2f, y + 0.2f, w - 0.4f, h - 0.4f, 0.3f, down(y, h, 0f to Color(0xFFFFFFFF), 0.5f to Color(0xFFD9DEE4), 1f to Color(0xFFA9B0B8)))
        if (!fine) return
        var px = x + 0.6f
        while (px < x + w - 0.3f) {
            line(px, y + 0.35f, px, y + h - 0.35f, 0.09f, Color(0xFF8D949C).copy(alpha = 0.8f))
            px += 0.5f
        }
    }

    /** A lens seen from the front. [barrel] is the mount, [coating] the color of its reflections. */
    fun lens(cx: Float, cy: Float, radius: Float, barrel: Color, coating: Color, glass: Float = 0.56f, front: Color = Color(0xFF131315)) {
        scope.drawCircle(
            Brush.radialGradient(0.80f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent, center = at(cx + 0.25f, cy + 0.7f), radius = long(radius * 1.16f)),
            long(radius * 1.16f), at(cx + 0.25f, cy + 0.7f),
        )
        scope.drawCircle(
            Brush.linearGradient(
                0f to barrel.lit(0.62f), 0.30f to barrel.lit(0.10f), 0.62f to barrel.shaded(0.22f), 1f to barrel.shaded(0.55f),
                start = at(cx - radius * 0.6f, cy - radius), end = at(cx + radius * 0.6f, cy + radius),
            ),
            long(radius), at(cx, cy),
        )
        ring(cx, cy, radius * 0.985f, radius * 0.03f, Color.White.copy(alpha = 0.18f))
        val inner = radius * 0.86f
        // The front of the barrel falls inwards, so its light comes from below.
        scope.drawCircle(
            Brush.linearGradient(listOf(front.shaded(0.55f), front.lit(0.16f)), start = at(cx, cy - inner), end = at(cx, cy + inner)),
            long(inner), at(cx, cy),
        )
        if (fine) {
            ring(cx, cy, radius * 0.77f, radius * 0.02f, Color.White.copy(alpha = 0.10f))
            ring(cx, cy, radius * 0.69f, radius * 0.025f, Color.Black.copy(alpha = 0.6f))
        }
        glass(cx, cy, radius * glass, coating)
    }

    fun glass(cx: Float, cy: Float, radius: Float, coating: Color) {
        dot(cx, cy, radius * 1.09f, Color(0xFF020203))
        val middle = at(cx, cy)
        scope.drawCircle(
            Brush.radialGradient(
                0f to Color(0xFF020306), 0.34f to coating.shaded(0.90f), 0.62f to coating.shaded(0.66f), 0.86f to coating.shaded(0.34f), 1f to coating.shaded(0.72f),
                center = middle, radius = long(radius),
            ),
            long(radius), middle,
        )
        // Second element behind the first, mirrored: that is what makes glass look deep.
        val low = at(cx + radius * 0.24f, cy + radius * 0.34f)
        scope.drawCircle(Brush.radialGradient(listOf(coating.lit(0.35f).copy(alpha = 0.55f), Color.Transparent), center = low, radius = long(radius * 0.46f)), long(radius * 0.46f), low)
        dot(cx, cy, radius * 0.20f, Color.Black.copy(alpha = 0.75f))
        val high = at(cx - radius * 0.36f, cy - radius * 0.42f)
        scope.drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = 0.95f), 0.5f to Color.White.copy(alpha = 0.55f), 1f to Color.Transparent, center = high, radius = long(radius * 0.30f)), long(radius * 0.30f), high)
        dot(cx + radius * 0.40f, cy + radius * 0.46f, radius * 0.07f, Color.White.copy(alpha = 0.5f))
    }

    /** Round plate of metal. */
    fun disc(cx: Float, cy: Float, radius: Float, color: Color) {
        scope.drawCircle(
            Brush.linearGradient(
                0f to color.lit(0.50f), 0.35f to color.lit(0.10f), 0.65f to color.shaded(0.16f), 1f to color.shaded(0.46f),
                start = at(cx - radius * 0.6f, cy - radius), end = at(cx + radius * 0.6f, cy + radius),
            ),
            long(radius), at(cx, cy),
        )
        ring(cx, cy, radius * 0.98f, 0.14f, Color.White.copy(alpha = 0.22f))
    }

    fun ball(cx: Float, cy: Float, radius: Float, color: Color) = scope.drawCircle(
        Brush.radialGradient(
            0f to color.lit(0.65f), 0.30f to color.lit(0.18f), 0.62f to color, 1f to color.shaded(0.62f),
            center = at(cx - radius * 0.34f, cy - radius * 0.44f), radius = long(radius * 1.55f),
        ),
        long(radius), at(cx, cy),
    )

    /** Front glass of a lens that points to the left: a narrow ellipse. */
    fun sideGlass(cx: Float, cy: Float, rx: Float, ry: Float, coating: Color) {
        scope.drawOval(Color(0xFF020203), at(cx - rx, cy - ry), Size(long(rx * 2), long(ry * 2)))
        scope.drawOval(
            Brush.verticalGradient(
                listOf(coating.shaded(0.2f), coating.shaded(0.75f), Color(0xFF05060A), coating.shaded(0.4f)),
                startY = y(cy - ry), endY = y(cy + ry),
            ),
            at(cx - rx * 0.62f, cy - ry * 0.82f), Size(long(rx * 1.24f), long(ry * 1.64f)),
        )
    }

    companion object {
        const val WIDTH = 36f
        const val HEIGHT = 26f
    }
}
