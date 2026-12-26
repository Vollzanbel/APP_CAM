package com.retrocam.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.camera.CameraControlsMath
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.camera.FlashSetting
import com.retrocam.app.camera.ProMath
import com.retrocam.app.camera.SelfTimer
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.ui.film.filmReadouts
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.DeskSize
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.NameRing
import com.retrocam.app.ui.kit.Readout
import com.retrocam.app.ui.kit.ReadoutRow
import com.retrocam.app.ui.kit.RoundKey
import com.retrocam.app.ui.kit.ShutterFace
import com.retrocam.app.ui.kit.ShutterKey
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.bodyPaint
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.kit.pushKey
import com.retrocam.app.ui.pro.GridKind
import com.retrocam.app.ui.theme.AppFonts
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.Finish
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroError
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlin.math.abs

/** Heights of the parts below the picture; they never depend on what is shown, because a resized viewfinder reopens the camera. */
enum class PanelSize(val upperRow: Dp, val lowerRow: Dp, val ring: Dp, val modes: Dp, val shutter: Dp, val gap: Dp) {
    NORMAL(44.dp, 40.dp, 56.dp, 38.dp, 84.dp, 8.dp),

    /** For short screens, which need the space for the picture. */
    COMPACT(38.dp, 36.dp, 48.dp, 32.dp, 70.dp, 5.dp),
    ;

    /** A desk of the same height, so changing to it leaves the picture alone. */
    val desk: DeskSize = DeskSize(upperRow, lowerRow, ring)
}

/** Places the parts of the camera screen; the viewfinder always gets the space that is left. */
@Composable
fun CameraLayout(
    landscape: Boolean,
    menu: @Composable () -> Unit,
    viewfinder: @Composable () -> Unit,
    panel: @Composable () -> Unit,
    shutter: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    size: PanelSize = PanelSize.NORMAL,
) {
    if (landscape) {
        Row(modifier = modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            menu()
            Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 6.dp), contentAlignment = Alignment.Center) { viewfinder() }
            Column(modifier = Modifier.width(316.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                panel()
                Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = size.gap)) { shutter() }
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            menu()
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { viewfinder() }
            Spacer(Modifier.height(size.gap))
            panel()
            Box(modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 4.dp, bottom = size.gap + 4.dp)) { shutter() }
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
    comboActive: Boolean,
    gridEnabled: Boolean,
    dateStampEnabled: Boolean,
    onCycleFlash: () -> Unit,
    onCycleTimer: () -> Unit,
    onOpenRatio: () -> Unit,
    onOpenCombos: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleDateStamp: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    /** For a video: themes take the place of packages, and the flash is a light that stays on. */
    films: Boolean = false,
    /** How many exposures go onto one piece of film; 0 while every photo stands alone. Null when there is no choice. */
    exposures: Int? = null,
    onToggleExposures: () -> Unit = {},
) {
    val items = listOfNotNull(
        if (films) {
            WheelItem(AppIcon.VIDEO, "Tema", "Daftar tema video", onOpenCombos, active = comboActive)
        } else {
            WheelItem(AppIcon.COMBO, "Paket", "Daftar paket gaya", onOpenCombos, active = comboActive)
        },
        WheelItem(AppIcon.RATIO, if (films) "Bentuk" else "Rasio", if (films) "Bentuk video" else "Rasio foto", onOpenRatio, active = customRatio),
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
        exposures?.let {
            WheelItem(
                icon = AppIcon.LAYERS,
                label = "Ganda",
                description = if (it > 0) "Matikan paparan ganda" else "Nyalakan paparan ganda",
                onClick = onToggleExposures,
                active = it > 0,
                badge = it.takeIf { count -> count > 0 }?.toString(),
            )
        },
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
            }.let { if (films) AppIcon.TORCH else it },
            label = if (films) "Lampu" else "Flash",
            description = when {
                !hasFlash -> "Kamera ini tidak punya flash"
                films -> if (flash == FlashSetting.TORCH) "Matikan lampu" else "Nyalakan lampu"
                else -> flash.label
            },
            onClick = onCycleFlash,
            active = hasFlash && flash != FlashSetting.OFF,
            enabled = hasFlash,
        ),
    )
    IconWheel(items = items, vertical = vertical, modifier = modifier)
}

