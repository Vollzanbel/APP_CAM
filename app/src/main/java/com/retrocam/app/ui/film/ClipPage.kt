package com.retrocam.app.ui.film

import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.ui.LoadingLine
import com.retrocam.app.ui.theme.RetroTextSecondary

/** A video among the pages of the viewer: its first picture, and as soon as somebody wants it the video itself. */
@Composable
internal fun ClipPage(
    source: Uri,
    /** Microseconds. */
    length: Long,
    /** This page is the one on the screen. */
    active: Boolean,
    description: String,
    owner: LifecycleOwner,
    loadPoster: suspend () -> ImageBitmap?,
) {
    val context = LocalContext.current
    var poster by remember(source) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(source) { mutableStateOf(false) }
    var player by remember(source) { mutableStateOf<ClipPlayer?>(null) }
    var moving by remember(source, player) { mutableStateOf(false) }

    LaunchedEffect(source) {
        poster = loadPoster()
        failed = poster == null
    }
    // A player takes a decoder of the phone, so it goes as soon as its page does.
    LaunchedEffect(active) { if (!active) player = null }
    DisposableEffect(player) {
        val mine = player
        onDispose { mine?.release() }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val picture = poster
        if (picture != null) {
            Box(Modifier.aspectRatio(picture.width / picture.height.toFloat(), matchHeightConstraintsFirst = picture.height > picture.width)) {
                player?.let { mine ->
                    FollowClip(mine)
                    ClipView(mine, onPicture = { moving = true }, Modifier.fillMaxSize())
                }
                if (!moving) Image(bitmap = picture, contentDescription = description, modifier = Modifier.fillMaxSize())
            }
            val known = if (length > 0L) length else 1L
            ClipFace(
                playing = player?.isPlaying == true,
                place = player?.place ?: 0L,
                length = known,
                onToggle = { (player ?: ClipPlayer(context, source, owner) { failed = true }.also { player = it }).toggle() },
                onPlace = { (player ?: ClipPlayer(context, source, owner) { failed = true }.also { player = it }).wind(it) },
            )
        } else if (!failed) {
            LoadingLine(Modifier.width(120.dp))
        }
        if (failed) Text(text = "Video ini tidak bisa diputar.", style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary)
    }
}

/** Where the pictures of [player] appear. [onPicture] is called for every new one. */
@Composable
private fun ClipView(player: ClipPlayer, onPicture: () -> Unit, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var surface: Surface? = null

                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        surface = Surface(texture).also(player::show)
                    }

                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit

                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = onPicture()

                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        player.show(null)
                        surface?.release()
                        return true
                    }
                }
            }
        },
    )
}
