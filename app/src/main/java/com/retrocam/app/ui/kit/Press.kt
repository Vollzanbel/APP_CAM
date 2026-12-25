package com.retrocam.app.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * How far a control is pushed in, from 0 to 1. Even the quickest tap pushes it all the way, because a
 * key that hardly moves feels like it weighs nothing.
 */
@Composable
fun pushOf(source: InteractionSource, feelRelease: Boolean = true): State<Float> {
    val push = remember { Animatable(0f) }
    val touch = LocalTouch.current
    LaunchedEffect(source) {
        coroutineScope {
            var down: Job? = null
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        touch.feel(Feel.PRESS)
                        down?.cancel()
                        down = launch { push.animateTo(1f, spring(dampingRatio = 1f, stiffness = 2_600f)) }
                    }

                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val going = down
                        if (feelRelease && interaction is PressInteraction.Release) touch.feel(Feel.RELEASE)
                        down = launch {
                            going?.join()
                            repeat(2) { withFrameMillis { } }
                            push.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 420f))
                        }
                    }
                }
            }
        }
    }
    return push.asState()
}

/** Sinks and darkens with [push]. */
fun Modifier.sinking(push: State<Float>, depth: Float = 0.055f): Modifier = graphicsLayer {
    val amount = push.value
    val scale = 1f - depth * amount
    scaleX = scale
    scaleY = scale
    translationY = 1.2.dp.toPx() * amount
    alpha = 1f - 0.22f * amount.coerceIn(0f, 1f)
}

/** A control with mass: it gives way under the finger and acts when the finger lets go. */
@Composable
fun Modifier.pushKey(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    label: String? = null,
    depth: Float = 0.055f,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val push = pushOf(source)
    return this
        .sinking(push, depth)
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}
