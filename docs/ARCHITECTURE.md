# ARCHITECTURE.md — Aplikasi Kamera Retro (Camera + Lens + Film)

Dokumen ini adalah sumber kebenaran proyek. Agent WAJIB membacanya di awal setiap sesi
dan tidak boleh menyimpang tanpa persetujuan pemilik proyek.

---

## 1. Tujuan

Aplikasi kamera Android untuk pemakaian pribadi pemilik proyek. Aplikasi ini tidak akan diterbitkan di toko
aplikasi; pemilik mengunduh APK dari halaman rilis GitHub. Pengguna memilih kombinasi **Camera + Lens + Film**.
Preview live langsung menampilkan efeknya, dan foto yang disimpan memiliki karakter yang sama (boleh lebih
bagus/resolusi penuh).

Prinsip utama:

1. **Satu mesin efek** dipakai oleh preview DAN foto. Tidak boleh ada dua implementasi efek.
2. **Data-driven**: kamera, lensa, dan film adalah file JSON, bukan kode. Menambah item baru
   tidak boleh mengubah kode mesin.
3. **Kombinasi, bukan daftar preset**: ribuan gabungan dibangun dari ratusan file kecil.
4. **Satu perubahan, satu uji, satu commit.**

## 2. Konsep inti

| Lapisan | Mewakili | Mengontrol (contoh) |
|---|---|---|
| Camera | badan kamera + sensor + pengolahan internal | rasio gambar, white balance, kurva tone, noise sensor, penajaman, date stamp, sinyal (sedikit titik, pita kaset), gerak rol film |
| Lens | optik dan filter | kelembutan, bloom/glow, vignette, distorsi, chromatic aberration, flare, kaca khusus (bintang, kabut, prisma, mata ikan) |
| Film | emulsi/warna | color grade/LUT, keluarga warna (`dyes`), kepekatan, grain, fade (hitam terangkat), halation |

Hasil akhir = penggabungan ketiganya dengan aturan di bagian 7.

## 3. Stack

- Bahasa: Kotlin
- UI: Jetpack Compose dengan komponen buatan sendiri (`ui/kit`)
- Kamera: CameraX (Preview + ImageCapture) dengan Camera2 interop untuk mode Pro; Camera2 langsung hanya untuk
  bukaan rana yang panjang (bagian 8.4)
- Pemrosesan gambar: OpenGL ES 3.0 (GLSL), satu mesin efek untuk layar, foto, dan video
- Video: MediaCodec dan MediaMuxer langsung dari mesin efek, AudioRecord untuk suara (bagian 16)
- Data: JSON di `assets/` (dibaca saat start, divalidasi)
- Penyimpanan foto: MediaStore (galeri), tulis metadata resep di EXIF UserComment
- Min SDK: 26
- Dependensi baru boleh ditambah bila semua syarat ini terpenuhi: benar-benar dibutuhkan, berlisensi bebas
  (Apache-2.0, MIT, BSD, atau OFL untuk huruf), tidak menambah izin internet, dan dicatat di CHANGELOG serta
  layar Lisensi.

## 4. Arsitektur modul

```
MainActivity -> RetroCamApp (layar mana yang tampil, gaya pilihan, pengaturan)
  CameraScreen  GalleryScreen  EditScreen  EditVideoScreen  AssistantScreen  SettingsScreen
        |              |
        |              v
        |        RecipeRepository  (memuat & memvalidasi JSON)
        |              |
        |              v
        |        RecipeCompositor  (gabung Camera+Lens+Film+kekuatan -> FinalRecipe)   [Kotlin murni, bisa diuji unit]
        |              |
        v              v
  CameraController --> EffectEngine (GL)  <-- FinalRecipe jadi uniform shader
   (CameraX)            |        |
                        v        v
                  PreviewSurface  CaptureProcessor (offscreen, resolusi penuh)
                        |               |
                        v               v
                  VideoRecorder   PhotoSaver (MediaStore)
                  (bagian 16)
```

Aturan batas modul:

- `RecipeCompositor` tidak boleh tahu soal GL, Android, atau UI.
- `EffectEngine` tidak boleh tahu soal JSON, nama kamera, atau UI. Ia hanya menerima `FinalRecipe`.
- UI tidak boleh memanggil GL langsung.
- `CameraController` tidak boleh menerapkan efek apa pun.
- `LookPainter` adalah satu-satunya yang menggambar gaya. Layar, video, foto, dan asisten semuanya lewat kelas ini.
- `video/` tidak boleh tahu soal UI; layar hanya mengenalnya lewat `FilmSession`, `Darkroom`, dan kelas Kotlin murninya.
- `edit/` hanya berisi hitungan (Kotlin murni): apa yang tersisa dari sebuah foto dan seberapa miring foto itu.
- Hanya `ManualCamera` dan `LongShutter` yang memakai Camera2 langsung. Hitungannya ada di `ProMath`, `ProMeter`, dan
  `WhitePoint` (Kotlin murni, diuji tanpa kamera).
- `ui/kit` tidak boleh tahu soal kamera atau resep. Getaran dan suara dipanggil lewat `LocalTouch`, jadi
  semua layar tetap bisa dirender tanpa HP; `touch/PhoneTouch` adalah satu-satunya yang menyentuh Android.
- Semua pilihan pengguna disimpan oleh `settings/SettingsStore` dan dibaca sebagai satu `AppSettings`.

## 5. Pipeline efek (URUTAN TETAP)

Urutan ini tidak boleh diubah tanpa mengubah dokumen ini.

1. Geometri: crop rasio gambar (camera), distorsi lensa (lens)
2. Optik: softness, chromatic aberration, bloom/halation, flare, vignette (lens, film untuk halation)
3. Sensor/kamera: white balance, kurva tone, saturasi dasar, noise sensor, penajaman (camera)
4. Film: keluarga warna dan kepekatan, color grade / LUT, fade, grain (film)
5. Overlay: date stamp, frame/light leak (camera)
6. Sinyal: pita kaset, kompresi, dan sedikit warna, lalu gambar dibesarkan (camera, hanya bila `signal` ada)

Pada **paparan ganda**, foto yang sudah diambil dicampur dengan gambar kamera SEBELUM tahap 1 (`exposures.frag`,
`ExposureMix`), seperti cahaya yang jatuh dua kali ke film yang sama. Jadi butiran, bingkai, dan cap tanggal hanya ada
satu kali. Foto yang diambil lebih dulu dilampirkan ke `LookPainter` sebagai tekstur, sama untuk layar dan foto.

Kebanyakan gaya selesai dalam satu langkah gambar (`retro_pipeline.frag`). Sebagian butuh persiapan, dan hanya gaya itu
yang membayarnya:

- **Salinan lembut** (`soft_map.frag`, sisi pendek 144 titik): untuk pendaran yang lebar dan latar kabur `miniature`.
- **Cahaya lampu** (`glow.frag`): lampu dicari dulu, lalu bintang dan kabutnya digambar di sekitarnya. Dinding yang
  seluruhnya terang tidak dihitung sebagai lampu, dan banyak lampu berbagi kekuatan sinar.
