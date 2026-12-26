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
import com.retrocam.app.camera.KelvinScale
import com.retrocam.app.camera.ProDial
import com.retrocam.app.camera.ProExposure
import com.retrocam.app.camera.ProLimits
import com.retrocam.app.camera.ProMath
import com.retrocam.app.camera.ProReading
import com.retrocam.app.camera.ProSettings
import com.retrocam.app.camera.ZoomBounds
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.FavoritesSorter
import com.retrocam.app.recipe.LookPart
import com.retrocam.app.recipe.LookStrength
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.ui.film.FilmRing
import com.retrocam.app.ui.film.FilmValues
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
    /** What the camera chose for everything that is not set by hand. */
    val reading: ProReading = ProReading(),
    /** By how many stops the photo gets too bright; only known while ISO and time are both set by hand. */
    val stops: Float? = null,
    val onPro: (ProSettings) -> Unit = {},
    val templates: List<PhotoTemplate> = emptyList(),
    val template: PhotoTemplate? = null,
    val onTemplate: (PhotoTemplate) -> Unit = {},
    /** Null while the camera takes photos. */
    val film: FilmValues? = null,
) {
    /** ISO and time as the display shows them: set by hand, or chosen by the camera. */
    val exposure: ProExposure? = ProMath.shown(pro.atPace(film?.order?.rate), reading, limits)
}

