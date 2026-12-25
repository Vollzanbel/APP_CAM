# ARCHITECTURE.md — Aplikasi Kamera Retro (Camera + Lens + Film)

Dokumen ini adalah sumber kebenaran proyek. Agent WAJIB membacanya di awal setiap sesi
dan tidak boleh menyimpang tanpa persetujuan pemilik proyek.

---

## 1. Tujuan

Aplikasi kamera Android untuk pemakaian pribadi. Pengguna memilih kombinasi
**Camera + Lens + Film**. Preview live langsung menampilkan efeknya, dan foto yang
disimpan memiliki karakter yang sama (boleh lebih bagus/resolusi penuh).

Prinsip utama:

1. **Satu mesin efek** dipakai oleh preview DAN foto. Tidak boleh ada dua implementasi efek.
2. **Data-driven**: kamera, lensa, dan film adalah file JSON, bukan kode. Menambah item baru
   tidak boleh mengubah kode mesin.
3. **Kombinasi, bukan daftar preset**: 12 kamera x 15 lensa x 120 film dibangun dari
   147 file, bukan 21.600 preset.
4. **Satu perubahan, satu uji, satu commit.**

## 2. Konsep inti

| Lapisan | Mewakili | Mengontrol (contoh) |
|---|---|---|
| Camera | badan kamera + sensor + pengolahan internal | rasio gambar, white balance, kurva tone, noise sensor, penajaman, date stamp |
| Lens | optik | kelembutan, bloom/glow, vignette, distorsi, chromatic aberration, flare |
| Film | emulsi/warna | color grade/LUT, grain, fade (hitam terangkat), halation |

Hasil akhir = penggabungan ketiganya dengan aturan di bagian 7.

## 3. Stack

- Bahasa: Kotlin
- UI: Jetpack Compose
- Kamera: CameraX (Preview + ImageCapture + exposure compensation)
- Pemrosesan gambar: OpenGL ES 3.0 (GLSL), satu shader pipeline
- Data: JSON di `assets/` (dibaca saat start, divalidasi)
- Penyimpanan foto: MediaStore (galeri), tulis metadata nama resep di EXIF UserComment
- Min SDK: tentukan saat M0 (usulan: 26)
- Dependensi baru di luar CameraX/Compose/kotlinx.serialization: DILARANG tanpa izin.

## 4. Arsitektur modul

```
UI (Compose)
  CameraScreen  PickerSheet  GalleryScreen  SettingsScreen
        |              |
        v              v
  CameraViewModel   RecipeRepository  (memuat & memvalidasi JSON)
        |              |
        |              v
        |        RecipeCompositor  (gabung Camera+Lens+Film -> FinalRecipe)   [Kotlin murni, bisa diuji unit]
        |              |
        v              v
  CameraController --> EffectEngine (GL)  <-- FinalRecipe jadi uniform shader
   (CameraX)            |        |
                        v        v
                  PreviewSurface  CaptureProcessor (offscreen, resolusi penuh)
                                        |
                                        v
                                  PhotoSaver (MediaStore)
```

Aturan batas modul:

- `RecipeCompositor` tidak boleh tahu soal GL, Android, atau UI.
- `EffectEngine` tidak boleh tahu soal JSON, nama kamera, atau UI. Ia hanya menerima `FinalRecipe`.
- UI tidak boleh memanggil GL langsung.
- `CameraController` tidak boleh menerapkan efek apa pun.

## 5. Pipeline efek (URUTAN TETAP)

Urutan ini tidak boleh diubah tanpa mengubah dokumen ini.

1. Geometri: crop rasio gambar (camera), distorsi lensa (lens)
2. Optik: softness, chromatic aberration, bloom/halation, flare, vignette (lens, film untuk halation)
3. Sensor/kamera: white balance, kurva tone, saturasi dasar, noise sensor, penajaman (camera)
4. Film: color grade / LUT, fade, grain (film)
5. Overlay: date stamp, frame/light leak (camera)

Cap tanggal dikirim ke shader sebagai tiga angka kecil (`uDateParts`: tahun, bulan, hari). Bilangan
bulat di shader boleh hanya 16-bit, jadi tanggal enam digit dalam satu angka bisa salah di preview.

Catatan implementasi: tahap 3 dan 4 dihitung dalam satu fungsi grade di `retro_pipeline.frag`, jadi
penajaman berjalan tepat setelah grade gabungan dan SEBELUM grain, supaya butiran film tidak ikut
ditajamkan.

Kontras di atas 1.0 memakai bahu lembut (mulai 0.75) yang tetap berakhir di putih murni, sehingga
gradasi area terang tidak terpotong. Rumusnya sama di shader dan `ColorGradeMath`.

## 6. Aturan "preview = foto"

