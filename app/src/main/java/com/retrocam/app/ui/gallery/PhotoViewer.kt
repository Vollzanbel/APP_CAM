package com.retrocam.app.ui.gallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.retrocam.app.ui.AppIcon
import com.retrocam.app.ui.LineIcon
import com.retrocam.app.ui.LoadingLine
import com.retrocam.app.ui.ScreenHeader
import com.retrocam.app.ui.kit.Cover
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** What is known about one photo or video in the viewer; [reusable] when its camera, lens, and film still exist. */
data class PhotoCaption(
    val camera: String,
    val lens: String = "",
    val film: String = "",
    /** Only when the look was not used at its normal strength. */
    val strength: String? = null,
    /** Only when the colours were worked on by hand. */
    val colours: String? = null,
    /** Time, aperture, ISO, and focal length, as far as they are known. */
    val exposure: String = "",
    /** Only when the film was exposed several times. */
    val layers: String = "",
    /** Only for videos: what they were made with, and what kind of file they are. */
    val theme: String = "",
    val format: String = "",
    val date: String = "",
    val reusable: Boolean = false,
)

/** Something that can be done with a photo: a short word on its key, and what a screen reader says. */
class ViewerAction(val icon: AppIcon, val word: String, val description: String, val onClick: () -> Unit)

/**
 * Full-screen viewer: swipe for the next photo, pinch or double tap to zoom, and a tap leaves nothing but the photo.
 * [loadPhoto] gets `detailed = true` once a photo is zoomed in, so only then the full file is decoded. For every place
 * that [isVideo], [video] shows what is there. On a phone held sideways everything about the photo stands beside it.
 */
@Composable
fun PhotoViewer(
    count: Int,
    startIndex: Int,
    keyOf: (Int) -> Any,
    captionOf: (Int) -> PhotoCaption,
    actionsOf: (Int) -> List<ViewerAction>,
    loadPhoto: suspend (index: Int, detailed: Boolean) -> ImageBitmap?,
    onPageShown: (Int) -> Unit,
    onReuse: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isVideo: (Int) -> Boolean = { false },
    video: @Composable (index: Int, active: Boolean) -> Unit = { _, _ -> },
) {
    val pager = rememberPagerState(initialPage = startIndex) { count }
    val touch = LocalTouch.current
    var zoomed by remember { mutableStateOf(false) }
    var bare by remember { mutableStateOf(false) }

    LaunchedEffect(pager.settledPage) {
        zoomed = false
        onPageShown(pager.settledPage)
    }
    val arrived = remember { intArrayOf(startIndex) }
    LaunchedEffect(pager.currentPage) {
        if (pager.currentPage != arrived[0]) touch.feel(Feel.NOTCH, 0.8f)
        arrived[0] = pager.currentPage
    }

    val current = pager.currentPage.coerceIn(0, (count - 1).coerceAtLeast(0))
    val title = "${current + 1} dari $count"
    // A video has keys of its own to be tapped.
    val alone = bare && !isVideo(current)

    @Composable
    fun Pages(modifier: Modifier) = HorizontalPager(
        state = pager,
        key = keyOf,
        userScrollEnabled = !zoomed,
        pageSpacing = 12.dp,
        modifier = modifier
            .background(Color.Black)
            .clipToBounds(),
    ) { page ->
        if (isVideo(page)) video(page, page == pager.settledPage) else ZoomablePhoto(
            photoKey = keyOf(page),
            description = captionOf(page).camera,
            active = page == pager.settledPage,
            load = { detailed -> loadPhoto(page, detailed) },
            onZoomedChange = { if (page == pager.settledPage) zoomed = it },
            onTap = { bare = !bare },
        )
    }

    Cover(modifier) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize()) {
                    Pages(Modifier.weight(1f).fillMaxHeight())
                    AnimatedVisibility(visible = !alone, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                        Column(Modifier.width(SIDE_WIDTH).fillMaxHeight()) {
                            ScreenHeader(title = title, onBack = onClose)
                            val caption = captionOf(current)
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                LookLines(caption)
                                TakenLines(caption)
                            }
                            if (caption.reusable) ReuseKey(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 12.dp)) { onReuse(current) }
                            Hairline()
                            val actions = actionsOf(current)
                            ViewerKeys(actions, perRow = if (actions.size > MOST_BESIDE) KEYS_BESIDE else actions.size, height = LOW_KEY)
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    AnimatedVisibility(visible = !alone, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        ScreenHeader(title = title, onBack = onClose)
                    }
                    Pages(Modifier.fillMaxWidth().weight(1f))
                    AnimatedVisibility(visible = !alone, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        Column {
                            Hairline()
                            PhotoData(captionOf(current), onReuse = { onReuse(current) })
                            Hairline()
                            val actions = actionsOf(current)
                            ViewerKeys(actions, perRow = actions.size, height = HIGH_KEY)
                        }
                    }
                }
            }
        }
    }
}

