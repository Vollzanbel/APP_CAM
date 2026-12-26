package com.retrocam.app.ui.layout

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.drawText
import com.retrocam.app.template.InfoField
import com.retrocam.app.template.InfoStyle
import com.retrocam.app.template.TemplateGeometry
import com.retrocam.app.template.TemplateInfo
import com.retrocam.app.template.TemplatePage
import com.retrocam.app.template.TextFont
import com.retrocam.app.template.TextSide
import com.retrocam.app.ui.drawCamera
import com.retrocam.app.ui.drawFilm
import com.retrocam.app.ui.drawLens
import kotlin.math.max
import kotlin.math.min

/**
 * Writes the names of the camera, the lens, and the film in one of the styles of [InfoStyle]. Everything is
 * measured in template units from the middle of the box, and gets smaller until it fits.
 */
internal class InfoPainter(private val words: WordPainter, private val notes: LayoutNotes, private val fields: Set<InfoField>) {

    private class Part(val field: InfoField, val text: String)

    /** One line of words, whose length is known before it is drawn. */
    private inner class Line(text: String, font: TextFont, private val spacing: Float = 0f) {
        private val layout = words.line(text, font, spacing)
        private val length = (layout.size.width / WordPainter.EM - spacing).coerceAtLeast(0.01f)

        fun width(size: Float): Float = length * size

        /** The largest size up to [most] at which the line is not longer than [room]. */
        fun fit(room: Float, most: Float): Float = min(most, room / length)

        /** [align] is the part of the line that lies left of [x]; [y] is its middle. */
        fun DrawScope.put(x: Float, y: Float, size: Float, color: Color, align: Float = 0f) = withTransform({
            translate(x - width(size) * align, y)
            scale(size / WordPainter.EM, size / WordPainter.EM, Offset.Zero)
        }) { drawText(layout, color = color, topLeft = Offset(0f, -layout.size.height / 2f)) }
    }

    private fun DrawScope.write(line: Line, x: Float, y: Float, size: Float, color: Color, align: Float = 0f) = with(line) { put(x, y, size, color, align) }

    fun DrawScope.info(info: TemplateInfo, unit: Float) {
        val parts = InfoField.entries.filter { it in fields }.mapNotNull { field -> notes.credit.of(field)?.let { Part(field, it) } }
        if (parts.isEmpty() && (info.style != InfoStyle.PALETTE || notes.palette.isEmpty())) return
        val w = info.width.toFloat()
        val h = info.height.toFloat()
        val ink = paint(info.color)
        val align = when (info.align) {
            TextSide.LEFT -> 0f
            TextSide.CENTER -> 0.5f
            TextSide.RIGHT -> 1f
        }
        withTransform({
            translate(info.centerX * unit, info.centerY * unit)
            rotate(info.rotation, Offset.Zero)
            scale(unit, unit, Offset.Zero)
        }) {
            when (info.style) {
                InfoStyle.LINE -> line(parts, w, h, ink, align)
                InfoStyle.STACK -> stack(parts, w, h, ink, align)
                InfoStyle.COLUMNS -> columns(parts, w, h, ink, align)
                InfoStyle.BAR -> bar(parts, w, h, ink)
                InfoStyle.PICTURES -> pictures(parts, w, h, ink, align)
                InfoStyle.PALETTE -> palette(parts, w, h, ink, align)
                InfoStyle.MUSEUM -> museum(parts, w, h, align)
                InfoStyle.STAMP -> stamp(parts, w, h, ink, align)
                InfoStyle.TAPE -> tape(parts, w, h, info.color, align)
                InfoStyle.EDGE -> edge(parts, w, h, if (TemplatePage.contrast(info.color, FILM_BASE) >= 4.0) ink else paint(EDGE_PRINT))
                InfoStyle.RECEIPT -> receipt(parts, w, h, ink)
            }
        }
    }

