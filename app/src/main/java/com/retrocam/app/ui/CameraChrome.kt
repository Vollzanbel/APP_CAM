package com.retrocam.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.FlashSetting
import com.retrocam.app.camera.SelfTimer
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroSurfaceBorder
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary

/** Places the camera screen parts; the viewfinder always gets the space that is left. */
@Composable
fun CameraLayout(
    landscape: Boolean,
    quickActions: @Composable () -> Unit,
    viewfinder: @Composable () -> Unit,
    lensControls: @Composable () -> Unit,
    recipe: @Composable () -> Unit,
    shutter: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (landscape) {
        Row(modifier = modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            quickActions()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { viewfinder() }
                Box(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
                ) { lensControls() }
            }
            Column(
                modifier = Modifier
                    .width(248.dp)
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            ) {
                recipe()
                shutter()
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            quickActions()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) { viewfinder() }
            Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) { lensControls() }
            Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)) { recipe() }
            Box(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 12.dp)) { shutter() }
        }
    }
}

/**
 * Entries of the turning menu. The first one starts in the middle and the last ones sit to its left,
 * so the choices used most often are visible right away.
 */
@Composable
fun CameraQuickActions(
    hasFlash: Boolean,
    flash: FlashSetting,
    timer: SelfTimer,
    customRatio: Boolean,
    templateActive: Boolean,
    proActive: Boolean,
    gridEnabled: Boolean,
    dateStampEnabled: Boolean,
    onCycleFlash: () -> Unit,
    onCycleTimer: () -> Unit,
    onOpenRatio: () -> Unit,
    onOpenTemplates: () -> Unit,
    onTogglePro: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleDateStamp: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleAi: () -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    aiActive: Boolean = false,
) {
    val items = listOf(
        WheelItem(
            icon = AppIcon.ASSISTANT,
            label = "AI",
            description = if (aiActive) "Matikan mode AI" else "Nyalakan mode AI, saran gaya untuk gambar ini",
            onClick = onToggleAi,
            active = aiActive,
        ),
        WheelItem(AppIcon.TEMPLATE, "Susunan", "Susunan foto", onOpenTemplates, active = templateActive),
        WheelItem(
            icon = AppIcon.PRO,
            label = "Pro",
            description = if (proActive) "Matikan mode Pro" else "Nyalakan mode Pro",
            onClick = onTogglePro,
            active = proActive,
        ),
        WheelItem(AppIcon.RATIO, "Rasio", "Rasio foto", onOpenRatio, active = customRatio),
        WheelItem(
            icon = AppIcon.DATE,
            label = "Tanggal",
            description = if (dateStampEnabled) "Matikan cap tanggal" else "Nyalakan cap tanggal",
            onClick = onToggleDateStamp,
            active = dateStampEnabled,
        ),
        WheelItem(
            icon = AppIcon.GRID,
            label = "Garis",
            description = if (gridEnabled) "Matikan garis bantu" else "Nyalakan garis bantu",
            onClick = onToggleGrid,
            active = gridEnabled,
        ),
        WheelItem(AppIcon.SETTINGS, "Atur", "Pengaturan", onOpenSettings),
        WheelItem(
            icon = AppIcon.TIMER,
            label = "Timer",
            description = timer.label,
            onClick = onCycleTimer,
            active = timer != SelfTimer.OFF,
            badge = timer.seconds.takeIf { it > 0 }?.toString(),
        ),
        WheelItem(
            icon = when (flash) {
                FlashSetting.OFF -> AppIcon.FLASH_OFF
                FlashSetting.AUTO -> AppIcon.FLASH_AUTO
                FlashSetting.ON -> AppIcon.FLASH_ON
                FlashSetting.TORCH -> AppIcon.TORCH
            },
            label = "Flash",
            description = if (hasFlash) flash.label else "Kamera ini tidak punya flash",
            onClick = onCycleFlash,
            active = hasFlash && flash != FlashSetting.OFF,
            enabled = hasFlash,
        ),
    )
    IconWheel(items = items, vertical = vertical, modifier = modifier)
}