/** Camera, lens, and film with their pictures. */
fun equipmentReadouts(look: LookChoice): List<Readout<Dial>> = listOf(
    Readout(Dial.CAMERA, Dial.CAMERA.label, look.camera?.let(CameraNames::short) ?: "Pilih", weight = 1.3f, opens = true) {
        look.camera?.let { CameraArt(it, Modifier.size(37.dp, 27.dp)) }
    },
    Readout(Dial.LENS, Dial.LENS.label, look.lens?.displayName ?: "Pilih", opens = true) {
        look.lens?.let { LensArt(it, Modifier.size(28.dp, 21.dp)) }
    },
    Readout(Dial.FILM, Dial.FILM.label, look.film?.displayName ?: "Pilih", opens = true) {
        look.film?.let { FilmArt(it, Modifier.size(28.dp, 21.dp)) }
    },
)

fun effectReadout(strength: LookStrength): Readout<Dial> =
    Readout(Dial.EFFECT, Dial.EFFECT.label, "${strength.percent(LookPart.ALL)}%", changed = strength != LookStrength.FULL, opens = true)

fun comboReadout(look: LookChoice): Readout<Dial> =
    Readout(Dial.COMBO, Dial.COMBO.label, look.named.name ?: "Bebas", weight = 1.35f, opens = true)

/** The values of the second row; which ones depends on the [mode]. */
fun valueReadouts(mode: CameraMode, look: LookChoice, camera: CameraValues): List<Readout<Dial>> {
    val zoom = Readout(Dial.ZOOM, Dial.ZOOM.label, CameraControlsMath.formatZoom(camera.zoom), changed = abs(camera.zoom - 1f) > 0.04f, enabled = camera.zoomBounds.supported)
    // With ISO and time set by hand there is nothing left to correct; the field then is the light meter.
    val light = if (camera.pro.fullyManual) {
        Readout(Dial.LIGHT, "Meter", camera.stops?.let(ProMath::formatStops) ?: "-", changed = abs(camera.stops ?: 0f) >= 0.5f)
    } else {
        Readout(
            key = Dial.LIGHT,
            label = if (mode.hasDesk) "EV" else Dial.LIGHT.label,
            value = ExposureCompensationMath.formatEv(camera.ev).removeSuffix(" EV"),
            changed = abs(camera.ev) >= 0.05f,
            enabled = camera.evBounds.supported,
        )
    }
    return when (mode) {
        CameraMode.PRO, CameraMode.VIDEO_PRO -> proReadouts(camera) + light + zoom + effectReadout(look.strength)
        CameraMode.VIDEO -> camera.film?.let(::filmReadouts).orEmpty() + zoom + light + effectReadout(look.strength)
        CameraMode.TEMPLATE -> listOf(
            Readout(Dial.TEMPLATE, Dial.TEMPLATE.label, camera.template?.displayName ?: "Pilih", weight = 1.7f, opens = true),
            Readout(Dial.FILL, Dial.FILL.label, "Galeri", enabled = camera.template != null),
            Readout(Dial.ARRANGE, Dial.ARRANGE.label, "Meja", enabled = camera.template != null),
            zoom,
            light,
            effectReadout(look.strength),
        )
        else -> listOf(zoom, light, effectReadout(look.strength), comboReadout(look))
    }
}

/** The values of the camera. An A behind the name says that the camera has chosen the value. */
private fun proReadouts(camera: CameraValues): List<Readout<Dial>> {
    val limits = camera.limits
    val settings = camera.pro
    val exposure = camera.exposure
    fun item(dial: Dial, value: String?): Readout<Dial> {
        val pro = checkNotNull(dial.pro)
        val auto = settings.isAuto(pro)
        val label = if (dial == Dial.FOCUS) (if (auto) "AF" else "MF") else if (auto) "${dial.label} A" else dial.label
        return Readout(dial, label, if (limits.supports(pro)) value ?: "Auto" else "-", changed = !auto, enabled = limits.supports(pro))
    }
    return listOf(
        item(Dial.ISO, exposure?.let { shown -> ProMath.isoStops(limits).let { it.getOrNull(ProMath.nearestIso(it, shown.iso)) } }?.toString()),
        item(Dial.SHUTTER, exposure?.let { ProMath.formatShutter(ProMath.standardShutter(it.shutterNs, limits)) }),
        item(Dial.WHITE_BALANCE, if (limits.whitePoint == null) settings.whiteBalance.label else (settings.kelvin ?: camera.reading.kelvin)?.let { "$it K" }),
        item(Dial.FOCUS, (settings.focus ?: camera.reading.focus)?.let { ProMath.formatFocus(it, limits) }),
    )
}

