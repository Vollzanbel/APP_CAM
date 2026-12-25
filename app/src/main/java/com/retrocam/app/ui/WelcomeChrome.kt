package com.retrocam.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.template.PhotoTemplate
import com.retrocam.app.template.SeamStyle
import com.retrocam.app.template.TemplateEdits
import com.retrocam.app.template.TemplateSeams
import com.retrocam.app.ui.theme.RetroAmber
import com.retrocam.app.ui.theme.RetroDarkBackground
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroSurfaceBorder
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlinx.coroutines.launch

/** Pages of the guide: a title, one sentence, and up to four short points with an icon. */
enum class WelcomePage(val title: String, val text: String, val points: List<Pair<AppIcon, String>>) {
    LOOK(
        title = "Selamat datang di RetroCam",
        text = "Setiap foto punya tiga pilihan: kamera, lensa, dan film. Gabungannya menentukan warna dan suasana, dan langsung terlihat di layar sebelum Anda memotret.",
        points = emptyList(),
    ),
    HELP(
        title = "Tidak perlu hafal kamera",
        text = "Dua jalan pintas ini memilihkan gaya untuk Anda.",
        points = listOf(
            AppIcon.COMBO to "Paket: gabungan kamera, lensa, dan film yang sudah dipasangkan. Tinggal ketuk.",
            AppIcon.ASSISTANT to "Asisten AI: mengenali isi dan cahaya foto, lalu menyarankan paket beserta alasannya. AI bisa keliru, jadi tetap nilai dengan mata Anda.",
        ),
    ),
    WHEEL(
        title = "Putar menunya",
        text = "Semua fitur ada di roda ini. Geser ke kiri atau kanan, putarannya tidak ada habisnya. Coba di atas.",
        points = emptyList(),
    ),
    SHOOT(
        title = "Memotret lebih mudah",
        text = "Gerakan yang berguna di layar kamera:",
        points = listOf(
            AppIcon.SEARCH to "Cubit gambar atau geser penggaris untuk zoom.",
            AppIcon.LENS to "Ketuk untuk fokus, tahan untuk mengunci fokus dan cahaya.",
            AppIcon.PLUS to "Tekan tombol volume untuk memotret.",
            AppIcon.PRO to "Mode Pro mengatur ISO, kecepatan, warna, dan fokus sendiri.",
        ),
    ),
    MORE(
        title = "Lebih dari satu foto",
        text = "Gabungkan momen atau hidupkan lagi foto lama.",
        points = listOf(
            AppIcon.TEMPLATE to "Susunan: potret beberapa foto ke dalam satu tata letak, lalu atur posisinya.",
            AppIcon.EDIT to "Edit foto: beri gaya pada foto dari galeri HP. Foto aslinya tidak berubah.",
        ),
    ),
    RESULT(
        title = "Satu foto, dua hasil",
        text = "Setelah foto pertama, Anda akan melihat keduanya dan memilih mana yang dipakai seterusnya.",
        points = listOf(
            AppIcon.LENS to "${PhotoResult.CAMERA.label}: ${PhotoResult.CAMERA.detail}",
            AppIcon.GALLERY to "${PhotoResult.SCREEN.label}: ${PhotoResult.SCREEN.detail}",
        ),
    ),
}

@Composable
fun WelcomeLayout(
    catalog: RecipeCatalog,
    templates: List<PhotoTemplate>,
    pager: PagerState,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == WelcomePage.entries.lastIndex
    Column(modifier = modifier.fillMaxSize().background(RetroDarkBackground)) {
        Box(modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp)) {
            if (!last) {
                TextButton(onClick = onDone, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text(text = "Lewati", color = RetroTextSecondary)
                }
            }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
            Page(WelcomePage.entries[index], catalog, templates)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (index in WelcomePage.entries.indices) {
                    val current = index == pager.currentPage
                    Box(
                        modifier = Modifier
                            .size(width = if (current) 22.dp else 8.dp, height = 8.dp)
                            .background(if (current) RetroAmber else RetroSurfaceBorder, CircleShape),
                    )
                }
            }
            PrimaryButton(
                text = if (last) "Mulai memotret" else "Lanjut",
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            )
        }
    }
}