- **Kanvas kecil** (`signal.frag`): gaya digambar pada kanvas dengan `lines` titik di sisi pendeknya, melewati pita kaset
  dan kompresi di sana, lalu dibesarkan. Garis bantu Pro (zebra, tepi fokus, warna semu) digambar tanpa kanvas ini,
  karena fokus dan cahaya harus dinilai dari semua titik.

Cap tanggal dikirim ke shader sebagai tiga angka kecil (`uDateParts`: tahun, bulan, hari). Bilangan
bulat di shader boleh hanya 16-bit, jadi tanggal enam digit dalam satu angka bisa salah di preview.

Catatan implementasi: tahap 3 dan 4 dihitung dalam satu fungsi grade di `retro_pipeline.frag`, jadi
penajaman berjalan tepat setelah grade gabungan dan SEBELUM grain, supaya butiran film tidak ikut
ditajamkan.

**Racikan warna** (`ColorGrade`, bagian 7.4b) mengganti hitungan tahap 3 dan 4 dengan satu tabel warna tiga dimensi
yang berisi keduanya sekaligus: cahaya dan suhu dulu, lalu gaya persis seperti di shader, lalu kurva, campuran, dan
roda, terakhir tabel `.cube`. Tabel dihitung `GradeColours` di Kotlin (33 langkah untuk layar, 49 untuk foto) dan hanya
dipakai bila racikannya tidak netral. Tanpa racikan, shader berjalan persis seperti sebelumnya, jadi warna gaya yang
sudah ada tidak pernah berubah.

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

### 7.1 Camera (`assets/cameras/catalog_cameras.json`)

Semua kamera ada di satu berkas dengan kunci `cameras`. Satu entri:

