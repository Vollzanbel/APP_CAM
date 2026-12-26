package com.retrocam.app.ui.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retrocam.app.template.LayoutCredit
import com.retrocam.app.template.TemplateText
import com.retrocam.app.template.TextFont
import com.retrocam.app.template.TextSide
import com.retrocam.app.ui.kit.engraved
import java.util.Locale
import kotlin.math.min

/**
 * Sets the words of a layout. They are measured once in letters of [EM] pixels and then drawn larger or
 * smaller, so a line breaks at the same place in a thumbnail, on the screen, and in the saved picture.
 */
internal class WordPainter(private val measurer: TextMeasurer) {

    /** One line in letters of [EM] pixels. */
    fun line(text: String, font: TextFont, spacing: Float = 0f): TextLayoutResult = measure(text, style(font, spacing, TextAlign.Left), maxLines = 1)

    fun DrawScope.words(text: TemplateText, credit: LayoutCredit, stage: WordStage, unit: Float) {
        val hint = text.hint
        if (hint != null && stage == WordStage.FINISHED) return
        val filled = credit.fill(hint ?: text.text)
        val words = if (text.capitals) filled.uppercase(Indonesian) else filled
        if (words.isBlank()) return
        val width = text.width * unit
        val height = text.height * unit
        val most = text.size * unit / EM
        val (layout, scale) = fitted(words, text, width, height, most)
        val pale = if (hint != null && stage == WordStage.DRAFT) HINT_ALPHA else 1f
        withTransform({
            translate(text.centerX * unit, text.centerY * unit)
            rotate(text.rotation, Offset.Zero)
            scale(scale, scale, Offset.Zero)
        }) {
            // The room after the last letter belongs to the line, but must not push it out of the middle.
            val after = text.spacing * EM
            val left = when (text.align) {
                TextSide.LEFT -> -width / scale / 2f
                TextSide.CENTER -> -(layout.size.width - after) / 2f
                TextSide.RIGHT -> width / scale / 2f - layout.size.width + after
            }
            // A paragraph starts at the top of its box, however long it becomes; a title stands in the middle.
            val top = if (text.lines > TITLE_LINES) -height / scale / 2f else -layout.size.height / 2f
            drawText(layout, color = paint(text.color).copy(alpha = text.alpha * pale), topLeft = Offset(left, top))
        }
    }

    /** The largest size up to [most] at which the words fit into their box. */
    private fun fitted(words: String, text: TemplateText, width: Float, height: Float, most: Float): Pair<TextLayoutResult, Float> {
        if (text.lines == 1 && '\n' !in words) {
            val layout = line(words, text.font, text.spacing)
            return layout to min(most, width / layout.size.width.coerceAtLeast(1))
        }
        val style = style(text.font, text.spacing, if (text.align == TextSide.LEFT) TextAlign.Left else if (text.align == TextSide.CENTER) TextAlign.Center else TextAlign.Right)
        for (step in 0 until STEPS) {
            val scale = most * (1f - step * (1f - LEAST) / (STEPS - 1))
            val room = (width / scale).toInt()
            val layout = measure(words, style, text.lines, room)
            val whole = !layout.hasVisualOverflow && layout.multiParagraph.minIntrinsicWidth <= room && layout.size.height * scale <= height * 1.04f
            if (whole || step == STEPS - 1) return layout to scale
        }
        error("The last step always returns")
    }

    private fun measure(text: String, style: TextStyle, maxLines: Int, width: Int? = null): TextLayoutResult = measurer.measure(
        text = engraved(text, style),
        style = style,
        overflow = TextOverflow.Ellipsis,
        softWrap = width != null,
        maxLines = maxLines,
        constraints = if (width == null) Constraints() else Constraints(maxWidth = width.coerceAtLeast(1)),
        layoutDirection = LayoutDirection.Ltr,
        density = PLAIN,
    )

    private fun style(font: TextFont, spacing: Float, align: TextAlign) = TextStyle(
        fontFamily = CaptionFonts.of(font),
        fontWeight = CaptionFonts.weight(font),
        fontSize = EM.sp,
        letterSpacing = spacing.em,
        textAlign = align,
        lineHeight = 1.14.em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )

    companion object {
        const val EM = 100f
        private const val HINT_ALPHA = 0.45f
        private const val TITLE_LINES = 3
        private const val STEPS = 12
        private const val LEAST = 0.3f
        private val PLAIN = Density(1f, 1f)
        private val Indonesian = Locale.forLanguageTag("id")
    }
}
