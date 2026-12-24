package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.ColorGradeMath
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.RgbColor

/*
 * Original colored illustrations on a 24 x 24 grid. Bodies are generic shapes per `iconType` with a
 * color picked from the camera id; they never copy a real product's design or logo.
 */

private val Graphite = Color(0xFF4A4E55)
private val Silver = Color(0xFFC9CDD2)
private val Champagne = Color(0xFFD8C7A3)
private val Blue = Color(0xFF5B8DB8)
private val Red = Color(0xFFC25450)
private val Pink = Color(0xFFE0A0B4)
private val Brown = Color(0xFF8A5A3C)
private val Green = Color(0xFF4F7A64)
private val Teal = Color(0xFF3E9E8F)
private val Orange = Color(0xFFD9743B)
private val Yellow = Color(0xFFE9B949)
private val Cream = Color(0xFFEFEAE0)
private val Ink = Color(0xFF1E2024)

private val bodyColors: Map<String, List<Color>> = mapOf(
    "compact_digital" to listOf(Silver, Blue, Champagne, Red, Graphite, Pink),
    "compact_film" to listOf(Graphite, Champagne, Silver, Blue),
    "slr_film" to listOf(Graphite, Brown, Green),
    "half_frame" to listOf(Red, Teal, Graphite, Brown),
    "disposable" to listOf(Yellow, Teal, Orange, Blue),
    "toy_lens" to listOf(Teal, Orange, Blue, Graphite),
    "instant" to listOf(Cream, Teal, Pink, Blue),
    "medium_format" to listOf(Graphite, Brown),
    "camcorder" to listOf(Silver, Graphite, Champagne),
    "camera_phone" to listOf(Graphite, Silver, Blue, Red),
)

@Composable
fun CameraArt(camera: CameraSpec, modifier: Modifier = Modifier.size(40.dp)) {
    val body = remember(camera.id) {
        val colors = bodyColors[camera.iconType] ?: bodyColors.getValue("compact_digital")
        colors[camera.id.hashCode().mod(colors.size)]
    }
    Canvas(modifier = modifier) { ArtPen(this).camera(camera.iconType, body) }
}

/** Front view of a lens. Coating color and glass size follow the lens recipe, so each one is recognizable. */
@Composable
fun LensArt(lens: LensSpec, modifier: Modifier = Modifier.size(40.dp)) {
    val coating = remember(lens) {
        Color.hsv(hue = (lens.focalLengthEquiv * 97 + lens.softness * 180f) % 360f, saturation = 0.62f, value = 0.86f)
    }
    val glass = when {
        lens.distortion.k1 <= -0.3f -> 7.8f
        else -> (4.6f + 4f * lens.bloom.intensity).coerceAtMost(7f)
    }
    Canvas(modifier = modifier) {
        ArtPen(this).run {
            circle(12f, 12f, 11f, Graphite)
            circle(12f, 12f, 9.8f, Ink)
            ring(12f, 12f, 9f, 0.7f, coating.copy(alpha = 0.9f))
            glass(12f, 12f, glass, coating)
        }
    }
}

/** 35mm cartridge whose label shows four everyday colors run through the film's real color grade. */
@Composable
fun FilmArt(film: FilmSpec, modifier: Modifier = Modifier.size(40.dp)) {
    val colors = remember(film) { filmSwatchColors(film) }
    Canvas(modifier = modifier) {
        ArtPen(this).run {
            // Film leader with sprocket holes.
            box(12f, 6.5f, 11f, 13f, 1f, Color(0xFF6B4A35))
            for (i in 0 until 4) {
                box(15.6f + i * 1.9f, 7.4f, 1f, 1.3f, 0.3f, Ink)
                box(15.6f + i * 1.9f, 17.3f, 1f, 1.3f, 0.3f, Ink)
            }
            box(5.6f, 1.6f, 4.8f, 3f, 0.8f, Graphite)
            val band = 13f / colors.size
            colors.forEachIndexed { i, color -> box(1.5f + i * band, 5f, band + 0.1f, 15.5f, 0f, color) }
            box(1f, 3.6f, 14f, 2.4f, 0.8f, Silver)
            box(1f, 19.6f, 14f, 2.4f, 0.8f, Silver)
        }
    }
}

private class ArtPen(private val scope: DrawScope) {
    private val unit = scope.size.minDimension / 24f

