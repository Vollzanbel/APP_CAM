package com.retrocam.app.ui.pro

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.screenPicture
import com.retrocam.app.recipe.MixerBand
import com.retrocam.app.ui.ViewfinderChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the desk lays over the live picture: the tones, the controls of the open page, the light meter, and a note while the colour work is hidden. */
@Composable
fun ProFinder(
    engine: EffectEngine,
    desk: DeskState,
    bench: GradeBench,
    /** Shows the tones on a plate in the corner. */
    plate: Boolean,
    /** False while something else needs the picture. */
    pads: Boolean,
    /** By how many stops the photo gets too bright; null unless ISO and time are both set by hand. */
    meter: Float?,
    modifier: Modifier = Modifier,
) {
    val watched = plate || desk.tab == DeskTab.CURVES
    var histogram by remember { mutableStateOf<Histogram?>(null) }
    LaunchedEffect(engine, watched) {
        while (watched) {
            engine.screenPicture(shortSide = TONES_SHORT_SIDE)?.let { picture ->
                histogram = withContext(Dispatchers.Default) { Histogram.of(picture.pixels()).also { picture.recycle() } }
            }
            delay(TONES_PAUSE_MS)
        }
        histogram = null
    }
    Box(modifier) {
        if (plate) HistogramPlate(histogram, Modifier.align(Alignment.TopStart).padding(10.dp))
        if (pads) DeskPads(desk, bench, Modifier.fillMaxSize(), histogram)
        if (pads && meter != null && !desk.comparing && (desk.tab == DeskTab.CAMERA || desk.tab == DeskTab.TOOLS)) {
            MeterScale(meter, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
        if (desk.comparing) ViewfinderChip("Tanpa racikan warna", active = false, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

/** The colours of a picture, row by row. */
fun Bitmap.pixels(): IntArray = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

/** The family of colours at [u], [v]; null where there is hardly any colour. */
fun Bitmap.bandAt(u: Float, v: Float): MixerBand? = ColourPick.band(pixels(), width, height, u, v)

/** The tones of a finished picture; a small copy of it says the same. */
fun Bitmap.tones(): Histogram {
    val part = TONES_SHORT_SIDE / minOf(width, height).toFloat()
    val small = Bitmap.createScaledBitmap(this, (width * part).toInt().coerceAtLeast(1), (height * part).toInt().coerceAtLeast(1), false)
    return Histogram.of(small.pixels()).also { if (small !== this) small.recycle() }
}

private const val TONES_SHORT_SIDE = 96
private const val TONES_PAUSE_MS = 200L
