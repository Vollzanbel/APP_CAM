package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SlotEdit
import com.retrocam.app.template.SlotFrame
import com.retrocam.app.template.SnapGuide
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateForm
import com.retrocam.app.template.TemplateGeometry
import com.retrocam.app.template.TemplateSeams
import com.retrocam.app.template.TemplateShape
import com.retrocam.app.template.TemplateSlot
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.theme.AppFonts
import com.retrocam.app.ui.theme.RetroAccent
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/*
 * One drawing routine for the layout behind the live camera, the thumbnails in the sheet, the editor, and
 * the saved picture, so what is seen is what is saved.
 */

/** Pixels per template unit in the saved picture: a 1080 wide template becomes 2160 pixels wide. */
const val TEMPLATE_OUTPUT_SCALE = 2

private val EmptySlot = Color(0xFF8E8E88)

/** Slow at both ends, so neither end of the fade shows as a line. */
private val FadeStops = Array(9) { i ->
    val t = i / 8f
    t to Color.Black.copy(alpha = t * t * (3f - 2f * t))
}

/**
 * The layout on screen. [liveSlot] is left open so the camera surface below shows through, with a frame
 * around it; slots without a photo show their number. The camera surface cannot be turned, so a tilted
 * slot stands upright while it is live and tilts once its photo is taken.
 */
@Composable
fun TemplateView(
    template: PhotoTemplate,
    photos: Map<Int, ImageBitmap>,
    modifier: Modifier = Modifier,
    liveSlot: Int? = null,
    edits: TemplateEdits = TemplateEdits(),
    selected: Int? = null,
    guides: List<SnapGuide> = emptyList(),
) {
    val measurer = rememberTextMeasurer(cacheSize = 32)
    Canvas(modifier = modifier) {
        drawTemplate(template, photos, edits, liveSlot)
        val unit = size.width / template.width
        for ((index, slot) in template.slots.withIndex()) {
            if (index == liveSlot) {
                atSlot(slot, SlotEdit(turn = -slot.rotation), unit) {
                    drawPath(slotPath(slot, unit), RetroAccent, style = Stroke(width = 2.dp.toPx()))
                }
            } else if (index !in photos) {
                val style = TextStyle(color = Color.White, fontFamily = AppFonts.engraved, fontSize = (minOf(slot.width, slot.height) * unit * 0.34f).toSp())
                val number = measurer.measure(engraved("${index + 1}", style), style, density = this)
                drawText(
                    number,
                    topLeft = Offset(slot.centerX * unit - number.size.width / 2f, slot.centerY * unit - number.size.height / 2f),
                )
            }
        }
        selected?.let(template.slots::getOrNull)?.let { slot ->
            val edit = edits.of(selected)
            atSlot(slot, edit, unit) {
                drawPath(slotPath(slot, unit), RetroAccent, style = Stroke(width = 2.5.dp.toPx() / edit.size))
            }
        }
        for (guide in guides) {
            val at = guide.position * unit
            val (start, end) = if (guide.vertical) Offset(at, 0f) to Offset(at, size.height) else Offset(0f, at) to Offset(size.width, at)
            // Dark below light, so the line shows on any photo.
            drawLine(Color.Black.copy(alpha = 0.5f), start, end, strokeWidth = 3.dp.toPx())
            drawLine(Color.White, start, end, strokeWidth = 1.2.dp.toPx())
        }
    }
}

/** The finished picture in full quality. Slow; call it off the main thread. */
fun composeTemplate(
    template: PhotoTemplate,
    photos: Map<Int, ImageBitmap>,
    edits: TemplateEdits = TemplateEdits(),
): ImageBitmap {
    val width = template.width * TEMPLATE_OUTPUT_SCALE
    val height = template.height * TEMPLATE_OUTPUT_SCALE
    val picture = ImageBitmap(width, height)
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = Canvas(picture),
        size = Size(width.toFloat(), height.toFloat()),
    ) { drawTemplate(TemplateSeams.arrange(template, edits), photos, edits, liveSlot = null) }
    return picture
}

private fun DrawScope.drawTemplate(
    template: PhotoTemplate,
    photos: Map<Int, ImageBitmap>,
    edits: TemplateEdits,
    liveSlot: Int?,
) {
    val unit = size.width / template.width
    val live = liveSlot?.let(template.slots::getOrNull)
    val hole = Path()
    if (live != null) hole.addPath(slotPath(live, unit), Offset(live.centerX * unit, live.centerY * unit))
    clipPath(hole, ClipOp.Difference) {
        drawRect(color(edits.background ?: template.background))
        template.shapes.filterNot { it.front }.forEach { drawShape(it, unit) }
        for (index in edits.drawOrder(template.slots.size)) {
            if (index == liveSlot) continue
            val slot = template.slots[index]
            val edit = edits.of(index)
            atSlot(slot, edit, unit) {
                slot.frame?.let { drawFrame(slot, it, unit) }
                drawPhoto(slot, edit, photos[index], unit)
            }
        }
        template.shapes.filter { it.front }.forEach { drawShape(it, unit) }
        if (live != null) atSlot(live, SlotEdit(turn = -live.rotation), unit) {
            live.frame?.let { drawFrame(live, it, unit) }
        }
    }
}

