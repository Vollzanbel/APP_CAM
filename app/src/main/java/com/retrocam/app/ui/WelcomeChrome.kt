package com.retrocam.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retrocam.app.camera.PhotoResult
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.ui.kit.Corners
import com.retrocam.app.ui.kit.Cover
import com.retrocam.app.ui.kit.EngravedLabel
import com.retrocam.app.ui.kit.EngravedText
import com.retrocam.app.ui.kit.Hairline
import com.retrocam.app.ui.kit.KeyTone
import com.retrocam.app.ui.kit.ReadoutRow
import com.retrocam.app.ui.kit.TextKey
import com.retrocam.app.ui.kit.engraved
import com.retrocam.app.ui.kit.plate
import com.retrocam.app.ui.layout.LayoutShelf
import com.retrocam.app.ui.layout.LayoutThumb
import com.retrocam.app.ui.theme.Engraving
import com.retrocam.app.ui.theme.RetroAccent
import com.retrocam.app.ui.theme.RetroSurface
import com.retrocam.app.ui.theme.RetroSurfaceHigh
import com.retrocam.app.ui.theme.RetroTextPrimary
import com.retrocam.app.ui.theme.RetroTextSecondary
import kotlinx.coroutines.launch

/** Pages of the guide: a title, one sentence, and up to four short points with an icon. */
enum class WelcomePage(val title: String, val text: String, val points: List<Pair<AppIcon, String>> = emptyList()) {
    LOOK(
        title = "Kamera, lensa, film",
        text = "Setiap foto punya tiga pilihan itu. Gabungannya menentukan warna dan suasana, dan langsung terlihat di layar sebelum Anda memotret.",
    ),
    RING(
        title = "Sentuh, lalu putar",
        text = "Sentuh satu kolom di layar baca, lalu putar cincin di bawahnya. Coba di atas. Sentuh kolom yang sama sekali lagi untuk membuka daftar lengkapnya.",
    ),
    HELP(
        title = "Tidak perlu hafal kamera",
        text = "Dua jalan pintas ini memilihkan gaya untuk Anda.",
        points = listOf(
            AppIcon.COMBO to "Paket: kamera, lensa, dan film yang sudah dipasangkan, lengkap dengan cara memotretnya.",
            AppIcon.ASSISTANT to "Mode AI: mengenali isi dan cahaya foto, lalu menyarankan paket beserta alasannya. AI bisa keliru, jadi tetap nilai dengan mata Anda.",
        ),
    ),
    WHEEL(
        title = "Menu di atas juga berputar",
        text = "Flash, timer, rasio, dan pengaturan ada di roda ini. Geser ke kiri atau kanan, putarannya tidak ada habisnya.",
    ),
    SHOOT(
        title = "Memotret",
        text = "Gerakan yang berguna di layar kamera:",
        points = listOf(
            AppIcon.SEARCH to "Cubit gambar atau putar cincin Zoom.",
            AppIcon.LENS to "Ketuk untuk fokus, tahan untuk mengunci fokus dan cahaya.",
            AppIcon.EXPOSURE to "Setelah memilih gaya, cincin di tengah gambar mengatur seberapa kuat efeknya.",
            AppIcon.PLUS to "Tombol volume juga memotret.",
        ),
    ),
    MORE(
        title = "Enam mode",
        text = "Cincin kecil di atas tombol rana mengganti mode.",
        points = listOf(
            AppIcon.VIDEO to "Video dan Video Pro: rekam dengan kamera, lensa, dan film pilihan Anda, lengkap dengan tema sinematik, momen, dan gerak lambat.",
            AppIcon.TEMPLATE to "Susunan: gabungkan foto dalam lebih dari seratus bentuk, dengan tulisan sendiri dan nama kamera di bawahnya.",
            AppIcon.PRO to "Pro: ISO, kecepatan, dan fokus diatur sendiri, ditambah meja warna lengkap dengan roda dan kurva.",
            AppIcon.EDIT to "Di galeri, Edit foto memberi gaya pada foto lama. Foto aslinya tidak berubah.",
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
    layouts: LayoutShelf,
    pager: PagerState,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == WelcomePage.entries.lastIndex
    Column(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().height(56.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            EngravedText("RETROCAM", style = Engraving.markLarge, color = RetroAccent, modifier = Modifier.weight(1f))
            if (!last) TextKey(text = "Lewati", onClick = onDone, tone = KeyTone.QUIET)
        }
        Hairline()
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
            Page(WelcomePage.entries[index], catalog, layouts)
        }
        Hairline()
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FrameCounter(pager.currentPage + 1, WelcomePage.entries.size)
            TextKey(
                text = if (last) "Mulai memotret" else "Lanjut",
                tone = KeyTone.MAIN,
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1, animationSpec = spring(dampingRatio = 1f, stiffness = 210f)) } },
            )
        }
    }
}