@Composable
private fun Page(page: WelcomePage, catalog: RecipeCatalog, templates: List<PhotoTemplate>) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val words = @Composable { modifier: Modifier ->
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(text = page.title, style = MaterialTheme.typography.headlineSmall, color = RetroTextPrimary)
                Text(text = page.text, style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary)
                for ((icon, text) in page.points) IconLine(icon, text)
            }
        }
        val picture = @Composable { modifier: Modifier ->
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(RetroSurface),
                contentAlignment = Alignment.Center,
            ) { PagePicture(page, catalog, templates) }
        }
        if (maxWidth > maxHeight) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                picture(Modifier.weight(1f).fillMaxHeight())
                words(Modifier.weight(1f).verticalScroll(rememberScrollState()))
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                picture(Modifier.fillMaxWidth().height((this@BoxWithConstraints.maxHeight * 0.42f).coerceIn(180.dp, 340.dp)))
                words(Modifier.widthIn(max = 520.dp).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PagePicture(page: WelcomePage, catalog: RecipeCatalog, templates: List<PhotoTemplate>) {
    when (page) {
        WelcomePage.LOOK -> Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            val art = Modifier.size(72.dp)
            catalog.cameras.firstOrNull { it.iconType == "slr_film" }?.let { Labelled("Kamera") { CameraArt(it, art) } }
            catalog.lenses.getOrNull(2)?.let { Labelled("Lensa") { LensArt(it, art) } }
            catalog.films.firstOrNull()?.let { Labelled("Film") { FilmArt(catalog.films.getOrElse(12) { _ -> it }, art) } }
        }
        WelcomePage.HELP -> Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
            Labelled("Paket") { LineIcon(AppIcon.COMBO, RetroAmber, Modifier.size(76.dp)) }
            Labelled("Asisten AI") { LineIcon(AppIcon.ASSISTANT, RetroAmber, Modifier.size(76.dp)) }
        }
        // The real menu, so the first turn already feels like the camera screen.
        WelcomePage.WHEEL -> IconWheel(items = DemoItems, vertical = false)
        WelcomePage.SHOOT -> Box(contentAlignment = Alignment.Center) {
            FocusFrame(u = 0.5f, v = 0.5f, locked = true, modifier = Modifier.fillMaxSize())
            LineIcon(AppIcon.LENS, RetroTextPrimary, Modifier.size(34.dp))
        }
        WelcomePage.MORE -> Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (template in templates.filter { it.id in ShownTemplates }) {
                TemplateView(
                    // The line shows how the photos are divided.
                    template = TemplateSeams.arrange(template, TemplateEdits(seam = SeamStyle.LINE)),
                    photos = emptyMap(),
                    modifier = Modifier.weight(1f).aspectRatio(template.aspect),
                )
            }
        }
        WelcomePage.RESULT -> Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
            Labelled(PhotoResult.CAMERA.label) { LineIcon(AppIcon.LENS, RetroAmber, Modifier.size(76.dp)) }
            Labelled(PhotoResult.SCREEN.label) { LineIcon(AppIcon.GALLERY, RetroAmber, Modifier.size(76.dp)) }
        }
    }
}

@Composable
private fun Labelled(text: String, art: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        art()
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = RetroTextPrimary)
    }
}

/** Features explained once, at the moment they are used for the first time. */
enum class FeatureTip(val icon: AppIcon, val title: String, val points: List<String>) {
    AI(
        icon = AppIcon.ASSISTANT,
        title = "Mode AI",
        points = listOf(
            "Arahkan kamera. Nama benda yang terbaca muncul di atas gambar.",
            "Tekan tombol AI di tengah untuk mendapat saran gaya. Foto belum diambil.",
            "Ketuk AI di menu atas lagi untuk kembali memotret biasa. AI bisa keliru.",
        ),
    ),
    TEMPLATE(
        icon = AppIcon.TEMPLATE,
        title = "Susunan foto",
        points = listOf(
            "Pilih tata letak, lalu potret satu per satu sesuai nomornya.",
            "Bingkai yang miring tampil tegak saat dipotret, lalu miring setelah terisi.",
            "Setelah penuh, Anda bisa menggeser, memperbesar, menukar, atau mengambil ulang fotonya.",
        ),
    ),
    PRO(
        icon = AppIcon.PRO,
        title = "Mode Pro",
        points = listOf(
            "ISO: makin tinggi makin terang, tetapi bintiknya bertambah.",
            "Kecepatan: angka besar seperti 1/500 membekukan gerakan, 1/30 menangkap lebih banyak cahaya.",
            "Biarkan Auto pada bagian yang tidak ingin Anda atur. Ketuk Pro lagi untuk mematikannya.",
        ),
    ),
}

@Composable
fun FeatureTipCard(tip: FeatureTip, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            // Keeps taps from reaching the camera behind.
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(RetroSurface)
                .border(1.dp, RetroSurfaceBorder, RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LineIcon(icon = tip.icon, tint = RetroAmber, modifier = Modifier.size(36.dp))
            Text(text = tip.title, style = MaterialTheme.typography.titleLarge, color = RetroTextPrimary)
            for ((index, point) in tip.points.withIndex()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "${index + 1}", style = MaterialTheme.typography.titleSmall, color = RetroAmber)
                    Text(text = point, style = MaterialTheme.typography.bodyMedium, color = RetroTextSecondary, textAlign = TextAlign.Start)
                }
            }
            PrimaryButton(text = "Mengerti", onClick = onDone, modifier = Modifier.fillMaxWidth())
        }
    }
}

private val DemoItems = listOf(
    WheelItem(AppIcon.ASSISTANT, "AI", "Asisten AI", {}),
    WheelItem(AppIcon.TEMPLATE, "Susunan", "Susunan foto", {}),
    WheelItem(AppIcon.PRO, "Pro", "Mode Pro", {}),
    WheelItem(AppIcon.RATIO, "Rasio", "Rasio foto", {}),
    WheelItem(AppIcon.DATE, "Tanggal", "Cap tanggal", {}),
    WheelItem(AppIcon.GRID, "Garis", "Garis bantu", {}),
    WheelItem(AppIcon.SETTINGS, "Atur", "Pengaturan", {}),
    WheelItem(AppIcon.TIMER, "Timer", "Timer", {}),
    WheelItem(AppIcon.FLASH_ON, "Flash", "Flash", {}),
)

private val ShownTemplates = setOf("atas_bawah", "polaroid_tumpuk", "bentuk_abstrak")