/** Draws with the middle of the [slot] as origin, turned and resized as designed and edited. */
private inline fun DrawScope.atSlot(slot: TemplateSlot, edit: SlotEdit, unit: Float, draw: DrawScope.() -> Unit) {
    withTransform({
        translate((slot.centerX + edit.moveX) * unit, (slot.centerY + edit.moveY) * unit)
        rotate(slot.rotation + edit.turn, Offset.Zero)
        scale(edit.size, edit.size, Offset.Zero)
    }) { draw() }
}

private fun DrawScope.drawPhoto(slot: TemplateSlot, edit: SlotEdit, photo: ImageBitmap?, unit: Float) {
    val path = slotPath(slot, unit)
    if (photo == null) {
        drawPath(path, EmptySlot)
        return
    }
    val width = slot.width * unit
    val height = slot.height * unit
    // Fills the frame whatever shape the photo has; swapped photos may come from another frame.
    val scale = max(width / photo.width, height / photo.height) * edit.zoom
    val left = edit.shiftX * width - photo.width * scale / 2f
    val top = edit.shiftY * height - photo.height * scale / 2f
    val x = floor(left).toInt()
    val y = floor(top).toInt()
    val fade = slot.fade
    clipPath(path) {
        if (fade != null) drawContext.canvas.saveLayer(Rect(-width / 2f, -height / 2f, width / 2f, height / 2f), Paint())
        drawImage(
            image = photo,
            dstOffset = IntOffset(x, y),
            dstSize = IntSize(
                ceil(left + photo.width * scale).toInt() - x,
                ceil(top + photo.height * scale).toInt() - y,
            ),
            filterQuality = FilterQuality.Medium,
        )
        if (fade != null) {
            val mask = Brush.linearGradient(
                colorStops = FadeStops,
                start = Offset(fade.startX * unit, fade.startY * unit),
                end = Offset(fade.endX * unit, fade.endY * unit),
            )
            // Larger than the photo: a soft mask edge would leave its outermost pixels standing as a thin line.
            drawRect(mask, topLeft = Offset(-width / 2f - 4f, -height / 2f - 4f), size = Size(width + 8f, height + 8f), blendMode = BlendMode.DstIn)
            drawContext.canvas.restore()
        }
    }
}

private fun DrawScope.drawFrame(slot: TemplateSlot, frame: SlotFrame, unit: Float) {
    val paper = if (slot.form == TemplateForm.RECT) {
        Path().apply {
            addRect(
                Rect(
                    left = -(slot.width / 2f + frame.side) * unit,
                    top = -(slot.height / 2f + frame.top) * unit,
                    right = (slot.width / 2f + frame.side) * unit,
                    bottom = (slot.height / 2f + frame.bottom) * unit,
                ),
            )
        }
    } else {
        outlinePath(
            TemplateGeometry.outline(slot.form, slot.width.toFloat(), slot.height.toFloat(), slot.points, frame.side.toFloat()),
            unit,
        )
    }
    if (frame.shadow) {
        // Three thin layers look like one soft edge.
        for (step in 1..3) {
            translate(left = 3f * step * unit, top = 5f * step * unit) {
                drawPath(paper, Color.Black.copy(alpha = 0.07f))
            }
        }
    }
    drawPath(paper, color(frame.color))
}

private inline fun DrawScope.translate(left: Float, top: Float, draw: DrawScope.() -> Unit) =
    withTransform({ translate(left, top) }) { draw() }

private fun DrawScope.drawShape(shape: TemplateShape, unit: Float) {
    val fill = color(shape.color).copy(alpha = shape.alpha)
    val width = shape.width * unit
    val height = shape.height * unit
    val radius = CornerRadius(shape.corner * unit, shape.corner * unit)
    for (i in 0 until shape.count) {
        withTransform({
            translate(
                (shape.x + i * shape.stepX + shape.width / 2f) * unit,
                (shape.y + i * shape.stepY + shape.height / 2f) * unit,
            )
            rotate(shape.rotation, Offset.Zero)
        }) {
            if (shape.form == TemplateForm.RECT) {
                drawRoundRect(fill, topLeft = Offset(-width / 2f, -height / 2f), size = Size(width, height), cornerRadius = radius)
            } else {
                val outline = TemplateGeometry.outline(shape.form, shape.width.toFloat(), shape.height.toFloat())
                drawPath(outlinePath(outline, unit), fill)
            }
        }
    }
}

/** Outline of the photo around the origin. */
private fun slotPath(slot: TemplateSlot, unit: Float): Path {
    if (slot.form != TemplateForm.RECT) {
        return outlinePath(TemplateGeometry.outline(slot.form, slot.width.toFloat(), slot.height.toFloat(), slot.points), unit)
    }
    val w = slot.width * unit / 2f
    val h = slot.height * unit / 2f
    val radius = CornerRadius(slot.corner * unit, slot.corner * unit)
    return Path().apply { addRoundRect(RoundRect(Rect(-w, -h, w, h), radius)) }
}

private fun outlinePath(outline: FloatArray, unit: Float): Path = Path().apply {
    moveTo(outline[0] * unit, outline[1] * unit)
    for (i in 2 until outline.size step 2) lineTo(outline[i] * unit, outline[i + 1] * unit)
    close()
}

private fun color(hex: String): Color = HexColorParser.parseOrDefault(hex).let { Color(it.r, it.g, it.b) }