    /** Engraved capitals in a row. When they get too small, the camera moves up to a row of its own. */
    private fun DrawScope.line(parts: List<Part>, w: Float, h: Float, ink: Color, align: Float) {
        fun row(of: List<Part>) = Line(of.joinToString("  \u00b7  ") { it.text }.uppercase(), TextFont.ENGRAVED, 0.1f)
        val (names, numbers) = parts.partition { it.field !in NUMBERS }
        var rows = listOf(names, numbers).filter { it.isNotEmpty() }
        fun most(count: Int) = h * if (count == 1) 0.56f else 0.88f / (count * 1.3f)
        if (rows.size == 1 && rows[0].size > 1 && row(rows[0]).fit(w, most(1)) < most(1) * 0.6f) rows = listOf(rows[0].take(1), rows[0].drop(1))
        val lines = rows.map(::row)
        val size = lines.minOf { it.fit(w, most(lines.size)) }
        lines.forEachIndexed { i, line ->
            write(line, w * (align - 0.5f), (i - (lines.size - 1) / 2f) * size * 1.42f, size, ink.copy(alpha = ink.alpha * if (i == 0) 1f else 0.62f), align)
        }
    }

    /** The camera large, everything else small below it. */
    private fun DrawScope.stack(parts: List<Part>, w: Float, h: Float, ink: Color, align: Float) {
        val x = w * (align - 0.5f)
        val head = Line(parts.first().text, TextFont.PLAIN)
        val rest = parts.drop(1)
        if (rest.isEmpty()) return write(head, x, 0f, head.fit(w, h * 0.42f), ink, align)
        val rows = inRows(rest, TextFont.PLAIN)
        // As high as two rows, and the third one below them.
        val two = h / (1f + 0.35f * (rows.size - 1))
        write(head, x, -h / 2f + two * 0.3f, head.fit(w, two * 0.42f), ink, align)
        val size = rows.minOf { it.fit(w, two * 0.29f) }
        rows.forEachIndexed { i, row -> write(row, x, -h / 2f + two * (0.75f + 0.35f * i), size, ink.copy(alpha = ink.alpha * 0.62f), align) }
    }

    /** Names in one row and numbers in the next, because together they get too long. */
    private fun inRows(parts: List<Part>, font: TextFont, spacing: Float = 0f, between: String = "  \u00b7  "): List<Line> {
        val (numbers, names) = parts.partition { it.field in NUMBERS }
        return listOf(names, numbers).filter { it.isNotEmpty() }.map { row -> Line(row.joinToString(between) { if (spacing > 0f) it.text.uppercase() else it.text }, font, spacing) }
    }

    /** A small heading over every name, with hairlines between them. */
    private fun DrawScope.columns(parts: List<Part>, w: Float, h: Float, ink: Color, align: Float) {
        // Four in a row would have to be tiny, because what the camera was set to is long.
        val rows = parts.chunked(if (parts.size == 4) 2 else 3)
        val height = h / rows.size
        val most = rows.maxOf { it.size }
        val gap = min(w / most * 0.12f, height * 0.3f)
        val values = rows.map { row -> row.map { Line(it.text, TextFont.NARROW) } }
        // Without a line on its left, the first column needs no room there.
        fun gaps(i: Int) = gap * if (align == 0.5f || i in 1 until most - 1) 2f else 1f
        fun size(columns: List<Float>) = values.minOf { row -> row.indices.minOf { row[it].fit(columns[it] - gaps(it), height * 0.38f) } }
        // Alike as long as everything fits; otherwise the longest name gets the widest column.
        val alike = List(most) { w / most }
        val longest = List(most) { i -> values.maxOf { it.getOrNull(i)?.width(1f) ?: 0f } }
        val spare = w - (0 until most).sumOf { gaps(it).toDouble() }.toFloat()
        val own = List(most) { longest[it] / longest.sum() * spare + gaps(it) }
        val columns = if (size(alike) >= min(size(own), height * 0.36f)) alike else own
        val size = size(columns)
        val label = min(size * 0.64f, height * 0.22f)
        rows.forEachIndexed { r, row ->
            val y = (r - (rows.size - 1) / 2f) * height
            val start = if (align == 0.5f) -columns.take(row.size).sum() / 2f else -w / 2f
            row.forEachIndexed { i, part ->
                val left = start + columns.take(i).sum()
                if (i > 0) drawLine(ink.copy(alpha = ink.alpha * 0.28f), Offset(left, y - height * 0.36f), Offset(left, y + height * 0.36f), 1.6f)
                val x = if (align == 0.5f) left + columns[i] / 2f else left + if (i == 0) 0f else gap
                val anchor = if (align == 0.5f) 0.5f else 0f
                write(Line(part.field.label.uppercase(), TextFont.ENGRAVED, 0.14f), x, y - size * 0.62f, label, ink.copy(alpha = ink.alpha * 0.58f), anchor)
                write(values[r][i], x, y + size * 0.42f, size, ink, anchor)
            }
        }
    }

