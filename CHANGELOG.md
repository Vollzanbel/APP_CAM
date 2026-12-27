# Changelog

Semua perubahan penting pada proyek ini akan dicatat di file ini.

Format mengacu pada [Keep a Changelog](https://keepachangelog.com/id-ID/1.0.0/).

## [1.0.0] - 2026-12-27

Galeri yang bisa dicari, susunan milik sendiri, dan aplikasi yang dirapikan.

- **Mencari di galeri** (`search/`, `ui/gallery/`): menurut isi foto, warna, waktu, kamera, lensa, film, paket, tema video, dan jenis berkas, misalnya `langit biru`, `kucing di sofa`, atau `kopi minggu lalu`. "atau" dan "tanpa" dipahami. Yang cocok ditampilkan lebih dulu, lalu yang mungkin juga. Kata yang salah tulis tidak diganti diam-diam; tebakannya ditawarkan.
- **Indeks** (`PhotoIndex`): semua yang bisa dicari beserta jumlah fotonya, seperti halaman belakang buku. Kata yang sedang ditulis dilengkapi dari sana.
- **Mirip** (`PhotoSearch.similar`): foto lain yang isinya serupa dengan foto yang sedang dibuka.
- **Semuanya di HP**: isi foto dibaca oleh pengenalan yang sama dengan asisten, hanya selama pencarian terbuka. Catatannya (`NoteLog`) tidak ikut cadangan HP.
- **Galeri** (`GallerySession`, `ContactSheet`, `PhotoViewer`): semua foto dan video langsung ada di satu lembar, nomor bingkainya dihitung dari foto pertama, dan tempat terakhir tidak hilang setelah mengedit atau menyusun. Tombol di penampil kini bernama, satu sentuhan menyisakan fotonya saja, dan pada HP mendatar keterangannya berdiri di samping foto.
- **Tanya AI** dari galeri: asisten menilai foto yang sedang dibuka.
- **Susunan milik sendiri** (`OwnLayouts`, `OwnLayoutShelf`; `templates.json`, `schemaVersion: 4`): halaman yang sudah diubah disimpan dengan nama sendiri di kelompok `Milik saya`, untuk kamera maupun foto dari HP.
- **Ikon baru**: kamera bergaris putih di atas hitam dengan satu titik merah, juga sebagai ikon bertema Android 13.
- **Warna merah** (`Finish.accent`, `accentFace`): semua penanda dan tombol utama memakai merah yang sama dengan titik di ikon, di kelima warna badan. Tulisan di atas gambar kini putih dengan penanda merah, dan tulisan di tepi film galeri putih gading.
- **Pengenalan** (`PictureReader`): sebuah kata tidak lagi jauh lebih yakin daripada kelompoknya. Derek pelabuhan tidak lagi disebut bangau, karena tidak ada hewan di gambarnya.
- **Dibersihkan**: fungsi, ikon, dan ukuran yang tidak dipakai lagi.
- `DeviceCheck` menyimpan susunan sendiri lalu mengisinya, dan mencari foto menurut isi, waktu, dan jumlah paparannya, membuka yang mirip, lalu bertanya kepada asisten.

## [0.16.0] - 2026-12-27

Tiga hal yang akrab dari kamera film: beberapa paparan di satu bingkai, kamera yang memotret sendiri, dan memotong hasilnya.

- **Paparan ganda** (`ui/DoubleExposure`, `ExposureMix`, `ExposurePainter`): dua sampai empat foto di satu film, di mode Foto dan Pro. Foto sebelumnya terlihat di layar saat membidik yang berikutnya. Empat cara mencampur: `Rata`, `Tumpuk`, `Terang`, dan `Gelap`. Fotonya dicampur sebelum gaya dipasang, seperti cahaya yang jatuh dua kali ke film yang sama, dan layar memakai hitungan yang sama dengan fotonya.
- **Timer dan foto beruntun** (`SelfTimer`, `PhotoSeries`, `TimerDrawer`): tunda 3, 5, atau 10 detik, lalu 3 sampai 50 foto dengan jeda 3 detik sampai 1 menit. HP tetap menyala selama itu. Di mode Susunan semua kotak bisa terisi sendiri seperti di bilik foto.
- **Potong dan putar** di layar edit (`edit/Framing`, `FramingBench`, `FramingPage`, `FramingPad`): bingkai yang bisa ditarik, sebelas bentuk selain bebas dan asli, kemiringan per sepersepuluh derajat, putar 90 derajat, dan cermin. Potongan tanpa kemiringan menyalin setiap titik apa adanya, dan foto miring tidak pernah meninggalkan sudut kosong. Potongan dibuat sebelum gaya, jadi bingkai, debu, dan sudut gelap mengikuti bentuk barunya.
- **Luruskan otomatis** (`edit/PhotoLean`, `edit/StraightLines`): mencari garis panjang yang hampir tegak atau hampir mendatar, dan memperhitungkan dinding yang tampak menyempit ke atas. Diukur pada 436 foto yang masing-masing diputar ke enam posisi: 97 dari 100 jawaban meleset paling banyak setengah derajat dan 2 dari 100 salah. Dua pertiga foto tidak mendapat jawaban, karena garisnya tidak cukup jelas; itu disengaja.
- **Simpan potongannya saja** menyimpan potongan tanpa mengubah warna dan mempertahankan catatan gayanya.
- Catatan di dalam foto (`RecipeExifMetadata`, `schemaVersion: 4`) menyebut jumlah paparannya, dan galeri menampilkannya.
- **Roda ikon** kini bisa diputar oleh pembaca layar, dan `Atur` tetap terlihat walau ikonnya bertambah.
- `DeviceCheck` membuat foto dengan dua paparan, menjalankan foto beruntun, lalu memutar dan memotong foto dari galeri.

## [0.15.0] - 2026-12-26

Koleksi yang jauh lebih besar, dan paket yang menjelaskan cara memakainya.

- **131 paket** (`combos.json`, `schemaVersion: 2`) dalam 15 kelompok, sebelumnya 16. Setiap paket berisi kegunaan, hasil, dua atau tiga langkah memotret, yang sebaiknya dihindari, dan setelan kamera. Semuanya memakai kamera yang berbeda, dan setiap lensa serta film terpakai. Daftar lengkap dan sumber petunjuknya ada di `docs/catalog/paket.md`. Enam belas paket lama tetap ada dengan pasangan yang sama.
- **Daftar paket** (`ComboPicker`, `ComboSearch`): kelompok, favorit, dan pencarian menurut benda, suasana, merek, atau film. Petunjuk terbuka di bawah paket yang dipilih, dan `Pasang` menaruh setelannya di kamera (`ShootingSetup`, `CameraController.setUp`).
- **Paket milik sendiri** (`OwnCombo`, `ComboShelf`): alat, kekuatan efek, dan racikan warna disimpan dengan nama, bisa diganti namanya dan dihapus, dan ikut tertulis di keterangan susunan. Kekuatan dari sebuah paket hanya dipinjam sampai gaya berikutnya dipilih.
- **73 kamera baru**, jadi 173 dari 51 merek (`schemaVersion: 5`): Super 8 dan 16 mm, perekam kaset, kamera bioskop digital, digicam dan kamera HP awal, pencari jarak, format sedang dan besar, panorama, dan instan. Sumbernya ada di `docs/catalog/batch_06.md`.
- **20 lensa dan filter baru**, jadi 32 (`schemaVersion: 2`): kelompok lensa, dan kaca khusus (`LensTrickSpec`) untuk bintang lampu, kabut, garis cahaya, latar berputar, miniatur, prisma, kaca alur, dan lingkaran gambar.
- **27 film baru**, jadi 48 (`schemaVersion: 3`): setiap keluarga warna bisa digeser sendiri (`grade.dyes`), warna bisa dipadatkan (`grade.density`), dan butiran bisa berwarna (`grain.color`).
- **Mesin efek** (`LookPainter`): sinyal kaset dan gambar dari sedikit titik (`signal.frag`), cahaya di sekitar lampu (`glow.frag`), pendaran yang lebar (`soft_map.frag`), gulungan film yang bergoyang (`ReelMotion`), dan cap tanggal gaya perekam (`RecorderStamp`). Layar, video, foto, dan asisten memakai kelas yang sama.
- **8 tema video baru**, jadi 32, yang memakai koleksi baru: Malam Anamorfik, Bioskop 1950-an, Film 16 mm, Dunia Lain, Liputan, HP Lipat, Papan Luncur, dan Kota Mini. `Film Keluarga` kini memakai Super 8 dan `Film Bisu` memakai kamera 16 mm, jadi gambarnya bergoyang dan berkedip.
- **Asisten** mencocokkan benda yang dikenali dengan `subjects` setiap paket. Enam belas paket paling menjanjikan dicoba dulu, paling banyak dua dengan film yang sama, lalu delapan lagi setiap kali diminta (`StyleAssistant.shortlist`, `Work`).
- **Pakai gaya ini** di galeri juga mengembalikan kekuatan efek foto itu.
- **Berubah**: `Game Boy Camera`, `Mavica MVC-FD7`, `Handycam DCR-TRV900`, `Handycam DCR-VX1000`, dan `AG-DVX100` kini memakai `signal`, jadi gambarnya tersusun dari sedikit titik. Gaya lama lainnya dibandingkan sebelum dan sesudah mesin baru: 58 dari 67 gambar uji sama persis, dan sisanya berbeda paling banyak 4 dari 255 tingkat.

## [0.14.0] - 2026-12-26

Video: merekam dengan kamera, lensa, dan film, mode Video Pro, tema, dan edit video.

- **Dua mode baru** di cincin mode: Video dan Video Pro (`CameraMode`). Setiap gambar kamera digambar dua kali oleh `EffectEngine` yang sama, ke layar dan ke penyandi video, jadi videonya sama dengan yang terlihat (`FilmGate`, `VideoRecorder`).
- **Format** (`VideoOrder`): 720p sampai 4K, 24, 25, 30, 50, 60, 120, dan 240 FPS, tujuh bentuk layar dengan atau tanpa batang hitam, tiga mutu, H.264 atau HEVC, dan penstabil gambar. Yang tampil hanya yang sanggup dibuka kamera HP (`VideoAbilities`).
- **Gerak lambat dan selang waktu** (`VideoSpeeds`, `VideoPace`): sampai 10 kali lebih lambat dan 60 kali lebih cepat. Rekaman 120 dan 240 FPS disimpan polos dulu, lalu diberi gaya setelah selesai (`FastRecorder`, `Darkroom`). Pekerjaan yang terputus dilanjutkan saat aplikasi dibuka lagi.
- **Kendali kamera untuk video**: EV, ISO, kecepatan, bukaan rana dalam derajat, warna cahaya, dan fokus. Pada laju yang tidak dipegang kamera sendiri, aplikasi mengatur cahayanya (`ProMeter`).
- **Suara** (`SoundTrack`, `SoundShaper`): AAC 48 kHz stereo, kekuatan -12 sampai +18 dB, peredam angin, dan batang suara di gambar.
- **24 tema** (`video_themes.json`, `schemaVersion: 1`) dalam tiga kelompok: Sinematik, Momen, serta Gerak & waktu. Satu tema memasang kamera, lensa, film, racikan warna, FPS, bentuk, rana, dan kecepatannya, dan menjelaskan kegunaan serta cara merekamnya.
- **Selama merekam**: jeda dan lanjut, foto dari gambar layar, penghitung waktu, sisa ruang, dan layar yang tetap menyala. Rekaman berhenti sendiri dan tersimpan pada 3,9 GB atau bila ruang HP hampir habis.
- **Edit video** (`EditVideoScreen`, `VideoLab`): potong, tema, gaya, warna, bentuk, ukuran, kecepatan, dan suara untuk video apa pun dari HP. Aslinya hanya dibaca.
- **Galeri** menampilkan video di antara foto, memutarnya, dan membaca lagi gayanya dari catatan di dalam berkas (`VideoNotes`, kotak `uuid` di MP4).
- CameraX naik dari 1.4.0 ke 1.5.3, dan `camera-video` dipakai untuk 120 dan 240 FPS. Izin baru: mikrofon dan melihat video di galeri.
- `DeviceCheck` merekam di emulator, mengambil foto saat merekam, menjeda, mengembangkan gerak lambat, mengedit satu video, lalu memeriksa ukuran, panjang, urutan gambar, suara, dan warnanya.

## [0.13.0] - 2026-12-26

Pengenalan gambar yang baru: 942 benda, tempat, dan suasana, dan bisa diajari.

- **Model baru** menggantikan ML Kit: Perception Encoder B/16 dari Meta dengan lapisan jawaban yang dilatih sendiri pada 213 ribu foto berlabel, dijalankan LiteRT sepenuhnya di HP (`PictureRecognizer`). Pada 32 ribu foto yang tidak ikut dilatih, kata pertamanya benar 98,2%. Cara membuatnya dan semua hasil ukurnya ada di `docs/AI.md`.
- **942 kata Indonesia** dalam 23 kelompok (`recognition.json`, dibuat dari `tools/ai/things.txt`), dari hewan, makanan, dan kendaraan sampai tembok, langit, dan suasana malam. Kata yang sempit menggantikan kata yang luas bila hampir sama yakinnya, misalnya Kucing persia daripada Hewan, dan kata yang jarang didahulukan, misalnya Mercusuar sebelum Langit.
- **Isi gambar dalam persen**: langit, air, tembok, jalan, orang, dan 18 bagian lain (`AreaMap`).
- **Benda utama** diberi bingkai dan dilihat sekali lagi dari dekat, sehingga benda kecil lebih sering dikenali (`PictureReader`).
- **Sentuh untuk bertanya**: menyentuh satu bagian gambar menampilkan isi bagian itu, di kamera maupun di layar asisten (`Spot`).
- **"Benda" atau "Tidak dikenal"**: bila tidak ada kata yang cukup yakin, yang disebut kelompoknya, lalu bagian terbesar gambarnya, dan tebakan terdekatnya ikut ditulis.
- **Ajaran sendiri**: pengguna memberi nama pada foto atau bagiannya, dan foto yang mirip dikenali dengan nama itu (`OwnThings`). Contohnya disimpan di HP, tidak ikut cadangan HP, dan bisa dihapus.
- **Tujuan foto** (potret, benda, pemandangan, dan lainnya) kini menghitung seberapa besar setiap benda di gambar (`PurposeGuess`). Figur dan boneka tidak lagi dikira potret orang, dan orang yang jauh di pantai tidak mengubah pemandangan menjadi potret. Pada 130 foto yang belum pernah dipakai menyetel aturannya, tujuan yang masuk akal naik dari 106 menjadi 123 foto.
- **Saran gaya** memakai kelompok kata yang baru dan tujuan yang lebih tepat itu.
- Hitungan Benar dan Salah dimulai dari nol; hitungan pengenalan yang lama ditampilkan sebagai pembanding.
- Ukuran APK menjadi sekitar 110 MB karena modelnya ikut di dalam.
- Model dilatih GitHub Actions (`recognition.yml`, `tools/ai/`). Gradle mengambilnya saat build dan memeriksa SHA-256-nya (`FetchRecognition`).
- `DeviceCheck` mencocokkan jawaban model di emulator dengan jawaban di komputer, lalu bertanya, mengajari, dan menghapus satu nama.

## [0.12.0] - 2026-12-26

Susunan foto: tulisan sendiri, nama kamera, lensa, dan film di bawahnya, dan 138 bentuk.

- **138 susunan** dalam 11 kelompok (`templates.json`, `schemaVersion: 3`): Keterangan, Rapi, Menyatu, Instan, Film, Bilik foto, Majalah, Buku tempel, Layar, Bentuk, dan Cerita. Dua puluh susunan lama tetap ada dengan bentuk yang sama.
- **Tulisan sendiri** (`TemplateText`): 16 bentuk huruf, ukuran, warna, perataan, letak, dan kemiringan. Tulisan yang terlalu panjang mengecil sampai muat. Tulisan contoh hanya tampil pucat di layar dan tidak ikut dicetak.
- **Keterangan alat** (`TemplateInfo`): kamera, lensa, dan film, ditambah paket, paparan, dan tanggal bila diinginkan, dalam 11 gaya (`InfoPainter`). Isinya dibaca dari catatan di dalam setiap foto (`PhotoCredit`), jadi foto lama RetroCam juga dikenali, dan foto dari kamera lain memakai nama HP atau kameranya. Kertas memanjang bila keterangannya butuh tempat.
- **Meja susunan** (`LayoutEditor`): lima halaman dengan satu cincin. Benda di gambar bisa diketuk, digeser, dicubit, dan diputar; panah mengurungkan perubahan. Setiap foto bisa dicetak berwarna, hitam putih, atau sepia, dan diatur terangnya. Kertas punya 16 warna, warna dari fotonya sendiri, sembilan jenis kertas, dan latar foto buram.
- **Isi dari galeri**: foto dari HP mengisi tempat yang kosong, dari layar kamera maupun dari galeri RetroCam (`LayoutScreen`). Foto aslinya hanya dibaca.
- **Bentuk hasil** 1:1, 3:4, 4:5, 9:16, atau bentuk aslinya. Ukuran berkas mengikuti ketajaman foto di dalamnya.
- **Berganti susunan** kapan saja: foto dan tulisan ikut pindah, dan foto yang tidak kebagian tempat menunggu susunan yang lebih besar (`LayoutWork`).
- **Susunan yang belum selesai bertahan** saat aplikasi ditutup (`KeptLayout`, `LayoutPhotoStore`). Foto yang dipotret untuk susunan bisa disimpan satu per satu.
- **Daftar susunan** dengan kelompok, saringan jumlah foto, dan yang terakhir dipakai. Contohnya sembilan foto milik umum dari Library of Congress (`assets/licenses/SamplePhotos.txt`).
- Tiga belas huruf baru untuk tulisan, berlisensi OFL dan Apache 2.0; teks lisensinya ada di `Pengaturan -> Lisensi`.
- `DeviceCheck` memotret dua foto untuk satu susunan di emulator, menulis di atasnya, menyimpannya, lalu memeriksa kertas, foto, dan tulisannya di berkas yang jadi.

## [0.11.0] - 2026-12-26

Mode Pro untuk foto: penyesuaian warna, meter cahaya, dan rana sampai 30 detik.

- **Meja Pro**: sebelas halaman yang semuanya diatur satu cincin: Kamera, Gaya, Cahaya, Warna, Campuran, Roda, Kurva, Detail, LUT, Simpanan, dan Alat (`ui/pro`).
- **Penyesuaian warna** (*grading*): eksposur, kontras, sorotan, bayangan, putih, hitam, pudar, suhu, rona, getar, dan saturasi; delapan kelompok warna yang bisa diatur sendiri-sendiri; roda warna untuk bagian gelap, tengah, dan terang; kurva RGB, merah, hijau, dan biru; serta sebelas pengatur detail. Hasilnya sama di layar, foto, dan layar edit (`ColorGrade`, `GradeColours`). Gaya yang sudah ada tidak berubah warnanya.
- **20 racikan siap pakai** (`grade_presets.json`), racikan sendiri yang disimpan dengan nama, dan **tabel warna `.cube`** dari berkas (`GradePresets`, `LutStore`). Tahan `A/B` untuk membandingkan, panah untuk mengurungkan.
- **Kendali kamera**: cincin berdiri di nilai yang dipilih kamera, dan memutarnya mengambil alih. Warna cahaya diatur dalam Kelvin menurut kalibrasi sensor HP, fokus memakai jarak sebenarnya (`ManualCamera`, `WhitePoint`).
- **Meter cahaya** saat ISO dan kecepatan sama-sama diatur sendiri; satu sentuhan membuat paparannya pas (`ProMeter`).
- **Rana sampai 30 detik** bila HP mengizinkan, dengan hitungan mundur dan tombol berhenti. Kamera dibuka khusus untuk foto itu, jadi gambar di layar tetap lancar (`LongShutter`).
- **Alat bantu**: histogram, zebra, penanda fokus, kaca pembesar, zona terang, garis datar, dan lima garis bantu. Tidak ada yang ikut masuk ke foto (`ViewAids`, `PreviewAssist`).
- **Data foto**: kecepatan, bukaan, ISO, dan panjang lensa dicatat di setiap foto dan tampil di galeri. Racikan warna ikut dicatat (EXIF `schemaVersion: 3`), sehingga "Pakai gaya ini" mengembalikannya (`ExifNotes`, `ShotInfo`).
- **Perbaikan**: pembaca layar kini bisa menekan lagi kolom yang sedang dipilih.
- **Perbaikan**: nama kamera, lensa, dan film di layar utama tidak lagi terpotong selama masih muat (`ReadoutRow`).
- **Perbaikan**: foto yang gagal diolah dilaporkan, tidak lagi tersimpan sebagai gambar hitam. Program gambar tidak lagi memuat bagian yang dimatikan, yang membingungkan sebagian pengolah grafis (`ShaderLoader`).
- `DeviceCheck` memakai mode Pro di emulator, memotret dengan rana paling lambat, dan memeriksa foto yang tersimpan. Emulator memakai penggambar lain karena yang lama rusak pada gradasi berwarna banyak (lihat `docs/CATATAN_BUILD.md`).

## [0.10.0] - 2026-12-26

Tampilan baru, kendali yang berbobot, dan kekuatan efek.

- **Tampilan baru di seluruh aplikasi**, dirancang seperti badan kamera: huruf ukiran, garis rambut, kolom baca, dan satu cincin besar yang mengatur apa pun yang sedang dipilih. Galeri tampil seperti lembar kontak film (`ui/kit`, `ui/theme`, `ui/art`).
- **Lima warna badan**: Hitam, Perak, Titanium, Zaitun, dan Biru malam.
- **Bobot**: cincin tertahan di tiap takik, meluncur lalu berhenti tepat, dan mentok di ujung skala. Tombol, tuas, dan panel bergerak seperti benda yang punya massa (`RingMath`, `RingState`).
- **Getaran** halus untuk takik, tombol, rana, dan ujung skala, dalam empat tingkat (`PhoneTouch`). Suara memakai kejadian yang sama. Butuh izin `VIBRATE`, yang tidak pernah ditanyakan Android kepada pengguna.
- **Kekuatan efek** dari 0 sampai 150 persen, untuk semuanya atau untuk kamera, lensa, dan film masing-masing. Cincinnya muncul di tengah gambar sesaat setelah gaya dipilih (`LookStrength`, `EffectDial`). Kekuatan ikut dicatat di EXIF foto (`schemaVersion: 2`).
- **Pindah mode** lewat cincin di atas tombol rana: AI, Susunan, Foto, Pro.
- **Panduan** diperbarui, dan muncul penjelasan singkat cara memilih yang baru.
- **Layar Lisensi** untuk huruf dan pustaka yang dipakai. Huruf baru: Barlow, Routed Gothic, dan DSEG7, semuanya berlisensi OFL.
- Pilihan pengguna kini disimpan oleh satu tempat (`SettingsStore`); pilihan dari versi lama tetap terbaca.
- `DeviceCheck` menyentuh layar baru di emulator dan menyimpan tangkapan layarnya di cabang `tangkapan-layar`.

## [0.9.0] - 2026-12-25

Mode AI di kamera, suara, dan gerakan.

- **Mode AI di layar kamera**: gambar kamera dibaca berkala (`LiveReader`, salinan kecil 480 piksel) dan nama bendanya tampil di atas gambar. Asisten baru bekerja setelah tombol AI ditekan. Jeda baca mengikuti kecepatan HP.
- **Tombol tengah** bertuliskan `AI` atau `PRO` sesuai mode; kedua mode tidak bisa aktif bersamaan.
- **Nama benda**: `photo_subjects.json` (`schemaVersion: 2`) memuat kata Indonesia untuk 337 label (`words`), ditambah jenis `Olahraga`.
- **Penilaian akurasi**: tombol Benar dan Salah, dicatat di HP per jenis foto (`AccuracyTally`, `AccuracyStore`).
- **Suara** rana, takik zoom dan menu, serta pergantian mode; dihitung oleh aplikasi, bukan rekaman (`SoundShapes`, `UiSoundPlayer`). Bisa dimatikan di Pengaturan.
- **Gerakan halus** pada tombol, panel, bingkai fokus, dan perpindahan layar (`Motion.kt`).
- **Perbaikan**: tujuan yang dipilih untuk satu foto tidak terbawa ke foto berikutnya; paket yang khusus untuk tujuan pilihan pengguna didahulukan, dan perubahannya dijelaskan.
- **Perbaikan**: kamera yang baru menutup setelah layarnya ditinggalkan kini tetap melepas permukaannya, sehingga memorinya langsung bebas.
- **Perbaikan**: asisten berhenti saat pengguna kembali ke kamera (`AssistantSession.stop`). Sebelumnya sisa paket tetap dicoba di latar belakang, padahal hasilnya tidak pernah ditampilkan.
- `DeviceCheck` kini juga memakai layar kamera di emulator: memotret, menyalakan mode Pro dan AI, lalu meminta saran.

## [0.8.0] - 2026-12-25

Asisten AI mengenali isi foto.

- **Pengenalan isi foto** dengan ML Kit Image Labeling dari Google (model ikut di dalam aplikasi, sekitar 430 label). `photo_subjects.json` menerjemahkan label menjadi 14 jenis isi foto dan tujuannya (`PhotoRecognizer`, `SubjectCatalog`, `PhotoSubjectsTest`). Isi foto lebih menentukan daripada warnanya.
- **Tetap luring**: izin `INTERNET` dan `ACCESS_NETWORK_STATE` serta komponen pengirim statistik bawaan pustaka dilepas dari manifest. Build gagal bila izin itu muncul kembali.
- **Tujuan baru** `Benda & mainan` dan `Ruangan`; tujuan beberapa paket di `combos.json` disesuaikan.
- **Proses bertahap**: 3 paket yang paling menjanjikan dicoba lebih dulu. Sisanya menyusul dengan perkiraan waktu yang diukur di HP itu; bila lebih dari 12 detik, menunggu permintaan pengguna (`WorkPace`).
- **Uji di emulator** (`device-check.yml`, `DeviceCheck`): asisten sungguhan dijalankan pada foto berlisensi bebas.
- APK hanya memuat kode untuk prosesor ARM (`arm64-v8a`, `armeabi-v7a`).

## [0.7.1] - 2026-12-25

Foto menyatu, posisi pas.

- **Sambungan dua foto** untuk Atas Bawah, Kiri Kanan, dan Belah Miring: `Menyatu` (bawaan, satu foto memudar ke foto lain), `Rapat`, atau `Garis`. Batasnya bisa digeser; setiap foto mendapat paling sedikit seperempat gambar (`TemplateSeams`, `TemplateSeamTest`).
- **Posisi pas**: bingkai menempel ke tengah, tepi, jarak tepi, atau sejajar foto lain; kemiringan kecil menjadi tegak; isi foto kembali tepat ke tengah; batas berhenti di setengah dan sepertiga. Garis bantu dan getaran kecil menandainya (`TemplateSnap`, `TemplateSnapTest`).

## [0.7.0] - 2026-12-25

Asisten AI, menu roda, susunan baru, pengenalan.

- **Asisten AI** berbasis aturan dan luring: mengukur terang, warna, dan kontras, mencari wajah dengan `FaceDetector` Android, merender 16 paket pada gambar yang sama, lalu mengurutkannya beserta alasan, kekurangan, dan saran memotret. Aplikasi menjelaskan cara kerjanya dan bahwa AI bisa keliru (`assistant/`, `AssistantChrome`, `StyleAssistantTest`). `combos.json` mendapat `goals`, `light`, dan `avoidFaces`.
- **Menu roda**: ikon layar kamera berputar tanpa ujung, berhenti pas di tengah, dan punya nama (`IconWheel`, `WheelMath`, `WheelMathTest`).
- **Pemilih**: baris panjang yang digulir ke bawah dengan gambar, nama, rincian, dan keterangan (`PickerSheet`, `CameraNotes`). Catatan simulasi dihapus.
- **20 susunan foto** (`templates.json` skema 2): bingkai miring, bentuk bebas, dan bingkai instan. Atas Bawah berada di urutan pertama. Tulisan dihapus.
- **Editor susunan**: geser isi foto, pindah bingkai, tukar, ambil ulang, warna latar, dan kembali semula (`TemplateEditor`, `TemplateEdits`, `TemplateGeometry`).
- **Pengenalan**: enam halaman saat pertama dibuka, perbandingan dua hasil pada foto pertama, serta penjelasan sekali tampil untuk Susunan dan mode Pro. `Pengaturan -> Lihat panduan lagi` mengulang semuanya (`WelcomeScreen`, `WelcomeChrome`, `PhotoChoice`).
- **Film**: Arang 400, Grafit 50, Kenanga 64, Zamrud 50, dan Kabut 3200 disetel ulang. Kombinasi buatan sendiri yang memakai film ini ikut berubah.

## [0.6.0] - 2026-12-25

Mode Pro, pilihan hasil foto, keterangan proses.

- **Ikon aplikasi**: vektor ikon berisi satu jalur kosong yang tidak bisa dibaca Android, sehingga sistem menampilkan ikon robot. Jalur itu dihapus dan `IconResourceTest` menjaga agar tidak terulang.
- **Ganti kamera**: gambar terakhir kamera lama digambar dengan arah kamera baru, jadi terbalik sekejap. Sekarang setiap kamera punya aliran dan arah sendiri, dan arah baru baru dipakai bersama gambar pertamanya (`PreviewStreams`, `PreviewStreamsTest`).
- **Hasil foto**: `Detail kamera` (bawaan, seperti sebelumnya), `Seperti layar` (salinan gambar preview, sekitar 3 MP), atau `Pilih setelah memotret` untuk membandingkan keduanya. Lampu kilat selalu memakai hasil kamera (`PhotoPlan`, `PhotoChoice`, `PhotoPlanTest`).
- **Mode Pro**: ISO, kecepatan rana, warna cahaya, dan fokus lewat Camera2 interop. Hanya pengaturan yang didukung kamera yang aktif. Bila hanya ISO atau kecepatan yang diatur, nilai satunya menyesuaikan agar terang foto tetap (`ProControls`, `ProControlsRow`, `ProControlsTest`).
- **Keterangan proses**: garis tipis dan teks singkat saat memotret, mengganti gaya, mengganti kamera, dan mengedit foto. Pergantian gaya yang cepat diproses sekali untuk pilihan terakhir (`CaptureStatus`).
- **Tombol volume untuk memotret** (bawaan nyala) dan **simpan foto asli** ke album `RetroCam Asli` (bawaan mati), keduanya di Pengaturan.
- **Galeri**: hapus foto dari penampil, selalu dengan konfirmasi. Foto dari pemasangan lama meminta persetujuan Android.
- **Susunan foto**: tulisan bisa diganti di layar hasil; tulisan panjang mengecil agar muat.

## [0.5.0] - 2026-12-25

Edit foto lama, susunan foto, paket, penggaris zoom.

- **Edit foto dari HP**: pilih foto lewat pemilih foto sistem (tanpa izin tambahan) atau ikon pensil di penampil foto, pilih gaya, lalu simpan sebagai berkas baru. Foto asli hanya dibaca. Tahan gambar untuk melihat aslinya. Cap tanggal memakai tanggal foto itu diambil. Foto di atas 16,5 MP diperkecil agar memori cukup (`EditScreen`, `EditChrome`, `PhotoImporter`, `PhotoImportMathTest`).
- **10 susunan foto** (`assets/templates.json`): kamera hidup di dalam kotak yang aktif, foto yang sudah diambil mengisi kotaknya, dan hasil baru bisa disimpan setelah semua kotak terisi. Ketuk kotak yang sudah terisi untuk mengulang foto itu (`template/`, `TemplatePainter`, `TemplateSheet`, `PhotoTemplateTest`, `BitmapScalerMathTest`).
- **16 paket siap pakai** (`assets/combos.json`): kamera, lensa, dan film yang sudah dipasangkan beserta kegunaannya (`ComboCatalog`, `ComboCatalogTest`). Sumber riset di `docs/catalog/combos_templates.md`.
- **Penggaris zoom** yang digeser perlahan, dalam baris tetap di bawah gambar bersama pengatur kecerahan (`ZoomDial`, `CameraControlsMath`).
- **Perbaikan cap tanggal di preview**: tanggal dikirim ke shader sebagai satu angka enam digit, terlalu besar untuk bilangan bulat 16-bit yang boleh dipakai GPU di shader preview. Sekarang dikirim sebagai tiga angka kecil (`uDateParts`, `OverlayMath.splitDateYmd`).
- **Pemilih**: panel yang rendah menampilkan satu baris kartu supaya nama tidak terpotong.

## [0.4.0] - 2026-12-25

Rasio foto, ikon piksel, catatan simulasi.

- **Rasio foto**: `Auto` (rasio bawaan kamera), 1:1, 5:4, 4:3, 3:2, 16:9, 21:9, atau bebas dengan mengatur lebar dan tinggi, tegak maupun mendatar. Pilihan tersimpan dan berlaku untuk semua kamera. Rasio memotong gambar, jadi tidak menambah luas pandang (`FrameRatio`, `RatioSheet`, `FrameRatioTest`).
- **Ikon aplikasi piksel** buatan sendiri, termasuk versi satu warna untuk ikon bertema di Android 13 ke atas.
- **Pemilih**: keterangan arketipe kamera diganti catatan bahwa hasil adalah simulasi; kelompok "Mainan & sekali pakai" menjadi "Plastik & sekali pakai".
- **Timer**: hitungan bisa dibatalkan dengan mengetuk gambar, tombol rana, atau ikon timer. Ikon timer saat menghitung hanya membatalkan, tidak lagi mengganti lama waktu.

## [0.3.0] - 2026-12-25

Film & lensa baru, ikon berwarna, timer, riwayat pembaruan.

- **Diperbaiki**: foto di galeri aplikasi tidak bisa dibuka ("Foto ini tidak bisa dibuka") walau izin sudah diberikan. Pembacaan ukuran gambar selalu dianggap gagal karena `BitmapFactory` memang mengembalikan `null` pada mode itu (`SampledDecoder`, `SampledDecoderTest`).
- **9 film & 6 lensa baru** (`draft`): `Kirana 100`, `Zamrud 50`, `Jernih 100`, `Kenanga 64`, `Bara 100`, `Usang 200`, `Silang 100`, `Grafit 50`, `Kabut 3200`; `Mata Ikan`, `21mm f4`, `40mm f2.8`, `50mm f1.5`, `50mm Lawas`, `60mm Plastik`. Arketipe film baru `experimental_altered`. Riset, sumber, dan hal yang belum bisa dibuat ada di `docs/catalog/film_lens_additions.md`.
- **Gambar berwarna** untuk kamera, lensa, dan film (`RecipeArt`), menggantikan ikon garis dan contoh warna lama. Film kini punya kelompok: Hangat, Potret, Cerah, Malam, Hitam putih, Eksperimen (`FilmGroup`).
- **Timer 3 dan 10 detik**: hitungan mundur di atas gambar; ketuk rana untuk membatalkan (`SelfTimer`).
- **"Pakai gaya ini"** di penampil foto: mengaktifkan lagi kamera, lensa, dan film dari foto itu.
- **Riwayat pembaruan** di Pengaturan: isi singkat tiap versi. Setiap kenaikan versi wajib punya catatan (`AppUpdateLog`, `AppUpdateLogTest`).

## [0.2.0] - 2026-12-25

Gelap minimalis.

- **Layar kamera**: baris ikon (flash, garis bantu, cap tanggal, pengaturan), gambar kamera lebih besar, nama kamera pendek, tombol galeri menampilkan foto terakhir, dan pengatur kecerahan tersembunyi di balik satu chip. Tersedia tata letak khusus landscape.
- **Pemilih**: tab `Kamera | Lensa | Film` menggantikan tiga baris bertumpuk sehingga preview tetap terlihat; kelompok kamera dengan kata biasa menggantikan chip `#lookTag` (tag tetap bisa dicari); contoh warna film dihitung dari grade film itu sendiri (`CameraPresentation`, `CameraPresentationTest`).
- **Galeri**: petak foto rapat, geser antar foto, cubit atau ketuk dua kali untuk memperbesar. Saat diperbesar, berkas ukuran penuh dimuat agar detail aslinya terlihat.
- **Pengaturan**: isi sementara diganti pilihan nyata (garis bantu, info performa, isi koleksi, versi, kalibrasi). Angka `ms` dan `ECO` di layar kamera kini hanya muncul bila `Info performa` dinyalakan.
- **Diperbaiki**: pesan "foto tersimpan" dulu mengubah ukuran viewfinder sehingga kamera dibuka ulang setiap selesai memotret; kini pesan melayang di atas gambar.
- **Diperbaiki**: ikon status HP tidak terbaca (gelap di atas hitam) bila HP memakai mode terang.

## Tahap awal (M0 sampai M6)

### Fixed
- **Orientasi Preview M1 (Bug Prioritas Tertinggi)**:
  - Menyatukan perhitungan orientasi kamera dan mirror ke satu sumber kebenaran `FrameTransform.computeCameraOrientation` (mengacu ke aturan CameraX `CameraOrientationUtil`) yang dipakai oleh jalur preview (`EffectEngine` + `CameraController`) dan foto (`CaptureProcessor`).
  - Memperbaiki *double-rotation* dan *double-mirroring* pada preview OpenGL dengan mendekomposisi rotasi/mirror bawaan HAL dari `SurfaceTexture.getTransformMatrix` (`extractBakedSurfaceTransform` & `solvePreviewDelta`) sehingga preview dan foto cocok di semua kombinasi orientasi sensor (`90°`/`270°`), rotasi layar (`0°`/`90°`/`180°`/`270°`), dan kamera belakang/depan (+ unit test komprehensif di `FrameTransformTest`).
  - Menambahkan `DisplayManager.DisplayListener` pada `CameraScreen` agar perubahan rotasi layar terdeteksi di keempat posisi (termasuk perpindahan langsung landscape kiri ↔ landscape kanan).

### Added
- Menambahkan dokumen arsitektur utama (`docs/ARCHITECTURE.md`) dan prompt kerja agent (`docs/AGENT_PROMPT.md`).
- Menambahkan `TEST_CHECKLIST.md`, `CHANGELOG.md`, dan `README.md` sebagai struktur awal proyek.
- Menambahkan workflow GitHub Actions (`.github/workflows/build.yml`) untuk menjalankan unit test dan membangun `app-debug.apk` (JDK 17, Gradle 8.9, compileSdk/targetSdk 35).
- **M0 (Kerangka)**:
  - Menyiapkan konfigurasi Gradle Kotlin DSL + Version Catalog (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, `applicationId = "com.retrocam.app"`).
  - Menambahkan `AndroidManifest.xml`, tema gelap orisinal (`Theme.kt`), ikon peluncur orisinal, alur izin kamera, dan navigasi layar (`CameraScreen`, `GalleryScreen`, `SettingsScreen`).
- **M1 (Jalur GL tanpa efek / passthrough)**:
  - Menambahkan `FrameTransform` (matematika transformasi koordinat murni Kotlin) beserta unit test `FrameTransformTest` untuk memastikan kesamaan framing, orientasi, dan mirror kamera depan antara preview dan foto.
  - Menambahkan shader passthrough GLSL ES 3.0 bersama dan `ShaderLoader`.
  - Menambahkan `EffectEngine` (preview live via OpenGL ES 3.0 `SurfaceTexture` + `EGLWindowSurface`) dan `CaptureProcessor` (pemrosesan FBO offscreen resolusi penuh dengan dukungan *tiling* otomatis).
  - Menambahkan `PhotoSaver` untuk menyimpan foto JPEG ke `MediaStore` (`Pictures/RetroCam`) dan menghubungkan `CameraController` serta `CameraScreen` untuk tombol rana dan balik kamera.
- **M2 (Satu efek color grade & fondasi video-ready)**:
  - Menambahkan shader bersama `retro_pipeline.vert` / `retro_pipeline.frag` (white balance, shadow lift, highlight rolloff, contrast, saturation, split-tone tint, black lift) beserta `EffectUniforms`, `HexColorParser`, `ColorGradeMath`, dan `ColorGradeGoldenTest`.
  - Menjadikan `EffectEngine` dan `CaptureProcessor` **video-ready** sejak awal melalui `RenderQuality` (`PREVIEW` / `VIDEO` / `PHOTO`), `FrameRenderParams` (`uTimeSec`, `uFrameIndex`, `uGrainSeed` tetap per foto & berubah per frame untuk stream/video, `uQualityLevel`), pengelolaan output multi-surface (`attachOutputSurface` / `detachOutputSurface`), serta unit test `RenderContextTest`.
- **M3 (Resep dari JSON, Picker, dan Kalibrasi)**:
  - Memperbarui `docs/ARCHITECTURE.md` dengan bagian **15. Katalog dan Kalibrasi** (`archetype`, `confidenceLook`, `confidenceSpecs`, `sources`, `calibrationStatus` untuk kamera dan film) serta bagian **16. Rencana Masa Depan: Video** beserta temuan dokumentasi resmi CameraX 1.4.0 (`CameraEffect`, `SurfaceProcessor`, `UseCaseGroup`, `OverlayEffect`).
  - Menambahkan `kotlinx.serialization`, `RecipeModels` (`CameraSpec` v3, `FilmSpec` v2, `LensSpec` v1, `ArchetypeSpec` v1), `RecipeValidator`, `RecipeCompositor` (+ `RecipeCompositorTest` & `RecipeValidatorTest`), `RecipeCatalogLoader`, `RecipeRepository` (+ `RecipeRepositoryTest`), dan `SelectionStore`.
  - Menyelaraskan 7 arketipe (`assets/archetypes/`), 3 kamera (`Kompak CCD 2003`, `Saku Lembut 2008`, `Klasik 35mm`), 3 lensa (`28mm f2.8`, `35mm f2`, `50mm f1.4`), dan 3 film orisinal (`Surya 200`, `Linen 400`, `Monokrom 400`) berdasarkan panduan kualitatif `docs/catalog/archetypes.md`, `batch_01`–`batch_05`, dan `film_looks.md` (seluruhnya berstatus perkiraan awal `draft`).
  - Menambahkan `PickerSheet`, 3 slot `CAMERA | LENS | FILM` pada `CameraScreen`, ikon geometris orisinal (`RecipeIcons.kt`), pemulihan pilihan terakhir, dan menghapus resep sementara M2 dari kode.
  - Menambahkan `CalibrationDebugScreen` sederhana (metadata kalibrasi kamera & film termasuk `confidenceLook`/`confidenceSpecs`, log error JSON, pilih foto referensi dari galeri, perbandingan berdampingan via `CaptureProcessor`, serta slider parameter).
- **M4 (Efek lengkap dalam koordinat ternormalisasi — satu efek per commit)**:
  - **Vignette**: falloff melingkar terkoreksi rasio aspek (`computeVignetteFactor`, `vImageUv`/`uImageUvRect`, `VignetteEffectTest`, slider *Vignette Strength/Radius*).
  - **Grain**: butiran film & noise kromatik relatif sisi pendek gambar dengan seed *video-ready* (tetap per foto, berubah per frame untuk video/preview) dan 2 tingkat kualitas (`preview` 1-oktaf vs `photo` 2-oktaf; `GrainMath`, `GrainEffectTest`, slider *Grain Amount/Size/Roughness/Chroma*).
  - **Softness / blur lembut**: kernel Gaussian relatif sisi pendek dengan 2 tingkat kualitas (`preview` 5-tap vs `photo` 9-tap; `OpticsMath`, `SoftnessEffectTest`, slider *Softness*).
  - **Bloom & Halation**: ekstraksi sorotan lembut + pendaran radial relatif sisi pendek dengan 2 tingkat kualitas (`preview` 8-tap vs `photo` 16-tap dua cincin; `BloomHalationEffectTest`, slider *Bloom Intensity/Threshold/Radius* & *Halation Intensity*).
  - **Chromatic Aberration**: pergeseran radial R/B nol di pusat dan meningkat menuju sudut (`ChromaticAberrationEffectTest`, slider *Chromatic Aberration*).
  - **Distorsi Lensa**: distorsi *barrel* (`k1 < 0`) dan *pincushion* (`k1 > 0`) di tahap Geometri tanpa tepi hitam (`DistortionEffectTest`, slider *Lens Distortion k1*).
  - **Crop Rasio Gambar**: dukungan penuh `4:3`, `3:4` (half-frame vertikal), `3:2`, `2:3`, `1:1`, `16:9` seragam antara viewfinder, `CaptureProcessor`, dan layar kalibrasi (`AspectCropEffectTest`).
  - **Date Stamp Orisinal**: stempel tanggal digital oranye 7-segmen prosedural orisinal (`'YY.MM.DD`) langsung di shader tahap Overlay (identik di preview dan foto), lengkap dengan toggle `DATE ON/OFF` di `CameraScreen` & layar kalibrasi (`OverlayMath`, `DateStampEffectTest`).
  - **Light Leak Opsional**: efek bocoran cahaya tepi film prosedural opsional (default mati) di tahap Overlay (`LightLeakEffectTest`, slider *Light Leak Intensity/Seed*).
  - Memperbarui resep awal 3 kamera / 3 lensa / 3 film agar memanfaatkan seluruh efek M4 sesuai deskripsi kualitatif katalog & `film_looks.md` (status tetap `draft`).
- **M5 (Pelengkap)**:
  - **Exposure Compensation**: skala `-2..+2 EV` di `CameraScreen` yang dibatasi rentang perangkat (`cameraInfo.exposureState`) dan berlaku seragam untuk preview maupun foto (`ExposureCompensationMath`, `CameraController`, `ExposureCompensationMathTest`).
  - **Grid Viewfinder (Aturan Sepertiga)**: overlay garis 3x3 on/off di viewfinder dengan penyimpanan status otomatis (`GridOverlayMath`, `SelectionStore`, `GridOverlayMathTest`).
  - **Metadata Resep di EXIF `UserComment`**: menulis `cameraId`, `lensId`, `filmId`, `schemaVersion`, dan versi skema resep pada setiap foto tersimpan (`RecipeExifMetadata`, `PhotoSaver`, `CameraController`, `RecipeExifMetadataTest` termasuk uji tahan-crash untuk foto tanpa metadata).
  - **`GalleryScreen`**: daftar foto aplikasi dari `Pictures/RetroCam` dengan muat berkala (*pagination* 24 item/halaman), label `"Kamera - Lensa - Film"` dari EXIF, layar penuh + aksi bagikan (`Intent.ACTION_SEND`), penanganan folder kosong, serta pembersihan aman saat foto dihapus dari luar aplikasi (`GalleryPagination`, `GalleryRepository`, `GalleryLogicTest`).
  - **Favorit (Lapisan Data & Penyimpanan)**: penyimpanan berbasis ID murni (`FavoritesStore`, `FavoritesRepository`, `FavoriteIds`) agar tetap valid setelah migrasi skema M6, serta pengurutan item favorit di bagian atas daftar `PickerSheet` (`FavoritesSorter`, `FavoritesTest`; tampilan ikon bintang di picker dijadwalkan di tahap UI berikutnya).
  - **Backlog Fitur**: menambahkan `docs/BACKLOG.md` untuk ide fitur lanjutan di luar tahap saat ini (video, tap-to-focus, ikon bintang picker, dll.).
- **M6 Gerbang 1 (Fondasi Katalog, 15 Arketipe, Kalibrasi, & Performa Preview)**:
  - **Migrasi Skema Kamera `v3 -> v4`**: menambah field `brand`, `model`, `aliases`, `displayName`, `iconType`, `archetype`, `lookTags`, `tuning_notes` dengan `CameraSchemaMigrator` tanpa mengubah `id` lama (`CameraSchemaMigratorTest`).
  - **Pewarisan Arketipe**: `ArchetypeSpec` `v2` (`cameraDefaults`), parameter opsional per kamera, dan resolusi pewarisan tunggal di `RecipeCompositor` tanpa membaca `tuning_notes` (`RecipeCompositorTest`).
  - **Peta Kata Kunci & 15 Arketipe (`draft`)**: menambahkan `assets/look_tag_map.json` (46 `lookTags` dengan penyesuaian kecil berstatus `draft`), `LookTagMapper`, dan seluruh 15 arketipe kamera `draft` di `assets/archetypes/` (`LookTagMapperTest`).
  - **Perluasan Layar Kalibrasi**: pemilih target 15 arketipe + resep aktif, perbandingan berdampingan foto referensi galeri, seluruh slider parameter (termasuk *Sharpen*, *Flare*, rasio `2:3`), tombol **Reset**, dan tombol **"Simpan sebagai calibrated"** yang mengekspor JSON valid ke `Documents/RetroCam/export/` (`CalibrationExporter`, `CalibrationExporterTest`).
  - **Optimasi Performa Preview & Penurunan Kualitas Otomatis**:
    - Menambahkan `PreviewPerformanceController` (`PreviewPerformanceMonitor.kt`), pengukuran waktu frame langsung di `EffectEngine` (`avg` / `p95` / `max` ms + pembacaan thermal `PowerManager.getCurrentThermalStatus()` pada API 29+), indikator ringan `ms` / `ECO` di `CameraScreen`, serta tier shader `RenderQuality.PREVIEW_LOW` (`uQualityLevel = -1`) yang hanya berlaku untuk preview (`PHOTO` & `VIDEO` tidak pernah diturunkan).
    - **Pengurangan beban shader pada mode adaptif `PREVIEW_LOW` (efek berat bloom + grain + blur aktif bersamaan, karakter warna/tampilan tetap sama)**:
      - Total *texture tap* per piksel: **15 tap (`PREVIEW`) -> 9 tap (`PREVIEW_LOW`, -40%)** — Softness `5 -> 3` tap, Bloom/Halation `8 -> 4` tap, Chromatic Aberration `2 -> 2` tap.
      - Operasi hash grain per piksel (dengan noise kromatik): **16 `hash12` (`PREVIEW`) -> 3 `hash12` (`PREVIEW_LOW`, -81%)**.
      - Ambang otomatis: turun ke `PREVIEW_LOW` bila frame preview `> 28 ms` selama 8 frame berturut-turut atau status thermal `>= MODERATE`; pulih kembali ke `PREVIEW` setelah 45 frame stabil `< 18 ms` pada thermal `<= LIGHT` (histeresis anti-kedip; diuji oleh `PreviewPerformanceTest`).
      - *Catatan pengukuran perangkat nyata*: karena lingkungan pengembangan tidak memiliki HP/GPU fisik, angka milidetik nyata (`avg`/`p95` ms) dibaca langsung dari indikator bar atas `CameraScreen` & `Logcat` (`EffectEngine: PreviewPerf ...`) saat uji Gerbang 1 di HP.
- **M6 Gerbang 2 (Katalog 100 Kamera, Validator, & Pencarian Picker)**:
  - **Impor 100 Kamera (`draft`)**: menambahkan bundel tunggal `assets/cameras/catalog_cameras.json` (`168 KB`, 1 kali `AssetManager.open` untuk menjaga waktu muat tetap cepat) berisi seluruh 100 kamera dari `docs/catalog/json/catalog_index.json` berstatus `draft` yang mewarisi parameter penuh dari 15 arketipe; `RecipeCatalogLoader` mendukung bundel tunggal sekaligus *drop-in override* berkas kamera per-ID hasil kalibrasi.
  - **Validator Katalog & Waktu Muat**: menambahkan `RecipeValidator.validateCatalog(...)` (cek 100 ID unik, semua arketipe valid dengan `cameraDefaults`, tidak ada field wajib kosong) serta pelacakan `RecipeCatalog.loadTimeMs` + uji unit `Catalog100ValidatorTest` (termasuk benchmark waktu muat median 100 kamera vs baseline).
  - **Pencarian 100 Kamera di `PickerSheet`**: menambahkan `CameraSearchFilter` (`CameraSearchFilterTest`) dan kolom pencarian + chip cepat `#lookTag` pada `PickerSheet` untuk menyaring 100 kamera berdasarkan nama, brand, alias regional, maupun `lookTags` (multi-kata, tetap menjaga urutan favorit di awal daftar).
- **M6 Lanjutan (Efek Lengkap, Karakter per Kamera, & Kontrol Kamera)**:
  - **Sharpen & Lens Flare di shader**: kedua nilai ini sudah dihitung dan punya slider, tetapi sebelumnya tidak pernah sampai ke gambar. Kini dirender di `retro_pipeline.frag` untuk preview dan foto (`OpticsMath`, `SharpenFlareEffectTest`). Bila aktif, *texture tap* per piksel naik: `PREVIEW` 15 -> maks. 28, `PREVIEW_LOW` 9 -> maks. 16 (angka 15/9 di Gerbang 1 berlaku tanpa kedua efek ini).
  - **Karakter per kamera**: 100 kamera sebelumnya hanya menghasilkan 15 tampilan (satu per arketipe). `look_tag_map.json` `v2` menambah 17 tag dasar dan sekitar 400 alias tag riset, sehingga kamera `draft` kini menghasilkan 94 tampilan berbeda (`CameraTraitsTest`). Kamera yang catatan risetnya setara sengaja tetap sama. Seluruh nilai tetap `draft`.
  - **Rasio bawaan kamera**: memperbaiki `aspectRatio` 10 kamera sesuai spesifikasi di `docs/catalog/batch_01.md`-`batch_05.md` (mis. `Leica M9` `3:2`, `Pentax 67` `4:3`, `Instax Square SQ6` `1:1`).
  - **Flash**: chip `OFF / AUTO / ON / SENTER` di viewfinder, tersembunyi bila kamera aktif tidak punya flash (`CameraControlsMath`, `CameraControlsMathTest`).
  - **Tap-to-Focus & Kunci AE/AF**: ketuk untuk fokus dan ukur cahaya, tahan untuk mengunci; titik ketuk dipetakan dengan transformasi yang sama dengan preview dan foto.
  - **Pinch-to-Zoom**: zoom sampai batas perangkat (maks. 10x), chip zoom untuk kembali ke 1x.
  - **Bintang Favorit di `PickerSheet`**: tombol bintang pada kartu Camera, Lens, dan Film; favorit langsung pindah ke awal daftar dan tersimpan.
- **M6 Kalibrasi & Detail Foto**:
  - **Galeri dalam aplikasi**: aplikasi kini meminta izin membaca foto (sebelumnya tidak pernah diminta, sehingga foto dari pemasangan lama tidak terlihat), menampilkan pesan bila galeri gagal dibaca, dan menyediakan tombol `Izinkan` / `Buka setelan` (`GalleryAccessPolicy`, `GalleryAccessPolicyTest`).
  - **Navigasi aman**: tombol kembali dari Galeri/Pengaturan kembali ke kamera (sebelumnya menutup aplikasi), dan pindah layar menunggu foto yang sedang disimpan.
  - **12 film & 6 lensa** dengan nama orisinal: tambahan `Senja 400`, `Kapas 400`, `Melati 160`, `Pesisir 200`, `Rimba 400`, `Lentera 800`, `Neon 500`, `Arang 400`, `Tanpa Film`, serta `Bawaan Kamera`, `58mm Vintage`, `85mm Lembut`. `Tanpa Film` dan `Bawaan Kamera` tidak menambah efek dan menjadi pilihan awal pemasangan baru. Film tetap `draft`.
  - **Kalibrasi 14 arketipe kamera** terhadap kumpulan foto referensi (metode di `docs/ARCHITECTURE.md` bagian 15). `camcorder_mini_dv_vhs` tetap `draft` karena referensinya belum memadai.
  - **Kontras tanpa memotong sorotan**: kontras di atas 1 kini melandai di area terang sehingga gradasi awan dan kulit tidak hilang (preview dan foto sama; `ColorGradeMath`, `ColorGradeGoldenTest`).
  - **Kualitas foto akhir**: pendaran lampu memakai 48 titik sampel yang diputar per piksel (sebelumnya 16 titik tetap yang membentuk cincin), grain foto tiga lapis tanpa pola kotak, mode potret `MAXIMIZE_QUALITY`, dan JPEG kualitas 98. Jepretan bisa sedikit lebih lama diproses.
  - **Kunci tanda tangan APK debug disimpan di cache CI** agar APK baru dapat dipasang menimpa yang lama.
