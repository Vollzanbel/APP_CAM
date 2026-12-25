package com.retrocam.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.CameraControlsMath
import com.retrocam.app.camera.ExposureCompensationMath
import com.retrocam.app.camera.ProDial
import com.retrocam.app.camera.ProExposure
import com.retrocam.app.camera.ProLimits
import com.retrocam.app.camera.ProMath
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.camera.ZoomBounds
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.FavoritesSorter
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.ui.kit.NameRing
import com.retrocam.app.ui.kit.RingMark
import com.retrocam.app.ui.kit.ScaleRing
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** What the camera itself lets the ring turn. */
class CameraValues(
    val zoom: Float,
    val zoomBounds: ZoomBounds,
    val onZoom: (Float) -> Unit,
    val ev: Float,
    val evBounds: ExposureCompensationMath.ExposureBounds,
    val onEv: (Float) -> Unit,
    val limits: ProLimits = ProLimits(),
    val pro: ProSettings = ProSettings(),
    val measured: ProExposure? = null,
    val onPro: (ProSettings) -> Unit = {},
    val templates: List<PhotoTemplate> = emptyList(),
    val template: PhotoTemplate? = null,
    val onTemplate: (PhotoTemplate) -> Unit = {},
)

/** The ring for [dial]. A tap on the name under the marker calls [onOpen], for values that also have a list. */
@Composable
fun DialRing(dial: Dial, look: LookChoice, camera: CameraValues?, onOpen: (Dial) -> Unit, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    Crossfade(targetState = dial, animationSpec = tween(150), label = "ring", modifier = modifier) { shown ->
        when (shown) {
            Dial.CAMERA, Dial.LENS, Dial.FILM, Dial.COMBO, Dial.EFFECT -> LookRing(shown, look, onOpen, height)
            else -> if (camera != null) CameraRing(shown, camera, onOpen, height)
        }
    }
}

@Composable
private fun LookRing(dial: Dial, look: LookChoice, onOpen: (Dial) -> Unit, height: Dp) {
    val catalog = look.catalog
    when (dial) {
        Dial.CAMERA -> {
            val cameras = remember(catalog.cameras, look.favorites.cameraIds) { FavoritesSorter.sortCameras(catalog.cameras, look.favorites) }
            NameRing(
                label = "Kamera",
                names = remember(cameras) { cameras.map(CameraNames::short) },
                selected = cameras.indexOfFirst { it.id == look.camera?.id }.coerceAtLeast(0),
                onSelect = { look.onCamera(cameras[it]) },
                height = height,
                onOpen = { onOpen(dial) },
            )
        }

        Dial.LENS -> {
            val lenses = remember(catalog.lenses, look.favorites.lensIds) { FavoritesSorter.sortLenses(catalog.lenses, look.favorites) }
            NameRing(
                label = "Lensa",
                names = remember(lenses) { lenses.map { it.displayName } },
                selected = lenses.indexOfFirst { it.id == look.lens?.id }.coerceAtLeast(0),
                onSelect = { look.onLens(lenses[it]) },
                height = height,
                onOpen = { onOpen(dial) },
            )
        }

        Dial.FILM -> {
            val films = remember(catalog.films, look.favorites.filmIds) { FavoritesSorter.sortFilms(catalog.films, look.favorites) }
            NameRing(
                label = "Film",
                names = remember(films) { films.map { it.displayName } },
                selected = films.indexOfFirst { it.id == look.film?.id }.coerceAtLeast(0),
                onSelect = { look.onFilm(films[it]) },
                height = height,
                onOpen = { onOpen(dial) },
            )
        }

        Dial.COMBO -> NameRing(
            label = "Paket",
            names = remember(catalog.combos) { listOf(OWN_LOOK) + catalog.combos.map { it.displayName } },
            selected = catalog.combos.indexOf(look.combo) + 1,
            onSelect = { index -> if (index == 0) look.onOwn() else look.onCombo(catalog.combos[index - 1]) },
            height = height,
            onOpen = { onOpen(dial) },
        )

        else -> EffectRing(look.strength, look.onStrength, height)
    }
}

/** The whole look from nothing to exaggerated, in steps of 5 %. */
@Composable
private fun EffectRing(strength: LookStrength, onStrength: (LookStrength) -> Unit, height: Dp) {
    val percent = strength.percent(LookPart.ALL)
    ScaleRing(
        label = "Kekuatan efek",
        value = "$percent persen, ${LookStrength.word(percent)}",
        marks = effectMarks,
        range = 0f..(LookStrength.MAX * 100f / EFFECT_STEP),
        position = percent / EFFECT_STEP.toFloat(),
        onTurn = { place -> onStrength(strength.with(LookPart.ALL, place * EFFECT_STEP / 100f)) },
        step = 15.dp,
        height = height,
        onReset = { onStrength(LookStrength.FULL) },
    )
}