Penyebab utama hasil foto tidak mirip preview adalah parameter yang bergantung resolusi.
Maka:

- Semua parameter efek dinyatakan dalam **koordinat ternormalisasi** (0..1 terhadap lebar/tinggi
  gambar), BUKAN piksel. Contoh: radius blur = 0.004 x sisi pendek gambar.
- Ukuran grain relatif terhadap sisi pendek gambar. Seed grain dapat diatur: **tetap per foto** (`photo`), dan **berubah per frame** untuk streaming/video (`preview`/`video`).
- Preview berjalan di resolusi rendah (target tinggi sekitar 720–1080 piksel) untuk 30 fps.
- Foto memakai shader SAMA di FBO offscreen pada resolusi penuh. Bila memori kurang, proses
  per tile dengan overlap agar efek blur/bloom tidak bergaris di sambungan.
- Orientasi dan mirror (kamera depan) ditangani SATU kali di `CameraController`/transform
  matrix, bukan di shader efek.
- Efek berat (mis. noise reduction, bloom radius besar) memiliki `quality` tiga tingkat:
  `preview`, `video`, dan `photo`. Karakter harus sama; efek berat hanya aktif penuh di `photo`.
- Tingkat `photo` boleh lebih halus dan lebih detail daripada preview: pendaran 48 sampel, flare
  24 sampel per pantulan, dan grain tiga lapis. Kekuatan grain dijaga setara preview oleh unit test.

- Setiap kamera yang dibuka punya aliran sendiri dengan ukuran dan arah sendiri (`PreviewStreams`).
  Gambar terakhir kamera lama tetap tampil dengan arahnya sendiri sampai gambar pertama kamera baru tiba.
- Pengguna boleh memilih sumber piksel foto (`PhotoResult`): hasil kamera resolusi penuh, atau salinan
  preview yang digambar ulang di `EffectEngine` dengan sisi pendek 1440 piksel. Keduanya memakai
  shader dan resep yang sama; bedanya, hasil kamera sudah ditajamkan dan dihaluskan oleh HP.
  `PhotoPlan` menentukan gambar mana yang dibuat untuk satu tekanan rana.

## 7. Skema data dan aturan penggabungan

Semua file punya `schemaVersion`. Mengubah skema = naikkan versi + migrasi + perbarui dokumen ini.

### 7.1 Camera (`assets/cameras/<id>.json`)

```json
{
  "schemaVersion": 4,
  "id": "compact_2003_ccd",
  "brand": "RetroCam",
  "model": "Kompak CCD 2003",
  "aliases": [],
  "displayName": "Kompak CCD 2003",
  "inspiredBy": "(catatan pribadi, tidak ditampilkan di UI publik)",
  "era": "2000s",
  "category": "digital_compact",
  "archetype": "ccd_compact_2000s",
  "lookTags": ["high-contrast", "punchy-daylight", "digital-noise"],
  "confidenceLook": "high",
  "confidenceSpecs": "high",
  "sources": [
    "Panduan kualitatif dari docs/catalog/archetypes.md dan docs/catalog/batch_01.md–batch_02.md (kelompok ccd_compact_2000s).",
    "Parameter numerik adalah perkiraan awal (draft), disetel lewat layar kalibrasi."
  ],
  "calibrationStatus": "draft",
  "iconType": "compact_digital",
  "icon": "icons/cameras/compact_generic.png",
  "aspectRatio": "4:3",
  "whiteBalance": { "temp": 0.08, "tint": 0.02 },
  "tone": { "contrast": 1.10, "highlightRolloff": 0.30, "shadowLift": 0.02 },
  "saturation": 1.05,
  "sensorNoise": { "amount": 0.18, "chroma": 0.35 },
  "sharpen": 0.35,
  "dateStamp": { "available": true, "defaultOn": false, "format": "yy MM dd", "color": "#FF8C1A" },
  "notes": "Perkiraan awal: hangat ringan, kontras tegas, highlight cepat matang.",
  "tuning_notes": "Catatan kualitatif pembeda kamera terhadap arketipenya (tidak dibaca mesin)."
}
```

> Migrasi otomatis `v3 -> v4` ditangani oleh `CameraSchemaMigrator` saat pemuatan JSON tanpa mengubah `id` yang sudah ada. Field `iconType` menggunakan 10 jenis siluet standar dari `docs/catalog/json/catalog_index.json`. Seluruh parameter numerik kamera (`aspectRatio`, `whiteBalance`, `tone`, `saturation`, `sensorNoise`, `sharpen`, `dateStamp`, `bodyOptics`) bersifat **opsional (*override*)**: bila tidak ditulis di file kamera, nilainya diwarisi otomatis dari `ArchetypeSpec.cameraDefaults` (`assets/archetypes/<archetype>.json`, `schemaVersion: 2`) oleh `RecipeCompositor`. Field `tuning_notes` hanya catatan manusia dan tidak pernah dibaca oleh mesin.