    /** The camera at the left edge, the film at the right one, a hairline before it. */
    private fun DrawScope.bar(parts: List<Part>, w: Float, h: Float, ink: Color) {
        fun of(vararg wanted: InfoField) = wanted.firstNotNullOfOrNull { field -> parts.firstOrNull { it.field == field } }
        val leftHead = of(InfoField.CAMERA) ?: parts.first()
        val rightHead = of(InfoField.FILM, InfoField.COMBO, InfoField.EXPOSURE, InfoField.DATE).takeIf { it !== leftHead }
        val left = parts.filter { it !== leftHead && it !== rightHead && it.field in setOf(InfoField.LENS, InfoField.COMBO) }
        val right = parts.filter { it !== leftHead && it !== rightHead && it !in left }

        /** Two rows, the lower one small; returns how wide they are. */
        fun DrawScope.block(head: Part, below: List<Part>, room: Float, x: (Float) -> Float): Float {
            val top = Line(head.text, TextFont.PLAIN)
            val bottom = below.takeIf { it.isNotEmpty() }?.let { rest -> Line(rest.joinToString("  \u00b7  ") { it.text }, TextFont.PLAIN) }
            val topSize = top.fit(room, h * 0.36f)
            val bottomSize = bottom?.fit(room, h * 0.28f) ?: 0f
            val width = max(top.width(topSize), bottom?.width(bottomSize) ?: 0f)
            val at = x(width)
            write(top, at, if (bottom == null) 0f else -h * 0.18f, topSize, ink)
            if (bottom != null) write(bottom, at, h * 0.24f, bottomSize, ink.copy(alpha = ink.alpha * 0.6f))
            return width
        }
        block(leftHead, left, w * if (rightHead == null) 1f else 0.5f) { -w / 2f }
        if (rightHead == null) return
        val width = block(rightHead, right, w * 0.4f) { w / 2f - it }
        val x = w / 2f - width - h * 0.2f
        drawLine(ink.copy(alpha = ink.alpha * 0.35f), Offset(x, -h * 0.36f), Offset(x, h * 0.4f), 2f)
    }

    /** The equipment as the app draws it, each with its name. */
    private fun DrawScope.pictures(parts: List<Part>, w: Float, h: Float, ink: Color, align: Float) {
        class Shown(val part: Part, val draw: DrawScope.() -> Unit)
        val shown = parts.mapNotNull { part ->
            when (part.field) {
                InfoField.CAMERA -> notes.camera?.let { Shown(part) { drawCamera(it) } }
                InfoField.LENS -> notes.lens?.let { Shown(part) { drawLens(it) } }
                InfoField.FILM -> notes.film?.let { Shown(part) { drawFilm(it) } }
                else -> null
            }
        }
        val rest = parts.filter { part -> shown.none { it.part === part } }
        if (shown.isEmpty()) return line(rest, w, h * 0.3f, ink, align)
        // Everything without a picture stands below in rows of its own.
        val rows = inRows(rest, TextFont.PLAIN)
        val line = h / InfoStyle.PICTURES.tall(fields.size)
        val step = line * 0.8f
        val room = h - rows.size * step
        val high = room * 0.68f
        val wide = min(high * 36f / 26f, w / shown.size * 0.86f)
        val column = min(w / shown.size, wide * 1.35f)
        val start = (w - column * shown.size) * align - w / 2f
        val names = shown.map { Line(it.part.text, TextFont.NARROW) }
        val size = names.minOf { it.fit(column * 0.94f, room * 0.15f) }
        shown.forEachIndexed { i, one ->
            val x = start + (i + 0.5f) * column
            val left = x - wide / 2f
            val top = -h / 2f
            inset(left, top, this.size.width - left - wide, this.size.height - top - high) { one.draw(this) }
            write(names[i], x, top + high + room * 0.12f, size, ink, 0.5f)
        }
        val small = rows.minOfOrNull { it.fit(w, line * 0.52f) } ?: return
        rows.forEachIndexed { i, row -> write(row, w * (align - 0.5f), room - h / 2f + (i + 0.5f) * step, small, ink.copy(alpha = ink.alpha * 0.62f), align) }
    }