    fun camera(iconType: String, body: Color) {
        val shade = lerp(body, Color.Black, 0.28f)
        when (iconType) {
            "compact_film" -> {
                box(16f, 4.2f, 4f, 2.4f, 0.7f, Red)
                box(1.5f, 6f, 21f, 14f, 2.4f, body)
                box(1.5f, 15.5f, 21f, 4.5f, 2.2f, shade)
                box(8.5f, 7.4f, 7f, 2.4f, 0.6f, Ink)
                box(17.5f, 7.4f, 3.4f, 2.4f, 0.6f, Cream)
                lens(12f, 14.4f, 4f)
            }
            "slr_film" -> {
                poly(Silver, 7.5f, 7f, 9.6f, 2.8f, 14.4f, 2.8f, 16.5f, 7f)
                box(3f, 4.6f, 3.4f, 2.4f, 0.6f, Silver)
                box(1.5f, 6f, 21f, 14f, 2f, Silver)
                box(1.5f, 9f, 21f, 8.6f, 0f, body)
                lens(12f, 13.4f, 5.6f)
            }
            "half_frame" -> {
                box(5f, 3.8f, 3.6f, 2.4f, 0.7f, Silver)
                box(3f, 5.5f, 18f, 15f, 2f, Silver)
                box(3f, 8.6f, 18f, 9.4f, 0f, body)
                lens(12f, 13.2f, 5.2f)
            }
            "disposable" -> {
                box(1.5f, 6f, 21f, 14f, 1.4f, body)
                box(1.5f, 16f, 21f, 2f, 0f, Cream)
                box(15.6f, 7.8f, 5f, 4.2f, 0.7f, Cream)
                box(4f, 4.6f, 4f, 1.8f, 0.5f, Graphite)
                lens(9.5f, 12f, 3.4f)
            }
            "toy_lens" -> {
                box(8f, 3f, 8f, 5f, 1.2f, Graphite)
                box(2f, 7f, 20f, 14f, 3f, body)
                box(2f, 16.8f, 20f, 4.2f, 2.6f, shade)
                lens(12f, 13.8f, 5f)
            }
            "instant" -> {
                poly(body, 3f, 10f, 5.8f, 3.6f, 18.2f, 3.6f, 21f, 10f, 21f, 21f, 3f, 21f)
                box(3f, 15.6f, 18f, 5.4f, 0.8f, shade)
                box(5.6f, 17.6f, 12.8f, 1.3f, 0.5f, Ink)
                box(16f, 6f, 2.4f, 2.4f, 1.2f, Red)
                lens(12f, 10.4f, 4f)
            }
            "medium_format" -> {
                box(4.5f, 1.8f, 15f, 20.4f, 1.8f, Silver)
                box(5.6f, 3f, 12.8f, 18f, 1f, body)
                lens(12f, 7.6f, 3.2f)
                lens(12f, 15.2f, 4.4f)
            }
            "camcorder" -> {
                box(4f, 4f, 9f, 3.4f, 1f, Graphite)
                box(1.5f, 7f, 15f, 11.5f, 2.2f, body)
                box(1.5f, 14.8f, 15f, 3.7f, 1.8f, shade)
                poly(Graphite, 16.5f, 10.8f, 22.5f, 7.6f, 22.5f, 17.6f, 16.5f, 14.4f)
                box(3.6f, 9f, 3f, 3f, 1.5f, Red)
                lens(11.4f, 11.6f, 3.2f)
            }
            "camera_phone" -> {
                box(6f, 1.5f, 12f, 21f, 2.6f, body)
                box(6f, 14f, 12f, 8.5f, 2.4f, shade)
                box(14.8f, 3.6f, 1.6f, 1.6f, 0.8f, Cream)
                lens(12f, 8.6f, 3.6f)
            }
            else -> {
                box(4.2f, 4.2f, 4f, 2.4f, 0.8f, shade)
                box(1.5f, 6f, 21f, 14f, 2.8f, body)
                box(1.5f, 6f, 5f, 14f, 2.4f, shade)
                box(17.6f, 7.6f, 3.2f, 1.8f, 0.5f, Cream)
                lens(13.2f, 13.4f, 4.9f)
            }
        }
    }

    private fun lens(cx: Float, cy: Float, radius: Float) {
        circle(cx, cy, radius, Silver)
        circle(cx, cy, radius * 0.86f, Ink)
        glass(cx, cy, radius * 0.6f, Color(0xFF6FA8D6))
    }

    fun glass(cx: Float, cy: Float, radius: Float, coating: Color) {
        val center = Offset(cx * unit, cy * unit)
        scope.drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(lerp(coating, Color.Black, 0.72f), lerp(coating, Color.Black, 0.35f), coating),
                center = center,
                radius = radius * unit,
            ),
            radius = radius * unit,
            center = center,
        )
        circle(cx - radius * 0.36f, cy - radius * 0.38f, radius * 0.2f, Color.White.copy(alpha = 0.85f))
    }

    fun circle(cx: Float, cy: Float, radius: Float, color: Color) =
        scope.drawCircle(color, radius = radius * unit, center = Offset(cx * unit, cy * unit))

    fun ring(cx: Float, cy: Float, radius: Float, width: Float, color: Color) = scope.drawCircle(
        color = color,
        radius = radius * unit,
        center = Offset(cx * unit, cy * unit),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width * unit),
    )

    fun box(x: Float, y: Float, w: Float, h: Float, corner: Float, color: Color) = scope.drawRoundRect(
        color = color,
        topLeft = Offset(x * unit, y * unit),
        size = Size(w * unit, h * unit),
        cornerRadius = CornerRadius(corner * unit, corner * unit),
    )

    private fun poly(color: Color, vararg points: Float) {
        val path = Path().apply {
            moveTo(points[0] * unit, points[1] * unit)
            for (i in 2 until points.size step 2) lineTo(points[i] * unit, points[i + 1] * unit)
            close()
        }
        scope.drawPath(path, color)
    }
}

private val swatchScene = listOf(
    RgbColor(0.45f, 0.66f, 0.88f), // sky
    RgbColor(0.36f, 0.55f, 0.30f), // leaves
    RgbColor(0.88f, 0.70f, 0.56f), // skin
    RgbColor(0.82f, 0.32f, 0.24f), // red
)

private fun filmSwatchColors(film: FilmSpec): List<Color> {
    val grade = film.grade
    val recipe = FinalRecipe(
        temp = grade.temp,
        tint = grade.tint,
        contrast = grade.contrast,
        saturation = grade.saturation,
        blackLift = grade.blackLift,
        highlightTintHex = grade.highlightTint,
        shadowTintHex = grade.shadowTint,
        tintStrength = grade.tintStrength,
    )
    return swatchScene.map { source ->
        val c = ColorGradeMath.applyColorGrade(source, recipe)
        Color(red = c.r, green = c.g, blue = c.b)
    }
}
