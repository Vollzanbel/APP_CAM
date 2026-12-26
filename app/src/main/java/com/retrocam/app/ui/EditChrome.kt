package com.retrocam.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.RetroTextFaint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the edit screen shows in the picture area. */
data class EditPicture(
    val original: ImageBitmap? = null,
    val edited: ImageBitmap? = null,
    val error: String? = null,
    /** What is being done right now, or null. */
    val working: String? = null,
)

/**
 * Frame of the screens that work on something finished: header, [picture], and [controls] below it, or beside it in
 * [landscape]. The picture makes room for a drawer of [drawerHeight], which then lies over the line below it, so that
 * need not explain anything.
 */
@Composable
fun EditLayout(
    title: String,
    subtitle: String,
    landscape: Boolean,
    dateStampEnabled: Boolean,
    onToggleDateStamp: () -> Unit,
    onBack: () -> Unit,
    picture: @Composable (modifier: Modifier, explained: Boolean) -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    drawerHeight: Dp = 0.dp,
    /** Opens the page for cutting and turning; null where nothing can be cut. */
    onFrame: (() -> Unit)? = null,
    framed: Boolean = false,
) {
    val header = @Composable {
        ScreenHeader(
            title = title,
            subtitle = subtitle,
            onBack = onBack,
            actions = {
                if (onFrame != null) IconAction(icon = AppIcon.CROP, label = "Potong dan putar", active = framed, onClick = onFrame)
                IconAction(
                    icon = AppIcon.DATE,
                    label = if (dateStampEnabled) "Matikan cap tanggal" else "Nyalakan cap tanggal",
                    active = dateStampEnabled,
                    onClick = onToggleDateStamp,
                )
            },
        )
    }
    if (landscape) {
        Row(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                header()
                picture(Modifier.weight(1f).fillMaxWidth(), true)
            }
            Column(modifier = Modifier.width(336.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) { controls() }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            header()
            picture(Modifier.weight(1f).fillMaxWidth(), drawerHeight == 0.dp)
            val room by animateDpAsState(drawerHeight, spring(dampingRatio = 1f, stiffness = 260f), label = "room")
            Column(modifier = Modifier.heightIn(min = room)) { controls() }
        }
    }
}

/**
 * Edited photo; the original shows while a finger rests on it. [onPicture] lies on top of it, and [onTouch] gets the
 * place of a tap on it as parts of its width and height.
 */
@Composable
fun ComparePicture(
    picture: EditPicture,
    note: String?,
    modifier: Modifier = Modifier,
    /** Whether the line below the picture is visible. */
    explained: Boolean = true,
    /** A sentence that lies on the picture for a while. */
    hint: String? = null,
    onTouch: (Float, Float) -> Unit = { _, _ -> },
    onPicture: @Composable BoxScope.() -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var comparing by remember { mutableStateOf(false) }
    val currentPicture by rememberUpdatedState(picture.original)
    val currentTouch by rememberUpdatedState(onTouch)
    val shown = if (comparing) picture.original else picture.edited ?: picture.original
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
            if (shown != null) {
                Image(
                    bitmap = shown,
                    contentDescription = if (comparing) "Foto asli" else "Foto dengan gaya pilihan",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            var compared = false
                            detectTapGestures(
                                onPress = {
                                    // A short tap is meant for the picture itself.
                                    compared = false
                                    val showing = scope.launch {
                                        delay(COMPARE_AFTER_MS)
                                        compared = true
                                        comparing = true
                                    }
                                    tryAwaitRelease()
                                    showing.cancel()
                                    comparing = false
                                },
                                onTap = { at ->
                                    val image = currentPicture
                                    if (!compared && image != null) placeOn(image, size, at)?.let { currentTouch(it.x, it.y) }
                                },
                            )
                        },
                )
            }
            if (!comparing) onPicture()
            if (picture.working != null) {
                ViewfinderStatus(
                    icon = AppIcon.COMBO,
                    text = picture.working,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                )
            }
            if (hint != null) ViewfinderMessage(text = hint, isError = false, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp))
            if (picture.error != null) {
                ViewfinderMessage(text = picture.error, isError = true, modifier = Modifier.padding(24.dp))
            }
            if (comparing) {
                ViewfinderChip(text = "Asli", active = false, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp))
            }
        }
        Text(
            text = if (shown == null || !explained) "" else note ?: "Tahan foto untuk melihat aslinya.",
            style = MaterialTheme.typography.bodySmall,
            color = RetroTextFaint,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 7.dp),
        )
    }
}

/** Where [at] lies on an [image] that is shown as a whole in a space of [size]; null beside it. */
private fun placeOn(image: ImageBitmap, size: IntSize, at: Offset): Offset? {
    val scale = minOf(size.width / image.width.toFloat(), size.height / image.height.toFloat())
    val u = (at.x - size.width / 2f) / (image.width * scale) + 0.5f
    val v = (at.y - size.height / 2f) / (image.height * scale) + 0.5f
    return if (u in 0f..1f && v in 0f..1f) Offset(u, v) else null
}

/** A finger that rests on a picture for so long wants to see the original. */
internal const val COMPARE_AFTER_MS = 150L