#### Pembeda kamera `draft` dari arketipenya (`assets/look_tag_map.json`, `schemaVersion: 2`)

- `tags`: tag dasar beserta penyesuaian kecilnya (`monochrome: true` = kamera memang hanya hitam putih).
- `aliases`: tag riset -> daftar tag dasar. Daftar kosong = tag sudah ditinjau, tetapi tidak punya
  padanan efek (flash, bokeh, mode opsional, label era).
- Untuk kamera `draft`, `RecipeCompositor` menambahkan HANYA tag yang tidak dimiliki arketipenya,
  sehingga sifat bersama tidak terhitung dua kali dan kalibrasi arketipe tetap menurun ke semua
  kamera di bawahnya. *Override* yang ditulis di file kamera tetap menang.
- Kamera `calibrated` tidak disentuh `lookTags`: angkanya dipakai apa adanya.

### 7.2 Lens (`assets/lenses/<id>.json`)

```json
{
  "schemaVersion": 1,
  "id": "lens_35_f2",
  "displayName": "35mm f2",
  "icon": "icons/lenses/prime_generic.png",
  "focalLengthEquiv": 35,
  "softness": 0.10,
  "bloom": { "intensity": 0.10, "threshold": 0.80, "radius": 0.006 },
  "vignette": { "strength": 0.20, "radius": 0.85 },
  "distortion": { "k1": 0.00 },
  "chromaticAberration": 0.05,
  "flare": 0.0,
  "notes": "Standar, sedikit lembut di tepi."
}
```

### 7.3 Film (`assets/films/<id>.json`)

```json
{
  "schemaVersion": 2,
  "id": "film_surya_200",
  "displayName": "Surya 200",
  "archetype": "warm_golden_film",
  "confidenceLook": "high",
  "confidenceSpecs": "low",
  "sources": [
    "Panduan kualitatif arketipe warm_golden_film di docs/catalog/film_looks.md.",
    "Parameter numerik adalah perkiraan awal (draft), disetel lewat layar kalibrasi."
  ],
  "calibrationStatus": "draft",
  "icon": "icons/films/canister_generic.png",
  "lut": null,
  "grade": {
    "temp": 0.16, "tint": 0.03,
    "saturation": 1.06, "contrast": 1.04,
    "blackLift": 0.04,
    "highlightTint": "#FFD8A8", "shadowTint": "#26332D", "tintStrength": 0.12
  },
  "grain": { "amount": 0.16, "size": 0.0016, "roughness": 0.55 },
  "halation": { "intensity": 0.08, "color": "#FF7244" },
  "notes": "Perkiraan awal: nuansa hangat keemasan dan hitam sedikit terangkat."
}
```

### 7.3a Paket (`assets/combos.json`, `schemaVersion: 1`)

Daftar pasangan siap pakai: `id`, `displayName`, `suitedFor`, `cameraId`, `lensId`, `filmId`, `tip`.
Untuk asisten: `goals` (tujuan, yang utama lebih dulu), `light` (rentang terang adegan 0..1), dan
`avoidFaces` (opsional, tidak disarankan untuk wajah).
Paket tidak menyimpan angka efek; ia hanya menunjuk ID yang sudah ada. `ComboCatalogTest` gagal bila
salah satu ID tidak ditemukan.

### 7.3b Susunan foto (`assets/templates.json`, `schemaVersion: 2`)

Setiap susunan punya `width`, `height`, dan `background`, lalu:

- `slots`: kotak foto (`x`, `y`, `width`, `height`, `corner`), diisi sesuai urutan di file. Opsional:
  kemiringan, bentuk selain persegi (`TemplateForm`), dan bingkai kertas (`SlotFrame`).
- `shapes`: hiasan, bisa diulang dengan `count`, `stepX`, `stepY`; `front` = di atas foto.

- `seam` (opsional, hanya untuk dua foto yang memenuhi kanvas): garis pertemuan (`from`, `to`, `vertical`).
  `TemplateSeams` menghitung bentuk kedua foto dari garis ini; `slots` hanya menentukan bentuk gambar kamera
  dan harus cocok dengan garisnya (`TemplateSeamTest`).

Satuan semua ukuran adalah unit kanvas, bukan piksel layar. Susunan tidak memuat tulisan.

Layar kamera dan berkas hasil digambar oleh `TemplatePainter` yang sama, dan berkas hasil dua kali
ukuran kanvas. Menambah susunan baru cukup dengan menambah entri JSON.
Perubahan pengguna di `TemplateEditor` (posisi, ukuran, putaran, tukar foto, warna latar) disimpan
terpisah dalam `TemplateEdits`, jadi data susunan tidak pernah berubah. `TemplateSnap` menempelkan posisi
yang hampir pas; gerakan jari tetap dihitung dari posisi yang belum ditempelkan supaya bisa lepas lagi.

