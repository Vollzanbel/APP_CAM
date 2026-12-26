package com.retrocam.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.RingEvents
import com.retrocam.app.ui.kit.RingMath
import com.retrocam.app.ui.kit.RingState
import com.retrocam.app.ui.kit.RingTrack
import com.retrocam.app.ui.kit.RingWeight
import com.retrocam.app.ui.kit.pushOf
import com.retrocam.app.ui.kit.sinking
import com.retrocam.app.ui.kit.turnable
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** One entry of the turning menu: [label] is written below the icon, [description] is read aloud. */
data class WheelItem(
    val icon: AppIcon,
    val label: String,
    val description: String,
    val onClick: () -> Unit,
    val active: Boolean = false,
    val enabled: Boolean = true,
    /** Tiny value beside the icon, such as the seconds of the timer. */
    val badge: String? = null,
)

/**
 * The menu of the camera screen: icons on a drum that turns without an end, to the side or, when
 * [vertical], up and down. New features only need one more [WheelItem]. A tap works on every icon, not
 * just the one in the middle. When all icons fit next to each other they simply stand still.
 */
@Composable
fun IconWheel(items: List<WheelItem>, vertical: Boolean, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    val frame = if (vertical) modifier.width(ITEM_WIDTH).fillMaxHeight() else modifier.fillMaxWidth().height(ITEM_HEIGHT)
    BoxWithConstraints(modifier = frame) {
        val step = if (vertical) ITEM_HEIGHT else ITEM_WIDTH
        val still = (if (vertical) maxHeight else maxWidth) >= step * items.size
        val state = remember(items.size) { RingState(0f) }
        val track = remember { RingTrack(range = null) }
        val scope = rememberCoroutineScope()
        val touch = LocalTouch.current
        val events = remember(touch) {
            object : RingEvents {
                override fun onLine(line: Int, speed: Float) = touch.feel(Feel.NOTCH, (0.45f + speed * 0.04f).coerceAtMost(0.9f))
                override fun onLand(place: Float, distance: Float) {
                    if (distance > 0.3f) touch.feel(Feel.LAND, 0.5f)
                }
            }
        }
        val halfLength = with(LocalDensity.current) { (if (vertical) maxHeight else maxWidth).toPx() / 2f }
        val stepPx = with(LocalDensity.current) { step.toPx() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .then(
                    if (still) Modifier
                    else Modifier
                        .turnable(state, track, RingWeight.MENU, events, step, scope, vertical)
                        .turnedByReader(vertical, stepPx) { icons -> scope.launch { state.glideTo(state.position.roundToInt() + icons.toFloat(), track, RingWeight.MENU) } },
                ),
            contentAlignment = Alignment.Center,
        ) {
            items.forEachIndexed { index, item ->
                // Only the layer moves with the drum; nothing is measured or composed again.
                val pose = Modifier.graphicsLayer {
                    val away: Float
                    if (still) {
                        away = ((index + 0.5f) / items.size - 0.5f) * 2f * halfLength
                    } else {
                        val radius = RingMath.radius(halfLength)
                        val angle = RingMath.angle((RingMath.nearestTurn(state.shown, index, items.size) - state.shown) * stepPx, radius)
                        val visible = abs(angle) < RingMath.EDGE
                        // Out of sight it lies far beside the drum. A size of zero would catch every tap instead.
                        val squeeze = if (visible) RingMath.squeeze(angle) else 1f
                        away = if (visible) RingMath.place(angle, radius) else 4f * halfLength
                        alpha = if (visible) (squeeze * squeeze * 1.1f).coerceAtMost(1f) else 0f
                        scaleX = if (vertical) 0.9f + 0.1f * squeeze else squeeze
                        scaleY = if (vertical) squeeze else 0.9f + 0.1f * squeeze
                    }
                    if (vertical) translationY = away else translationX = away
                }
                WheelIcon(
                    item = item,
                    onClick = {
                        item.onClick()
                        if (!still) scope.launch { state.glideTo(RingMath.nearestTurn(state.position, index, items.size), track, RingWeight.MENU) }
                    },
                    modifier = pose,
                )
            }
        }
    }
}

/** Lets a screen reader turn the drum. What lies on its back is not on the screen, so it could not be reached otherwise. */
private fun Modifier.turnedByReader(vertical: Boolean, stepPx: Float, onTurn: (Int) -> Unit): Modifier = semantics {
    // Without an end there is always something before and behind what can be seen.
    val endless = ScrollAxisRange(value = { 1f }, maxValue = { 2f })
    if (vertical) verticalScrollAxisRange = endless else horizontalScrollAxisRange = endless
    scrollBy { x, y ->
        onTurn(((if (vertical) y else x) / stepPx).roundToInt().coerceIn(-READER_STEP, READER_STEP))
        true
    }
}

@Composable
private fun WheelIcon(item: WheelItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val push = pushOf(source)
    Column(
        modifier = modifier
            .size(width = ITEM_WIDTH, height = ITEM_HEIGHT)
            .clickable(interactionSource = source, indication = null, enabled = item.enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = item.description }
            .sinking(push, depth = 0.09f)
            .alpha(if (item.enabled) 1f else 0.35f),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            LineIcon(icon = item.icon, tint = if (item.active) RetroAccent else RetroTextPrimary, modifier = Modifier.size(23.dp))
            if (item.badge != null) {
                EngravedText(text = item.badge, color = RetroAccent, modifier = Modifier.offset(x = 23.dp, y = (-5).dp))
            }
        }
        EngravedText(
            text = item.label,
            style = caption,
            color = if (item.active) RetroAccent else RetroTextSecondary,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

private val caption: TextStyle get() = Engraving.mark.copy(fontSize = 11.5.sp, lineHeight = 14.sp)
private val ITEM_WIDTH = 68.dp
private val ITEM_HEIGHT = 56.dp

/** At most so many icons at once, or some would pass by unseen. */
private const val READER_STEP = 3
