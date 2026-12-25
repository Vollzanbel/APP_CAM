package com.retrocam.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroTextSecondary

/** What the edit screen shows in the picture area. */
data class EditPicture(
    val original: ImageBitmap? = null,
    val edited: ImageBitmap? = null,
    val error: String? = null,
    /** What is being done right now, or null. */
    val working: String? = null,
)

/** Edit screen frame: header, picture, and [controls] below it, or beside it in [landscape]. */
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
    val screen = modifier.fillMaxSize().background(RetroDarkBackground)
    if (landscape) {
        // The header sits above the picture only, so the picker gets the full height.
        Row(modifier = screen) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                header()
                ComparePicture(picture, note, Modifier.weight(1f).fillMaxWidth())
            }
            Column(
                modifier = Modifier.width(380.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
            ) { controls() }
        }
    } else {
        Column(modifier = screen) {
            header()
            ComparePicture(picture, note, Modifier.weight(1f).fillMaxWidth())
            controls()
        }
    }
}

/** Edited photo; the original shows while a finger rests on it. */
@Composable
private fun ComparePicture(picture: EditPicture, note: String?, modifier: Modifier) {
    var comparing by remember { mutableStateOf(false) }
    val shown = if (comparing) picture.original else picture.edited ?: picture.original
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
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
            text = if (shown == null) "" else note ?: "Tahan foto untuk melihat aslinya.",
            style = MaterialTheme.typography.labelSmall,
            color = RetroTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }
}