/** The ring for [dial]. A tap on the name under the marker calls [onOpen], for values that also have a list. */
@Composable
fun DialRing(
    dial: Dial,
    look: LookChoice,
    camera: CameraValues?,
    onOpen: (Dial) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    film: FilmValues? = camera?.film,
) {
    Crossfade(targetState = dial, animationSpec = tween(150), label = "ring", modifier = modifier) { shown ->
        when (shown) {
            Dial.CAMERA, Dial.LENS, Dial.FILM, Dial.COMBO, Dial.EFFECT -> LookRing(shown, look, onOpen, height)
            Dial.THEME, Dial.SIZE, Dial.RATE -> if (film != null) FilmRing(shown, film, onOpen, height)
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

        // First what was put together by hand, then the packages of the user, then those of the app.
        Dial.COMBO -> {
            val own = look.shelf.combos
            val combos = remember(catalog.combos, look.favorites.comboIds) { FavoritesSorter.sortCombos(catalog.combos, look.favorites) }
            val named = look.named
            NameRing(
                label = "Paket",
                names = remember(own, combos) { listOf(OWN_LOOK) + own.map { it.name } + combos.map { it.displayName } },
                selected = when {
                    named.own != null -> 1 + own.indexOf(named.own)
                    named.combo != null -> 1 + own.size + combos.indexOf(named.combo)
                    else -> 0
                },
                onSelect = { index ->
                    when {
                        index == 0 -> look.onOwn()
                        index <= own.size -> look.onOwnCombo(own[index - 1])
                        else -> look.onCombo(combos[index - 1 - own.size])
                    }
                },
                height = height,
                onOpen = { onOpen(dial) },
            )
        }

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

        // The rings of these four stand on what the camera chose, and turning one of them takes over.
        Dial.ISO -> {
            val stops = remember(camera.limits) { ProMath.isoStops(camera.limits) }
            val shown = camera.exposure ?: ProMath.TYPICAL
            NameRing(
                label = "ISO",
                names = remember(stops) { stops.map { it.toString() } },
                selected = ProMath.nearestIso(stops, shown.iso),
                onSelect = { camera.onPro(camera.pro.copy(iso = stops[it])) },
                step = 78.dp,
                height = height,
                endless = false,
                onOpen = { onOpen(dial) },
            )
        }

        Dial.SHUTTER -> {
            val stops = remember(camera.limits) { ProMath.shutterStops(camera.limits) }
            val shown = camera.exposure ?: ProMath.TYPICAL
            NameRing(
                label = "Kecepatan rana",
                names = remember(stops) { stops.map(ProMath::formatShutter) },
                selected = ProMath.nearestShutter(stops, shown.shutterNs),
                onSelect = { camera.onPro(camera.pro.copy(shutterNs = stops[it], angle = null)) },
                step = 84.dp,
                height = height,
                endless = false,
                onOpen = { onOpen(dial) },
            )
        }

        Dial.WHITE_BALANCE -> {
            val choices = camera.limits.whiteBalances
            if (camera.limits.whitePoint != null) {
                val kelvin = camera.pro.kelvin ?: camera.reading.kelvin ?: ProMath.TYPICAL_KELVIN
                ScaleRing(
                    label = "Warna cahaya",
                    value = "$kelvin K",
                    marks = kelvinMarks,
                    range = KelvinScale.places,
                    position = KelvinScale.place(kelvin),
                    onTurn = { camera.onPro(camera.pro.copy(kelvin = KelvinScale.at(it))) },
                    stops = kelvinStops,
                    step = 14.dp,
                    height = height,
                    reach = 0.35f,
                    live = camera.pro.kelvin == null,
                    onReset = { camera.onPro(camera.pro.withAuto(ProDial.WHITE_BALANCE)) },
                )
            } else if (choices.isNotEmpty()) {
                NameRing(
                    label = "Warna cahaya",
                    names = remember(choices) { choices.map { it.label } },
                    selected = choices.indexOf(camera.pro.whiteBalance).coerceAtLeast(0),
                    onSelect = { camera.onPro(camera.pro.copy(whiteBalance = choices[it])) },
                    step = 104.dp,
                    height = height,
                    endless = false,
                    onOpen = { onOpen(dial) },
                )
            }
        }

        Dial.FOCUS -> {
            val focus = camera.pro.focus ?: camera.reading.focus ?: 0f
            ScaleRing(
                label = "Jarak fokus",
                value = ProMath.formatFocus(focus, camera.limits),
                marks = remember(camera.limits) { focusMarks(camera.limits) },
                range = 0f..FOCUS_PLACES,
                position = focus * FOCUS_PLACES,
                onTurn = { camera.onPro(camera.pro.copy(focus = (it / FOCUS_PLACES).coerceIn(0f, 1f))) },
                stops = focusEnds,
                step = 12.dp,
                height = height,
                reach = 1.4f,
                live = camera.pro.focus == null,
                onReset = { camera.onPro(camera.pro.withAuto(ProDial.FOCUS)) },
            )
        }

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
private const val EFFECT_STEP = 5

private val effectMarks = (0..(LookStrength.MAX * 100).toInt() / EFFECT_STEP).map { step ->
    val percent = step * EFFECT_STEP
    RingMark(step.toFloat(), if (percent % 50 == 0) percent.toString() else null, rank = if (percent % 50 == 0) 2 else if (percent % 25 == 0) 1 else 0)
}

private val kelvinMarks = KelvinScale.lines.map { kelvin ->
    val named = kelvin in KelvinScale.named
    RingMark(KelvinScale.place(kelvin), if (named) kelvin.toString() else null, rank = if (named) 2 else if (kelvin % 500 == 0) 1 else 0)
}
private val kelvinStops = FloatArray(kelvinMarks.size) { kelvinMarks[it].at }

private const val FOCUS_PLACES = 40f
private val focusEnds = floatArrayOf(0f, FOCUS_PLACES)

/** The distances this lens has a number for, with small lines in between. */
private fun focusMarks(limits: ProLimits): List<RingMark> {
    val named = ProMath.focusMarks(limits).map { (place, name) -> RingMark(place * FOCUS_PLACES, name, rank = 2) }
    val between = (0..FOCUS_PLACES.toInt()).map { it.toFloat() }.filter { line -> named.none { abs(it.at - line) < 0.75f } }
    return (named + between.map { RingMark(it) }).sortedBy { it.at }
}
