package com.retrocam.app.ui.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.retrocam.app.template.PaperKind
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateGeometry
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.template.TemplatePaper
import kotlin.math.max
import kotlin.math.roundToInt

/** The page itself: a colour, a run of two colours, or a blurred photo, and the paper it is printed on. */
internal fun DrawScope.drawPage(page: PhotoTemplate, backdrop: ImageBitmap?, unit: Float) {
    val end = page.backgroundEnd
    when {
        backdrop != null -> {
            val scale = max(size.width / backdrop.width, size.height / backdrop.height)
            val width = (backdrop.width * scale).roundToInt() + 2
            val height = (backdrop.height * scale).roundToInt() + 2
            drawImage(
                image = backdrop,
                dstOffset = IntOffset(((size.width - width) / 2f).roundToInt(), ((size.height - height) / 2f).roundToInt()),
                dstSize = IntSize(width, height),
                filterQuality = FilterQuality.Medium,
            )
            drawRect(Color.Black.copy(alpha = 0.16f))
        }
        end != null -> drawRect(Brush.verticalGradient(listOf(paint(page.background), paint(end))))
        else -> drawRect(paint(page.background))
    }
    drawPaper(page.paper, page.background, unit)
}

private fun DrawScope.drawPaper(paper: TemplatePaper, background: String, unit: Float) {
    val dark = TemplatePage.inkOn(background) == TemplatePage.LIGHT_INK
    // A pattern without a colour of its own is a shade of the page.
    val mark = paper.color?.let(::paint) ?: if (dark) Color.White.copy(alpha = 0.13f) else Color(0xFF3A2C1A).copy(alpha = 0.15f)
    val step = paper.size * unit
    val thin = (1.6f * unit).coerceAtLeast(0.6f)
    when (paper.kind) {
        PaperKind.PLAIN -> Unit
        PaperKind.GRAIN -> texture(Textures.grain, unit, if (dark) 0.7f else 1f)
        PaperKind.KRAFT -> texture(Textures.kraft, unit, 1f)
        PaperKind.LINEN -> texture(Textures.linen, unit, if (dark) 0.8f else 1f)
        PaperKind.GRID, PaperKind.LINES -> {
            var y = step
            while (y < size.height) {
                drawLine(mark, Offset(0f, y), Offset(size.width, y), thin)
                y += step
            }
            var x = step
            while (paper.kind == PaperKind.GRID && x < size.width) {
                drawLine(mark, Offset(x, 0f), Offset(x, size.height), thin)
                x += step
            }
        }
        PaperKind.DOTS -> {
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(mark, step * 0.075f, Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        PaperKind.CHECK -> {
            var row = 0
            while (row * step < size.height) {
                var x = if (row % 2 == 0) 0f else step
                while (x < size.width) {
                    drawRect(mark, Offset(x, row * step), Size(step, step))
                    x += 2f * step
                }
                row++
            }
        }
        PaperKind.STRIPES -> {
            var x = 0f
            while (x < size.width) {
                drawRect(mark, Offset(x, 0f), Size(step, size.height))
                x += 2f * step
            }
        }
    }
}

/** Repeats a small [tile] over the page. On a thumbnail it would only be dirt. */
private fun DrawScope.texture(tile: ImageBitmap, unit: Float, strength: Float) {
    if (unit < 0.3f) return
    withTransform({ scale(unit, unit, Offset.Zero) }) {
        drawRect(ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)), size = Size(size.width / unit, size.height / unit), alpha = strength)
    }
}

/** Small pieces of paper, drawn once and repeated. */
private object Textures {
    private const val EDGE = 160

    val grain: ImageBitmap by lazy {
        tile { _, _, noise -> speck(noise - 0.5f, 0.11f) }
    }

    /** Fibres of recycled paper lie in all directions, mostly along the sheet. */
    val kraft: ImageBitmap by lazy {
        tile(fibres = 90) { _, _, noise -> speck(noise - 0.5f, 0.16f) }
    }

    /** Threads of different thickness, crossing each other. */
    val linen: ImageBitmap by lazy {
        tile { x, y, noise ->
            val across = TemplateGeometry.noise(y / 2, 21) - 0.5f
            val down = TemplateGeometry.noise(x / 2, 22) - 0.5f
            speck(across * 0.5f + down * 0.5f + (noise - 0.5f) * 0.35f + (if ((x / 2 + y / 2) % 2 == 0) 0.12f else -0.12f), 0.17f)
        }
    }

    private fun speck(light: Float, strength: Float): Color =
        if (light > 0f) Color.White.copy(alpha = (light * 2f * strength).coerceIn(0f, 1f)) else Color.Black.copy(alpha = (-light * 2f * strength).coerceIn(0f, 1f))

    private fun tile(fibres: Int = 0, color: (x: Int, y: Int, noise: Float) -> Color): ImageBitmap {
        val tile = ImageBitmap(EDGE, EDGE)
        val canvas = Canvas(tile)
        val brush = Paint().apply { isAntiAlias = false }
        for (y in 0 until EDGE) for (x in 0 until EDGE) {
            brush.color = color(x, y, TemplateGeometry.noise(y * EDGE + x, 5))
            canvas.drawRect(Rect(x.toFloat(), y.toFloat(), x + 1f, y + 1f), brush)
        }
        val fibre = Paint().apply { strokeWidth = 0.9f }
        for (i in 0 until fibres) {
            fun chance(seed: Int) = TemplateGeometry.noise(i, seed)
            // Kept away from the border, so the repeated piece shows no seam.
            val from = Offset(12f + chance(31) * (EDGE - 40f), 6f + chance(32) * (EDGE - 12f))
            fibre.color = (if (chance(33) > 0.45f) Color(0xFF5B4327) else Color.White).copy(alpha = 0.10f + 0.12f * chance(34))
            canvas.drawLine(from, from + Offset(6f + 16f * chance(35), 5f * (chance(36) - 0.5f)), fibre)
        }
        return tile
    }
}

/** A photo without any detail, for the page behind a layout: made small in steps and large again in steps. */
internal fun blurred(photo: ImageBitmap): ImageBitmap {
    val long = max(photo.width, photo.height).toFloat()
    fun resized(from: ImageBitmap, edge: Int): ImageBitmap {
        val width = (photo.width / long * edge).roundToInt().coerceAtLeast(2)
        val height = (photo.height / long * edge).roundToInt().coerceAtLeast(2)
        val to = ImageBitmap(width, height)
        Canvas(to).drawImageRect(from, dstSize = IntSize(width, height), paint = Paint().apply { filterQuality = FilterQuality.Medium })
        return to
    }
    val sizes = generateSequence(long.toInt() / 2) { it / 2 }.takeWhile { it > 14 }.toList() + listOf(14, 28, 56, 112, 224)
    return sizes.fold(photo) { picture, edge -> resized(picture, edge) }
}
