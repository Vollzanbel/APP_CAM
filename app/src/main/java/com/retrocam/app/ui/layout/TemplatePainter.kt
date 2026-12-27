package com.retrocam.app.ui.layout

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.retrocam.app.template.PagePick
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SlotBlend
import com.retrocam.app.template.SlotEdit
import com.retrocam.app.template.SlotFrame
import com.retrocam.app.template.SlotTone
import com.retrocam.app.template.SnapGuide
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateForm
import com.retrocam.app.template.TemplateGeometry
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.template.TemplateShape
import com.retrocam.app.template.TemplateSlot
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.theme.AppFonts
import com.retrocam.app.ui.theme.RetroAccent
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * One drawing routine for the layout behind the live camera, the thumbnails in the list, the editor, and
 * the saved picture, so what is seen is what is saved. It always gets a page from TemplatePage.arrange.
 */

/** The saved picture has at most this many pixels per unit, and about as many pixels as a phone photo. */
private const val MOST_PER_UNIT = 3f
private const val OUTPUT_PIXELS = 12_500_000f

/** How much of the photo below shows through the camera picture of a double exposure. */
private const val GHOST = 0.45f

/** Paper, line, and number of a place without a photo. */
private class EmptyInk(val paper: Color, val line: Color, val number: Color)

private val PaleEmpty = EmptyInk(Color(0xFFDAD6CD), Color(0xFFBDB8AD), Color(0xFF746F66))
private val DarkEmpty = EmptyInk(Color(0xFF3A3732), Color(0xFF58544C), Color(0xFFB9B3A7))

/** An empty place stands out from its page, whatever colour that has. */
private fun emptyInk(page: PhotoTemplate): EmptyInk = if (TemplatePage.inkOn(page.background) == TemplatePage.DARK_INK) PaleEmpty else DarkEmpty

/** Slow at both ends, so neither end of the fade shows as a line. */
private val FadeStops = Array(9) { i ->
    val t = i / 8f
    t to Color.Black.copy(alpha = t * t * (3f - 2f * t))
}

