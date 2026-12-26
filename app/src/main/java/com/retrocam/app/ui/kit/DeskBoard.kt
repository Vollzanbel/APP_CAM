package com.retrocam.app.ui.kit

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.Finish

/** One field of a desk: what the display shows and what the ring below it turns. */
class DeskItem(
    val key: String,
    val label: String,
    val value: String,
    val changed: Boolean = false,
    val enabled: Boolean = true,
    val weight: Float = 1f,
    /** A field with a task of its own does it at once and never takes the ring. */
    val act: (() -> Unit)? = null,
    /** What another touch on the chosen field does. */
    val more: (() -> Unit)? = null,
    val opens: Boolean = false,
    val ring: @Composable (Dp) -> Unit = {},
) {
    /** The same field under another key, for one whose place matters more than what it shows. */
    fun named(key: String) = DeskItem(key, label, value, changed, enabled, weight, act, more, opens, ring)
}

/** The key beside the values: brings something back to its normal state. */
class DeskReset(val label: String, val description: String, val enabled: Boolean, val act: () -> Unit)

/** Heights of the names of the pages, of the values, and of the ring. */
@Immutable
data class DeskSize(val names: Dp = 44.dp, val values: Dp = 40.dp, val ring: Dp = 56.dp)

/**
 * A desk: a row of pages, the values of the open page, and the one ring that turns the chosen value. Its
 * height never changes, whatever lies on it.
 */
@Composable
fun <T : Any> DeskBoard(
    pages: List<TabMark<T>>,
    open: T,
    onOpen: (T) -> Unit,
    items: (T) -> List<DeskItem>,
    /** Key of the field chosen last on a page. */
    field: (T) -> String?,
    onField: (T, String) -> Unit,
    modifier: Modifier = Modifier,
    size: DeskSize = DeskSize(),
    /** Fields are never narrower than this; names need more room than numbers. */
    least: (T) -> Dp = { 66.dp },
    /** The key for a page and the field chosen on it. */
    reset: (T, String) -> DeskReset? = { _, _ -> null },
    /** Keys at the end of the row of pages. */
    keys: @Composable RowScope.() -> Unit = {},
) = Column(modifier = modifier.fillMaxWidth()) {
    Hairline()
    Row(Modifier.fillMaxWidth().height(size.names), verticalAlignment = Alignment.CenterVertically) {
        TabStrip(tabs = pages, selected = open, onSelect = onOpen, height = size.names, modifier = Modifier.weight(1f))
        keys()
    }
    Hairline()
    DeskValues(open, items, field, onField, size = size, least = least, reset = reset)
}

/** The lower part of a desk, for one that has a single page: the values, and the one ring that turns the chosen one. */
@Composable
fun <T : Any> DeskValues(
    open: T,
    items: (T) -> List<DeskItem>,
    field: (T) -> String?,
    onField: (T, String) -> Unit,
    modifier: Modifier = Modifier,
    size: DeskSize = DeskSize(),
    least: (T) -> Dp = { 66.dp },
    reset: (T, String) -> DeskReset? = { _, _ -> null },
) {
    val finish = Finish.current
    val shown = items(open)
    val turnable = shown.filter { it.act == null }
    val chosen = turnable.firstOrNull { it.key == field(open) && it.enabled } ?: turnable.firstOrNull { it.enabled } ?: shown.first()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(size.values), verticalAlignment = Alignment.CenterVertically) {
            // Every page scrolls for itself.
            key(open) {
                ReadoutRow(
                    items = shown.map { Readout(it.key, it.label, it.value, it.changed, it.enabled, it.weight, it.opens) },
                    selected = chosen.key,
                    onSelect = { key ->
                        val item = shown.first { it.key == key }
                        when {
                            item.act != null -> item.act.invoke()
                            item.key == chosen.key -> item.more?.invoke()
                            else -> onField(open, key)
                        }
                    },
                    height = size.values,
                    dense = true,
                    least = least(open),
                    modifier = Modifier.weight(1f),
                )
            }
            reset(open, chosen.key)?.let { reset ->
                DeskLine()
                Box(
                    modifier = Modifier
                        .widthIn(min = 46.dp)
                        .fillMaxHeight()
                        .pushKey(enabled = reset.enabled, onClick = reset.act)
                        .semantics { contentDescription = reset.description }
                        .alpha(if (reset.enabled) 1f else 0.35f)
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center,
                ) { EngravedLabel(reset.label, color = finish.ink, modifier = Modifier.clearAndSetSemantics { }) }
            }
        }
        Box(Modifier.fillMaxWidth().height(size.ring)) {
            Crossfade(targetState = open to chosen.key, animationSpec = tween(150), label = "ring") { (page, key) ->
                (if (page == open) shown else items(page)).firstOrNull { it.key == key }?.ring?.invoke(size.ring)
            }
        }
    }
}

/** A thin line between two keys of a desk. */
@Composable
fun DeskLine() = Box(Modifier.padding(vertical = 8.dp).width(1.dp).fillMaxHeight().background(Finish.current.line))

/** Seven letters fit into a usual field; longer names get more room, so none is cut off. */
fun roomFor(label: String): Float = (label.length * 0.135f + 0.09f).coerceAtLeast(1f)
