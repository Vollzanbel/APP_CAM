package com.retrocam.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

// One short, quiet movement everywhere. All of it stops when animations are switched off on the phone.
private const val IN_MS = 220
private const val OUT_MS = 160

/** A sheet that slides in from its edge and back out. */
@Composable
fun SheetMotion(visible: Boolean, sidePanel: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val enter = tween<androidx.compose.ui.unit.IntOffset>(IN_MS, easing = FastOutSlowInEasing)
    val exit = tween<androidx.compose.ui.unit.IntOffset>(OUT_MS)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(IN_MS)) + if (sidePanel) slideInHorizontally(enter) { it / 3 } else slideInVertically(enter) { it / 3 },
        exit = fadeOut(tween(OUT_MS)) + if (sidePanel) slideOutHorizontally(exit) { it / 3 } else slideOutVertically(exit) { it / 3 },
        modifier = modifier,
    ) { content() }
}

/** Lets a full screen rise into place whenever [key] changes; not for the camera, which must show at once. */
@Composable
fun ScreenMotion(key: Any, enabled: Boolean, content: @Composable () -> Unit) {
    val progress = remember(key) { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(IN_MS, easing = FastOutSlowInEasing)) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = progress.value
                translationY = (1f - progress.value) * 18.dp.toPx()
            },
    ) { content() }
}

/** Gives way a little under the finger and springs back. */
@Composable
fun Modifier.springyPress(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