### 7.3c Asisten gaya (`assistant/`)

Luring dan tidak belajar dari pengguna. Urutannya:

1. `PhotoRecognizer` mengenali isi foto dengan ML Kit Image Labeling (model di dalam aplikasi). Label Inggrisnya
   diterjemahkan oleh `SubjectCatalog` dari `assets/photo_subjects.json`: setiap jenis isi foto punya nama,
   bobot tujuan, dan daftar label. Satu label hanya boleh dimiliki satu jenis.
   Label bermakna ganda (`unless`), misalnya `Ear` pada kucing atau `Building` untuk bagian dalam toko, diabaikan
   bila jenis lain yang disebutkan terbaca jelas.
2. `PhotoStats` mengukur terang, kontras, warna, serta bagian hitam dan putih; `FaceDetector` Android mencari wajah.
3. `StyleAssistant.promising` mengurutkan paket menurut tujuan dan cahaya, tanpa merender.
4. `CaptureProcessor` merender paket satu per satu pada salinan kecil gambar itu, dengan shader yang sama seperti
   foto. Tiga paket teratas dulu, lalu sisanya. `WorkPace` mengukur waktunya; bila sisanya lebih dari 12 detik,
   asisten menunggu permintaan pengguna.
5. `StyleAssistant.rank` menilai kecocokan tujuan (42%), cahaya (20%), dan hasil render (38%), lalu menulis
   alasan, kekurangan, dan saran memotret. Bila isi foto tidak bisa dikenali, tujuan ditebak dari cahaya dan warna.

**Aplikasi tidak boleh punya izin internet.** ML Kit membawa izin jaringan dan pengirim statistik; keduanya dilepas
di `AndroidManifest.xml`. Yang wajib tetap dilepas adalah `TransportBackendDiscovery`: tanpa itu catatan statistik
langsung dibuang, sedangkan dengannya pustaka mencoba mengirim dan bisa menutup aplikasi karena tidak ada izin.
`build.yml` memeriksa izin pada APK, dan `device-check.yml` menjalankan asisten di emulator.

**Mode AI di layar kamera** hanya membaca: `LiveReader` menerima salinan kecil gambar kamera, `SteadyLabels` meratakan
label antar gambar, dan `AiFinder` menampilkan nama bendanya. Jeda baca dua kali lama kerjanya, supaya preview di HP
lambat tetap lancar. Asisten baru berjalan setelah tombol AI ditekan, dan WAJIB berhenti begitu layar kamera kembali
(`AssistantSession.stop`), karena keduanya memakai GPU yang sama.

Emulator tanpa GPU berhenti 10 detik atau lebih pada gambar pertama kamera, juga saat aplikasi baru dibuka. Itu waktu
menggambar efek dengan prosesor, bukan aplikasi yang macet; `MainThreadWatch` di `DeviceCheck` mencatatnya.

`words` di `photo_subjects.json` adalah nama benda dalam bahasa Indonesia; setiap label wajib punya. Penilaian Benar atau
Salah dari pengguna hanya dihitung (`AccuracyTally`) dan tidak mengubah saran.

Layar asisten WAJIB menjelaskan cara kerjanya, menampilkan hasil bacaan gambar, dan menyebut bahwa AI bisa keliru.

### 7.4 Aturan penggabungan (`RecipeCompositor`)

| Parameter | Aturan |
|---|---|
| temp, tint, blackLift, shadowLift, bloom.intensity, vignette.strength, chromaticAberration | dijumlah, lalu di-clamp ke rentang valid |
| saturation, contrast | dikalikan |
| grain.amount (film) dan sensorNoise.amount (camera) | digabung sebagai akar jumlah kuadrat |
| aspectRatio, dateStamp | hanya dari Camera |
| softness, distortion, flare | hanya dari Lens |
| lut, halation, tint | hanya dari Film |

Compositor harus punya unit test yang mengunci aturan ini (input tetap -> output tetap).

### 7.5 Validasi

`RecipeRepository` memvalidasi setiap file (field wajib, rentang nilai). File rusak tidak boleh
membuat aplikasi crash: lewati, catat di log, tampilkan di layar debug.

## 8. Layar dan UI

Desain WAJIB orisinal (ikon, warna, tata letak buatan sendiri). Boleh terinspirasi konsep
"pilih kamera + lensa + film", tapi jangan menyalin aset, nama, atau tampilan aplikasi lain.

