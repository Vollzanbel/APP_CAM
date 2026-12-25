package com.retrocam.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.camera.PhotoSource
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.Cover
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroTextFaint
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/**
 * The scale of a film counter that lights up from left to right; without [progress] a few lit lines keep
 * running across.
 */
@Composable
fun LoadingLine(modifier: Modifier = Modifier, progress: Float? = null) {
    val running by rememberInfiniteTransition(label = "loading").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_250, easing = LinearEasing), RepeatMode.Restart),
        label = "position",
    )
    val accent = RetroAccent
    Canvas(modifier = modifier.height(9.dp)) {
        val count = (size.width / 5.dp.toPx()).toInt().coerceAtLeast(5) / 5 * 5
        val width = 1.4.dp.toPx()
        for (index in 0..count) {
            val at = index / count.toFloat()
            val lit = if (progress != null) progress > 0f && at <= progress + 0.001f else running * 1.4f - at in 0f..0.4f
            val x = width / 2f + at * (size.width - width)
            val top = if (index % 5 == 0) 0f else size.height * 0.45f
            drawLine(if (lit) accent else Color.White.copy(alpha = 0.26f), Offset(x, top), Offset(x, size.height), width)
        }
    }
}

/** What the app is busy with, floating over the picture. */
@Composable
fun ViewfinderStatus(icon: AppIcon, text: String, modifier: Modifier = Modifier, progress: Float? = null) {
    Column(
        modifier = modifier
            // Keeps its width over a narrow picture, where the text would otherwise break up.
            .requiredWidth(228.dp)
            .clip(Corners.key)
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            LineIcon(icon = icon, tint = RetroAccent, modifier = Modifier.size(17.dp))
            Text(text = text, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 2)
        }
        LoadingLine(modifier = Modifier.fillMaxWidth(), progress = progress)
    }
}

/** Dims the last picture of the old camera until the next one delivers. */
@Composable
fun CameraOpening(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(Color.Black.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) { ViewfinderStatus(icon = AppIcon.FLIP, text = text) }
}

/**
 * Compares the two results of one photo. Zoom and position stay the same while switching, because the
 * difference shows best on the same spot. A picture is null while it is still being read.
 */
@Composable
fun PhotoChoice(
    pictures: Map<PhotoSource, ImageBitmap?>,
    onKeep: (PhotoSource) -> Unit,
    onKeepBoth: () -> Unit,
    modifier: Modifier = Modifier,
    /** Explains both results and lets the user settle on one for all photos to come. */
    firstTime: Boolean = false,
) {
    var shown by remember { mutableStateOf(PhotoSource.CAMERA) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }

    fun zoomTo(target: Float, pan: Offset = Offset.Zero) {
        scale = target.coerceIn(1f, 6f)
        val limitX = area.width * (scale - 1f) / 2f
        val limitY = area.height * (scale - 1f) / 2f
        offset = Offset(
            x = (offset.x + pan.x).coerceIn(-limitX, limitX),
            y = (offset.y + pan.y).coerceIn(-limitY, limitY),
        )
    }

    Cover(modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            val title = MaterialTheme.typography.titleLarge
            Text(
                text = engraved(if (firstTime) "Satu foto, dua hasil" else "Pilih hasil foto", title),
                style = title,
                color = RetroTextPrimary,
                modifier = Modifier.padding(start = 18.dp, top = 16.dp),
            )
            if (firstTime) {
                Text(
                    text = "Foto tadi tersimpan dengan dua cara. Bandingkan lewat dua pilihan ini, cubit untuk melihat detailnya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroTextSecondary,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp),
                )
            }
            Row(modifier = Modifier.padding(start = 9.dp, top = 10.dp)) {
                for (source in PhotoSource.entries) WordTab(text = source.label, selected = source == shown, onClick = { shown = source })
            }
            Hairline()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black)
                    .clipToBounds()
                    .onSizeChanged { area = it }
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoomTo(if (scale > 1.01f) 1f else 3f) }) }
                    .transformable(rememberTransformableState { zoom, pan, _ -> zoomTo(scale * zoom, pan) }),
                contentAlignment = Alignment.Center,
            ) {
                val picture = pictures[shown]
                if (picture == null) {
                    ViewfinderStatus(icon = AppIcon.GALLERY, text = "Membuka foto")
                } else {
                    Image(
                        bitmap = picture,
                        contentDescription = "Hasil ${shown.label}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                }
            }
            Hairline()
            Text(
                text = when (shown) {
                    PhotoSource.CAMERA -> if (firstTime) CAMERA_EXPLAINED else PhotoResult.CAMERA.detail
                    PhotoSource.SCREEN -> if (firstTime) SCREEN_EXPLAINED else PhotoResult.SCREEN.detail
                },
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                minLines = 2,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp),
            )
            if (firstTime) {
                Text(
                    text = "Hasil yang tidak dipilih dihapus. Pilihan bisa diubah di Atur, bagian Hasil foto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroTextFaint,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextKey(text = if (firstTime) "Tanya setiap kali" else "Simpan keduanya", onClick = onKeepBoth, modifier = Modifier.weight(1f))
                TextKey(
                    text = if (firstTime) "Pakai ini seterusnya" else "Simpan yang ini",
                    onClick = { onKeep(shown) },
                    tone = KeyTone.MAIN,
                    modifier = Modifier.weight(1.2f),
                )
            }
        }
    }
}

private const val CAMERA_EXPLAINED =
    "Kamera mengambil foto beresolusi penuh, lalu gaya diterapkan di atasnya. Paling tajam dan bagus untuk dicetak, " +
        "tetapi HP ikut menghaluskan sehingga bisa sedikit berbeda dari layar."
private const val SCREEN_EXPLAINED =
    "Menyimpan persis gambar yang Anda lihat di layar sebelum memotret, termasuk warna dan bintiknya. " +
        "Ukurannya lebih kecil, sekitar 3 MP, cukup untuk media sosial."
