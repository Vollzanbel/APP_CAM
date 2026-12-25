package com.retrocam.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.RetroTextFaint

/** What the edit screen shows in the picture area. */
data class EditPicture(
    val original: ImageBitmap? = null,
    val edited: ImageBitmap? = null,
    val error: String? = null,
    /** What is being done right now, or null. */
    val working: String? = null,
)

/**
 * Edit screen frame: header, picture, and [controls] below it, or beside it in [landscape]. The picture
 * makes room for a drawer of [drawerHeight]. [onPicture] lies on top of it.
 */
@Composable
fun EditLayout(
    landscape: Boolean,
    picture: EditPicture,
    note: String?,
    dateStampEnabled: Boolean,
    onToggleDateStamp: () -> Unit,
    onBack: () -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    drawerHeight: Dp = 0.dp,
    onPicture: @Composable () -> Unit = {},
) {
    val header = @Composable {
        ScreenHeader(
            title = "Edit foto",
            subtitle = "Foto asli tidak diubah",
            onBack = onBack,
            actions = {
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
                ComparePicture(picture, note, onPicture, Modifier.weight(1f).fillMaxWidth())
            }
            Column(modifier = Modifier.width(336.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) { controls() }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            header()
            // An open drawer lies over the line below the picture.
            ComparePicture(picture, note.takeIf { drawerHeight == 0.dp }, onPicture, Modifier.weight(1f).fillMaxWidth(), hint = drawerHeight == 0.dp)
            val room by animateDpAsState(drawerHeight, spring(dampingRatio = 1f, stiffness = 260f), label = "room")
            Column(modifier = Modifier.heightIn(min = room)) { controls() }
        }
    }
}

/** Edited photo; the original shows while a finger rests on it. */
@Composable
private fun ComparePicture(picture: EditPicture, note: String?, onPicture: @Composable () -> Unit, modifier: Modifier, hint: Boolean = true) {
    var comparing by remember { mutableStateOf(false) }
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
                            detectTapGestures(
                                onPress = {
                                    comparing = true
                                    tryAwaitRelease()
                                    comparing = false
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
            if (picture.error != null) {
                ViewfinderMessage(text = picture.error, isError = true, modifier = Modifier.padding(24.dp))
            }
            if (comparing) {
                ViewfinderChip(text = "Asli", active = false, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp))
            }
        }
        Text(
            text = if (shown == null || !hint) "" else note ?: "Tahan foto untuk melihat aslinya.",
            style = MaterialTheme.typography.bodySmall,
            color = RetroTextFaint,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 7.dp),
        )
    }
}
