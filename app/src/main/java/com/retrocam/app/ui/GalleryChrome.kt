package com.retrocam.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** Text shown with one photo in the viewer; [reusable] when its camera, lens, and film still exist. */
data class PhotoCaption(val title: String, val recipe: String, val date: String, val reusable: Boolean = false)

@Composable
fun GalleryTile(
    photo: ImageBitmap?,
    failed: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(RetroSurface)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (failed) {
            Text(
                text = "Gagal memuat",
                style = MaterialTheme.typography.labelSmall,
                color = RetroTextSecondary,
            )
        }
    }
}

@Composable
fun GalleryEmpty(onTakePhoto: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LineIcon(icon = AppIcon.GALLERY, tint = RetroTextSecondary, modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(20.dp))
        Text(text = "Belum ada foto", style = MaterialTheme.typography.titleLarge, color = RetroTextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Foto yang Anda ambil dengan RetroCam akan muncul di sini.",
            style = MaterialTheme.typography.bodyMedium,
            color = RetroTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        PrimaryButton(text = "Ambil foto", onClick = onTakePhoto)
    }
}

/** Entry to editing any photo of the phone, not only the ones taken here. */
@Composable
fun EditPhotoRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RetroSurface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LineIcon(icon = AppIcon.EDIT, tint = RetroAmber, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Edit foto dari HP", style = MaterialTheme.typography.titleSmall, color = RetroTextPrimary)
            Text(
                text = "Beri gaya kamera, lensa, dan film pada foto lama.",
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
            )
        }
        LineIcon(icon = AppIcon.CHEVRON, tint = RetroTextSecondary, modifier = Modifier.size(18.dp))
    }
}

/** Deleting cannot be undone, so it always takes a second tap. */
@Composable
fun DeletePhotoDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroSurface,
        title = { Text(text = "Hapus foto ini?") },
        text = { Text(text = "Foto akan dihapus dari HP dan tidak bisa dikembalikan.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text(text = "Hapus", color = RetroError) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = "Batal", color = RetroTextPrimary) } },
    )
}

/** One-line hint with an action, e.g. asking for access to older photos. */
@Composable
fun NoticeCard(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RetroSurface)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = RetroTextSecondary,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
        )
        TextButton(onClick = onAction) { Text(text = actionLabel, color = RetroAmber) }
    }
}

/**
 * Full-screen viewer: swipe for the next photo, pinch or double tap to zoom.
 * [loadPhoto] gets `detailed = true` once a photo is zoomed in, so only then the full file is decoded.
 */
@Composable
fun PhotoViewer(
    count: Int,
    startIndex: Int,
    keyOf: (Int) -> Any,
    captionOf: (Int) -> PhotoCaption,
    loadPhoto: suspend (index: Int, detailed: Boolean) -> ImageBitmap?,
    onPageShown: (Int) -> Unit,
    onShare: (Int) -> Unit,
    onReuse: (Int) -> Unit,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pager = rememberPagerState(initialPage = startIndex) { count }
    var zoomed by remember { mutableStateOf(false) }

    LaunchedEffect(pager.settledPage) {
        zoomed = false
        onPageShown(pager.settledPage)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RetroDarkBackground)
            // Keeps taps from reaching the grid behind the viewer.
            .pointerInput(Unit) {},
    ) {
        val current = pager.currentPage.coerceIn(0, (count - 1).coerceAtLeast(0))
        ScreenHeader(
            title = "${current + 1} dari $count",
            onBack = onClose,
            actions = {
                IconAction(icon = AppIcon.EDIT, label = "Edit foto", onClick = { onEdit(current) })
                IconAction(icon = AppIcon.SHARE, label = "Bagikan foto", onClick = { onShare(current) })
                IconAction(icon = AppIcon.TRASH, label = "Hapus foto", onClick = { onDelete(current) })
            },
        )
        HorizontalPager(
            state = pager,
            key = keyOf,
            userScrollEnabled = !zoomed,
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds(),
        ) { page ->
            ZoomablePhoto(
                photoKey = keyOf(page),
                description = captionOf(page).title,
                active = page == pager.settledPage,
                load = { detailed -> loadPhoto(page, detailed) },
                onZoomedChange = { if (page == pager.settledPage) zoomed = it },
            )
        }
        val caption = captionOf(current)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = caption.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = RetroTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (caption.recipe.isNotEmpty()) {
                    Text(text = caption.recipe, style = MaterialTheme.typography.bodyMedium, color = RetroAmber)
                }
                Text(text = caption.date, style = MaterialTheme.typography.bodySmall, color = RetroTextSecondary)
            }
            if (caption.reusable) PrimaryButton(text = "Pakai gaya ini", onClick = { onReuse(current) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomablePhoto(
    photoKey: Any,
    description: String,
    active: Boolean,
    load: suspend (detailed: Boolean) -> ImageBitmap?,
    onZoomedChange: (Boolean) -> Unit,
) {
    var photo by remember(photoKey) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(photoKey) { mutableStateOf(false) }
    var scale by remember(photoKey) { mutableFloatStateOf(1f) }
    var offset by remember(photoKey) { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val zoomed = scale > 1.01f

    fun zoomTo(target: Float, pan: Offset = Offset.Zero) {
        scale = target.coerceIn(1f, MAX_ZOOM)
        val limitX = area.width * (scale - 1f) / 2f
        val limitY = area.height * (scale - 1f) / 2f
        offset = Offset(
            x = (offset.x + pan.x).coerceIn(-limitX, limitX),
            y = (offset.y + pan.y).coerceIn(-limitY, limitY),
        )
    }

    LaunchedEffect(photoKey, zoomed) {
        val loaded = load(zoomed)
        // Keep the smaller picture when the full file cannot be decoded.
        if (loaded != null) photo = loaded else failed = photo == null
    }
    LaunchedEffect(zoomed) { onZoomedChange(zoomed) }
    LaunchedEffect(active) { if (!active) zoomTo(1f) }

    val transform = rememberTransformableState { zoomChange, pan, _ -> zoomTo(scale * zoomChange, pan) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .pointerInput(photoKey) {
                detectTapGestures(onDoubleTap = { zoomTo(if (scale > 1.01f) 1f else DOUBLE_TAP_ZOOM) })
            }
            .transformable(state = transform, canPan = { scale > 1.01f }),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = photo
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = description,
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

            failed -> Text(
                text = "Foto ini tidak bisa dibuka.",
                style = MaterialTheme.typography.bodyMedium,
                color = RetroTextSecondary,
            )

            else -> CircularProgressIndicator(color = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(28.dp))
        }
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