Gaya: gelap minimalis. Latar hitam, ikon garis, satu warna aksen (kuning), dan gambar kamera sebagai
fokus. Bagian yang tidak memakai kelas Android (`UiKit`, `AppIcons`, `CameraChrome`, `GalleryChrome`,
`PickerSheet`, `SettingsScreen`, `RecipeArt`, `RatioSheet`, `UpdateLogScreen`, `ZoomDial`,
`TemplatePainter`, `TemplateSheet`, `TemplateEditor`, `IconWheel`, `AssistantChrome`, `WelcomeChrome`, `EditChrome`, `CaptureStatus`, `ProControlsRow`) dipisah agar bisa dirender dan diperiksa tanpa HP.

1. **CameraScreen**
   - **Roda menu** (`IconWheel`), berputar tanpa ujung dengan nama di bawah ikon: Asisten AI, flash (mati/otomatis/nyala/senter), timer (mati/3/10 detik), rasio, susunan foto, mode Pro, garis bantu, cap tanggal, pengaturan.
   - Viewfinder live (efek aktif): ketuk = fokus + ukur cahaya, tahan = kunci AE/AF, cubit = zoom.
   - Baris tetap di bawah viewfinder (`LensControlsRow`): penggaris zoom yang digeser, chip zoom (ketuk =
     kembali 1x), dan chip EV yang menukar penggaris dengan penggeser exposure compensation -2..+2.
   - **Mode Pro** (`ProControlsRow`) menempati baris yang sama dengan tinggi yang sama: ISO, kecepatan,
     warna, fokus. Kemampuan dibaca dari kamera aktif (`ProLimits`). Mengganti kamera atau mematikan mode
     mengembalikan semuanya ke otomatis. Lampu kilat tidak menyala saat ISO atau kecepatan diatur sendiri.
   - **Keterangan proses** (`CaptureStatus`): memotret, mengganti gaya, dan mengganti kamera. Gaya baru
     dipakai setelah garis 0,45 detik selesai, jadi pilihan yang berganti cepat hanya diproses sekali.
   - Pesan dan panel WAJIB melayang di atas viewfinder. Bila ikut memakan ruang tata letak, ukuran
     viewfinder berubah dan kamera dibuka ulang.
   - Ringkasan resep: nama kamera, lalu tombol lensa dan film. Mengetuk salah satunya membuka
     PickerSheet pada tab yang sesuai. Nama pendek dari `CameraNames`; nama lengkap tetap dipakai
     untuk pencarian dan label galeri.
   - Baris rana: foto terakhir (buka galeri), tombol rana, balik kamera depan/belakang.
     Saat timer menghitung, mengetuk gambar, rana, atau ikon timer membatalkan. Timer juga batal bila
     aplikasi ke latar belakang.
   - **RatioSheet**: rasio pilihan pengguna (`FrameRatio`) menggantikan rasio resep hanya pada bentuk
     viewfinder. Preview dan foto sama-sama mengikuti bentuk viewfinder, jadi resep tidak diubah.
   - **Susunan foto** (`TemplateSheet`, `TemplateSession`): viewfinder mengecil ke kotak aktif, sisanya
     digambar `TemplatePainter`. Rasio mengikuti susunan dan kamera tidak dibuka ulang antar kotak.
     Kotak miring ditampilkan tegak saat dipotret. Setelah semua kotak terisi, `TemplateEditor` terbuka
     untuk mengatur letak; ketuk kotak terisi untuk mengulang foto itu. Foto
     sementara hanya ada di memori.
   - Landscape: ikon di kiri, viewfinder di tengah, resep dan rana di kanan.
2. **PickerSheet** (bottom sheet)
   - Empat tab (Paket, Kamera, Lensa, Film), satu tampil dalam satu waktu agar preview tetap terlihat.
   - Memilih langsung memperbarui preview (tanpa menutup sheet). Mengetuk area preview menutup sheet.
   - Kamera: pencarian + kelompok (`CameraGroup`, dari `iconType`). Film: kelompok (`FilmGroup`, dari
     `archetype`). Favorit selalu di awal daftar.
   - Daftar digulir ke bawah; setiap baris berisi gambar, nama, rincian, dan keterangan (`CameraNotes`).
     Teks tidak menyebut kamera "mainan" atau "lo-fi", dan tidak ada catatan simulasi.
   - Gambar kamera, lensa, dan film digambar di kode (`RecipeArt`). Warna gambar film dihitung dari
     grade film itu sendiri lewat `ColorGradeMath`.
3. **GalleryScreen**: petak foto hasil aplikasi; penampil layar penuh dengan geser antar foto, zoom,
   bagikan, hapus (dengan konfirmasi), label resep (kamera, lensa, film), dan "Pakai gaya ini" untuk mengaktifkan resep itu lagi. Berkas ukuran penuh hanya dimuat saat diperbesar.
   Dari sini juga dibuka **EditScreen**: foto dari pemilih foto sistem atau dari penampil diproses oleh
   `CaptureProcessor` yang sama, lalu disimpan sebagai berkas baru. Foto asli hanya dibaca, dan pilihan
   gaya di sini tidak mengubah layar kamera. Pratinjau memakai salinan kecil; hasil paling besar 16,5 MP.
   Galeri hanya menampilkan album `RetroCam`; foto asli tanpa gaya ada di album `RetroCam Asli`.