/** Active combination: the camera on its own line, lens and film below, [stacked] where the column is narrow. */
@Composable
fun RecipeSummary(
    camera: CameraSpec?,
    lens: LensSpec?,
    film: FilmSpec?,
    onOpenPicker: (PickerTab) -> Unit,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
    comboActive: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClickLabel = "Ganti kamera") { onOpenPicker(PickerTab.CAMERA) }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (camera != null) CameraArt(camera = camera, modifier = Modifier.size(34.dp))
                Text(
                    text = camera?.let(CameraNames::short) ?: "Pilih kamera",
                    style = MaterialTheme.typography.titleMedium,
                    color = RetroTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                )
                if (!stacked) {
                    LineIcon(icon = AppIcon.CHEVRON, tint = RetroTextSecondary, modifier = Modifier.size(18.dp))
                }
            }
            ViewfinderChip(
                text = "Paket",
                active = comboActive,
                icon = AppIcon.COMBO,
                onClick = { onOpenPicker(PickerTab.COMBO) },
                container = RetroSurface,
            )
        }
        val lensPart = @Composable { partModifier: Modifier ->
            RecipePart(
                text = lens?.displayName ?: "Lensa",
                actionLabel = "Ganti lensa",
                onClick = { onOpenPicker(PickerTab.LENS) },
                modifier = partModifier,
            ) {
                if (lens != null) LensArt(lens = lens, modifier = Modifier.size(26.dp))
            }
        }
        val filmPart = @Composable { partModifier: Modifier ->
            RecipePart(
                text = film?.displayName ?: "Film",
                actionLabel = "Ganti film",
                onClick = { onOpenPicker(PickerTab.FILM) },
                modifier = partModifier,
            ) {
                if (film != null) FilmArt(film = film, modifier = Modifier.size(26.dp))
            }
        }
        if (stacked) {
            lensPart(Modifier.fillMaxWidth())
            filmPart(Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lensPart(Modifier.weight(1f))
                filmPart(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RecipePart(
    text: String,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RetroSurface)
            .clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = RetroTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** What the button in the middle does; [label] is written on it. */
enum class ShutterMode(val label: String?) {
    PHOTO(null),
    AI("AI"),
    PRO("PRO"),
}

/** Last photo, shutter, and camera flip. [progress] is the photo number inside a template, like "2/4". */
@Composable
fun ShutterRow(
    latestPhoto: ImageBitmap?,
    isCapturing: Boolean,
    countingDown: Boolean,
    onOpenGallery: () -> Unit,
    onShutter: () -> Unit,
    onFlipCamera: () -> Unit,
    modifier: Modifier = Modifier,
    progress: String? = null,
    mode: ShutterMode = ShutterMode.PHOTO,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(RetroSurface)
                .clickable(role = Role.Button, onClick = onOpenGallery)
                .semantics { contentDescription = "Buka galeri" },
            contentAlignment = Alignment.Center,
        ) {
            if (latestPhoto != null) {
                Image(
                    bitmap = latestPhoto,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LineIcon(icon = AppIcon.GALLERY, tint = RetroTextPrimary)
            }
        }

        val press = remember { MutableInteractionSource() }
        val scanning = mode == ShutterMode.AI && !countingDown
        val color by animateColorAsState(if (isCapturing || scanning) RetroAmber else RetroTextPrimary, tween(200), label = "shutter")
        val inner by animateDpAsState(if (countingDown) 30.dp else if (isCapturing) 50.dp else 62.dp, tween(160), label = "size")
        val corner by animateDpAsState(if (countingDown) 8.dp else 31.dp, tween(160), label = "corner")
        Box(
            modifier = Modifier
                .springyPress(press)
                .size(78.dp)
                .clip(CircleShape)
                .border(3.dp, color, CircleShape)
                .clickable(interactionSource = press, indication = ripple(), enabled = !isCapturing, role = Role.Button, onClick = onShutter)
                .semantics {
                    contentDescription = when {
                        isCapturing -> "Menyimpan foto"
                        countingDown -> "Batalkan timer"
                        scanning -> "Minta saran AI untuk gambar ini"
                        progress != null -> "Ambil foto $progress"
                        else -> "Ambil foto"
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(inner)
                    .clip(RoundedCornerShape(corner))
                    .background(color),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(targetState = if (countingDown) null else mode.label, animationSpec = tween(200), label = "mode") { label ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (label != null) {
                            Text(
                                text = label,
                                style = if (progress == null || scanning) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                                color = RetroDarkBackground,
                            )
                        }
                        if (progress != null && !countingDown && !scanning) {
                            Text(text = progress, style = MaterialTheme.typography.titleSmall, color = RetroDarkBackground)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(RetroSurface)
                .clickable(role = Role.Button, onClick = onFlipCamera)
                .semantics { contentDescription = "Ganti kamera depan atau belakang" },
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(icon = AppIcon.FLIP, tint = RetroTextPrimary)
        }
    }
}

/** Small label, translucent by default so it can lie on top of the viewfinder. */
@Composable
fun ViewfinderChip(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    icon: AppIcon? = null,
    onClick: (() -> Unit)? = null,
    container: Color = Color.Black.copy(alpha = 0.5f),
    enabled: Boolean = true,
) {
    val tint = if (active) RetroAmber else Color.White
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = 36.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) LineIcon(icon = icon, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Seconds left before the timer takes the photo, with a reminder that a tap on the picture stops it. */
@Composable
fun CountdownNumber(seconds: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(132.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = seconds.toString(), style = MaterialTheme.typography.displayMedium, color = Color.White)
        Text(text = "Ketuk untuk batal", style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

/** Message floating over the viewfinder. It must never take layout space: resizing the viewfinder reopens the camera. */
@Composable
fun ViewfinderMessage(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else Color.White,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.66f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun GridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        for (seg in GridOverlayMath.computeRuleOfThirdsLines(size.width, size.height)) {
            val start = Offset(seg.startX, seg.startY)
            val end = Offset(seg.endX, seg.endY)
            drawLine(color = Color.Black.copy(alpha = 0.28f), start = start, end = end, strokeWidth = 2.5f)
            drawLine(color = Color.White.copy(alpha = 0.48f), start = start, end = end, strokeWidth = 1.2f)
        }
    }
}

/** Focus frame at a normalized viewfinder position; drawn thicker while AE/AF is locked. */
@Composable
fun FocusFrame(u: Float, v: Float, locked: Boolean, modifier: Modifier = Modifier) {
    // Closes in on the spot, like a lens finding its focus.
    val closing = remember(u, v, locked) { Animatable(1.35f) }
    LaunchedEffect(closing) { closing.animateTo(1f, tween(220)) }
    Canvas(modifier = modifier) {
        val side = 68.dp.toPx() * closing.value
        val corner = 16.dp.toPx()
        val width = (if (locked) 2.5f else 1.5f).dp.toPx()
        val left = u * size.width - side / 2f
        val top = v * size.height - side / 2f
        for ((x, dx) in listOf(left to corner, left + side to -corner)) {
            for ((y, dy) in listOf(top to corner, top + side to -corner)) {
                drawLine(RetroAmber, Offset(x, y), Offset(x + dx, y), strokeWidth = width)
                drawLine(RetroAmber, Offset(x, y), Offset(x, y + dy), strokeWidth = width)
            }
        }
        if (locked) {
            drawRect(
                color = RetroAmber.copy(alpha = 0.35f),
                topLeft = Offset(left, top),
                size = Size(side, side),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

@Composable
fun CameraPermissionPrompt(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RetroDarkBackground)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(RetroSurface)
                .border(1.dp, RetroSurfaceBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CameraTypeIcon(iconType = "slr_film", tint = RetroAmber, modifier = Modifier.size(40.dp))
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "Izinkan akses kamera", style = MaterialTheme.typography.titleLarge, color = RetroTextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "RetroCam memakai kamera untuk menampilkan gambar langsung dan mengambil foto.",
            style = MaterialTheme.typography.bodyMedium,
            color = RetroTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        PrimaryButton(text = "Izinkan kamera", onClick = onRequest)
    }
}
