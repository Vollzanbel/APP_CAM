package com.retrocam.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.ui.kit.AskDialog
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.Cover
import com.retrocam.app.ui.kit.DeskLine
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroTextFaint
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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

/** What is exposed along the edge of a film next to a picture: its [number] and the name of the film. */
data class FilmEdge(val number: String, val film: String)

/**
 * One frame of a contact sheet: perforation above and below, the picture in between, and the edge print.
 * Neighbours join up to a strip. The photo looked at last is circled with a grease pencil.
 */
@Composable
fun GalleryTile(
    photo: ImageBitmap?,
    failed: Boolean,
    label: String,
    edge: FilmEdge,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circled: Boolean = false,
    /** How long the video lasts, such as "0:12"; null for a photo. */
    length: String? = null,
) {
    val body = RetroDarkBackground
    val accent = RetroAccent
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(FilmBase)
                drawPerforation(body)
            }
            .pushKey(depth = 0.03f, onClick = onClick)
            .semantics { contentDescription = if (length == null) label else "Video $length, $label" }
            .padding(top = PerforationHeight),
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .drawWithContent {
                    drawContent()
                    if (circled) drawGreasePencil(accent)
                },
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) {
                Image(bitmap = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF1D1712)), contentAlignment = Alignment.Center) {
                    if (failed) Text(text = "Gagal memuat", style = MaterialTheme.typography.labelMedium, color = RetroTextSecondary)
                }
            }
            if (length != null) LengthMark(length, Modifier.align(Alignment.BottomEnd).padding(5.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(PerforationHeight + EdgePrintHeight).padding(start = 5.dp, end = 5.dp, top = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EngravedText(edge.number, color = EdgePrint, style = Engraving.label)
            Text(
                text = engraved(edge.film.uppercase(), Engraving.label),
                style = Engraving.label,
                color = EdgePrint.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f).clearAndSetSemantics { },
            )
        }
    }
}

/** Tells a video from a photo. */
@Composable
private fun LengthMark(length: String, modifier: Modifier) {
    Row(
        modifier = modifier.clip(Corners.key).background(Color.Black.copy(alpha = 0.62f)).clearAndSetSemantics { }.padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon = AppIcon.PLAY, tint = RetroAccent, modifier = Modifier.size(9.dp))
        Text(text = length, style = Engraving.digits.copy(fontSize = 11.sp, lineHeight = 12.sp), color = Color.White, maxLines = 1, softWrap = false)
    }
}

private fun DrawScope.drawPerforation(hole: Color) {
    val pitch = 11.dp.toPx()
    val holeSize = Size(6.5.dp.toPx(), 5.dp.toPx())
    val corner = CornerRadius(1.6.dp.toPx())
    val count = (size.width / pitch).roundToInt().coerceAtLeast(1)
    val step = size.width / count
    val above = (PerforationHeight.toPx() - holeSize.height) / 2f
    for (index in 0 until count) {
        val x = step * (index + 0.5f) - holeSize.width / 2f
        drawRoundRect(hole, Offset(x, above), holeSize, corner)
        drawRoundRect(hole, Offset(x, size.height - above - holeSize.height), holeSize, corner)
    }
}

/** A quick loop drawn by hand: it does not close, and its line gets thinner and thicker. */
private fun DrawScope.drawGreasePencil(color: Color) {
    val points = 46
    var before: Offset? = null
    for (index in 0..points) {
        val part = index / points.toFloat()
        val angle = (-1.9f + part * 6.75f)
        val wobble = 1f + 0.035f * sin(part * 9.5f) - 0.05f * part
        val at = Offset(
            center.x + cos(angle) * size.width * 0.445f * wobble,
            center.y + sin(angle) * size.height * 0.415f * (2f - wobble),
        )
        before?.let { drawLine(color.copy(alpha = 0.9f), it, at, strokeWidth = (2.4f + 1.1f * sin(part * 7f)).dp.toPx(), cap = StrokeCap.Round) }
        before = at
    }
}

private val PerforationHeight = 11.dp
private val EdgePrintHeight = 15.dp
private val FilmBase = Color(0xFF241A12)
private val EdgePrint = Color(0xFFE8A24A)

@Composable
fun GalleryEmpty(onTakePhoto: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LineIcon(icon = AppIcon.GALLERY, tint = RetroTextFaint, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(18.dp))
        Text(text = "Rolnya masih kosong", style = MaterialTheme.typography.titleLarge, color = RetroTextPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Foto dan video yang Anda buat dengan RetroCam akan muncul di sini.",
            style = MaterialTheme.typography.bodyMedium,
            color = RetroTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        TextKey(text = "Ambil foto", onClick = onTakePhoto, tone = KeyTone.MAIN)
    }
}