    /** Five colours of the photo as paint chips with their codes. */
    private fun DrawScope.palette(parts: List<Part>, w: Float, h: Float, ink: Color, align: Float) {
        val colours = notes.palette.ifEmpty { return line(parts, w, h * 0.34f, ink, align) }
        val one = h / InfoStyle.PALETTE.tall(fields.size) * InfoStyle.PALETTE.tall()
        val gap = one * 0.05f
        val chip = (w - gap * (colours.size - 1)) / colours.size
        val high = if (parts.isEmpty()) h * 0.78f else one * 0.52f
        val codes = colours.map { Line("#%06X".format(it.toArgb() and 0xFFFFFF), TextFont.MONO) }
        val size = codes.minOf { it.fit(chip * 0.96f, one * 0.1f) }
        colours.forEachIndexed { i, colour ->
            val x = -w / 2f + i * (chip + gap)
            drawRect(colour, Offset(x, -h / 2f), Size(chip, high))
            drawRect(ink.copy(alpha = ink.alpha * 0.16f), Offset(x, -h / 2f), Size(chip, high), style = Stroke(1.2f))
            write(codes[i], x, -h / 2f + high + one * 0.09f, size, ink.copy(alpha = ink.alpha * 0.62f))
        }
        val left = h - one * 0.72f
        if (parts.isNotEmpty()) withTransform({ translate(0f, (h - left) / 2f + one * 0.01f) }) { line(parts, w, left * 1.07f, ink, align) }
    }

    /** The little card beside a picture on the wall of a museum. */
    private fun DrawScope.museum(parts: List<Part>, w: Float, h: Float, align: Float) {
        val ink = Color(0xFF23201C)
        val (numbers, names) = parts.partition { it.field in NUMBERS }
        val head = names.firstOrNull() ?: numbers.first()
        val rows = listOfNotNull(
            Line(head.text, TextFont.SERIF) to 0.25f,
            names.drop(1).takeIf { it.isNotEmpty() }?.let { rest -> Line(rest.joinToString(", ") { it.text }, TextFont.ITALIC) to 0.19f },
            numbers.filter { it !== head }.takeIf { it.isNotEmpty() }?.let { rest -> Line(rest.joinToString(", ") { it.text }, TextFont.SERIF) to 0.145f },
        )
        val side = h * 0.14f
        val shrink = rows.minOf { (line, size) -> line.fit(w - 2f * side, size * h) / (size * h) }
        val wide = rows.maxOf { (line, size) -> line.width(size * h * shrink) } + 2f * side
        val high = rows.sumOf { (_, size) -> size * h * shrink * 1.32 }.toFloat() + side * 1.5f
        val left = (w - wide) * align - w / 2f
        softShadow(Size(wide, high), Offset(left, -high / 2f), h * 0.05f)
        drawRect(Color(0xFFFDFCF8), Offset(left, -high / 2f), Size(wide, high))
        var y = -high / 2f + side * 0.75f
        for ((line, size) in rows) {
            val tall = size * h * shrink * 1.32f
            write(line, left + side, y + tall / 2f, size * h * shrink, ink.copy(alpha = if (size < 0.15f) 0.7f else 1f))
            y += tall
        }
    }