4. **SettingsScreen**: garis bantu, tombol volume untuk memotret, hasil foto, simpan foto asli, info performa (waktu frame di viewfinder, bawaan mati), lokasi foto,
   isi koleksi, riwayat pembaruan, dan layar kalibrasi (lihat bagian 11, M6).
5. **UpdateLogScreen**: isi `AppUpdateLog`. Setiap menaikkan `versionName`, tambahkan catatan singkat
   berbahasa sehari-hari di sana; `AppUpdateLogTest` gagal bila catatannya tidak ada.
6. **WelcomeScreen**: perkenalan sekali tampil, sebelum izin kamera diminta. Selama `photoResultKnown`
   belum benar, foto diperlakukan sebagai `PhotoResult.ASK` dan `PhotoChoice` menjelaskan kedua hasil.
   `FeatureTip` menjelaskan Susunan dan mode Pro saat pertama dipakai. Semua tanda ada di `SelectionStore`.
7. **AssistantScreen**: lihat bagian 7.3c. Bisa dimulai dari gambar kamera atau foto galeri.

**Suara dan gerakan**: komponen memutar suara lewat `LocalUiSounds`, sehingga tetap bisa dirender tanpa Android. Suara
dihitung di `SoundShapes`; jangan menambah rekaman tanpa memeriksa lisensinya. Gerakan memakai `Motion.kt`, singkat, dan
tidak boleh mengubah ukuran viewfinder karena itu membuka ulang kamera.

Item terakhir yang dipilih disimpan dan dipulihkan saat aplikasi dibuka.

## 9. Struktur folder

```
app/src/main/
  java/.../
    ui/            (compose screens, theme)
    camera/        (CameraController)
    effects/       (EffectEngine, shaders loader, CaptureProcessor)
    recipe/        (models, RecipeRepository, RecipeCompositor, validator)
    template/      (PhotoTemplate, TemplateSession, TemplateEdits)
    assistant/     (PhotoStats, StyleAssistant, AssistantSession)
    storage/       (PhotoSaver, PhotoImporter)
  assets/
    archetypes/ cameras/ lenses/ films/ luts/
    combos.json  templates.json  photo_subjects.json  look_tag_map.json
    shaders/       (*.glsl)
    icons/
  res/
app/src/test/      (unit test compositor, validator)
app/src/androidTest/ (DeviceCheck: asisten sungguhan di emulator)
docs/ARCHITECTURE.md  CHANGELOG.md  TEST_CHECKLIST.md
```

## 10. Konten awal (MVP)

> Isi saat ini: 100 kamera, 12 lensa, 21 film, dan 22 arketipe (15 kamera + 7 film). Daftar di bawah
> adalah rencana awal. `film_netral` selalu di urutan pertama daftar film, dan bersama `lens_bawaan`
> menjadi pilihan awal yang tidak menambah efek apa pun.

Mulai kecil, mesin harus stabil dulu.

- 5 Camera: kompak digital 2000-an, kompak digital CCD gaya dreamy/lembut, film sekali pakai,
  camcorder, kamera lensa mainan.
- 5 Lens: 28mm f2.8, 35mm f2, 50mm f1.4, lensa lembut (soft), lensa vintage berflare.
- 10 Film: campuran warna hangat, vivid, pudar, hitam putih, tungsten.
- Perluasan ke puluhan/ratusan dilakukan SETELAH M6 dan hanya dengan menambah file JSON.

## 11. Tahapan dan kriteria selesai

Kerjakan berurutan. Jangan mulai tahap berikutnya sebelum pemilik proyek menyetujui.

- **M0 – Kerangka**: proyek build, izin kamera, CameraX preview polos, navigasi layar kosong.
  Selesai bila: aplikasi jalan di perangkat, preview tampil, tidak crash saat rotasi/balik kamera.
- **M1 – Jalur GL tanpa efek**: preview lewat EffectEngine (shader passthrough), foto lewat
  CaptureProcessor (shader passthrough), tersimpan ke galeri.
  Selesai bila: foto sama persis dengan preview dari sisi framing, orientasi, mirror, kamera depan/belakang.
- **M2 – Satu efek**: color grade dari resep yang ditulis tangan di kode (sementara).
  Selesai bila: warna preview dan foto jelas cocok; golden-image test lulus.