/** One key beside the other, each with its word. */
@Composable
private fun ViewerKeys(actions: List<ViewerAction>, perRow: Int, height: Dp) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        for (row in actions.chunked(perRow.coerceAtLeast(1))) {
            Row(Modifier.fillMaxWidth()) {
                for (action in row) ViewerKey(action, Modifier.weight(1f).heightIn(min = height))
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ViewerKey(action: ViewerAction, modifier: Modifier) {
    Column(
        modifier = modifier
            .pushKey(depth = 0.06f, onClick = action.onClick)
            .semantics { contentDescription = action.description }
            .padding(vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LineIcon(icon = action.icon, tint = RetroTextPrimary, modifier = Modifier.size(21.dp))
        EngravedLabel(action.word, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** The note behind a print. The key stands beside the look, so that the longer lines below it keep their full width. */
@Composable
private fun PhotoData(caption: PhotoCaption, onReuse: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { LookLines(caption) }
            if (caption.reusable) ReuseKey(onClick = onReuse)
        }
        TakenLines(caption)
    }
}

@Composable
private fun ReuseKey(modifier: Modifier = Modifier, onClick: () -> Unit) = TextKey(text = "Pakai gaya ini", onClick = onClick, tone = KeyTone.MAIN, modifier = modifier)

/** What the photo or the video was made with. */
@Composable
private fun LookLines(caption: PhotoCaption) {
    DataLine("Kamera", caption.camera)
    DataLine("Lensa", caption.lens)
    DataLine("Film", caption.film)
    caption.strength?.let { DataLine("Efek", it) }
    caption.colours?.let { DataLine("Warna", it) }
}

/** How and when it was taken. */
@Composable
private fun TakenLines(caption: PhotoCaption) {
    DataLine("Tema", caption.theme)
    DataLine("Format", caption.format)
    DataLine("Ganda", caption.layers)
    DataLine("Paparan", caption.exposure)
    DataLine("Tanggal", caption.date)
}

@Composable
private fun DataLine(label: String, value: String) {
    if (value.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        EngravedLabel(label, modifier = Modifier.width(74.dp))
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = RetroTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    onTap: () -> Unit,
) {
    var photo by remember(photoKey) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(photoKey) { mutableStateOf(false) }
    var scale by remember(photoKey) { mutableFloatStateOf(1f) }
    var offset by remember(photoKey) { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val zoomed = scale > 1.01f
    val tapped by rememberUpdatedState(onTap)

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
                detectTapGestures(onDoubleTap = { zoomTo(if (scale > 1.01f) 1f else DOUBLE_TAP_ZOOM) }, onTap = { tapped() })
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

            else -> LoadingLine(Modifier.width(120.dp))
        }
    }
}

private val SIDE_WIDTH = 304.dp

/** On a phone held sideways more keys than [MOST_BESIDE] get a second row; each is lower there, so that the lines above them have room. */
private const val MOST_BESIDE = 4
private const val KEYS_BESIDE = 3
private val HIGH_KEY = 62.dp
private val LOW_KEY = 52.dp
private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
