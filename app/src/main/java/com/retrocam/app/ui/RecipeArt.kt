package com.retrocam.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.GradeColours
import com.retrocam.app.recipe.CameraSpec
import com.retrocam.app.recipe.FilmSpec
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.LensSpec
import com.retrocam.app.recipe.RgbColor
import com.retrocam.app.ui.art.CameraLooks
import com.retrocam.app.ui.art.CameraPainter
import com.retrocam.app.ui.art.FilmLook
import com.retrocam.app.ui.art.FilmPainter
import com.retrocam.app.ui.art.LensLook
import com.retrocam.app.ui.art.LensPainter
import com.retrocam.app.ui.art.StudioPen

/*
 * Pictures of the equipment, drawn by the app itself. Housings are general shapes in the colors such
 * cameras came in; they carry no name or logo and copy no exact design. All of them share a field of 36 to 26.
 */

@Composable
fun CameraArt(camera: CameraSpec, modifier: Modifier = Modifier.size(54.dp, 39.dp)) {
    val look = remember(camera.id, camera.iconType) { CameraLooks.of(camera) }
    // An own layer keeps the finished drawing while a list scrolls.
    Canvas(modifier = modifier.graphicsLayer()) { CameraPainter(StudioPen(this), look).paint() }
}

/** Front view of a lens. The color of the glass and its size follow the lens, so each one is recognizable. */
@Composable
fun LensArt(lens: LensSpec, modifier: Modifier = Modifier.size(54.dp, 39.dp)) {
    val look = remember(lens) { LensLook.of(lens) }
    Canvas(modifier = modifier.graphicsLayer()) { LensPainter(StudioPen(this), look).paint() }
}

/** A film cartridge whose label shows everyday colors as this film renders them. */
@Composable
fun FilmArt(film: FilmSpec, modifier: Modifier = Modifier.size(54.dp, 39.dp)) {
    val look = remember(film) { FilmLook.of(film, filmSwatchColors(film)) }
    Canvas(modifier = modifier.graphicsLayer()) { FilmPainter(StudioPen(this), look).paint() }
}

// The same pictures for places that draw everything themselves, such as a layout.

internal fun DrawScope.drawCamera(camera: CameraSpec) = CameraPainter(StudioPen(this), CameraLooks.of(camera)).paint()

internal fun DrawScope.drawLens(lens: LensSpec) = LensPainter(StudioPen(this), LensLook.of(lens)).paint()

internal fun DrawScope.drawFilm(film: FilmSpec) = FilmPainter(StudioPen(this), FilmLook.of(film, filmSwatchColors(film))).paint()

private val swatchScene = listOf(
    RgbColor(0.45f, 0.66f, 0.88f), // sky
    RgbColor(0.36f, 0.55f, 0.30f), // leaves
    RgbColor(0.88f, 0.70f, 0.56f), // skin
    RgbColor(0.82f, 0.32f, 0.24f), // red
)

private fun filmSwatchColors(film: FilmSpec): List<Color> {
    val grade = film.grade
    val colours = GradeColours(
        FinalRecipe(
            temp = grade.temp,
            tint = grade.tint,
            contrast = grade.contrast,
            saturation = grade.saturation,
            blackLift = grade.blackLift,
            highlightTintHex = grade.highlightTint,
            shadowTintHex = grade.shadowTint,
            tintStrength = grade.tintStrength,
            dyes = grade.dyes,
            density = grade.density,
        ),
    )
    return swatchScene.map { source ->
        val rgb = floatArrayOf(source.r, source.g, source.b)
        colours.apply(rgb)
        Color(red = rgb[0], green = rgb[1], blue = rgb[2])
    }
}