- **M3 – Resep dari JSON**: RecipeRepository, RecipeCompositor (+unit test), 3 camera/3 lens/3 film,
  PickerSheet, simpan pilihan terakhir, folder `assets/archetypes/`, serta layar debug kalibrasi
  sederhana (slider parameter + tampilan berdampingan dengan foto referensi dari galeri).
- **M4 – Efek lengkap**: grain, vignette, bloom/halation, chromatic aberration, distorsi, softness,
  crop rasio, date stamp. Satu efek per commit, masing-masing dengan uji.
- **M5 – Pelengkap**: exposure compensation, grid, galeri, label resep di EXIF, favorit.
- **M6 – Kalibrasi dan konten**: layar debug lanjutan (simpan kembali ke JSON), optimasi
  performa/panas, lalu perluasan konten.

## 12. Aturan kerja untuk agent (WAJIB)

1. Baca dokumen ini sebelum mengerjakan apa pun. Kerjakan HANYA tahap yang diminta.
2. Sebelum mengubah kode, sebutkan file yang akan diubah dan dampaknya. Jangan menulis ulang
   file yang tidak berkaitan.
3. Satu perubahan = satu commit dengan pesan jelas. Jangan campur perbaikan bug dan fitur baru.
4. Jangan menyimpan nilai resep di dalam kode. Semua nilai estetika ada di JSON.
5. Jangan menambah dependensi tanpa izin. Jangan mengubah skema JSON tanpa menaikkan `schemaVersion`.
6. Jangan menduplikasi logika efek untuk preview dan foto.
7. Setiap bug yang diperbaiki harus disertai uji (unit/golden/atau item baru di TEST_CHECKLIST.md)
   agar tidak muncul lagi.
8. Setelah selesai satu tahap: jalankan build + uji, perbarui CHANGELOG.md, tampilkan
   TEST_CHECKLIST untuk pemilik proyek, lalu BERHENTI dan tunggu konfirmasi.
9. Jika ada hal yang ambigu atau berpotensi memutus aturan di atas, tanyakan, jangan menebak.

## 13. TEST_CHECKLIST (dijalankan manual tiap tahap selesai)

- Preview tampil di kamera belakang dan depan
- Kamera depan tidak terbalik pada preview maupun foto
- Rotasi layar (portrait/landscape) aman, framing foto sama dengan preview
- Foto tersimpan di galeri, dapat dibuka aplikasi lain
- Efek pada preview dan foto cocok secara karakter (bandingkan berdampingan)
- Ganti Camera/Lens/Film berkali-kali cepat: tidak crash, tidak berkedip aneh
- Aplikasi ke background lalu kembali: preview pulih
- 5 menit preview terus-menerus: tidak terlalu panas, fps wajar
- Foto resolusi penuh tidak OOM
- File JSON rusak sengaja: aplikasi tetap jalan, item dilewati

## 14. Catatan hak dan merek

- Aplikasi saat ini untuk pemakaian pribadi. Field `inspiredBy` boleh berisi nama kamera asli
  sebagai catatan pribadi.
- Jika suatu hari dipublikasikan: ganti nama tampilan menjadi generik, jangan pakai logo atau
  foto produk resmi, buat ikon sendiri, dan jangan menyebut merek di judul/deskripsi toko.
  Hanya `displayName` dan `icon` yang perlu diganti; mesin efek tidak tersentuh.

## 15. Katalog dan Kalibrasi

- Setiap entri **kamera** (`assets/cameras/`) dan **film** (`assets/films/`) WAJIB memiliki field berikut:
  - `archetype`: ID arketipe dasar (mengacu ke `assets/archetypes/<id>.json`).
  - `confidenceLook`: tingkat keyakinan deskripsi tampilan visual (`high` / `medium` / `low`).
  - `confidenceSpecs`: tingkat keyakinan verifikasi spesifikasi teknis (`high` / `medium` / `low`).
  - `sources`: daftar catatan sumber/observasi yang mendasari perkiraan awal.
  - `calibrationStatus`: status kalibrasi (`draft` / `calibrated`).
- **Kebijakan nilai parameter**: seluruh angka di file JSON awal adalah **perkiraan awal**
  (`draft`), bukan klaim akurat. Dilarang mengarang nilai yang terkesan pasti tanpa proses
  kalibrasi terhadap foto referensi nyata.
- **Panduan karakter kualitatif**: gunakan `docs/catalog/archetypes.md`, `docs/catalog/batch_01.md`
  hingga `docs/catalog/batch_05.md`, serta `docs/catalog/film_looks.md` sebagai panduan arah
  karakter (kualitatif) saat menyusun resep awal. Penyetelan angka parameter dilakukan lewat
  layar kalibrasi, bukan ditebak.
- **Folder arketipe (`assets/archetypes/`)**: menyimpan definisi arketipe kamera/sensor dan film
  sebagai fondasi pengelompokan karakter sebelum perluasan katalog.