@Composable
private fun CameraRing(dial: Dial, camera: CameraValues, onOpen: (Dial) -> Unit, height: Dp) {
    when (dial) {
        Dial.ZOOM -> {
            val bounds = camera.zoomBounds
            val marks = remember(bounds) {
                CameraControlsMath.zoomTicks(bounds).map { tick ->
                    RingMark(at = CameraControlsMath.zoomPlace(tick.ratio, bounds), label = tick.label, rank = if (tick.label != null) 2 else if (tick.strong) 1 else 0)
                }
            }
            ScaleRing(
                label = "Zoom",
                value = CameraControlsMath.formatZoom(camera.zoom),
                marks = marks,
                range = 0f..CameraControlsMath.zoomPlace(bounds.maxRatio, bounds).coerceAtLeast(1f),
                position = CameraControlsMath.zoomPlace(camera.zoom, bounds),
                onTurn = { camera.onZoom(CameraControlsMath.zoomAt(it, bounds)) },
                stops = remember(marks) { marks.filter { it.label != null }.map { it.at }.toFloatArray() },
                step = 11.dp,
                height = height,
                reach = 0.8f,
                onReset = { camera.onZoom(1f) },
            )
        }

        Dial.LIGHT -> {
            val bounds = camera.evBounds
            val unit = remember(bounds) { ExposureCompensationMath.ringUnit(bounds) }
            val range = remember(bounds, unit) { ceil(bounds.minEv / unit - 0.01f)..floor(bounds.maxEv / unit + 0.01f) }
            ScaleRing(
                label = "Kecerahan foto",
                value = ExposureCompensationMath.formatEv(camera.ev),
                marks = remember(range, unit) {
                    (range.start.roundToInt()..range.endInclusive.roundToInt()).map { place ->
                        val ev = place * unit
                        val whole = abs(ev - ev.roundToInt()) < 0.02f
                        RingMark(place.toFloat(), if (whole) signed(ev.roundToInt()) else null, rank = if (whole) 2 else 0)
                    }
                },
                range = range,
                position = (camera.ev / unit).coerceIn(range),
                onTurn = { camera.onEv(it * unit) },
                step = 26.dp,
                height = height,
                onReset = { camera.onEv(0f) },
            )
        }

        Dial.ISO -> {
            val stops = remember(camera.limits) { ProMath.isoStops(camera.limits) }
            NameRing(
                label = "ISO",
                names = remember(stops) { listOf(AUTO) + stops.map { it.toString() } },
                selected = camera.pro.iso?.let { ProMath.nearestIso(stops, it) + 1 } ?: 0,
                onSelect = { index -> camera.onPro(camera.pro.copy(iso = stops.getOrNull(index - 1))) },
                step = 78.dp,
                height = height,
                endless = false,
            )
        }

        Dial.SHUTTER -> {
            val stops = remember(camera.limits) { ProMath.shutterStops(camera.limits) }
            NameRing(
                label = "Kecepatan rana",
                names = remember(stops) { listOf(AUTO) + stops.map(ProMath::formatShutter) },
                selected = camera.pro.shutterNs?.let { ProMath.nearestShutter(stops, it) + 1 } ?: 0,
                onSelect = { index -> camera.onPro(camera.pro.copy(shutterNs = stops.getOrNull(index - 1))) },
                step = 84.dp,
                height = height,
                endless = false,
            )
        }

        Dial.WHITE_BALANCE -> {
            val choices = camera.limits.whiteBalances
            if (choices.isNotEmpty()) NameRing(
                label = "Warna cahaya",
                names = remember(choices) { choices.map { it.label } },
                selected = choices.indexOf(camera.pro.whiteBalance).coerceAtLeast(0),
                onSelect = { camera.onPro(camera.pro.copy(whiteBalance = choices[it])) },
                step = 104.dp,
                height = height,
                endless = false,
            )
        }

        Dial.FOCUS -> ScaleRing(
            label = "Jarak fokus",
            value = camera.pro.focus?.let(ProMath::formatFocus) ?: AUTO,
            marks = focusMarks,
            range = 0f..FOCUS_NEAR,
            position = camera.pro.focus?.let { FOCUS_FAR + it * (FOCUS_NEAR - FOCUS_FAR) } ?: 0f,
            onTurn = { place ->
                val focus = if (place < FOCUS_FAR / 2f) null else ((place - FOCUS_FAR) / (FOCUS_NEAR - FOCUS_FAR)).coerceIn(0f, 1f)
                camera.onPro(camera.pro.copy(focus = focus))
            },
            stops = floatArrayOf(0f, FOCUS_FAR, FOCUS_NEAR),
            step = 12.dp,
            height = height,
            reach = 1.4f,
            onReset = { camera.onPro(camera.pro.withAuto(ProDial.FOCUS)) },
        )

        Dial.TEMPLATE -> if (camera.templates.isNotEmpty()) NameRing(
            label = "Susunan foto",
            names = remember(camera.templates) { camera.templates.map { it.displayName } },
            selected = camera.templates.indexOfFirst { it.id == camera.template?.id }.coerceAtLeast(0),
            onSelect = { camera.onTemplate(camera.templates[it]) },
            height = height,
            onOpen = { onOpen(dial) },
        )

        else -> Unit
    }
}

private fun signed(value: Int): String = if (value > 0) "+$value" else value.toString()

internal const val OWN_LOOK = "Racikan sendiri"
private const val AUTO = "Auto"
private const val EFFECT_STEP = 5

private val effectMarks = (0..(LookStrength.MAX * 100).toInt() / EFFECT_STEP).map { step ->
    val percent = step * EFFECT_STEP
    RingMark(step.toFloat(), if (percent % 50 == 0) percent.toString() else null, rank = if (percent % 50 == 0) 2 else if (percent % 25 == 0) 1 else 0)
}

// The first place of the focus ring is automatic; the distances start a little further on.
private const val FOCUS_FAR = 5f
private const val FOCUS_NEAR = 45f
private val focusMarks = listOf(RingMark(0f, "AF", rank = 2)) + (0..40).map { step ->
    RingMark(FOCUS_FAR + step, if (step == 0) "\u221E" else if (step == 40) "Dekat" else null, rank = if (step == 0 || step == 40) 2 else if (step % 10 == 0) 1 else 0)
}
