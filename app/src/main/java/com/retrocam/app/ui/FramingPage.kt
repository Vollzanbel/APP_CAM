package com.retrocam.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.FrameTransform.Dimensions
import com.retrocam.app.edit.Framing
import com.retrocam.app.edit.PhotoLean
import com.retrocam.app.ui.kit.Cover
import com.retrocam.app.ui.kit.DeskItem
import com.retrocam.app.ui.kit.DeskReset
import com.retrocam.app.ui.kit.DeskValues
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.LocalTouch
import com.retrocam.app.ui.kit.NameRing
import com.retrocam.app.ui.kit.SlantRing
import com.retrocam.app.ui.kit.TextKey
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The page on which a photo is cut, straightened, and turned before it gets its look. */
@Composable
fun FramingPage(
    bench: FramingBench,
    /** A small copy of the photo as it was opened. */
    photo: ImageBitmap,
    /** Size of the photo as it would be saved if nothing were cut; null when that is not known. */
    pixels: Dimensions?,
    landscape: Boolean,
    onDone: () -> Unit,
    /** Saves what the frame keeps with the colours it has. */
    onSavePlain: () -> Unit,
    modifier: Modifier = Modifier,
    saving: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val touch = LocalTouch.current
    val aspect = photo.width.toFloat() / photo.height
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hint) {
        val text = hint ?: return@LaunchedEffect
        delay((1500L + 45L * text.length).coerceIn(2500L, 6000L))
        hint = null
    }

    fun straighten() {
        scope.launch {
            val lean = withContext(Dispatchers.Default) { PhotoLean.of(IntArray(photo.width * photo.height).also { photo.readPixels(it) }, photo.width, photo.height) }
            if (lean == null) {
                touch.feel(Feel.STOP)
                hint = "Tidak ada garis lurus yang jelas. Putar sendiri dengan cincin."
                return@launch
            }
            val degrees = if (bench.framing.mirrored) lean else -lean
            bench.field = FramingBench.TILT
            if (abs(degrees - bench.framing.tilt) < 0.15f) {
                hint = "Foto ini sudah lurus"
            } else {
                bench.straighten(degrees)
                hint = "Diluruskan ${SlantWords.degrees(degrees)}"
            }
        }
    }

    val header = @Composable {
        val kept = pixels?.let { bench.framing.size(it.width, it.height) }
        ScreenHeader(
            title = "Potong dan putar",
            subtitle = if (kept == null) "Geser foto atau tarik bingkainya" else "Hasilnya ${kept.width} x ${kept.height} piksel",
            onBack = { if (!saving) onDone() },
            actions = {
                TextKey("Selesai", onClick = onDone, enabled = !saving, tone = KeyTone.MAIN, modifier = Modifier.padding(end = 10.dp))
            },
        )
    }
    val picture = @Composable { area: Modifier ->
        Box(area) {
            FramingPad(photo, bench, Modifier.fillMaxSize(), enabled = !saving)
            hint?.let { ViewfinderMessage(text = it, isError = false, modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)) }
            if (saving) ViewfinderStatus(icon = AppIcon.CROP, text = "Menyimpan potongan", modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
    }
    val board = @Composable {
        Column {
            Hairline()
            DeskValues(
                open = Unit,
                items = { framingItems(bench, aspect, ::straighten) },
                field = { bench.field },
                onField = { _, field -> bench.field = field },
                least = { 58.dp },
                reset = { _, _ -> DeskReset("Awal", "Kembalikan seluruh foto", enabled = !bench.framing.isWhole || !bench.hold.isFree, act = bench::reset) },
            )
            Hairline()
            Row(Modifier.fillMaxWidth().height(74.dp).padding(start = 8.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                UndoKey("Urungkan perubahan terakhir", enabled = bench.canUndo && !saving, onClick = bench::undo)
                TextKey(
                    text = "Simpan potongannya saja",
                    onClick = onSavePlain,
                    enabled = !saving && !bench.framing.isWhole,
                    modifier = Modifier.padding(start = 10.dp).weight(1f),
                )
            }
        }
    }

    Cover(modifier) {
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    header()
                    picture(Modifier.weight(1f).fillMaxWidth())
                }
                Column(Modifier.width(336.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) { board() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                header()
                picture(Modifier.weight(1f).fillMaxWidth())
                board()
            }
        }
    }
}

private fun framingItems(bench: FramingBench, aspect: Float, onStraighten: () -> Unit): List<DeskItem> {
    val framing = bench.framing
    return listOf(
        DeskItem(FramingBench.SHAPE, "Bentuk", bench.hold.name, changed = framing.shape != null) { height ->
            NameRing(
                label = "Bentuk bingkai",
                names = FrameHold.ALL.map { it.name },
                selected = FrameHold.ALL.indexOf(bench.hold),
                onSelect = { bench.hold(FrameHold.ALL[it], aspect) },
                step = 86.dp,
                height = height,
            )
        },
        DeskItem(FramingBench.TILT, "Miring", SlantWords.degrees(framing.tilt), changed = framing.tilt != 0f) { height ->
            SlantRing("Kemiringan", framing.tilt, SlantWords.degrees(framing.tilt), Framing.MOST_TILT, bench::tilt, height)
        },
        DeskItem("straighten", "Luruskan", "Otomatis", act = onStraighten),
        DeskItem("turn", "Putar", "90\u00B0", changed = framing.quarters != 0, act = bench::turn),
        DeskItem("mirror", "Cermin", if (framing.mirrored) "Nyala" else "Mati", changed = framing.mirrored, act = bench::mirror),
    )
}

/** Angles as the display writes them: "+2,5°". */
internal object SlantWords {
    fun degrees(value: Float): String {
        val tenths = Math.round(abs(value) * 10f)
        val sign = if (tenths == 0) "" else if (value < 0f) "-" else "+"
        return "$sign${tenths / 10},${tenths % 10}\u00B0"
    }
}
