package com.retrocam.app.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.Finish

/** One value the ring can turn. [changed] values differ from their normal state and light up. */
@Immutable
data class Readout<K>(
    val key: K,
    val label: String,
    val value: String,
    val changed: Boolean = false,
    val enabled: Boolean = true,
    val weight: Float = 1f,
    /** Touching the chosen field again opens something; it then shows a small arrow. */
    val opens: Boolean = false,
    val art: (@Composable () -> Unit)? = null,
)

@Composable
private fun OpensArrow(color: Color) = Canvas(Modifier.size(7.dp, 4.dp)) {
    drawPath(
        Path().apply {
            moveTo(0f, size.height)
            lineTo(size.width / 2f, 0f)
            lineTo(size.width, size.height)
            close()
        },
        color,
    )
}

/** How narrow letters may get before a line ends with dots. */
private const val SNUGGEST = 0.78f

/** Sets a line that is a little too long narrower instead of cutting it off. */
private fun Modifier.snug(): Modifier = layout { measurable, constraints ->
    val room = constraints.maxWidth
    val line = measurable.measure(constraints.copy(minWidth = 0, maxWidth = (room / SNUGGEST).toInt()))
    val part = (room.toFloat() / line.width.coerceAtLeast(1)).coerceAtMost(1f)
    layout((line.width * part).toInt(), line.height) {
        line.placeWithLayer(0, 0) {
            scaleX = part
            transformOrigin = TransformOrigin(0f, 0.5f)
        }
    }
}

/**
 * The display of the camera: every field shows a value, and touching a field hands it to the ring
 * below. The chosen field points down at the ring.
 */
@Composable
fun <K> ReadoutRow(
    items: List<Readout<K>>,
    selected: K?,
    onSelect: (K) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    /** Less space between many fields. */
    dense: Boolean = false,
    /** Fields are never narrower than this; when they do not fit side by side, the row scrolls. */
    least: Dp = 0.dp,
) {
    val finish = Finish.current
    BoxWithConstraints(modifier = modifier.fillMaxWidth().height(height)) {
        val weights = items.sumOf { it.weight.toDouble() }.toFloat()
        val fitting = maxWidth / weights
        val scrolls = fitting < least
        // Half a field at the edge shows that there is more.
        val share = if (scrolls) maxWidth / ((maxWidth / least - 0.5f).toInt() + 0.5f).coerceAtLeast(1.5f) else fitting
        val place = rememberScrollState()
        if (scrolls) {
            val density = LocalDensity.current
            val chosen = items.indexOfFirst { it.key == selected }
            LaunchedEffect(chosen, share) {
                if (chosen < 0) return@LaunchedEffect
                val before = items.take(chosen).sumOf { it.weight.toDouble() }.toFloat()
                val middle = share * (before + items[chosen].weight / 2f) - maxWidth / 2
                place.animateScrollTo(with(density) { middle.roundToPx() }.coerceAtLeast(0))
            }
        }
        val scrolling = Modifier
            .fadingSides(before = { place.canScrollBackward }, after = { place.canScrollForward })
            .horizontalScroll(place, flingBehavior = rememberHeavyFling())
        Row(if (scrolls) scrolling else Modifier) {
            items.forEachIndexed { index, item ->
                if (index > 0) Box(Modifier.padding(vertical = 8.dp).width(1.dp).fillMaxHeight().background(finish.line))
                val chosen = item.key == selected
                // A name that can be read is worth more than a picture beside it.
                val art = item.art.takeIf { share * item.weight >= 112.dp }
                val source = remember { MutableInteractionSource() }
                val push = pushOf(source)
                Row(
                    modifier = Modifier
                        .then(if (scrolls) Modifier.width(share * item.weight) else Modifier.weight(item.weight))
                        .fillMaxHeight()
                        .drawBehind {
                            if (!chosen) return@drawBehind
                            drawRect(finish.plateHigh)
                            val half = 5.dp.toPx()
                            val middle = size.width / 2f
                            drawPath(
                                Path().apply {
                                    moveTo(middle - half, size.height - half)
                                    lineTo(middle + half, size.height - half)
                                    lineTo(middle, size.height + 0.5f)
                                    close()
                                },
                                finish.accent,
                            )
                        }
                        .sinking(push, depth = 0.04f)
                        .selectable(
                            selected = chosen,
                            interactionSource = source,
                            indication = null,
                            enabled = item.enabled,
                            // Pressing the chosen field again opens something. A chosen tab could not be pressed by a screen reader.
                            role = Role.Button,
                            onClick = { onSelect(item.key) },
                        )
                        .semantics { contentDescription = "${item.label}, ${item.value}" }
                        .alpha(if (item.enabled) 1f else 0.35f)
                        .padding(horizontal = if (dense) 3.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp, if (art == null) Alignment.CenterHorizontally else Alignment.Start),
                ) {
                    art?.invoke()
                    Column(horizontalAlignment = if (art == null) Alignment.CenterHorizontally else Alignment.Start) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            EngravedLabel(item.label, color = if (chosen) finish.accent else finish.inkFaint, modifier = Modifier.weight(1f, fill = false).snug().clearAndSetSemantics { })
                            if (chosen && item.opens) OpensArrow(finish.accent)
                        }
                        Text(
                            text = item.value,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (item.changed) finish.accent else finish.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.snug().clearAndSetSemantics { },
                        )
                    }
                }
            }
        }
    }
}
