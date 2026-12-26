package com.retrocam.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.retrocam.app.ui.kit.rememberHeavyFling

/** Work of other people inside the app; [file] is its licence text in the assets. */
private enum class ForeignWork(val title: String, val author: String, val licence: String, val file: String? = null, val link: String) {
    BARLOW("Barlow", "The Barlow Project Authors", "SIL Open Font License 1.1", "licenses/Barlow.txt", "github.com/jpt/barlow"),
    ROUTED_GOTHIC("Routed Gothic", "Darren Embry", "SIL Open Font License 1.1", "licenses/RoutedGothic.txt", "github.com/dse/routed-gothic"),
    DSEG("DSEG", "keshikan", "SIL Open Font License 1.1", "licenses/DSEG.txt", "github.com/keshikan/DSEG"),
    CAPTIONS(
        "Anton, Bodoni Moda, Caveat, Instrument Serif, Pinyon Script, Reenie Beanie, Shrikhand, Space Mono, VT323",
        "Pembuatnya tertulis di berkas lisensi",
        "SIL Open Font License 1.1",
        "licenses/CaptionFonts.txt",
        "github.com/google/fonts",
    ),
    CAPTIONS_APACHE(
        "Homemade Apple, Permanent Marker, Special Elite",
        "Font Diner, Astigmatic",
        "Apache License 2.0",
        "licenses/CaptionFontsApache.txt",
        "github.com/google/fonts",
    ),
    SAMPLES(
        "Foto contoh di daftar susunan",
        "Jack Delano, John Collier Jr., Russell Lee, Andreas Feininger, John Vachon, Marion Post Wolcott",
        "Milik umum (public domain)",
        "licenses/SamplePhotos.txt",
        "loc.gov/collections/fsa-owi-color-photographs",
    ),
    ANDROIDX("AndroidX, Jetpack Compose, CameraX", "The Android Open Source Project", "Apache License 2.0", link = "apache.org/licenses/LICENSE-2.0"),
    KOTLIN("Kotlin, kotlinx.coroutines, kotlinx.serialization", "JetBrains", "Apache License 2.0", link = "apache.org/licenses/LICENSE-2.0"),
    RECOGNITION(
        "Perception Encoder",
        "Meta, dilatih lagi untuk aplikasi ini dengan catatan dari Open Images, COCO, dan COCO-Stuff",
        "Apache License 2.0, catatan foto CC BY 4.0",
        "licenses/Recognition.txt",
        "github.com/facebookresearch/perception_models",
    ),
    LITE_RT("LiteRT", "Google", "Apache License 2.0", "licenses/LiteRT.txt", "github.com/google-ai-edge/LiteRT"),
}

@Composable
fun LicensesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf<ForeignWork?>(null) }
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = "Lisensi", onBack = onBack)
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), flingBehavior = rememberHeavyFling()) {
            item(key = "intro") {
                Note("RetroCam dibuat dengan bantuan huruf, foto, dan komponen berikut. Pembuatnya mengizinkan pemakaian ini, dan inilah tanda terima kasihnya.")
            }
            items(ForeignWork.entries, key = { it.name }) { work ->
                IndexRow(
                    title = work.title,
                    subtitle = work.author,
                    description = "${work.licence}\n${work.link}",
                    selected = work == open,
                    onClick = { open = if (work == open) null else work },
                )
                if (work == open && work.file != null) {
                    val text = remember(work) {
                        runCatching { context.assets.open(work.file).bufferedReader().use { it.readText() } }.getOrDefault("Berkas lisensi tidak ditemukan.")
                    }
                    Note(text)
                }
            }
        }
    }
}
