package com.retrocam.app.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.retrocam.app.ui.theme.Finish
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * A drawer of the camera. It comes up with weight, lands with a thud, and is pushed back by its [head].
 * A tap on the picture above closes it as well. [side] lets it come from the right, for a phone held sideways.
 */
@Composable
fun BoxScope.Drawer(
    visible: Boolean,
    side: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sideWidth: Dp = 380.dp,
    head: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val touch = LocalTouch.current
    val scope = rememberCoroutineScope()
    // 0 is open, 1 is all the way back.
    val place = remember { Animatable(if (visible) 0f else 1f) }
    var length by remember { mutableIntStateOf(1) }
    var inside by remember { mutableStateOf(visible) }
    val dismiss by rememberUpdatedState(onDismiss)
    if (visible) inside = true

    suspend fun open() {
        var landed = place.value < 0.03f
        place.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 230f)) {
            if (!landed && value < 0.015f) {
                landed = true
                touch.feel(Feel.LAND, 0.6f)
            }
        }
    }
    LaunchedEffect(visible) {
        if (visible) {
            open()
        } else if (inside) {
            place.animateTo(1f, spring(dampingRatio = 1f, stiffness = 330f)) { if (value > 0.985f) inside = false }
            inside = false
        }
    }
    if (!inside) return

    if (visible) Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { dismiss() } })
    val drag = rememberDraggableState { delta ->
        scope.launch { place.snapTo((place.value + delta / length).coerceIn(-0.02f, 1f)) }
    }
    val finish = Finish.current
    Column(
        modifier = modifier
            .align(if (side) Alignment.CenterEnd else Alignment.BottomCenter)
            .then(if (side) Modifier.width(sideWidth).fillMaxHeight() else Modifier.fillMaxWidth())
            .onSizeChanged { length = (if (side) it.width else it.height).coerceAtLeast(1) }
            .graphicsLayer { if (side) translationX = place.value * length else translationY = place.value.coerceAtLeast(0f) * length }
            .clip(if (side) RectangleShape else Corners.sheet)
            .bodyPaint()
            .drawBehind { drawRect(finish.plate.copy(alpha = 0.55f)) }
            .edge(side, finish.ringLight.copy(alpha = 0.35f))
            // Keeps taps from reaching the camera behind.
            .pointerInput(Unit) { detectTapGestures {} }
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .draggable(
                    state = drag,
                    orientation = if (side) Orientation.Horizontal else Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (velocity > 900f || place.value > 0.3f) dismiss() else open()
                    },
                )
                .grip(side, finish.inkFaint)
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = 6.dp, top = if (side) 0.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = head,
        )
        Hairline()
        content()
    }
}

/** The lit front edge of the drawer. */
private fun Modifier.edge(side: Boolean, color: Color): Modifier = drawBehind {
    val width = 1.dp.toPx()
    if (side) drawLine(color, Offset(width / 2f, 0f), Offset(width / 2f, size.height), width) else drawLine(color, Offset(0f, width / 2f), Offset(size.width, width / 2f), width)
}

/** Three ridges for the finger. */
private fun Modifier.grip(side: Boolean, color: Color): Modifier = drawBehind {
    val half = 13.dp.toPx()
    for (i in 0..2) {
        val at = 5.dp.toPx() + i * 3.dp.toPx()
        if (side) drawLine(color, Offset(at, size.height / 2f - half), Offset(at, size.height / 2f + half), 1.dp.toPx())
        else drawLine(color, Offset(size.width / 2f - half, at), Offset(size.width / 2f + half, at), 1.dp.toPx())
    }
}

/** Asks before something is lost. */
@Composable
fun AskDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, dismiss: String = "Batal") {
    Dialog(onDismissRequest = onDismiss) {
        val finish = Finish.current
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .plate(Corners.key, finish.plateHigh)
                .padding(start = 22.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = finish.ink)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = finish.inkSoft)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextKey(text = dismiss, onClick = onDismiss, tone = KeyTone.QUIET)
                TextKey(text = confirm, onClick = onConfirm, tone = KeyTone.MAIN)
            }
        }
    }
}

/** Covers what lies behind, with body paint unless a [color] is given, and keeps every tap to itself. */
@Composable
fun Cover(modifier: Modifier = Modifier, color: Color? = null, content: @Composable BoxScope.() -> Unit) {
    val paint = if (color == null) Modifier.bodyPaint() else Modifier.background(color)
    Box(Modifier.fillMaxSize().then(paint).pointerInput(Unit) { detectTapGestures {} }.then(modifier), content = content)
}

/** Lists with mass: they start as quickly as any other, but friction brings them to rest sooner. */
@Composable
fun rememberHeavyFling(): FlingBehavior = remember { HeavyFling(exponentialDecay(frictionMultiplier = 0.62f)) }

private class HeavyFling(private val decay: DecayAnimationSpec<Float>) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (abs(initialVelocity) < 1f) return initialVelocity
        var left = initialVelocity
        var last = 0f
        AnimationState(initialValue = 0f, initialVelocity = initialVelocity).animateDecay(decay) {
            val step = value - last
            val consumed = scrollBy(step)
            last = value
            left = velocity
            // At the end of the list the rest of the push is over.
            if (abs(step - consumed) > 0.5f) cancelAnimation()
        }
        return left
    }
}