- **Layar debug kalibrasi sederhana (M3)**: menyediakan slider parameter dan tampilan
  berdampingan dengan foto referensi yang dipilih dari galeri melalui pipeline shader yang
  sama, agar kalibrasi dapat dimulai lebih awal sejak M3.
- **Metode kalibrasi arketipe kamera (M6)**: foto referensi dikelompokkan per arketipe, lalu dihitung
  sebaran terang-gelap, rona, saturasi, dan rasio terang sudut terhadap tengah. Nilai `cameraDefaults`
  disetel ke arah itu dan diperiksa mata lewat render shader aplikasi yang sebenarnya pada lima foto
  uji. Adegan referensi berbeda dari foto uji, jadi hasilnya mendekati kesan, bukan pencocokan persis.
  Foto referensi bersifat pribadi: tidak pernah masuk repo maupun aplikasi.
- Arketipe `draft` wajib sama dengan turunan `look_tag_map.json`; arketipe `calibrated` bebas darinya.

## 16. Rencana Masa Depan: Video (di luar M0–M6)

Fitur perekaman video **BELUM dikerjakan** pada tahap M0–M6, tetapi `EffectEngine` dirancang
**video-ready sejak sekarang** agar penambahan video di masa depan tidak memerlukan penulisan
ulang mesin shader maupun pipeline render:

1. **Antarmuka frame & waktu**: mesin efek menerima satu frame (texture input) beserta uniform
   waktu dan nomor frame (`uTimeSec`, `uFrameIndex`) melalui `FrameRenderParams`.
2. **Seed grain yang dapat diatur (`uGrainSeed`)**: tetap/deterministik per foto (`photo`),
   dan berubah per frame untuk pratinjau/video (`preview`/`video`), dengan opsi *override* seed
   untuk pengujian deterministik.
3. **Tiga tingkat kualitas (`RenderQuality`)**: `preview` (`0`), `video` (`1`), dan `photo` (`2`).
   Karakter warna/estetika tetap konsisten di ketiganya, sementara efek berat (mis. blur/bloom
   radius besar atau *multi-pass* resolusi tinggi) hanya dijalankan penuh pada `photo`.
4. **Output multi-surface (tidak terikat satu surface)**: `EffectEngine` mengelola daftar target
   output (`attachOutputSurface(id, surface, width, height, quality)` / `detachOutputSurface(id)`)
   sehingga kelak dapat merender frame yang sama ke permukaan preview dan permukaan encoder video
   secara bersamaan.

### Temuan Dokumentasi Resmi CameraX 1.4.0 (Versi yang Dipakai Proyek)

Berdasarkan dokumentasi resmi Android Developers untuk CameraX `1.4.0` (versi di
`gradle/libs.versions.toml`):

- **`CameraEffect` & `UseCaseGroup`**: CameraX menyediakan `androidx.camera.core.CameraEffect`
  dengan target bitmask `CameraEffect.PREVIEW`, `CameraEffect.VIDEO_CAPTURE`, dan
  `CameraEffect.IMAGE_CAPTURE` (dapat digabung dengan operator `or`) yang dipasang lewat
  `UseCaseGroup.Builder().addEffect(effect)` sebelum `bindToLifecycle(...)`.
- **`SurfaceProcessor` vs `ImageProcessor`**:
  - `SurfaceProcessor` bekerja pada `Surface` / tekstur OpenGL ES untuk jalur real-time
    (`PREVIEW` dan `VIDEO_CAPTURE`; CameraX mengelola *stream sharing* internal bila beberapa
    use case berbagi efek yang sama).
  - `ImageProcessor` bekerja per-frame pada `ImageProxy` untuk pemrosesan berbasis buffer.
- **Tambahan di CameraX 1.4.0**: artefak opsional `camera-effects` menghadirkan `OverlayEffect`
  berbasis `Canvas` (untuk overlay seperti watermark/stempel), serta adaptor `Media3Effect`
  (`androidx.camera.media3.effect`) untuk jembatan ke Jetpack Media3.
- **Implikasi arsitektur RetroCam**: pada M0–M6 kita tidak menambah dependensi `camera-video`
  atau `camera-effects`. Setelah M6, ketika video mulai dikerjakan, `EffectEngine` yang sudah
  multi-surface dan menerima `FrameRenderParams` dapat langsung dibungkus ke `SurfaceProcessor`
  untuk `CameraEffect(CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE)` tanpa mengganti
  shader maupun resep JSON.
- **Referensi resmi**:
  - `https://developer.android.com/reference/androidx/camera/core/CameraEffect`
  - `https://developer.android.com/reference/androidx/camera/core/SurfaceProcessor`
  - `https://developer.android.com/jetpack/androidx/releases/camera`