/** The page as the frame counter of a camera would show it. */
@Composable
private fun FrameCounter(page: Int, count: Int) {
    Row(
        modifier = Modifier.clip(Corners.picture).background(Color.Black).padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(text = "$page", style = Engraving.digits.copy(fontSize = 22.sp, lineHeight = 22.sp), color = RetroAccent)
        Text(text = "/$count", style = Engraving.digits, color = RetroAccent.copy(alpha = 0.55f))
    }
}

@Composable
private fun Page(page: WelcomePage, catalog: RecipeCatalog, layouts: LayoutShelf) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val words = @Composable { modifier: Modifier ->
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(13.dp)) {
                val title = MaterialTheme.typography.headlineMedium
                Text(text = engraved(page.title, title), style = title, color = RetroTextPrimary)
                Text(text = page.text, style = MaterialTheme.typography.bodyLarge, color = RetroTextSecondary)
                for ((icon, text) in page.points) IconLine(icon, text)
            }
        }
        val picture = @Composable { modifier: Modifier ->
            Box(modifier = modifier.background(RetroSurface), contentAlignment = Alignment.Center) { PagePicture(page, catalog, layouts) }
        }
        if (maxWidth > maxHeight) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.weight(1f).fillMaxHeight())
                words(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 26.dp, vertical = 18.dp))
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                picture(Modifier.fillMaxWidth().height((this@BoxWithConstraints.maxHeight * 0.44f).coerceIn(190.dp, 360.dp)))
                Hairline()
                words(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp))
            }
        }
    }
}

@Composable
private fun PagePicture(page: WelcomePage, catalog: RecipeCatalog, layouts: LayoutShelf) {
    when (page) {
        WelcomePage.LOOK -> Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            catalog.cameras.firstOrNull { it.iconType == "slr_film" }?.let { Labelled("Kamera") { CameraArt(it, Modifier.size(150.dp, 108.dp)) } }
            catalog.lenses.firstOrNull { it.id == SampleLens }?.let { Labelled("Lensa") { LensArt(it, Modifier.size(97.dp, 70.dp)) } }
            catalog.films.firstOrNull { it.id == SampleFilm }?.let { Labelled("Film") { FilmArt(it, Modifier.size(97.dp, 70.dp)) } }
        }
        // The real parts, so the first turn already feels like the camera screen.
        WelcomePage.RING -> RingDemo(catalog)
        WelcomePage.HELP -> Row(horizontalArrangement = Arrangement.spacedBy(44.dp)) {
            Labelled("Paket") { LineIcon(AppIcon.COMBO, RetroAccent, Modifier.size(70.dp)) }
            Labelled("Mode AI") { LineIcon(AppIcon.ASSISTANT, RetroAccent, Modifier.size(70.dp)) }
        }
        WelcomePage.WHEEL -> IconWheel(items = DemoItems, vertical = false)
        WelcomePage.SHOOT -> Box(contentAlignment = Alignment.Center) {
            FocusFrame(u = 0.5f, v = 0.5f, locked = true, modifier = Modifier.fillMaxSize())
            LineIcon(AppIcon.LENS, RetroTextPrimary, Modifier.size(32.dp))
        }
        WelcomePage.MORE -> Row(
            modifier = Modifier.padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (id in ShownLayouts) layouts.templates.firstOrNull { it.id == id }?.let { template ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LayoutThumb(template, layouts, photos = emptyList()) }
            }
        }
        WelcomePage.RESULT -> Row(horizontalArrangement = Arrangement.spacedBy(44.dp)) {
            Labelled(PhotoResult.CAMERA.label) { LineIcon(AppIcon.LENS, RetroAccent, Modifier.size(70.dp)) }
            Labelled(PhotoResult.SCREEN.label) { LineIcon(AppIcon.GALLERY, RetroAccent, Modifier.size(70.dp)) }
        }
    }
}

/** Equipment on the first pages. */
private const val SampleLens = "lens_50_f15"
private const val SampleFilm = "film_surya_200"

@Composable
private fun RingDemo(catalog: RecipeCatalog) {
    var dial by remember { mutableStateOf(Dial.LENS) }
    var camera by remember { mutableStateOf(catalog.cameras.firstOrNull { it.iconType == "slr_film" } ?: catalog.cameras.firstOrNull()) }
    var lens by remember { mutableStateOf(catalog.lenses.firstOrNull { it.id == SampleLens }) }
    var film by remember { mutableStateOf(catalog.films.firstOrNull { it.id == SampleFilm }) }
    val look = LookChoice(catalog, camera, lens, film, onCamera = { camera = it }, onLens = { lens = it }, onFilm = { film = it })
    Column {
        Hairline()
        ReadoutRow(items = equipmentReadouts(look), selected = dial, onSelect = { dial = it }, height = 52.dp)
        DialRing(dial = dial, look = look, camera = null, onOpen = {}, height = 64.dp)
        Hairline()
    }
}