/** The tone and the brightness a photo is printed with; null for a photo as it is. */
private fun print(slot: TemplateSlot): ColorFilter? {
    if (slot.tone == SlotTone.COLOUR && slot.light == 1f) return null
    val matrix = when (slot.tone) {
        SlotTone.COLOUR -> ColorMatrix()
        SlotTone.MONO -> ColorMatrix().apply { setToSaturation(0f) }
        SlotTone.SEPIA -> ColorMatrix(
            floatArrayOf(
                0.30f, 0.62f, 0.12f, 0f, 18f,
                0.26f, 0.55f, 0.11f, 0f, 9f,
                0.21f, 0.45f, 0.09f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
    for (row in 0..2) for (column in 0..4) matrix[row, column] *= slot.light
    return ColorFilter.colorMatrix(matrix)
}

/**
 * The layout on screen. [liveSlot] is left open so the camera surface below shows through, with a frame
 * around it; places without a photo show their number. The camera surface cannot be turned, so a tilted
 * slot stands upright while it is live and tilts once its photo is taken.
 */
@Composable
fun TemplateView(
    page: PhotoTemplate,
    photos: Map<Int, ImageBitmap>,
    modifier: Modifier = Modifier,
    liveSlot: Int? = null,
    edits: TemplateEdits = TemplateEdits(),
    notes: LayoutNotes = LayoutNotes(),
    stage: WordStage = WordStage.DRAFT,
    selected: PagePick? = null,
    guides: List<SnapGuide> = emptyList(),
) {
    val measurer = rememberTextMeasurer(cacheSize = 48)
    val ink = remember(measurer, notes, stage) { LayoutInk(measurer, notes, stage) }
    val behind = page.backdrop?.let { photos[it] ?: photos.values.firstOrNull() }
    val backdrop = remember(behind) { behind?.let(::blurred) }
    // Decorations and a blurred photo reach beyond the page.
    Canvas(modifier = modifier.clipToBounds()) {
        drawLayout(page, edits, ink, backdrop, liveSlot, photos::get)
        val unit = size.width / page.width
        for ((index, slot) in page.slots.withIndex()) {
            if (index == liveSlot) {
                atSlot(slot, SlotEdit.upright(slot, page), unit) {
                    drawPath(slotPath(slot, unit), RetroAccent, style = Stroke(width = 2.dp.toPx()))
                }
            } else if (index !in photos) {
                val move = edits.of(index).move
                val middle = Offset(slot.centerX + move.x, slot.centerY + move.y)
                // Something else lies on top of its middle.
                if (page.slotAt(middle.x / page.width, middle.y / page.height, edits) != index) continue
                val room = min(slot.width, slot.height) * unit * move.size
                val colours = emptyInk(page)
                drawCircle(colours.paper, room * 0.19f, middle * unit)
                drawCircle(colours.line, room * 0.19f, middle * unit, style = Stroke(1.dp.toPx()))
                val style = TextStyle(color = colours.number, fontFamily = AppFonts.engraved, fontSize = (room * 0.2f).toSp())
                val number = measurer.measure(engraved("${index + 1}", style), style, density = this)
                drawText(number, topLeft = middle * unit - Offset(number.size.width / 2f, number.size.height / 2f))
            }
        }
        drawPicked(page, edits, selected, unit)
        for (guide in guides) {
            val at = guide.position * unit
            val (start, end) = if (guide.vertical) Offset(at, 0f) to Offset(at, size.height) else Offset(0f, at) to Offset(size.width, at)
            // Dark below light, so the line shows on any photo.
            drawLine(Color.Black.copy(alpha = 0.5f), start, end, strokeWidth = 3.dp.toPx())
            drawLine(Color.White, start, end, strokeWidth = 1.2.dp.toPx())
        }
    }
}

private fun DrawScope.drawPicked(page: PhotoTemplate, edits: TemplateEdits, selected: PagePick?, unit: Float) {
    val thick = 2.5.dp.toPx()
    fun box(centerX: Float, centerY: Float, width: Int, height: Int, rotation: Float) = withTransform({
        translate(centerX * unit, centerY * unit)
        rotate(rotation, Offset.Zero)
    }) {
        val room = 5.dp.toPx()
        val area = Size(width * unit + 2f * room, height * unit + 2f * room)
        val corner = Offset(-area.width / 2f, -area.height / 2f)
        // The line about the equipment and the words have no edge of their own, so they get a double one.
        drawRect(Color.Black.copy(alpha = 0.35f), corner, area, style = Stroke(thick))
        drawRect(RetroAccent, corner, area, style = Stroke(thick * 0.6f))
    }
    when (selected) {
        null -> Unit
        is PagePick.Photo -> page.slots.getOrNull(selected.slot)?.let { slot ->
            val edit = edits.of(selected.slot)
            atSlot(slot, edit, unit) { drawPath(slotPath(slot, unit), RetroAccent, style = Stroke(width = thick / edit.move.size)) }
        }
        is PagePick.Words -> TemplatePage.words(page, edits)[selected.index]?.let { box(it.centerX, it.centerY, it.width, it.height, it.rotation) }
        PagePick.Info -> TemplatePage.info(page, edits)?.let { box(it.centerX, it.centerY, it.width, it.height, it.rotation) }
    }
}

/** Pixels per template unit in the saved picture of a [page]. */
fun outputScale(page: PhotoTemplate): Float = min(MOST_PER_UNIT, sqrt(OUTPUT_PIXELS / (page.width.toFloat() * page.height)))

/**
 * The finished picture in full quality. [photo] is asked for one photo after the other, together with the
 * size in pixels it is needed in, so never more than one has to be in memory. Slow; call it off the main thread.
 */
fun composeLayout(
    page: PhotoTemplate,
    edits: TemplateEdits,
    ink: LayoutInk,
    backdrop: ImageBitmap? = null,
    scale: Float = outputScale(page),
    photo: (slot: Int, width: Int, height: Int) -> ImageBitmap?,
): ImageBitmap {
    val width = (page.width * scale).roundToInt()
    val height = (page.height * scale).roundToInt()
    val picture = ImageBitmap(width, height)
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = Canvas(picture),
        size = Size(width.toFloat(), height.toFloat()),
    ) {
        drawLayout(page, edits, ink, backdrop, liveSlot = null) { index ->
            val slot = page.slots[index]
            val edit = edits.of(index)
            val large = scale * edit.move.size * edit.zoom
            photo(index, (slot.width * large).roundToInt(), (slot.height * large).roundToInt())
        }
    }
    return picture
}

private fun DrawScope.drawLayout(
    page: PhotoTemplate,
    edits: TemplateEdits,
    ink: LayoutInk,
    backdrop: ImageBitmap?,
    liveSlot: Int?,
    photo: (Int) -> ImageBitmap?,
) {
    val unit = size.width / page.width
    val live = liveSlot?.let(page.slots::getOrNull)
    val order = edits.drawOrder(page)
    val texts = TemplatePage.words(page, edits, liveSlot).values
    val writer = WordPainter(ink.measurer)
    val upright = live?.let { SlotEdit.upright(it, page) } ?: SlotEdit()

    fun DrawScope.shapes(front: Boolean, on: Int?, edit: SlotEdit = SlotEdit()) {
        val wanted = page.shapes.filter { it.front == front && it.on == on }
        if (wanted.isEmpty()) return
        val slot = on?.let(page.slots::get)
        withTransform({
            if (slot != null) {
                translate((slot.centerX + edit.move.x) * unit, (slot.centerY + edit.move.y) * unit)
                rotate(edit.move.turn, Offset.Zero)
                scale(edit.move.size, edit.move.size, Offset.Zero)
                translate(-slot.centerX * unit, -slot.centerY * unit)
            }
        }) { wanted.forEach { drawShape(it, unit) } }
    }

    fun DrawScope.words(on: Int?) = with(writer) { texts.filter { it.on == on }.forEach { words(it, ink.notes.credit, ink.stage, unit) } }

    val hole = Path()
    if (live != null) hole.addPath(slotPath(live, unit * upright.move.size), Offset(live.centerX + upright.move.x, live.centerY + upright.move.y) * unit)
    clipPath(hole, ClipOp.Difference) {
        drawPage(page, backdrop, unit)
        shapes(front = false, on = null)
        for (index in order) {
            if (index == liveSlot) continue
            val slot = page.slots[index]
            val edit = edits.of(index)
            shapes(front = false, on = index, edit)
            atSlot(slot, edit, unit) {
                slot.frame?.let { drawFrame(slot, it, unit) }
                drawPhoto(page, slot, edit, photo(index), unit)
            }
            shapes(front = true, on = index, edit)
            words(on = index)
        }
        if (live != null) {
            shapes(front = false, on = liveSlot, upright)
            atSlot(live, upright, unit) { live.frame?.let { drawFrame(live, it, unit) } }
        }
    }
    if (live != null) {
        if (live.blend != SlotBlend.COVER) clipPath(hole) {
            for (index in order.takeWhile { it != liveSlot }) {
                atSlot(page.slots[index], edits.of(index), unit) { photo(index)?.let { drawPhoto(page, page.slots[index], edits.of(index), it, unit, GHOST) } }
            }
        }
        shapes(front = true, on = liveSlot, upright)
        words(on = liveSlot)
    }
    shapes(front = true, on = null)
    words(on = null)
    TemplatePage.info(page, edits, liveSlot)?.let { with(InfoPainter(writer, ink.notes, it.fields)) { info(it, unit) } }
}

/** Draws with the middle of the [slot] as origin, turned and resized as designed and edited. */
private inline fun DrawScope.atSlot(slot: TemplateSlot, edit: SlotEdit, unit: Float, draw: DrawScope.() -> Unit) {
    withTransform({
        translate((slot.centerX + edit.move.x) * unit, (slot.centerY + edit.move.y) * unit)
        rotate(slot.rotation + edit.move.turn, Offset.Zero)
        scale(edit.move.size, edit.move.size, Offset.Zero)
    }) { draw() }
}

private fun DrawScope.drawPhoto(page: PhotoTemplate, slot: TemplateSlot, edit: SlotEdit, photo: ImageBitmap?, unit: Float, alpha: Float = 1f) {
    val path = slotPath(slot, unit)
    if (photo == null) {
        // Crossed through, the way a place for a picture is drawn on a layout sheet. On a double exposure the
        // second place lies on the first and must not hide it.
        val colours = emptyInk(page)
        drawPath(path, colours.paper, alpha = if (slot.blend == SlotBlend.COVER) 1f else 0.4f)
        val corner = Offset(slot.width * unit / 2f, slot.height * unit / 2f)
        clipPath(path) {
            drawLine(colours.line, -corner, corner, strokeWidth = 1.dp.toPx())
            drawLine(colours.line, Offset(corner.x, -corner.y), Offset(-corner.x, corner.y), strokeWidth = 1.dp.toPx())
        }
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
    val masked = fade != null || slot.feather > 0f
    val blend = when (slot.blend) {
        SlotBlend.COVER -> BlendMode.SrcOver
        SlotBlend.SCREEN -> BlendMode.Screen
        SlotBlend.MULTIPLY -> BlendMode.Multiply
    }
    clipPath(path) {
        if (masked) drawContext.canvas.saveLayer(Rect(-width / 2f, -height / 2f, width / 2f, height / 2f), Paint().apply { blendMode = blend })
        drawImage(
            image = photo,
            dstOffset = IntOffset(x, y),
            dstSize = IntSize(ceil(left + photo.width * scale).toInt() - x, ceil(top + photo.height * scale).toInt() - y),
            alpha = alpha,
            colorFilter = print(slot),
            blendMode = if (masked) BlendMode.SrcOver else blend,
            filterQuality = FilterQuality.Medium,
        )
        if (!masked) return@clipPath
        // Larger than the photo: a soft mask edge would leave its outermost pixels standing as a thin line.
        fun mask(brush: Brush) = drawRect(brush, topLeft = Offset(-width / 2f - 4f, -height / 2f - 4f), size = Size(width + 8f, height + 8f), blendMode = BlendMode.DstIn)
        if (fade != null) mask(Brush.linearGradient(colorStops = FadeStops, start = Offset(fade.startX * unit, fade.startY * unit), end = Offset(fade.endX * unit, fade.endY * unit)))
        if (slot.feather > 0f) {
            if (slot.form == TemplateForm.RECT) {
                fun ramp(from: Float, to: Float): Array<Pair<Float, Color>> {
                    val start = if (from > 0f) FadeStops.map { (t, c) -> t * from to c } else listOf(0f to Color.Black)
                    val end = if (to > 0f) FadeStops.reversed().map { (t, c) -> 1f - t * to to c } else listOf(1f to Color.Black)
                    return (start + end).toTypedArray()
                }
                val soft = TemplateGeometry.softEdge(page, slot, edit)
                mask(Brush.horizontalGradient(*ramp(soft.left / slot.width, soft.right / slot.width), startX = -width / 2f, endX = width / 2f))
                mask(Brush.verticalGradient(*ramp(soft.top / slot.height, soft.bottom / slot.height), startY = -height / 2f, endY = height / 2f))
            } else {
                val stops = (listOf(0f to Color.Black) + FadeStops.reversed().map { (t, c) -> 1f - t * slot.feather to c }).toTypedArray()
                withTransform({ scale(width / height, 1f, Offset.Zero) }) {
                    val edge = height / 2f + 4f
                    drawRect(Brush.radialGradient(*stops, center = Offset.Zero, radius = height / 2f), Offset(-edge, -edge), Size(edge * 2f, edge * 2f), blendMode = BlendMode.DstIn)
                }
            }
        }
        drawContext.canvas.restore()
    }
}

private fun DrawScope.drawFrame(slot: TemplateSlot, frame: SlotFrame, unit: Float) {
    val form = frame.form ?: slot.form
    val paper = when {
        form == TemplateForm.RECT -> Path().apply {
            val area = Rect(
                left = -(slot.width / 2f + frame.side) * unit,
                top = -(slot.height / 2f + frame.top) * unit,
                right = (slot.width / 2f + frame.side) * unit,
                bottom = (slot.height / 2f + frame.bottom) * unit,
            )
            addRoundRect(RoundRect(area, CornerRadius(frame.corner * unit)))
        }
        // Its own outline lies around photo and border together, whose middle is not the one of the photo.
        frame.form != null -> Path().apply {
            val outline = TemplateGeometry.outline(form, slot.width + 2f * frame.side, slot.height + frame.top.toFloat() + frame.bottom)
            addPath(outlinePath(outline, unit), Offset(0f, (frame.bottom - frame.top) / 2f * unit))
        }
        else -> outlinePath(TemplateGeometry.outline(form, slot.width.toFloat(), slot.height.toFloat(), slot.points, frame.side.toFloat()), unit)
    }
    if (frame.shadow) drawShadow(paper, unit)
    drawPath(paper, paint(frame.color))
}

/** Three thin layers look like one soft edge. */
private fun DrawScope.drawShadow(path: Path, unit: Float) {
    for (step in 1..3) withTransform({ translate(3f * step * unit, 5f * step * unit) }) { drawPath(path, Color.Black.copy(alpha = 0.07f)) }
}

private fun DrawScope.drawShape(shape: TemplateShape, unit: Float) {
    val color = paint(shape.color)
    val width = shape.width * unit
    val height = shape.height * unit
    val style = if (shape.line > 0) Stroke(shape.line * unit, cap = StrokeCap.Round, join = StrokeJoin.Round) else Fill
    val path = when (shape.form) {
        TemplateForm.RECT -> Path().apply { addRoundRect(RoundRect(Rect(-width / 2f, -height / 2f, width / 2f, height / 2f), CornerRadius(shape.corner * unit))) }
        TemplateForm.BARCODE -> Path().apply {
            for ((from, wide) in TemplateGeometry.bars()) addRect(Rect(Offset((from - 0.5f) * width, -height / 2f), Size(wide * width, height)))
        }
        else -> outlinePath(TemplateGeometry.outline(shape.form, shape.width.toFloat(), shape.height.toFloat()), unit, closed = !shape.form.open)
    }
    for (i in 0 until shape.count) {
        withTransform({
            translate(
                (shape.x + i * shape.stepX + shape.width / 2f) * unit,
                (shape.y + i * shape.stepY + shape.height / 2f) * unit,
            )
            rotate(shape.rotation, Offset.Zero)
        }) {
            if (shape.shadow) drawShadow(path, unit)
            if (shape.soft) {
                val light = Brush.radialGradient(listOf(color.copy(alpha = shape.alpha), color.copy(alpha = shape.alpha * 0.45f), color.copy(alpha = 0f)), center = Offset.Zero, radius = height / 2f)
                withTransform({ scale(width / height, 1f, Offset.Zero) }) { drawRect(light, Offset(-height / 2f, -height / 2f), Size(height, height)) }
            } else {
                drawPath(path, color.copy(alpha = shape.alpha), style = style)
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

private fun outlinePath(outline: FloatArray, unit: Float, closed: Boolean = true): Path = Path().apply {
    moveTo(outline[0] * unit, outline[1] * unit)
    for (i in 2 until outline.size step 2) lineTo(outline[i] * unit, outline[i + 1] * unit)
    if (closed) close()
}
