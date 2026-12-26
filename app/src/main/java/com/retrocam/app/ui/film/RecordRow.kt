package com.retrocam.app.ui.film

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.LastPrint
import com.retrocam.app.ui.LineIcon
import com.retrocam.app.ui.kit.RoundKey
import com.retrocam.app.ui.kit.ShutterFace
import com.retrocam.app.ui.kit.ShutterKey
import com.retrocam.app.ui.theme.Finish

/** The keys below the picture of a video. While it is being recorded the outer two pause it and take a photo. */
@Composable
fun RecordRow(
    latest: ImageBitmap?,
    stage: FilmStage,
    countingDown: Boolean,
    onOpenGallery: () -> Unit,
    onShutter: () -> Unit,
    onPause: () -> Unit,
    onPhoto: () -> Unit,
    onFlipCamera: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
) {
    val ink = Finish.current.ringInk
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        if (stage.isRecording) {
            RoundKey(description = if (stage == FilmStage.PAUSED) "Lanjutkan rekaman" else "Jeda rekaman", onClick = onPause, size = SideKey) {
                LineIcon(icon = if (stage == FilmStage.PAUSED) AppIcon.PLAY else AppIcon.PAUSE, tint = ink, modifier = Modifier.size(22.dp))
            }
        } else {
            LastPrint(photo = latest, onClick = onOpenGallery)
        }
        ShutterKey(
            face = when {
                countingDown -> ShutterFace.STOP
                stage.isRecording -> ShutterFace.RECORDING
                else -> ShutterFace.RECORD
            },
            description = when {
                countingDown -> "Batalkan timer"
                stage.isRecording -> "Hentikan rekaman"
                stage == FilmStage.READY -> "Mulai merekam"
                else -> stage.label
            },
            onClick = onShutter,
            busy = stage == FilmStage.STARTING || stage == FilmStage.SAVING,
            size = size,
        )
        if (stage.isRecording) {
            RoundKey(description = "Ambil foto", onClick = onPhoto, size = SideKey) { LineIcon(icon = AppIcon.PHOTO, tint = ink) }
        } else {
            RoundKey(description = "Ganti kamera depan atau belakang", onClick = onFlipCamera, size = SideKey) { LineIcon(icon = AppIcon.FLIP, tint = ink) }
        }
    }
}

private val SideKey = 54.dp
