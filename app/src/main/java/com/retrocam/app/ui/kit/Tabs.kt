package com.retrocam.app.ui.kit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.Finish
import kotlinx.coroutines.flow.first

/** The name of a page; [changed] pages differ from their normal state and carry a small point. */
@Immutable
data class TabMark<K>(val key: K, val label: String, val changed: Boolean = false)

private val tabStyle = Engraving.label.copy(fontSize = 11.sp, lineHeight = 14.sp)

/** Names of pages side by side; they scroll when there is no room for all. The chosen one stands on a line in the accent colour. */
@Composable
fun <K> TabStrip(tabs: List<TabMark<K>>, selected: K, onSelect: (K) -> Unit, modifier: Modifier = Modifier, height: Dp = 44.dp) {
    val finish = Finish.current
    val place = rememberLazyListState()
    val chosen = tabs.indexOfFirst { it.key == selected }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(chosen) {
        if (chosen >= 0) place.showInMiddle(chosen, smooth = opened)
        opened = true
    }
    LazyRow(
        state = place,
        flingBehavior = rememberHeavyFling(),
        contentPadding = PaddingValues(horizontal = 7.dp),
        modifier = modifier
            .height(height)
            .fadingSides(before = { place.canScrollBackward }, after = { place.canScrollForward }),
    ) {
        items(tabs, key = { it.label }) { tab ->
            val on = tab.key == selected
            val source = remember { MutableInteractionSource() }
            val push = pushOf(source)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .drawBehind {
                        if (on) {
                            val edge = 9.dp.toPx()
                            drawRect(finish.accent, Offset(edge, size.height - 2.5.dp.toPx()), Size(size.width - 2 * edge, 2.5.dp.toPx()))
                        }
                        if (tab.changed) drawCircle(finish.accent, 2.dp.toPx(), Offset(size.width - 6.dp.toPx(), size.height / 2f - 6.dp.toPx()))
                    }
                    .sinking(push, depth = 0.05f)
                    .selectable(selected = on, interactionSource = source, indication = null, role = Role.Tab, onClick = { onSelect(tab.key) })
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                EngravedLabel(tab.label, color = if (on) finish.ink else finish.inkFaint, style = tabStyle)
            }
        }
    }
}

private suspend fun LazyListState.showInMiddle(index: Int, smooth: Boolean) {
    // Right after the start nothing has a size yet.
    val width = snapshotFlow { layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset }.first { it > 0 }
    val name = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size ?: (width / 4)
    val before = -(width - name) / 2
    if (smooth) animateScrollToItem(index, before) else scrollToItem(index, before)
}

/** Lets a row that goes on beyond its edge fade into the body there. */
fun Modifier.fadingSides(before: () -> Boolean, after: () -> Boolean): Modifier = drawWithContent {
    drawContent()
    val width = 24.dp.toPx()
    val body = Finish.current.body
    val none = body.copy(alpha = 0f)
    if (before()) drawRect(Brush.horizontalGradient(listOf(body, none), startX = 0f, endX = width), size = Size(width, size.height))
    if (after()) {
        val from = size.width - width
        drawRect(Brush.horizontalGradient(listOf(none, body), startX = from, endX = size.width), topLeft = Offset(from, 0f), size = Size(width, size.height))
    }
}

/** Something that lasts exactly as long as the finger stays on it. */
@Composable
fun HoldKey(text: String, description: String, onHold: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val finish = Finish.current
    val source = remember { MutableInteractionSource() }
    val push = pushOf(source)
    val held by source.collectIsPressedAsState()
    val report by rememberUpdatedState(onHold)
    LaunchedEffect(held) { report(held) }
    DisposableEffect(Unit) { onDispose { report(false) } }
    Box(
        modifier = modifier
            .sinking(push, depth = 0.08f)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = {})
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        EngravedText(text, color = if (held) finish.accent else finish.ink, modifier = Modifier.clearAndSetSemantics { })
    }
}