    /** A rubber stamp with too little ink here and there. */
    private fun DrawScope.stamp(parts: List<Part>, w: Float, h: Float, ink: Color, align: Float) {
        val head = Line(parts.first().text.uppercase(), TextFont.POSTER, 0.03f)
        val rest = parts.drop(1)
        val above = rest.firstOrNull { it.field == InfoField.FILM } ?: rest.firstOrNull()
        val top = listOfNotNull(above).let { inRows(it, TextFont.ENGRAVED, 0.12f, " \u00b7 ") }
        val below = inRows(rest.filter { it !== above }, TextFont.ENGRAVED, 0.12f, " \u00b7 ")
        val small = top + below
        // The part of the box that a stamp with three rows takes.
        val one = h / InfoStyle.STAMP.tall(fields.size) * InfoStyle.STAMP.tall()
        val side = one * 0.16f
        val room = w - 2f * side
        val headSize = head.fit(room, one * if (rest.isEmpty()) 0.46f else 0.34f)
        val smallSize = small.minOfOrNull { it.fit(room, one * 0.13f) } ?: 0f
        val wide = max(head.width(headSize), small.maxOfOrNull { it.width(smallSize) } ?: 0f) + 2f * side
        val high = headSize * 1.1f + small.size * smallSize * 1.75f + side * 1.5f
        val x = (w - wide) * align + wide / 2f - w / 2f
        withTransform({
            translate(x, 0f)
            rotate(-4f, Offset.Zero)
        }) {
            drawContext.canvas.saveLayer(Rect(-wide, -high, wide, high), Paint())
            for ((inwards, thick) in listOf(0f to one * 0.028f, one * 0.05f to one * 0.011f)) {
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(-wide / 2f + inwards, -high / 2f + inwards),
                    size = Size(wide - 2f * inwards, high - 2f * inwards),
                    cornerRadius = CornerRadius(one * 0.07f - inwards * 0.6f),
                    style = Stroke(thick),
                )
            }
            val middle = (top.size - below.size) * smallSize * 0.875f
            write(head, 0f, middle, headSize, ink, 0.5f)
            for (row in top) write(row, 0f, middle - headSize * 0.55f - smallSize * 0.95f, smallSize, ink, 0.5f)
            below.forEachIndexed { i, row -> write(row, 0f, middle + headSize * 0.55f + smallSize * (0.95f + 1.75f * i), smallSize, ink, 0.5f) }
            for (i in 0 until 220) {
                val at = Offset((TemplateGeometry.noise(i, 41) - 0.5f) * wide, (TemplateGeometry.noise(i, 42) - 0.5f) * high)
                val size = TemplateGeometry.noise(i, 43)
                drawCircle(Color.Black.copy(alpha = 0.35f + 0.5f * TemplateGeometry.noise(i, 44)), one * (0.003f + 0.012f * size * size), at, blendMode = BlendMode.DstOut)
            }
            // One corner was pressed down less than the others.
            val pale = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), Offset(wide * 0.42f, high * 0.34f), wide * 0.36f)
            drawRect(pale, Offset(-wide, -high), Size(wide * 2f, high * 2f), blendMode = BlendMode.DstOut)
            drawContext.canvas.restore()
        }
    }

    /** Strips from a label maker, with letters pressed into the plastic. */
    private fun DrawScope.tape(parts: List<Part>, w: Float, h: Float, color: String, align: Float) {
        val strip = paint(color)
        val ink = paint(TemplatePage.inkOn(color))
        val lines = parts.map { Line(it.text.uppercase(), TextFont.ENGRAVED, 0.16f) }
        val all = lines.map { it.width(1f) }
        // Beside each other or in a stack, whichever leaves more room for the letters.
        val rowHigh = h * 0.7f
        val rowSize = min(rowHigh * 0.56f, (w - ((lines.size - 1) * 0.22f + 0.84f * lines.size) * rowHigh) / all.sum())
        val stackHigh = h / (lines.size * 1.16f)
        val stackSize = min(stackHigh * 0.56f, (w - 0.84f * stackHigh) / all.max())
        val inRow = rowSize >= stackSize
        val high = if (inRow) rowHigh else stackHigh
        val gap = high * 0.22f
        val pad = high * 0.42f
        val size = max(rowSize, stackSize)
        val tall = size / 0.56f
        val widths = lines.map { it.width(size) + 2f * pad }
        var x = if (inRow) (w - widths.sum() - (lines.size - 1) * gap) * align - w / 2f else 0f
        lines.forEachIndexed { i, line ->
            val left = if (inRow) x else (w - widths[i]) * align - w / 2f
            val y = if (inRow) 0f else (i - (lines.size - 1) / 2f) * high * 1.16f
            withTransform({
                translate(left + widths[i] / 2f, y)
                rotate(if (inRow) 0f else (TemplateGeometry.noise(i, 51) - 0.5f) * 1.6f, Offset.Zero)
            }) {
                val corner = Offset(-widths[i] / 2f, -tall / 2f)
                val body = Size(widths[i], tall)
                softShadow(body, corner, tall * 0.07f)
                drawRect(strip, corner, body)
                drawRect(
                    Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.16f to Color.Transparent, 0.8f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.22f), startY = -tall / 2f, endY = tall / 2f),
                    corner, body,
                )
                // The plastic turns pale around every letter.
                for ((dx, dy) in listOf(-0.035f to 0f, 0.035f to 0f, 0f to 0.045f)) write(line, dx * size, dy * size, size, ink.copy(alpha = 0.4f), 0.5f)
                write(line, 0f, 0f, size, ink, 0.5f)
            }
            x += widths[i] + gap
        }
    }

    /** The rim of a film with the print that only shows after developing. */
    private fun DrawScope.edge(parts: List<Part>, w: Float, h: Float, ink: Color) {
        // Names above the holes, and numbers below them where there are any.
        val (settings, equipment) = parts.partition { it.field in NUMBERS }
        val prints = listOf(equipment, settings).filter { it.isNotEmpty() }
        val one = if (prints.size == 1) h else h / 1.42f
        val top = -h / 2f
        val count = (w / (one * 0.52f)).toInt()
        val film = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(-w / 2f, top, w / 2f, h / 2f))
            for (i in 0 until count) {
                val x = (i - (count - 1) / 2f) * w / count
                addRoundRect(RoundRect(Rect(x - one * 0.13f, top + one * 0.56f, x + one * 0.13f, top + one * 0.90f), CornerRadius(one * 0.055f)))
            }
        }
        drawPath(film, paint(FILM_BASE))
        val numbers = listOf("24", "24A", "25", "25A", "26", "26A")
        val room = w * 0.94f

        class Print(val mark: Line, val name: Line) {
            val long = mark.width(1f) + name.width(1f) + 1.9f
        }
        val rows = prints.map { print -> print.map { Print(Line(numbers[parts.indexOf(it) % numbers.size], TextFont.ENGRAVED, 0.08f), Line(it.text.uppercase(), TextFont.ENGRAVED, 0.12f)) } }
        fun long(row: List<Print>) = row.sumOf { it.long.toDouble() }.toFloat()
        val size = rows.minOf { min(one * 0.27f, room / long(it)) }
        rows.forEachIndexed { r, row ->
            val y = top + one * if (r == 0) 0.27f else 1.16f
            val free = (room - long(row) * size) / row.size
            var x = -room / 2f + free / 2f
            for (print in row) {
                val arrow = Path().apply {
                    moveTo(x, y - size * 0.26f)
                    lineTo(x + size * 0.42f, y)
                    lineTo(x, y + size * 0.26f)
                    close()
                }
                drawPath(arrow, ink)
                write(print.mark, x + size * 0.6f, y, size, ink)
                write(print.name, x + size * 1.35f + print.mark.width(size), y, size, ink)
                x += print.long * size + free
            }
        }
    }

    /** One row for each name, with dots leading from the left to the right. */
    private fun DrawScope.receipt(parts: List<Part>, w: Float, h: Float, ink: Color) {
        val labels = parts.map { Line(it.field.label.uppercase(), TextFont.MONO) }
        val values = parts.map { Line(it.text.uppercase(), TextFont.MONO) }
        val row = h / max(fields.size, InfoField.USUAL.size)
        // Two letters of room are the least that dots need.
        val size = parts.indices.minOf { min(row * 0.62f, w / (labels[it].width(1f) + values[it].width(1f) + 2f)) }
        for (i in parts.indices) {
            val y = (i - (parts.size - 1) / 2f) * row
            write(labels[i], -w / 2f, y, size, ink)
            write(values[i], w / 2f, y, size, ink, 1f)
            var x = -w / 2f + labels[i].width(size) + size * 0.6f
            while (x < w / 2f - values[i].width(size) - size * 0.4f) {
                drawCircle(ink.copy(alpha = ink.alpha * 0.55f), size * 0.045f, Offset(x, y + size * 0.24f))
                x += size * 0.42f
            }
        }
    }

    private companion object {
        val NUMBERS = setOf(InfoField.EXPOSURE, InfoField.DATE)
        const val FILM_BASE = "#15110E"
        const val EDGE_PRINT = "#E8A33D"
    }
}

/** Three thin layers look like one soft edge. */
internal fun DrawScope.softShadow(size: Size, at: Offset, depth: Float) {
    for (step in 1..3) drawRect(Color.Black.copy(alpha = 0.07f), at + Offset(depth * 0.35f * step, depth * 0.6f * step), size)
}