```json
{
  "schemaVersion": 5,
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

Bagian yang hanya dimiliki sebagian kamera, semuanya opsional:

- `signal` (`SignalSpec`): gambar dari sedikit titik. `lines` = titik di sisi pendek (48 sampai 1440); `bleed`, `jitter`,
  `wear`, `ringing`, `scan` untuk kaset dan layar tabung; `blocks` untuk kompresi kuat; `tones` dan `dither` untuk layar
  dengan beberapa warna saja; `edge` = titik melebur (0) atau tampak kotak (1). Kamera digital 2 MP ke atas tidak memakainya.
- `reel` (`ReelSpec`): gambar bergoyang, kedip, debu, goresan, dan sudut gerbang film. Bergerak di layar dan video, diam di foto.
- `trick` (`LensTrickSpec`, 7.2): bila lensa yang menyatu dengan kamera berbuat lebih dari sekadar tajam.
- `dateStamp.format`: `yy MM dd` untuk angka yang dibakar ke film, `recorder` untuk tanggal dan jam gaya perekam video.

> Berkas `v3` dan `v4`, misalnya hasil ekspor kalibrasi, dinaikkan ke versi terbaru oleh `CameraSchemaMigrator` saat dimuat, tanpa mengubah `id`-nya. Field `iconType` menggunakan 10 jenis siluet standar dari `docs/catalog/json/catalog_index.json`. Seluruh parameter numerik kamera (`aspectRatio`, `whiteBalance`, `tone`, `saturation`, `sensorNoise`, `sharpen`, `dateStamp`, `bodyOptics`) bersifat **opsional (*override*)**: yang ditulis mengganti seluruh objeknya, dan yang tidak ditulis di file kamera diwarisi otomatis dari `ArchetypeSpec.cameraDefaults` (`assets/archetypes/<archetype>.json`, `schemaVersion: 2`) oleh `RecipeCompositor`. Field `tuning_notes` hanya catatan manusia dan tidak pernah dibaca oleh mesin.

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
  "schemaVersion": 2,
  "id": "lens_35_f2",
  "displayName": "35mm f2",
  "icon": "icons/lenses/prime_generic.png",
  "group": "normal",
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

`group` (`LensGroup`) menentukan halaman di daftar lensa; hanya `lens_bawaan` yang tidak punya. `focalLengthEquiv` hanya
untuk urutan dan gambar lensanya: **lensa di aplikasi tidak memotong gambar**, jadi jarak pandang tetap diatur dengan zoom.

`trick` (`LensTrickSpec`, opsional) berisi kaca khusus: `rays` + `rayStrength` + `rayLength` (bintang di sekitar lampu; 2 sinar =
garis mendatar), `mist` (kabut halus di sekitar cahaya), `swirl` (latar berputar), `miniature` (hanya satu jalur yang tajam),
`prism` (benda berulang ke samping), `reeded` (kaca beralur), dan `circle` (gambar bundar). Bila kamera dan lensa sama-sama
punya, yang lebih kuat yang dipakai.

### 7.3 Film (`assets/films/<id>.json`)

```json
{
  "schemaVersion": 3,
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

Film bisa menggambar satu keluarga warna secara berbeda: `grade.dyes` memetakan pita warna (`MixerBand`) ke `turn` (derajat),
`strength`, dan `light`. `grade.density` membuat warna kuat menjadi lebih pekat, bukan lebih terang, dan `grain.color`
mengubah butiran perak menjadi mosaik berwarna. Keluarga warna dihitung sebelum color grade film.

### 7.3a Paket (`assets/combos.json`, `schemaVersion: 2`)

Pasangan siap pakai beserta petunjuknya. Daftar lengkap dan sumbernya ada di [catalog/paket.md](catalog/paket.md).

- `id`, `displayName`, `group` (`ComboGroup`, halaman di daftar), `suitedFor`, `cameraId`, `lensId`, `filmId`. Paket tidak
  menyimpan angka efek; ia hanya menunjuk ID yang sudah ada.
- Petunjuk: `result` (seperti apa hasilnya), `steps` (dua atau tiga langkah), `avoid` (opsional), dan `setup`
  (`ShootingSetup`: flash, zoom, cahaya, cap tanggal, timer). Setelan hanya ditawarkan lewat tombol, tidak pernah dipaksakan.
- Untuk asisten: `goals` (tujuan, yang utama lebih dulu), `subjects` (benda yang cocok, dengan kata dari `recognition.json`),
  `light` (rentang terang adegan 0..1), dan `avoidFaces` (opsional, tidak disarankan untuk wajah).

`ComboCatalogTest` gagal bila sebuah ID atau kata tidak dikenal, teksnya terlalu panjang, atau dua paket memakai kamera yang sama.

**Paket milik pengguna** (`OwnCombo`): nama, alat, kekuatan efek, dan racikan warna. Disimpan di pengaturan lewat `ComboShelf`, yang
dipakai bersama oleh kamera dan kedua layar edit. `RecipeCatalog.named` menentukan nama gaya yang sedang dipakai: paket dengan
alat dan racikan yang sama tetap paket itu walau kekuatannya diputar; warna lain menjadikannya racikan sendiri. Kekuatan dari
sebuah paket hanya dipinjam: gaya berikutnya kembali ke kekuatan yang biasa, kecuali cincinnya diputar.

### 7.3b Susunan foto (`assets/templates.json`, `schemaVersion: 4`)

Setiap susunan punya `group` (halaman di daftar), `width`, `height`, `background`, dan bila perlu `paper` (serat atau
pola) atau `backdrop` (foto buram sebagai latar), lalu:

- `slots`: tempat foto (`x`, `y`, `width`, `height`, `corner`), diisi sesuai urutan di file. Opsional: kemiringan,
  bentuk selain persegi (`TemplateForm`), bingkai kertas (`SlotFrame`), warna cetakan (`tone`), dan cara menumpuk di
  atas foto lain (`blend`, `feather`, `light`).
- `shapes`: hiasan, bisa diulang dengan `count`, `stepX`, `stepY`; `front` = di atas foto.
- `texts`: tulisan. Yang punya `hint` diisi pengguna, dan contohnya tidak pernah dicetak. Yang lain dicetak apa adanya,
  dengan isi kurung kurawal diganti `LayoutCredit`, misalnya `{tanggal}` atau `{kamera}`.
- `info`: tempat nama kamera, lensa, dan film, beserta gayanya (`InfoStyle`). Susunan tanpa `info` mendapat strip
  kertas di bawah fotonya begitu pengguna menyalakannya.
- `on` pada hiasan, tulisan, dan `info`: nomor foto yang kertasnya mereka tempati, supaya ikut bergerak dengannya.
- `seam` (hanya untuk dua foto yang memenuhi halaman): garis pertemuan (`from`, `to`, `vertical`). `TemplateSeams`
  menghitung bentuk kedua foto dari garis ini; `slots` hanya menentukan bentuk gambar kamera dan harus cocok dengan
  garisnya (`TemplateSeamTest`).
- `format`: bentuk gambar yang jadi; halaman mendapat tambahan kertas sampai bentuknya tercapai. `lifted`: foto yang
  selalu berada di atas yang lain. Keduanya hanya diisi oleh susunan milik pengguna.

Satuan semua ukuran adalah unit halaman, bukan piksel layar. Menambah susunan cukup dengan menambah entri JSON;
`TemplateCatalog.validate` dan `PhotoTemplateTest` memeriksa apakah semuanya berada di dalam halaman dan bisa dibaca.

Dari data sampai gambar:

1. `LayoutWork` memegang susunan, foto, dan perubahan pengguna (`TemplateEdits`). Data susunan sendiri tidak pernah
   berubah, dan pada susunan lain hanya perubahan yang masih masuk akal yang ikut pindah.
2. `TemplatePage.arrange` membuat halaman jadinya: sambungan, tulisan tambahan, tinggi keterangan, warna, dan bentuk.
3. `composeLayout` menggambar halaman itu, untuk layar maupun berkas. Karena itu keduanya selalu sama. Berkasnya dibuat
   sebesar yang dibutuhkan foto di dalamnya (`outputScale`), dan foto ukuran penuh dibaca satu per satu.

`PageHold` menerjemahkan gerakan jari, dan `TemplateSnap` menempelkan posisi yang hampir pas; gerakan tetap dihitung dari
posisi yang belum ditempelkan supaya bisa lepas lagi. `LayoutPhotoStore` menyimpan foto yang dipotret untuk susunan di
folder milik aplikasi sampai susunannya disimpan, jadi pekerjaan yang belum selesai bertahan (`KeptLayout`). Foto dari
galeri HP hanya dibaca. Layar kamera dan galeri masing-masing punya susunan yang sedang dikerjakan (`LayoutSessions`).

**Susunan milik pengguna** (`OwnLayouts`, `OwnLayoutShelf`): halaman yang sudah diubah ditulis menjadi `PhotoTemplate` biasa
di kelompok `OWN`, jadi tidak ada bagian lain yang perlu tahu asalnya. Yang milik fotonya tetap menjadi perubahan
(`TemplateEdits`): letak dan terangnya di dalam bingkai, dan kata yang ditulis di tempat ber-`hint`. Di susunannya tempat itu
kosong lagi. Setiap simpanan mendapat ID baru, dan nama yang sama menggantikan yang lama, jadi satu ID selalu berarti
halaman yang sama. `KeptLayout` menyimpan susunan milik pengguna secara utuh, sehingga pekerjaan yang belum selesai bisa
diteruskan walau susunannya sudah dihapus dari daftar.

### 7.3c Pengenalan gambar dan asisten gaya (`assistant/`)

Semuanya luring. Cara modelnya dibuat, seberapa sering benar, dan cara menambah kata ada di [AI.md](AI.md). Urutannya di
aplikasi:

1. `PictureRecognizer` menjalankan model (`recognition.tflite`, dengan LiteRT) pada seluruh gambar, lalu sekali lagi pada
   benda utamanya. Jawabannya angka: seberapa yakin untuk setiap kata, setiap kelompok, dan setiap kotak gambar, serta
   satu arah (`direction`) yang mewakili isinya. Model hanya dibuka lewat `SharedRecognizer`, yang menutupnya sendiri
   setelah tidak dipakai.
   `PictureReader` mengubah angka itu menjadi `PictureReading` dengan kata dari `Vocabulary`
   (`assets/recognition.json`). `AreaMap` menghitung bagian gambar dan mencari benda utamanya. Aturan memilih kata
   HARUS sama dengan `shown` di `tools/ai/train.py`, supaya angka ukurnya berlaku untuk aplikasi. Urutannya menurut
   keyakinan, ditambah sedikit untuk kata yang jarang (`Vocabulary.telling`) dan kata yang cocok dengan benda utamanya.
   Sebelum itu setiap kata ditahan supaya tidak jauh lebih yakin daripada kelompoknya (`kept`, juga ada di `train.py`).
   `PictureReading.words` berisi semua kata yang pantas, juga kata yang lebih umum dengan bobot lebih kecil.
2. `PhotoStats` mengukur terang, kontras, warna, serta bagian hitam dan putih; `FaceDetector` Android mencari wajah.
3. `StyleAssistant.promising` mengurutkan paket menurut tujuan, benda di gambar (`subjects`), dan cahaya, tanpa merender.
   Benda yang tidak cocok hanya mengurangi nilai tujuan, jadi tujuan yang dipilih pengguna selalu menang. `shortlist`
   mengambil 16 teratas, paling banyak dua dengan film yang sama supaya pilihannya beragam.
4. `CaptureProcessor` merender ke-16 paket itu satu per satu pada salinan kecil gambarnya, dengan shader yang sama seperti
   foto. Tiga teratas dulu, lalu sisanya. `WorkPace` mengukur waktunya; bila sisanya lebih dari 12 detik, asisten menunggu
   permintaan pengguna. Setelah selesai, delapan paket berikutnya bisa diminta.
5. `StyleAssistant.rank` menilai kecocokan tujuan (42%), cahaya (20%), dan hasil render (38%), lalu menulis
   alasan, kekurangan, dan saran memotret. Setiap kelompok kata punya bobot tujuan (`goals`), dan `PurposeGuess`
   menimbang seberapa penting setiap kelompok di gambar itu: menurut besar bagiannya, apakah hanya latar, dan apakah
   yang mirip orang itu figur. Bila isi foto tidak bisa dikenali, tujuan ditebak dari cahaya dan warna.

**Daftar kata dan model selalu sepasang.** `recognition.json` dibuat bersama modelnya dan memuat SHA-256-nya; jangan
diubah dengan tangan. Modelnya terlalu besar untuk repositori, jadi Gradle (`FetchRecognition`) mengambilnya dari
halaman rilis yang namanya tertulis di `tools/ai/release.txt` dan menolak berkas yang tidak cocok. `VocabularyTest`
menolak daftar yang tidak berasal dari `things.txt` dan `areas.txt` yang sekarang.

**Ajaran pengguna** (`OwnThings`, `OwnThingStore`): nama yang ditulis pengguna disimpan bersama arah gambarnya, lalu
dibandingkan dengan setiap gambar baru. Model tidak berubah. Contoh fotonya disimpan di folder yang tidak ikut cadangan
HP, dan dibaca ulang bila modelnya berganti.

**Aplikasi tidak boleh punya izin internet.** `build.yml` memeriksa izin pada APK, dan `device-check.yml` menjalankan
pengenalan dan asisten di emulator, lalu mencocokkan jawabannya dengan jawaban di komputer.

**Mode AI di layar kamera** hanya membaca: `LiveReader` menerima salinan kecil gambar kamera, `SteadyReading` meratakan
jawaban antar gambar, dan `AiFinder` menampilkan nama benda, bingkainya, dan isi gambarnya. Menyentuh gambar menanyakan
bagian itu (`Spot`). Jeda baca dua kali lama kerjanya, supaya preview di HP lambat tetap lancar. Asisten baru berjalan
setelah tombol AI ditekan, dan WAJIB berhenti begitu layar kamera kembali (`AssistantSession.stop`), karena keduanya
memakai GPU yang sama.

Emulator tanpa GPU berhenti 10 detik atau lebih pada gambar pertama kamera, juga saat aplikasi baru dibuka. Itu waktu
menggambar efek dengan prosesor, bukan aplikasi yang macet; `MainThreadWatch` di `DeviceCheck` mencatatnya.

Penilaian Benar atau Salah dari pengguna hanya dihitung (`AccuracyTally`) dan tidak mengubah jawaban; yang mengubahnya
hanya ajaran. Hitungan dimulai dari nol untuk setiap pengenalan baru, dan hitungan lama ditampilkan sebagai pembanding.

Layar asisten WAJIB menjelaskan cara kerjanya, menampilkan hasil bacaan gambar, dan menyebut bahwa AI bisa keliru.

### 7.3d Mencari di galeri (`search/`)

Semuanya Kotlin murni dan diuji; layarnya ada di `ui/gallery/`.

1. **Catatan per foto** (`PhotoNote`): gaya, tema, jumlah paparan, dan apa yang terlihat (`Sight`), yaitu kata dan kelompok
   beserta keyakinannya, bagian gambar, warna (`ColourName`), dan arah isinya. Bacaannya sama dengan bacaan asisten
   (`PictureReader.chances`), dan kata yang lebih umum sudah ikut dihitung.
2. **Membaca** (`GallerySearch.learn`) hanya berjalan selama pencarian terbuka dan aplikasi berada di depan: dulu catatan di
   semua berkas, lalu gambarnya mulai dari yang terbaru. `NoteLog` menyimpannya di folder yang tidak ikut cadangan HP.
   Berkas yang berubah dibaca ulang, dan catatan dari model lain dibuang.
3. **Pertanyaan** (`PhotoSearch.read`): nama terpanjang yang dikenal menang, misalnya "langit biru" sebelum "langit".
   Setiap permintaan harus terpenuhi; "atau" dan "tanpa" mengubahnya. `TimeWords` membaca waktu ("kemarin", "minggu lalu",
   "sore", "Desember 2026"), dan padanan kata ada di `SearchWords`.
4. **Kata yang tidak dikenal tidak pernah diganti diam-diam.** Tebakannya ditawarkan ("Maksud Anda kucing?"), dan kata yang
   lain tetap dicari.
5. **Jawaban** dibagi dua: yang cocok (mulai 50 persen) dan yang mungkin juga (mulai 25 persen).
6. **Mirip** (`PhotoSearch.similar`) membandingkan arah isinya, dengan ukuran yang sama seperti ajaran pengguna.
7. **Indeks** (`PhotoIndex`) menulis semua yang bisa dicari beserta jumlahnya, dan juga menjadi sumber pelengkap kata.

Menambah padanan kata cukup di `SearchWords`; `SearchWordsTest` gagal bila padanannya menunjuk kata yang tidak ada.

### 7.4 Aturan penggabungan (`RecipeCompositor`)

| Parameter | Aturan |
|---|---|
| temp, tint, blackLift, shadowLift, bloom.intensity, vignette.strength, chromaticAberration | dijumlah, lalu di-clamp ke rentang valid |
| saturation, contrast | dikalikan |
| grain.amount (film) dan sensorNoise.amount (camera) | digabung sebagai akar jumlah kuadrat |
| aspectRatio, dateStamp, signal, reel, light leak | hanya dari Camera |
| softness, distortion, flare | dijumlah dari Lens dan optik badan kamera (`bodyOptics`) |
| trick (kaca khusus) | yang lebih kuat dari Camera dan Lens |
| lut, halation, dyes, density, warna sorotan dan bayangan, warna butiran | hanya dari Film |

Compositor harus punya unit test yang mengunci aturan ini (input tetap -> output tetap).

### 7.4a Kekuatan efek (`LookStrength`)

Pengguna mengatur seberapa kuat gaya dipakai: keseluruhan, lalu kamera, lensa, dan film masing-masing, dari 0 sampai
150 persen. `RecipeCompositor` menggeser setiap nilai ke arah netralnya (0 untuk yang dijumlah, 1 untuk kontras
dan saturasi) SEBELUM penggabungan, jadi 0 persen sama dengan foto tanpa gaya dan 100 persen sama dengan gaya
aslinya. Keluarga warna film dan sinyal kamera ikut melemah dengan cara yang sama. Rasio gambar, ukuran butiran, dan cap
tanggal tidak ikut berubah. Kekuatan disimpan di pengaturan dan di
EXIF foto (`RecipeExifMetadata`, `schemaVersion: 4`), sehingga "Pakai gaya ini" mengembalikan keduanya.

### 7.4b Racikan warna (`ColorGrade`)

Pekerjaan warna yang dibuat sendiri di atas sebuah gaya. Semua nilai netral di 0 dan berjalan dari -1 sampai 1, jadi
setiap racikan bisa dilemahkan atau dikuatkan (`scaled`). Aturannya:

- Racikan milik gaya: tetap dipakai di semua mode, ikut ke foto, dan dicatat di EXIF. Memilih paket menggantinya
  dengan netral. Kekuatan efek (7.4a) tidak mengubah racikan.
- Pengatur detail (kejernihan, butiran, pendar, dan lainnya) menggeser nilai resep: -1 menghilangkannya, +1
  mendekatkannya ke batas atas (`ColorGrade.applyTo`).
- `assets/grade_presets.json` (`schemaVersion: 1`) berisi racikan siap pakai: `id`, `name`, `about`, dan `grade`.
  Racikan pengguna memakai bentuk yang sama dan disimpan di pengaturan.
- Tabel `.cube` disimpan di folder aplikasi oleh `LutStore`; racikan hanya menunjuk namanya. Tabel yang sudah dihapus
  diabaikan, tidak membuat gagal.

### 7.4c Catatan di dalam foto

`ExifNotes` menulis semuanya bersama gambarnya: waktu, gaya dan racikannya (`UserComment`, JSON), serta kecepatan,
bukaan, ISO, dan panjang lensa (`ShotInfo`). Foto dengan paparan ganda juga mencatat jumlah paparannya. Kelas EXIF milik Android tidak dipakai untuk menulis, karena membulatkan
waktu yang pendek (1/4000 menjadi 1/5000) dan menyalin seluruh berkas sekali lagi.

### 7.5 Validasi

`RecipeRepository` memvalidasi setiap file (field wajib, rentang nilai). File rusak tidak boleh
membuat aplikasi crash: lewati, catat di log, tampilkan di layar debug.

## 8. Layar dan UI

Desain WAJIB orisinal (ikon, warna, tata letak buatan sendiri). Boleh terinspirasi konsep
"pilih kamera + lensa + film", tapi jangan menyalin aset, nama, atau tampilan aplikasi lain.

### 8.1 Bahasa bentuk: "badan kamera"

Seluruh aplikasi mengikuti satu gagasan: **pilih di kolom baca, putar satu cincin.** Kolom (`ReadoutRow`)
menampilkan nama dan nilainya, dan menentukan APA yang diatur. Satu cincin besar (`NameRing` untuk nama,
`ScaleRing` untuk angka) mengatur nilainya. Cincin dan tempatnya sama di setiap mode.

- **Bahan**: badan gelap hangat dengan butiran halus, garis rambut, pelat bersudut kecil. Tidak ada kapsul, bayangan
  mengambang, kaca buram, atau gradasi warna-warni.
- **Warna**: satu warna aksen, merah (`Finish.accent`), hanya untuk yang sedang aktif atau dipilih. Merahnya sama di lima
  warna badan dan sama dengan titik di ikon aplikasi. `accentFace` adalah merah untuk permukaan tombol, cukup gelap untuk
  huruf putih. Di atas foto, tulisan selalu putih karena huruf merah hilang di gambar yang terang; yang dipilih ditandai
  garis, titik, atau bingkai merah. Semua komponen membaca warna dari `Finish`, jangan menulis warna langsung.
- **Ikon**: kamera bergaris putih di atas hitam dengan satu titik merah. Berkas vektornya `ic_launcher_*`, dan
  `docs/images/icon.png` digambar dari berkas itu.
- **Huruf**: Routed Gothic untuk ukiran di badan dan cincin, Barlow untuk teks, DSEG7 untuk angka hitungan mundur
  dan penghitung. Ketiganya berlisensi OFL dan teks lisensinya ikut di `assets/licenses`.
- **Daftar** ditulis seperti indeks bergaris, dengan penanda aksen di tepi baris terpilih. **Galeri** ditulis seperti
  lembar kontak film: nomor bingkai, nama film, dan lingkaran pensil lemak.
- **Teks** singkat dan profesional. Jangan menyebut kamera "mainan" atau "lo-fi", dan tidak ada catatan simulasi.

### 8.2 Bobot

Setiap kendali terasa punya massa. Angkanya ada di `RingWeight`, geraknya di `RingMath` (Kotlin murni, diuji):

1. Cincin tertinggal sedikit di belakang jari, tertahan di setiap takik, lalu meluncur dan berhenti tepat di takik.
2. Ujung skala memberi sedikit lalu menahan, disertai getaran yang lebih berat.
3. Tombol turun saat ditekan dan kembali saat dilepas (`pushKey`); tuas dan panel bergerak dengan pegas.
4. Setiap kejadian punya nama di `Feel` (takik, tekan, mentok, rana, dan lainnya). `PhoneTouch` menerjemahkannya
   menjadi getaran dan suara. Suara dihitung oleh `SoundShapes`; jangan menambah rekaman tanpa memeriksa lisensinya.

Gerakan tidak boleh mengubah ukuran viewfinder, karena itu membuka ulang kamera.

### 8.3 Layar

1. **CameraScreen**
   - **Roda menu** (`IconWheel`), berputar tanpa ujung: flash, timer, paparan ganda, rasio, garis bantu, cap tanggal,
     paket, pengaturan. Layar HP menampilkan tujuh ikon sekaligus. Dengan delapan ikon, yang kelima berada di belakang
     roda, jadi tempat itu untuk yang paling jarang dipakai (`CameraQuickActions`).
   - Viewfinder live (efek aktif): ketuk = fokus + ukur cahaya, tahan = kunci AE/AF, cubit = zoom.
   - Baris kolom pertama: kamera, lensa, film. Baris kedua mengikuti mode. Sentuh sekali = cincin mengatur kolom itu;
     sentuh lagi = daftar lengkap (`PickerDrawer`) dengan gambar, keterangan, pencarian, kelompok, dan favorit.
   - **Daftar paket** (`ComboPicker`, `ComboSearch`): paket milik pengguna, favorit, lalu 15 kelompok. Paket yang dipilih
     membuka petunjuknya di tempat itu juga: hasil, setelan, cara, dan yang dihindari. `Pasang` menaruh setelannya di kamera
     (`CameraController.setUp`, EV, timer, cap tanggal). Bila kekuatan atau warnanya sudah diubah, `Simpan` menjadikannya
     paket milik pengguna.
   - **Cincin mode** di atas tombol rana: AI, Susunan, Foto, Pro, Video, Video Pro (`CameraMode`).
   - **Video dan Video Pro** (`ui/film/`): tombol rana menjadi merah, menu atas berisi Tema dan Bentuk, dan selama merekam
     tombol kiri menjeda sedangkan tombol kanan memotret. Video Pro memakai `DeskPanel` dengan halaman tambahan Format
     dan Suara. Lihat bagian 16.
   - **Cincin efek** (`EffectDial`) muncul di tengah gambar sesaat setelah gaya dipilih, untuk mengatur kekuatan efek.
     Tampilnya bisa dimatikan di Pengaturan; kolom Efek tetap ada.
   - **Mode Pro** (`DeskPanel`): panel yang sama tinggi, tetapi baris pertama berisi halaman: Kamera, Gaya, Cahaya, Warna,
     Campuran, Roda, Kurva, Detail, LUT, Simpanan, Alat. Layar edit memakai meja yang sama tanpa Kamera dan Alat.
     Lihat 8.4.
   - **Keterangan proses** (`CaptureStatus`): memotret, mengganti gaya, dan mengganti kamera. Gaya baru
     dipakai setelah garis 0,45 detik selesai, jadi pilihan yang berganti cepat hanya diproses sekali.
   - Pesan dan panel WAJIB melayang di atas viewfinder. Bila ikut memakan ruang tata letak, ukuran
     viewfinder berubah dan kamera dibuka ulang.
   - **Timer dan foto beruntun** (`SelfTimer`, `PhotoSeries`, `TimerDrawer`): tunda, jumlah, dan jeda. Jeda dihitung dari
     awal satu foto ke awal foto berikutnya, dan foto berikutnya menunggu yang sebelumnya selesai. Di mode Susunan
     hitungannya mengisi semua kotak yang masih kosong. Selama berjalan layar tetap menyala dan arah HP dikunci. Mengetuk
     gambar, rana, atau ikon timer menghentikannya; begitu juga tombol kembali, kesalahan, dan aplikasi yang ditinggalkan.
   - **Paparan ganda** (`DoubleExposure`, `ExposurePlate`): foto yang sudah diambil disimpan di memori sampai yang terakhir,
     lalu menjadi satu foto. Hanya di mode Foto dan Pro, dan tidak bersama foto beruntun.
   - **RatioDrawer**: rasio pilihan pengguna (`FrameRatio`) menggantikan rasio resep hanya pada bentuk
     viewfinder. Preview dan foto sama-sama mengikuti bentuk viewfinder, jadi resep tidak diubah.
   - **Susunan foto** (`LayoutDrawer`, `LiveLayout`): viewfinder mengecil ke tempat yang aktif, sisanya digambar
     `TemplatePainter`. Rasio mengikuti susunan dan kamera tidak dibuka ulang antar tempat. Tempat yang miring
     ditampilkan tegak saat dipotret. Ketuk tempat lain untuk memotretnya, atau ketuk yang sudah terisi untuk
     mengulangnya. Setelah semuanya terisi, meja susunan terbuka.
   - **Meja susunan** (`LayoutEditor`) menutupi kamera: gambar yang bisa disentuh, dan di bawahnya halaman Susunan, Foto,
     Tulisan, Keterangan, dan Latar dengan satu cincin (`LayoutPages`). Meja yang sama dipakai `LayoutScreen` untuk foto
     dari galeri.
   - Layar kecil memakai kolom yang lebih rendah. Mendatar: ikon di kiri, viewfinder di tengah, kolom, cincin, dan
     rana di kanan.
2. **GalleryScreen** (`ui/gallery/`): semua foto dan video hasil aplikasi di satu lembar kontak. `GallerySession` memegang
   daftarnya, pencariannya, dan foto yang sedang dibuka, jadi semuanya masih di tempatnya setelah mengedit, menyusun, atau
   bertanya kepada asisten; kembali ke kamera membereskannya. Daftarnya langsung lengkap, sedangkan gambar kecil dan catatan
   di dalam berkas baru dibaca saat bingkainya terlihat.
   - **Penampil** (`PhotoViewer`): geser antar foto, zoom, pemutar video, catatan fotonya, dan tombol bernama: Edit, Susun,
     Tanya AI, Mirip, Bagikan, dan Hapus (dengan konfirmasi). "Pakai gaya ini" mengaktifkan resep itu lagi. Satu sentuhan
     menyisakan fotonya saja. Saat HP mendatar semua keterangan berdiri di samping foto. Berkas ukuran penuh hanya dimuat
     saat diperbesar.
   - **Pencarian** (`SearchPages`, `GallerySearch`, lihat 7.3d): yang pertama tampil adalah indeksnya, bukan papan ketik.
     Tombol kembali mengosongkan kata, lalu menutup pencarian; dari "Mirip" ia kembali ke foto asalnya. Selama sebuah foto
     terbuka, daftar hasil di belakangnya tidak berubah.

   Dari sini juga dibuka **EditScreen**: foto dari pemilih foto sistem atau dari penampil diproses oleh
   `CaptureProcessor` yang sama, lalu disimpan sebagai berkas baru. Foto asli hanya dibaca, dan pilihan
   gaya di sini tidak mengubah layar kamera. Pratinjau memakai salinan kecil; hasil paling besar 16,5 MP.
   **Potong dan putar** (`FramingPage`) mengubah fotonya sebelum gaya dipasang, jadi bingkai, debu, dan sudut gelap
   mengikuti bentuk barunya. Semua angkanya (`Framing`) berupa bagian dari foto, sehingga salinan kecil dan berkas penuh
   dipotong sama. Urutannya tetap: cermin, putaran 90 derajat, kemiringan, lalu bingkai, dan bingkai tidak pernah melewati
   tepi foto. "Luruskan" (`PhotoLean`) hanya menjawab bila garis di foto cukup jelas.
   **EditVideoScreen** melakukan hal yang sama untuk video dan menyerahkan pekerjaannya ke kamar gelap (bagian 16).
   **LayoutScreen** menyusun foto yang sudah ada, dari pemilih foto sistem atau mulai dari foto di penampil.
   Galeri hanya menampilkan album `RetroCam`; foto asli tanpa gaya ada di album `RetroCam Asli`. Yang terakhir selesai
   berada paling depan: video ada di depan foto yang diambil selama video itu direkam atau dikembangkan.
3. **SettingsScreen**: warna badan kamera, getaran, suara, cincin efek, garis bantu, tombol volume, hasil foto, simpan
   foto asli, info performa, isi koleksi, riwayat pembaruan, lisensi, dan layar kalibrasi (lihat bagian 11, M6).
4. **UpdateLogScreen**: isi `AppUpdateLog`. Setiap menaikkan `versionName`, tambahkan catatan singkat
   berbahasa sehari-hari di sana; `AppUpdateLogTest` gagal bila catatannya tidak ada.
5. **WelcomeScreen**: perkenalan sekali tampil, sebelum izin kamera diminta. Selama `photoResultKnown`
   belum benar, foto diperlakukan sebagai `PhotoResult.ASK` dan `PhotoChoice` menjelaskan kedua hasil.
   `FeatureTip` menjelaskan cincin, AI, Susunan, dan mode Pro saat pertama dipakai.
6. **AssistantScreen**: lihat bagian 7.3c. Bisa dimulai dari gambar kamera atau foto galeri.

Pilihan terakhir (kamera, lensa, film, kekuatan, dan racikan warnanya) disimpan dan dipulihkan saat aplikasi dibuka.

Bagian yang tidak memakai kelas Android (`ui/kit`, `ui/art`, `ui/layout` selain sesi, penyimpan, dan layarnya, semua berkas
`...Chrome` dan `...Sheet`, serta `DialRings`, `EffectDial`, `IconWheel`, `CaptureStatus`) dipisah agar bisa dirender dan
diperiksa tanpa HP.

### 8.4 Kamera di mode Pro

1. **Ambil alih.** Cincin ISO, kecepatan, warna cahaya, dan fokus berdiri di nilai yang dipilih kamera (`ProReading`) dan
   bertanda `A`. Memutarnya berarti mengatur sendiri; menyentuh kolomnya sekali lagi mengembalikannya.
2. **Kemampuan** dibaca dari kamera yang aktif (`ProLimits`) dan menyusut bila kamera ternyata mengabaikan permintaan,
   misalnya angka Kelvin. Mengganti kamera atau meninggalkan mode mengembalikan semuanya ke otomatis. Lampu kilat tidak
   menyala saat ISO atau kecepatan diatur sendiri.
3. **Kelvin** dihitung `WhitePoint` dari matriks kalibrasi sensor menjadi penguatan merah, hijau, dan biru.
4. **Meter cahaya.** Kamera berhenti mengukur begitu ISO atau kecepatan diatur sendiri. Karena itu aplikasi mengukur
   gambar layarnya sendiri beberapa kali per detik (`ProMeter`): bila satu nilai diatur, yang lain mengikuti cahaya; bila
   keduanya diatur, selisihnya tampil di meter.
5. **Bukaan panjang.** Sampai 1/10 detik, layar dan foto memakai nilai yang sama lewat CameraX. Lebih lama dari itu,
   CameraX melepas kamera dan `LongShutter` membukanya sendiri untuk satu foto, lalu CameraX dipasang lagi. Selama itu
   layar memakai cahaya yang setara dengan ISO lebih tinggi. Bukaan bisa dihentikan, dan berhenti sendiri bila aplikasi
   ditinggalkan. Hasilnya selalu foto kamera, bukan salinan layar.
6. **Alat bantu** (`ViewAids`) hanya digambar di layar (`PreviewAssist`), tidak pernah di foto.

## 9. Struktur folder

```
app/src/main/
  java/.../
    ui/            (layar Compose)
      kit/         (cincin, tombol, tuas, laci, kolom baca: tidak tahu soal kamera)
      art/         (gambar kamera, lensa, dan film)
      pro/         (meja Pro: halaman, cincin angka, roda, kurva, alat bantu)
      layout/      (susunan foto: daftar, meja, dan yang menggambarnya)
      film/        (mode video dan edit video)
      gallery/     (lembar kontak, penampil, dan layar pencarian)
      theme/       (huruf, warna badan)
    touch/         (getaran dan suara)
    settings/      (SettingsStore)
    camera/        (CameraController, mode Pro, rasio)
    effects/       (EffectEngine, shaders loader, CaptureProcessor)
    recipe/        (models, RecipeRepository, RecipeCompositor, LookStrength, validator)
    template/      (PhotoTemplate, TemplateEdits, TemplatePage, LayoutWork: Kotlin murni)
    edit/          (Framing, PhotoLean: potong dan luruskan; Kotlin murni)
    assistant/     (PictureRecognizer, PictureReading, OwnThings, StyleAssistant, AssistantSession)
    search/        (PhotoSearch, PhotoIndex, TimeWords, PhotoNote, NoteLog; Kotlin murni)
    storage/       (PhotoSaver, ExifNotes, PhotoImporter, VideoStore, LutStore)
    video/         (perekam, format, tema, kamar gelap)
  assets/
    archetypes/ cameras/ lenses/ films/ luts/ licenses/
    combos.json  templates.json  recognition.json  look_tag_map.json  grade_presets.json  video_themes.json
    shaders/       (*.glsl)
  res/font/        (Barlow, Routed Gothic, DSEG7, dan huruf untuk tulisan di susunan)
  res/drawable-nodpi/ (foto contoh untuk daftar susunan)
app/src/test/      (unit test)
app/src/androidTest/ (DeviceCheck: aplikasi sungguhan di emulator)
tools/ai/          (daftar kata dan pelatihan model; berjalan di GitHub Actions)
docs/ARCHITECTURE.md  docs/AI.md  docs/BACKLOG.md  docs/CATATAN_BUILD.md  CHANGELOG.md  TEST_CHECKLIST.md
```

## 10. Konten awal (MVP)

> Isi saat ini: 173 kamera dari 51 merek, 32 lensa, 48 film, 35 arketipe, dan 131 paket. Daftar di bawah
> adalah rencana awal. `film_netral` selalu di urutan pertama daftar film, dan bersama `lens_bawaan`
> menjadi pilihan awal yang tidak menambah efek apa pun.

Mulai kecil, mesin harus stabil dulu.

- 5 Camera: kompak digital 2000-an, kompak digital CCD gaya dreamy/lembut, film sekali pakai,
  camcorder, kamera lensa mainan.
- 5 Lens: 28mm f2.8, 35mm f2, 50mm f1.4, lensa lembut (soft), lensa vintage berflare.
- 10 Film: campuran warna hangat, vivid, pudar, hitam putih, tungsten.
- Perluasan ke puluhan/ratusan dilakukan SETELAH M6 dan hanya dengan menambah file JSON.

## 11. Tahapan dan kriteria selesai

M0 sampai M6 sudah dilalui; daftarnya disimpan sebagai riwayat. Urutan setelahnya, satu versi untuk tiap tema:
0.10 tampilan, bobot, dan kekuatan efek; 0.11 mode Pro foto; 0.12 susunan foto; 0.13 pengenalan benda; 0.14 video;
0.15 katalog dan paket; 0.16 paparan ganda, foto beruntun, dan potong; 1.0 pencarian di galeri, susunan milik sendiri,
dan penyempurnaan.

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

1. Baca dokumen ini sebelum mengerjakan apa pun.
2. Sebelum mengubah kode, sebutkan file yang akan diubah dan dampaknya. Jangan menulis ulang
   file yang tidak berkaitan.
3. Satu perubahan = satu commit dengan pesan jelas. Jangan campur perbaikan bug dan fitur baru.
4. Jangan menyimpan nilai resep di dalam kode. Semua nilai estetika ada di JSON.
5. Dependensi baru harus memenuhi syarat di bagian 3. Jangan mengubah skema JSON tanpa menaikkan `schemaVersion`.
6. Jangan menduplikasi logika efek untuk preview dan foto.
7. Setiap bug yang diperbaiki harus disertai uji (unit/golden/atau item baru di TEST_CHECKLIST.md)
   agar tidak muncul lagi.
8. Pemilik proyek sudah menyerahkan kendali pengerjaan. Setelah satu versi selesai: jalankan uji, perbarui CHANGELOG,
   catatan pembaruan di aplikasi, dan TEST_CHECKLIST, terbitkan, pastikan build hijau, lalu lanjut ke versi berikutnya.
9. Build yang merah diperbaiki sampai hijau, dan sebabnya dicatat di `docs/CATATAN_BUILD.md`.
10. Jangan menghapus berkas yang bukan buatan proyek ini, jangan menulis di luar folder proyek dan folder sementara
    milik sendiri, dan laporkan setiap berkas yang dibersihkan kepada pemilik.

## 13. Uji di HP

Daftar uji manual ada di `TEST_CHECKLIST.md`, disusun menurut layar. Yang bisa diuji otomatis tidak ditulis di sana:
unit test berjalan di setiap build, dan `device-check.yml` memakai aplikasi di emulator lalu menyimpan tangkapan
layarnya di cabang `tangkapan-layar`.

## 14. Catatan hak dan merek

- Aplikasi untuk pemakaian pribadi. Nama kamera dan film dipakai hanya untuk menjelaskan gaya yang ditiru; tidak ada
  logo atau foto produk resmi, dan semua gambar kamera digambar sendiri.
- Repositori ini publik. Foto pribadi, foto referensi, dan video pemilik tidak pernah masuk ke dalamnya.
- Huruf, model, dan pustaka pihak ketiga harus berlisensi bebas, dan teks lisensinya ikut di dalam aplikasi.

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

## 16. Video

### 16.1 Satu mesin, dua tujuan

`EffectEngine` menggambar setiap gambar kamera ke layar, lalu sekali lagi ke penyandi video (`FilmGate`). Resep, shader,
racikan warna, dan cap tanggalnya sama, jadi videonya sama dengan yang terlihat dan tidak ada logika efek kedua.

| Bagian | Berkas | Tugas |
|---|---|---|
| Format | `VideoOrder`, `VideoSetup`, `VideoAbilities`, `VideoPace` | Ukuran, FPS, bentuk, kecepatan waktu, mutu, dan apa yang sanggup dilakukan HP. Kotlin murni, diuji tanpa kamera |
| Kamera | `FilmCamera`, `ManualCamera`, `ProMeter` | Aliran gambar seukuran videonya, pada laju yang diminta |
| Perekam | `VideoRecorder` | Menyatukan gambar (`PictureEncoder`), suara (`SoundTrack`), waktu (`RecordingClock`), dan berkas (`VideoFile`) |
| 120 dan 240 FPS | `FastCamera`, `FastRecorder` | Rekaman polos lewat CameraX, disimpan di folder aplikasi |
| Kamar gelap | `Darkroom`, `VideoLab` | Memberi gaya pada video yang sudah jadi, satu per satu, untuk rekaman cepat dan untuk hasil edit |
| Edit | `EditVideoScreen`, `ClipPlayer` | `MediaPlayer` memutar video ke `EffectEngine`, jadi gayanya terlihat selama memilih |
| Simpanan | `VideoStore`, `VideoNotes` | Berkas di `Movies/RetroCam`; gaya, format, dan temanya ditulis di kotak `uuid` pada akhir MP4 |
| Layar | `ui/film/` | `FilmSession` memegang satu rekaman; `FilmRig` menyambungkannya ke layar kamera |

### 16.2 Aturan

1. **Kamera hanya memasang gambar layar**, selalu 16:9. Bentuk lain dipotong oleh mesin, dan foto selama merekam diambil
   dari gambar layar. Hanya `FilmOrder` (ukuran, FPS, penstabil) yang boleh membuka ulang kamera; pilihan lain tidak.
2. **Laju.** Bila kamera bisa memegang laju itu sendiri, ia tetap mengatur cahayanya. Bila tidak, aplikasi memegang lama
   setiap gambar dan mengatur cahaya lewat `ProMeter`, dengan rana 180 derajat sebagai awal.
3. **Waktu.** Gambar dan suara memakai satu jam (`RecordingClock`, `System.nanoTime`). Yang menentukan tempatnya adalah
   kapan ia terjadi, bukan kapan ia tiba, jadi keduanya tetap pas setelah jeda. `StampClock` menerjemahkan jam kamera.
4. **Arah.** Bentuk dan arah video ditentukan saat tombol ditekan, dari cara HP dipegang (`Hold`). Selama merekam, layar
   tidak ikut berputar, karena itu membuka ulang kamera.
5. **HP yang kewalahan** (`FrameWatch`): layar melewatkan gambar lebih dulu, supaya videonya tetap lengkap.
6. **Penyandi** diminta dari yang terbaik; yang ditolak HP diminta lagi dengan syarat lebih sederhana, baru kemudian
   dengan ukuran lebih kecil. Pengguna diberi tahu bila ukurannya berubah.
7. **Tidak ada rekaman yang hilang.** Rekaman berhenti dan tersimpan saat aplikasi ditinggalkan, pada 3,9 GB, atau bila
   ruang HP kurang dari 200 MB. Setiap rekaman cepat punya kertas perintah (`LabJob`) di folder `developing`: bila
   aplikasi tertutup, pekerjaannya dilanjutkan nanti. Bila gayanya gagal dipasang, videonya disimpan tanpa gaya.
8. **Kamar gelap hanya bekerja selama aplikasi terlihat** dan berhenti sementara saat merekam, karena Android bisa
   mengambil penyandi dari aplikasi yang tidak terlihat.
9. **Video HDR** diubah menjadi SDR oleh pembaca video HP (Android 12 ke atas). Di layar edit warnanya masih HDR.
10. Seed butiran film berubah di setiap gambar; pada foto ia tetap.

### 16.3 Tema (`assets/video_themes.json`, `schemaVersion: 1`)

Satu tema memasang semuanya sekaligus: `cameraId`, `lensId`, `filmId`, `grade`, `rate`, `shape`, dan bila perlu `bars`,
`speed`, `angle`, `sound`, `steady`. `group` adalah halamannya, `suitedFor` menjelaskan gunanya, dan `tip` cara
merekamnya. `VideoThemesTest` memeriksa setiap ID dan apakah gerak lambatnya cukup rapat. Bila HP tidak sanggup, `VideoAbilities`
memilih yang terdekat.

### 16.4 Batasan CameraX

- Sesi 120 dan 240 FPS (`HighSpeedVideoSessionConfig`, CameraX 1.5) hanya memberi dua aliran berukuran sama, dan selama itu
  kamera mengatur cahaya, warna, dan fokus sendiri. Selama merekam, layar hanya mendapat sebagian gambarnya.
- Laju yang ditawarkan kepada aplikasi bisa lebih sedikit daripada di aplikasi kamera bawaan HP.
- Emulator tidak punya kamera cepat. `DeviceCheck` menguji jalurnya dengan memberi kamar gelap rekaman biasa.