/**
 * Two rows that show the values and the ring that turns the chosen one. Touching the chosen value again calls
 * [onOpen], and so does the first touch on one that does something at once.
 */
@Composable
fun ControlPanel(
    upper: List<Readout<Dial>>,
    lower: List<Readout<Dial>>,
    dial: Dial,
    onDial: (Dial) -> Unit,
    onOpen: (Dial) -> Unit,
    ring: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    size: PanelSize = PanelSize.NORMAL,
) {
    val choose = { choice: Dial -> if (choice == dial || choice.acts) onOpen(choice) else onDial(choice) }
    Column(modifier = modifier.fillMaxWidth()) {
        Hairline()
        ReadoutRow(items = upper, selected = dial, onSelect = choose, height = size.upperRow)
        Hairline()
        ReadoutRow(items = lower, selected = dial, onSelect = choose, height = size.lowerRow, dense = lower.size > 5)
        Box(Modifier.fillMaxWidth().height(size.ring)) { ring() }
    }
}

@Composable
fun ModeRing(mode: CameraMode, onMode: (CameraMode) -> Unit, modifier: Modifier = Modifier, height: Dp = 38.dp) {
    val modes = CameraMode.entries
    NameRing(
        label = "Mode kamera",
        names = remember { modes.map { it.label.uppercase() } },
        selected = mode.ordinal,
        onSelect = { onMode(modes[it]) },
        modifier = modifier,
        step = 92.dp,
        height = height,
        endless = false,
        style = Engraving.mark,
        metal = false,
    )
}

/** What the button in the middle does; [label] is engraved on it. */
enum class ShutterMode(val label: String?) {
    PHOTO(null),
    AI("AI"),
    PRO("PRO"),

    /** Every place of a layout has its photo; the button opens the desk. */
    ARRANGE("ATUR"),
}

/**
 * Last photo, shutter, and camera flip. [progress] is the photo number inside a template, like "2/4". While
 * the shutter of the camera stands open for long, the button is [stoppable] and closes it.
 */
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
    size: Dp = 84.dp,
    stoppable: Boolean = false,
) {
    val scanning = mode == ShutterMode.AI && !countingDown
    val stops = countingDown || stoppable
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        LastPrint(photo = latestPhoto, onClick = onOpenGallery)
        ShutterKey(
            face = if (stops) ShutterFace.STOP else if (scanning) ShutterFace.SCAN else ShutterFace.PHOTO,
            description = when {
                stoppable -> "Hentikan bukaan rana"
                isCapturing -> "Menyimpan foto"
                countingDown -> "Batalkan timer"
                scanning -> "Minta saran AI untuk gambar ini"
                mode == ShutterMode.ARRANGE -> "Atur dan simpan susunan"
                progress != null -> "Ambil foto $progress"
                else -> "Ambil foto"
            },
            onClick = onShutter,
            label = if (stops) null else mode.label,
            detail = if (stops || scanning) null else progress,
            busy = isCapturing && !stoppable,
            size = size,
        )
        RoundKey(description = "Ganti kamera depan atau belakang", onClick = onFlipCamera, size = 54.dp) {
            LineIcon(icon = AppIcon.FLIP, tint = Finish.current.ringInk)
        }
    }
}

/** The last photo as a small paper print, dropped a little crooked onto the body. */
@Composable
internal fun LastPrint(photo: ImageBitmap?, onClick: () -> Unit) {
    val drop = remember(photo) { Animatable(if (photo == null) 1f else 0f) }
    LaunchedEffect(drop) { drop.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f)) }
    Box(
        modifier = Modifier
            .size(54.dp)
            .pushKey(depth = 0.08f, onClick = onClick)
            .semantics { contentDescription = "Buka galeri" }
            .graphicsLayer {
                rotationZ = -3f - 7f * (1f - drop.value)
                scaleX = 1.25f - 0.25f * drop.value
                scaleY = scaleX
                alpha = drop.value.coerceIn(0f, 1f)
                shadowElevation = 3.dp.toPx()
            }
            .background(Paper)
            .padding(start = 3.dp, end = 3.dp, top = 3.dp, bottom = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(bitmap = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(Color(0xFF2A2622)), contentAlignment = Alignment.Center) {
                LineIcon(icon = AppIcon.GALLERY, tint = Paper, modifier = Modifier.size(20.dp))
            }
        }
    }
}

