package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.TemplateAlign
import com.retrocam.app.template.TemplateFont
import com.retrocam.app.template.TemplateShape
import com.retrocam.app.template.TemplateSlot
import com.retrocam.app.template.TemplateText
import com.retrocam.app.ui.theme.RetroAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/*
 * One drawing routine for the layout behind the live camera, the thumbnails in the sheet, and the saved
 * picture, so what is seen while shooting is what is saved.
 */

/** Pixels per template unit in the saved picture: a 1080 wide template becomes 2160 pixels wide. */
const val TEMPLATE_OUTPUT_SCALE = 2

private val EmptySlot = Color(0xFF8E8E88)

/**
 * The layout on screen. [liveSlot] is left open so the camera surface below shows through, with a frame
 * around it; slots without a photo show their number.
 */
@Composable
fun TemplateView(
    template: PhotoTemplate,
    photos: Map<Int, ImageBitmap>,
    modifier: Modifier = Modifier,
    liveSlot: Int? = null,
) {
    val measurer = rememberTextMeasurer(cacheSize = 32)
    Canvas(modifier = modifier) {
        drawTemplate(template, photos, measurer, templateDate(), liveSlot)
        for ((index, slot) in template.slots.withIndex()) {
            if (index == liveSlot) {
                drawPath(slotPath(slot, template), RetroAmber, style = Stroke(width = 2.dp.toPx()))
            } else if (index !in photos) {
                val area = slotRect(slot, template)
                val style = TextStyle(color = Color.White, fontSize = (area.minDimension * 0.34f).toSp())
                val number = measurer.measure("${index + 1}", style, density = this)
                drawText(
                    number,
                    topLeft = area.center - Offset(number.size.width / 2f, number.size.height / 2f),
                )
            }
        }
    }
}

/** The finished picture in full quality. Slow; call it off the main thread. */
fun composeTemplate(template: PhotoTemplate, photos: Map<Int, ImageBitmap>, measurer: TextMeasurer): ImageBitmap {
    val width = template.width * TEMPLATE_OUTPUT_SCALE
    val height = template.height * TEMPLATE_OUTPUT_SCALE
    val picture = ImageBitmap(width, height)
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = Canvas(picture),
        size = Size(width.toFloat(), height.toFloat()),
    ) { drawTemplate(template, photos, measurer, templateDate(), liveSlot = null) }
    return picture
}

internal fun templateDate(): String = SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date())

private fun DrawScope.drawTemplate(
    template: PhotoTemplate,
    photos: Map<Int, ImageBitmap>,
    measurer: TextMeasurer,
    date: String,
    liveSlot: Int?,
) {
    val hole = Path()
    liveSlot?.let(template.slots::getOrNull)?.let { hole.addPath(slotPath(it, template)) }
    clipPath(hole, ClipOp.Difference) {
        drawRect(color(template.background))
        template.shapes.filterNot { it.front }.forEach { drawShape(it, template) }
    }
    for ((index, slot) in template.slots.withIndex()) {
        if (index == liveSlot) continue
        val path = slotPath(slot, template)
        val photo = photos[index]
        if (photo == null) {
            drawPath(path, EmptySlot)
        } else {
            val area = slotRect(slot, template)
            val left = area.left.roundToInt()
            val top = area.top.roundToInt()
            clipPath(path) {
                drawImage(
                    image = photo,
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(area.right.roundToInt() - left, area.bottom.roundToInt() - top),
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
    }
    template.shapes.filter { it.front }.forEach { drawShape(it, template) }
    template.texts.forEach { drawLabel(it, template, measurer, date) }
}

private fun DrawScope.drawShape(shape: TemplateShape, template: PhotoTemplate) {
    val unit = size.width / template.width
    val radius = CornerRadius(shape.corner * unit, shape.corner * unit)
    for (i in 0 until shape.count) {
        drawRoundRect(
            color = color(shape.color).copy(alpha = shape.alpha),
            topLeft = Offset((shape.x + i * shape.stepX) * unit, (shape.y + i * shape.stepY) * unit),
            size = Size(shape.width * unit, shape.height * unit),
            cornerRadius = radius,
        )
    }
}

private fun DrawScope.drawLabel(label: TemplateText, template: PhotoTemplate, measurer: TextMeasurer, date: String) {
    val unit = size.width / template.width
    val style = TextStyle(
        color = color(label.color),
        // Through pixels, so the phone's font size setting cannot change the picture.
        fontSize = (label.size * unit).toSp(),
        fontWeight = if (label.bold) FontWeight.Bold else FontWeight.Normal,
        fontFamily = when (label.font) {
            TemplateFont.SANS -> FontFamily.SansSerif
            TemplateFont.SERIF -> FontFamily.Serif
            TemplateFont.MONO -> FontFamily.Monospace
            TemplateFont.HAND -> FontFamily.Cursive
        },
    )
    fun measure(style: TextStyle) = measurer.measure(
        text = label.text.replace(TemplateText.DATE, date),
        style = style,
        softWrap = false,
        maxLines = 1,
        density = this,
    )
    val room = label.roomIn(template.width) * unit
    val natural = measure(style)
    // Words typed by the user may be longer than the designed ones; they get smaller instead of cut off.
    val text = if (natural.size.width > room) {
        measure(style.copy(fontSize = (label.size * unit * room / natural.size.width).toSp()))
    } else {
        natural
    }
    val x = label.x * unit - if (label.align == TemplateAlign.CENTER) text.size.width / 2f else 0f
    drawText(text, topLeft = Offset(x, label.y * unit))
}

private fun DrawScope.slotRect(slot: TemplateSlot, template: PhotoTemplate): Rect {
    val unit = size.width / template.width
    return Rect(slot.x * unit, slot.y * unit, (slot.x + slot.width) * unit, (slot.y + slot.height) * unit)
}

private fun DrawScope.slotPath(slot: TemplateSlot, template: PhotoTemplate): Path {
    val radius = slot.corner * size.width / template.width
    return Path().apply { addRoundRect(RoundRect(slotRect(slot, template), CornerRadius(radius, radius))) }
}

private fun color(hex: String): Color = HexColorParser.parseOrDefault(hex).let { Color(it.r, it.g, it.b) }