@Composable
private fun Labelled(text: String, art: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        art()
        EngravedLabel(text)
    }
}

/** Features explained once, at the moment they are used for the first time. */
enum class FeatureTip(val icon: AppIcon, val title: String, val points: List<String>) {
    /** For everyone who knows the app from before the camera got its rings. */
    RINGS(
        icon = AppIcon.LENS,
        title = "Cara baru memilih",
        points = listOf(
            "Sentuh satu kolom di bawah gambar, misalnya Lensa atau Zoom, lalu putar cincin besarnya.",
            "Sentuh kolom yang sama sekali lagi untuk membuka daftar dengan gambar dan penjelasan.",
            "Cincin kecil di atas tombol rana mengganti mode: AI, Susunan, Foto, Pro, Video, dan Video Pro.",
            "Setelah memilih gaya, cincin di tengah gambar mengatur seberapa kuat efeknya.",
        ),
    ),
    COMBO(
        icon = AppIcon.COMBO,
        title = "Paket dan petunjuknya",
        points = listOf(
            "Sentuh satu paket. Di bawahnya terbaca seperti apa hasilnya, dan cara memotretnya langkah demi langkah.",
            "Tombol Pasang mengatur flash, zoom, dan cahaya untuk paket itu. Semuanya tetap bisa Anda ubah sendiri.",
            "Cari dengan kata apa saja, misalnya kucing, kopi, atau malam. Sentuh bintang supaya paketnya naik ke atas.",
            "Alat yang Anda pilih sendiri bisa disimpan jadi paket, termasuk kekuatan efek dan racikan warnanya.",
        ),
    ),
    SEEING(
        icon = AppIcon.ASSISTANT,
        title = "Mode AI",
        points = listOf(
            "Arahkan kamera. Bingkai mengikuti benda utamanya, dan di bawah terbaca namanya, seberapa yakin, serta gambar itu terdiri dari apa.",
            "Sentuh benda mana saja di gambar untuk bertanya itu apa. Sentuh lagi untuk kembali ke seluruh gambar.",
            "Tekan tombol AI di tengah untuk mendapat saran gaya. Foto belum diambil.",
            "AI bisa keliru. Di layar sarannya Anda bisa mengajari nama yang benar, dan AI mengingatnya.",
        ),
    ),
    EXPOSURES(
        icon = AppIcon.LAYERS,
        title = "Paparan ganda",
        points = listOf(
            "Dua foto atau lebih dipotret di satu lembar film, lalu menyatu jadi satu gambar.",
            "Tekan tombol rana untuk foto pertama. Bayangannya tetap terlihat, jadi foto berikutnya mudah dipaskan.",
            "Papan kecil di bawah gambar mengatur jumlah foto dan cara menyatunya. Panah melepas foto terakhir.",
            "Coba wajah lalu ranting pohon atau langit, dengan campuran Gelap atau Terang. Kamera depan dan belakang boleh digabung.",
        ),
    ),
    TEMPLATE(
        icon = AppIcon.TEMPLATE,
        title = "Susunan foto",
        points = listOf(
            "Ada lebih dari seratus bentuk dalam beberapa kelompok. Baris Jumlah foto di bawah menyaring daftarnya.",
            "Ketuk satu bentuk, lalu potret satu per satu sesuai nomornya. Isi dari galeri mengambil foto yang sudah ada.",
            "Nama kamera, lensa, dan film di bawah foto mengikuti pilihan Anda. Semua tulisannya bisa diganti di meja Atur.",
            "Bingkai yang miring tampil tegak saat dipotret, lalu miring setelah terisi.",
        ),
    ),
    LAYOUT(
        icon = AppIcon.TEMPLATE,
        title = "Meja susunan",
        points = listOf(
            "Ketuk apa saja di gambar untuk mengaturnya: foto, tulisan, atau nama kamera. Geser dengan satu jari, cubit dan putar dengan dua jari.",
            "Ketuk tulisan dua kali untuk menulis sendiri. Tulisan pucat hanya contoh dan tidak ikut dicetak.",
            "Lima halaman di bawah gambar mengatur sisanya: Susunan, Foto, Tulisan, Keterangan, dan Latar. Sentuh satu kolom, lalu putar cincinnya.",
            "Ganti bentuk kapan saja, foto dan tulisan ikut pindah, dan panah mengurungkan. Kolom Jadikan menyimpan bentuk yang sudah Anda ubah ke daftar Milik saya.",
        ),
    ),
    DESK(
        icon = AppIcon.PRO,
        title = "Meja Pro",
        points = listOf(
            "Baris nama adalah halaman. Kamera berisi ISO, kecepatan (S), warna cahaya (WB), dan fokus (AF). Cahaya sampai LUT berisi racikan warna. Geser barisnya untuk melihat semuanya.",
            "Di halaman Kamera, cincin berdiri di nilai yang dipilih kamera. Huruf A berarti otomatis. Putar cincinnya untuk mengatur sendiri, sentuh kolomnya sekali lagi untuk kembali otomatis.",
            "Di halaman warna, sentuh satu kolom lalu putar cincin. Sentuh sekali lagi untuk membaca gunanya. Bingung mulai dari mana? Buka Simpanan dan coba racikan yang sudah jadi.",
            "Tahan A/B untuk membandingkan, panah untuk mengurungkan. Warna yang Anda buat tetap dipakai di mode lain.",
        ),
    ),
    VIDEO(
        icon = AppIcon.VIDEO,
        title = "Mode Video",
        points = listOf(
            "Kamera, lensa, dan film bekerja seperti di foto. Tema memasangkan semuanya sekaligus, termasuk FPS, bentuk layar, dan warnanya.",
            "Sentuh Tema sekali lagi untuk membuka daftarnya. Setiap tema menjelaskan cocok untuk apa dan cara merekamnya.",
            "Tombol merah memulai dan mengakhiri. Selama merekam, tombol kiri menjeda dan tombol kanan mengambil foto.",
            "Ukuran dan FPS mengikuti kemampuan kamera HP. 120 dan 240 FPS untuk gerak lambat, gayanya diterapkan setelah merekam.",
        ),
    ),
    VIDEO_PRO(
        icon = AppIcon.PRO,
        title = "Meja Video Pro",
        points = listOf(
            "Format berisi tema, ukuran sampai 4K, FPS, bentuk layar, waktu lambat atau cepat, mutu, dan penstabil gambar.",
            "Kamera berisi EV, ISO, kecepatan (S), rana dalam derajat, WB, dan AF. Rana 180\u00B0 memberi gerakan seperti di film, sementara ISO mengikuti cahaya.",
            "Suara mengatur kuatnya mikrofon dan meredam angin. Batang suara di gambar sebaiknya tidak sampai merah.",
            "Halaman warna sampai LUT sama dengan meja Pro dan boleh diputar selama merekam. Format dan Suara terkunci sampai rekaman selesai.",
        ),
    ),
}