internal val Paper = Color(0xFFF3EDE1)

/** Rounds the corners of the live picture, which no clip can reach, by painting the body over them. */
@Composable
fun FinderCornersMask(modifier: Modifier = Modifier) {
    val color = Finish.current.body
    Canvas(modifier = modifier) {
        val radius = 3.dp.toPx()
        val whole = Path().apply { addRect(Rect(Offset.Zero, size)) }
        val inner = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), radius, radius)) }
        drawPath(Path.combine(PathOperation.Difference, whole, inner), color)
        drawRoundRect(Color.White.copy(alpha = 0.10f), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius), style = Stroke(1.dp.toPx()))
    }
}

/** A small plate with a few words, translucent by default so it can lie on the picture. */
@Composable
fun ViewfinderChip(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    icon: AppIcon? = null,
    onClick: (() -> Unit)? = null,
    container: Color = Color.Black.copy(alpha = 0.55f),
    enabled: Boolean = true,
) {
    val tint = if (active) RetroAccent else Color.White
    Row(
        modifier = modifier
            .then(if (onClick != null) Modifier.pushKey(enabled = enabled, depth = 0.04f, onClick = onClick) else Modifier)
            .clip(Corners.key)
            .background(container)
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = if (onClick != null) 38.dp else 28.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) LineIcon(icon = icon, tint = tint, modifier = Modifier.size(15.dp))
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, softWrap = false)
    }
}

/** Seconds left before the timer takes the photo, with a reminder that a tap on the picture stops it. */
@Composable
fun CountdownNumber(seconds: Int, modifier: Modifier = Modifier) {
    val beat = remember(seconds) { Animatable(1.16f) }
    LaunchedEffect(beat) { beat.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f)) }
    Column(
        modifier = modifier
            .clip(Corners.key)
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = seconds.toString(),
            style = Engraving.digits.copy(fontSize = 64.sp, lineHeight = 66.sp, fontFamily = AppFonts.digits),
            color = RetroAccent,
            modifier = Modifier.graphicsLayer {
                scaleX = beat.value
                scaleY = beat.value
            },
        )
        Text(text = "Ketuk untuk batal", style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

/** Message floating over the viewfinder. It must never take layout space: resizing the viewfinder reopens the camera. */
@Composable
fun ViewfinderMessage(text: String, isError: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) RetroError else Color.White,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(Corners.key)
            .background(Color.Black.copy(alpha = 0.68f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun GridOverlay(modifier: Modifier = Modifier, kind: GridKind = GridKind.THIRDS) {
    Canvas(modifier = modifier) {
        for (seg in GridOverlayMath.lines(kind, size.width, size.height)) {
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
    val closing = remember(u, v, locked) { Animatable(1.42f) }
    LaunchedEffect(closing) { closing.animateTo(1f, tween(240)) }
    Canvas(modifier = modifier) {
        val side = 68.dp.toPx() * closing.value
        val corner = 14.dp.toPx()
        val width = (if (locked) 2.5f else 1.6f).dp.toPx()
        val left = u * size.width - side / 2f
        val top = v * size.height - side / 2f
        for ((x, dx) in listOf(left to corner, left + side to -corner)) {
            for ((y, dy) in listOf(top to corner, top + side to -corner)) {
                drawLine(RetroAccent, Offset(x, y), Offset(x + dx, y), strokeWidth = width)
                drawLine(RetroAccent, Offset(x, y), Offset(x, y + dy), strokeWidth = width)
            }
        }
        if (locked) drawRect(color = RetroAccent.copy(alpha = 0.35f), topLeft = Offset(left, top), size = Size(side, side), style = Stroke(width = 1.dp.toPx()))
    }
}

@Composable
fun CameraPermissionPrompt(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .bodyPaint()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EngravedLabel("RetroCam", style = Engraving.markLarge, color = RetroAccent)
        Spacer(modifier = Modifier.height(18.dp))
        Text(text = engraved("Izinkan akses kamera", MaterialTheme.typography.titleLarge), style = MaterialTheme.typography.titleLarge, color = RetroTextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "RetroCam memakai kamera untuk menampilkan gambar langsung dan mengambil foto.",
            style = MaterialTheme.typography.bodyMedium,
            color = RetroTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        TextKey(text = "Izinkan kamera", onClick = onRequest, tone = KeyTone.MAIN)
    }
}
