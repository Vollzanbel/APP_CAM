package com.retrocam.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Lets a full screen rise into place whenever [key] changes; not for the camera, which must show at once.
 * It arrives like something with mass and does not swing past its place.
 */
@Composable
fun ScreenMotion(key: Any, enabled: Boolean, content: @Composable () -> Unit) {
    val progress = remember(key) { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(progress) { progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 340f)) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (progress.value * 1.7f).coerceIn(0f, 1f)
                translationY = (1f - progress.value) * 46.dp.toPx()
            },
    ) { content() }
}