@Composable
fun FeatureTipCard(tip: FeatureTip, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Cover(modifier, color = Color.Black.copy(alpha = 0.7f)) {
        val arriving = remember { Animatable(0f) }
        LaunchedEffect(arriving) { arriving.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 260f)) }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .graphicsLayer {
                    translationY = (1f - arriving.value) * 60.dp.toPx()
                    alpha = (arriving.value * 1.6f).coerceIn(0f, 1f)
                }
                .plate(Corners.key, RetroSurfaceHigh)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LineIcon(icon = tip.icon, tint = RetroAccent, modifier = Modifier.size(26.dp))
                Text(text = tip.title, style = MaterialTheme.typography.headlineSmall, color = RetroTextPrimary)
            }
            for ((index, point) in tip.points.withIndex()) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    EngravedText("${index + 1}", style = Engraving.markLarge, color = RetroAccent, modifier = Modifier.width(12.dp))
                    Text(text = point, style = MaterialTheme.typography.bodyMedium, color = RetroTextPrimary)
                }
            }
            TextKey(text = "Mengerti", onClick = onDone, tone = KeyTone.MAIN, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        }
    }
}

private val DemoItems = listOf(
    WheelItem(AppIcon.COMBO, "Paket", "Daftar paket gaya", {}),
    WheelItem(AppIcon.RATIO, "Rasio", "Rasio foto", {}),
    WheelItem(AppIcon.DATE, "Tanggal", "Cap tanggal", {}),
    WheelItem(AppIcon.SETTINGS, "Atur", "Pengaturan", {}),
    WheelItem(AppIcon.GRID, "Garis", "Garis bantu", {}),
    WheelItem(AppIcon.TIMER, "Timer", "Timer", {}),
    WheelItem(AppIcon.FLASH_ON, "Flash", "Flash", {}),
)

private val ShownLayouts = listOf("sedang_bersantai", "polaroid_tumpuk", "bentuk_abstrak")
