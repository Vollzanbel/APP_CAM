package com.retrocam.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.abs
import kotlinx.coroutines.flow.drop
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
        val itemLength = if (vertical) ITEM_HEIGHT else ITEM_WIDTH
        val length = if (vertical) maxHeight else maxWidth
        if (length >= itemLength * items.size) {
            StillIcons(items, vertical)
            return@BoxWithConstraints
        }

        val state = rememberLazyListState(WheelMath.startPosition(items.size))
        val scope = rememberCoroutineScope()
        val haptics = LocalHapticFeedback.current
        val sounds = LocalUiSounds.current
        LaunchedEffect(state) {
            snapshotFlow { state.middlePosition() }
                .drop(2)
                .collect {
                    if (state.isScrollInProgress) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sounds.play(UiSound.TICK)
                    }
                }
        }
        val current by rememberUpdatedState(items)
        val content: LazyListScope.() -> Unit = {
            items(count = WheelMath.ENDLESS, key = null) { position ->
                val item = current[WheelMath.itemAt(position, current.size)]
                WheelIcon(
                    item = item,
                    onClick = {
                        item.onClick()
                        scope.launch { state.animateScrollToItem(position) }
                    },
                    modifier = Modifier.graphicsLayer {
                        val info = state.layoutInfo
                        val place = info.visibleItemsInfo.firstOrNull { it.index == position } ?: return@graphicsLayer
                        val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        val half = (info.viewportEndOffset - info.viewportStartOffset) / 2f
                        val pose = WheelMath.pose((place.offset + place.size / 2f - middle) / half, half)
                        scaleX = pose.scale
                        scaleY = pose.scale
                        alpha = pose.alpha
                        cameraDistance = 12f * density
                        if (vertical) {
                            rotationX = -pose.degrees
                            translationY = pose.shift
                        } else {
                            rotationY = pose.degrees
                            translationX = pose.shift
                        }
                    },
                )
            }
        }
        // The space at both ends puts the first visible position in the middle of the drum.
        val side = (length - itemLength) / 2
        val fling = rememberSnapFlingBehavior(state)
        if (vertical) {
            LazyColumn(Modifier.fillMaxSize(), state, PaddingValues(vertical = side), flingBehavior = fling, content = content)
        } else {
            LazyRow(Modifier.fillMaxSize(), state, PaddingValues(horizontal = side), flingBehavior = fling, content = content)
        }
    }
}

private fun LazyListState.middlePosition(): Int? {
    val info = layoutInfo
    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index
}

@Composable
private fun StillIcons(items: List<WheelItem>, vertical: Boolean) {
    if (vertical) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            for (item in items) WheelIcon(item, item.onClick)
        }
    } else {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (item in items) WheelIcon(item, item.onClick)
        }
    }
}

@Composable
private fun WheelIcon(item: WheelItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(width = ITEM_WIDTH, height = ITEM_HEIGHT)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 34.dp),
                enabled = item.enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = item.description }
            .alpha(if (item.enabled) 1f else 0.4f),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            LineIcon(
                icon = item.icon,
                tint = if (item.active) RetroAmber else RetroTextPrimary,
                modifier = Modifier.size(24.dp),
            )
            if (item.badge != null) {
                Text(
                    text = item.badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = RetroAmber,
                    modifier = Modifier.offset(x = 23.dp, y = (-4).dp),
                )
            }
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (item.active) RetroAmber else RetroTextSecondary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

private val ITEM_WIDTH = 68.dp
private val ITEM_HEIGHT = 60.dp
