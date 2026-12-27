package com.retrocam.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.assistant.AreaShare
import com.retrocam.app.assistant.FoundThing
import com.retrocam.app.assistant.PicturePart
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import kotlin.math.roundToInt

/**
 * Four corners around a part of the picture with the name of what lies there. They glide to the next thing, like
 * the focus field of a camera that follows somebody. The parent has the size of the picture; [floor] is the lowest
 * place in it that is free, from 0 to 1.
 */
@Composable
fun SeenFrame(part: PicturePart, thing: FoundThing?, color: Color, modifier: Modifier = Modifier, floor: Float = 1f) {
    val glide = spring<Float>(dampingRatio = 1f, stiffness = 130f)
    val left by animateFloatAsState(part.left, glide, label = "left")
    val top by animateFloatAsState(part.top.coerceAtMost(floor - SMALLEST_FRAME).coerceAtLeast(0f), glide, label = "top")
    val right by animateFloatAsState(part.right, glide, label = "right")
    val bottom by animateFloatAsState(part.bottom.coerceAtMost(floor), glide, label = "bottom")
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val inset = 5.dp.toPx()
            val arm = 17.dp.toPx()
            for ((width, ink) in listOf(3.6.dp.toPx() to Color.Black.copy(alpha = 0.45f), 1.8.dp.toPx() to color)) {
                for ((x, dx) in listOf(left * size.width + inset to arm, right * size.width - inset to -arm)) {
                    for ((y, dy) in listOf(top * size.height + inset to arm, bottom * size.height - inset to -arm)) {
                        drawLine(ink, Offset(x - width / 2f * (if (dx > 0) 1 else -1), y), Offset(x + dx, y), strokeWidth = width)
                        drawLine(ink, Offset(x, y), Offset(x, y + dy), strokeWidth = width)
                    }
                }
            }
        }
        if (thing != null) Row(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val label = measurable.measure(Constraints(maxWidth = constraints.maxWidth))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val gap = 13.dp.roundToPx()
                        label.place(
                            (left * constraints.maxWidth + gap).roundToInt().coerceIn(0, (constraints.maxWidth - label.width).coerceAtLeast(0)),
                            (top * constraints.maxHeight + gap).roundToInt().coerceIn(0, (constraints.maxHeight - label.height).coerceAtLeast(0)),
                        )
                    }
                }
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EngravedLabel(thing.word, color = Color.White, style = Engraving.label.copy(fontSize = 11.sp, lineHeight = 15.sp))
            EngravedText("${thing.percent}", color = Color.White)
        }
    }
}

/**
 * What the picture consists of as one line, like the scale along the edge of a print: every part is as long as
 * its share. Parts that are too short for their name stay without one.
 */
@Composable
fun AreaScale(areas: List<AreaShare>, modifier: Modifier = Modifier, ink: Color = RetroTextPrimary) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = maxWidth
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            areas.forEachIndexed { index, area ->
                key(area.word) {
                    val share by animateFloatAsState(area.share, spring(dampingRatio = 1f, stiffness = 160f), label = "share")
                    val text = "${area.word} ${area.percent}"
                    val length = with(density) { measurer.measure(text.uppercase(), Engraving.label).size.width.toDp() }
                    Column(Modifier.width((room - 2.dp * (areas.size - 1)).coerceAtLeast(0.dp) * share), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Canvas(Modifier.fillMaxWidth().height(5.dp)) { drawRect(ink.copy(alpha = AREA_INKS[index.coerceAtMost(AREA_INKS.lastIndex)])) }
                        if (room * area.share > length + 2.dp) EngravedLabel(text, color = ink.copy(alpha = 0.86f))
                    }
                }
            }
        }
    }
}

/** One recognised thing: its name, how sure the assistant is, and the same as a line. The [first] one is the largest. */
@Composable
fun ThingBar(thing: FoundThing, first: Boolean, modifier: Modifier = Modifier, ink: Color = RetroTextPrimary) {
    val accent = RetroAccent
    val filled by animateFloatAsState((thing.percent / 100f).coerceIn(0f, 1f), spring(dampingRatio = 1f, stiffness = 160f), label = "sure")
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = if (thing.own) "${thing.word} (dari Anda)" else thing.word,
                style = if (first) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                color = if (first) ink else ink.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            EngravedText("${thing.percent}%", color = if (first) ink else ink.copy(alpha = 0.78f), style = if (first) Engraving.markLarge.copy(fontSize = 24.sp) else Engraving.mark)
        }
        Canvas(Modifier.fillMaxWidth().height(if (first) 3.dp else 2.dp)) {
            drawRect(ink.copy(alpha = 0.18f))
            drawRect(if (first) accent else ink.copy(alpha = 0.6f), size = Size(size.width * filled, size.height))
        }
    }
}

/** "Sofa 71%, Bantal 64%" */
fun List<FoundThing>.inOneLine(): String = joinToString(", ") { "${it.word} ${it.percent}%" }

/** Lower than this the four corners would run into each other. */
private const val SMALLEST_FRAME = 0.16f

private val AREA_INKS = listOf(0.9f, 0.6f, 0.42f, 0.3f, 0.22f, 0.16f)