/** What can be done with everything on the phone, not only with what was made here: a new look, or a layout of several photos. */
@Composable
fun PhonePhotoKeys(onEdit: () -> Unit, onArrange: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            PhonePhotoKey(AppIcon.EDIT, "Edit dari HP", "Beri gaya pada foto atau video lama", onEdit, Modifier.weight(1f))
            DeskLine()
            PhonePhotoKey(AppIcon.TEMPLATE, "Susun foto dari HP", "Gabungkan jadi satu gambar", onArrange, Modifier.weight(1f))
        }
        Hairline()
    }
}

@Composable
private fun PhonePhotoKey(icon: AppIcon, title: String, text: String, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .pushKey(depth = 0.02f, onClick = onClick)
            .padding(start = 16.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        LineIcon(icon = icon, tint = RetroAccent, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = RetroTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = RetroTextSecondary)
        }
    }
}

/** A video that still gets its look; it joins the others as soon as that is done. */
@Composable
fun DevelopingLine(text: String, part: Float, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(icon = AppIcon.LENS, tint = RetroAccent, modifier = Modifier.size(16.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = RetroTextPrimary, maxLines = 1)
            LoadingLine(Modifier.weight(1f), progress = part)
        }
        Hairline()
    }
}

/** Deleting cannot be undone, so it always takes a second tap. */
@Composable
fun DeleteDialog(isVideo: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val what = if (isVideo) "Video" else "Foto"
    AskDialog(
        title = "Hapus ${what.lowercase()} ini?",
        text = "$what akan dihapus dari HP dan tidak bisa dikembalikan.",
        confirm = "Hapus",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** One-line hint with an action, e.g. asking for access to older photos. */
@Composable
fun NoticeCard(text: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RetroSurface)
                .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = RetroTextSecondary,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            WordTab(text = actionLabel, selected = true, onClick = onAction)
        }
        Hairline()
    }
}

/**
 * Full-screen viewer: swipe for the next photo, pinch or double tap to zoom.
 * [loadPhoto] gets `detailed = true` once a photo is zoomed in, so only then the full file is decoded. For every place
 * that [isVideo], [video] shows what is there.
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
    onArrange: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isVideo: (Int) -> Boolean = { false },
    video: @Composable (index: Int, active: Boolean) -> Unit = { _, _ -> },
) {
    val pager = rememberPagerState(initialPage = startIndex) { count }
    val touch = LocalTouch.current
    var zoomed by remember { mutableStateOf(false) }

    LaunchedEffect(pager.settledPage) {
        zoomed = false
        onPageShown(pager.settledPage)
    }
    val arrived = remember { intArrayOf(startIndex) }
    LaunchedEffect(pager.currentPage) {
        if (pager.currentPage != arrived[0]) touch.feel(Feel.NOTCH, 0.8f)
        arrived[0] = pager.currentPage
    }

    Cover(modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            val current = pager.currentPage.coerceIn(0, (count - 1).coerceAtLeast(0))
            ScreenHeader(
                title = "${current + 1} dari $count",
                onBack = onClose,
                actions = {
                    val moves = isVideo(current)
                    val what = if (moves) "video" else "foto"
                    IconAction(icon = AppIcon.EDIT, label = "Edit $what", onClick = { onEdit(current) })
                    if (!moves) IconAction(icon = AppIcon.TEMPLATE, label = "Susun foto ini", onClick = { onArrange(current) })
                    IconAction(icon = AppIcon.SHARE, label = "Bagikan $what", onClick = { onShare(current) })
                    IconAction(icon = AppIcon.TRASH, label = "Hapus $what", onClick = { onDelete(current) })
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
                    .background(Color.Black)
                    .clipToBounds(),
            ) { page ->
                if (isVideo(page)) video(page, page == pager.settledPage) else ZoomablePhoto(
                    photoKey = keyOf(page),
                    description = captionOf(page).camera,
                    active = page == pager.settledPage,
                    load = { detailed -> loadPhoto(page, detailed) },
                    onZoomedChange = { if (page == pager.settledPage) zoomed = it },
                )
            }
            Hairline()
            PhotoData(captionOf(current), onReuse = { onReuse(current) })
        }
    }
}

/** The note behind a print: what the photo or the video was made with. */
@Composable
private fun PhotoData(caption: PhotoCaption, onReuse: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            DataLine("Kamera", caption.camera)
            DataLine("Lensa", caption.lens)
            DataLine("Film", caption.film)
            caption.strength?.let { DataLine("Efek", it) }
            caption.colours?.let { DataLine("Warna", it) }
            DataLine("Tema", caption.theme)
            DataLine("Format", caption.format)
            DataLine("Ganda", caption.layers)
            DataLine("Paparan", caption.exposure)
            DataLine("Tanggal", caption.date)
        }
        if (caption.reusable) TextKey(text = "Pakai gaya ini", onClick = onReuse, tone = KeyTone.MAIN)
    }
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

            else -> LoadingLine(Modifier.width(120.dp))
        }
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
