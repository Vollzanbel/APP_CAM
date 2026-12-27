<div align="center">

<img src="docs/images/icon.png" alt="Ikon RetroCam" width="128">

# RetroCam

**Kamera foto dan video bergaya retro untuk Android: pilih kamera, lensa, dan film, lalu lihat hasilnya langsung di layar.**

![Versi](https://img.shields.io/badge/versi-1.0.0-FF3B36)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Tanpa internet](https://img.shields.io/badge/internet-tidak%20perlu-2F4858)
[![Build](https://github.com/Vollzanbel/APP_CAM/actions/workflows/build.yml/badge.svg)](https://github.com/Vollzanbel/APP_CAM/actions/workflows/build.yml)

[Fitur](#fitur-utama) • [Unduh APK](#unduh-aplikasi) • [Tech Stack](#tech-stack) • [Instalasi Dev](#menjalankan-secara-lokal) • [Changelog](CHANGELOG.md)

</div>

---

## Ringkasan

RetroCam menggabungkan tiga bagian yang bisa ditukar bebas: **kamera**, **lensa**, dan **film**. Gambar di layar, foto, dan video diolah oleh efek yang sama. Semua proses berjalan di HP, tanpa akun dan tanpa internet.

Hasilnya adalah simulasi dan bisa berbeda dari kamera atau film aslinya.

<p align="center">
  <img src="docs/images/layar-foto.webp" alt="Mode foto: kamera, lensa, dan film di atas satu cincin besar" width="24%">
  <img src="docs/images/layar-pro.webp" alt="Mode Pro: ISO, rana, warna cahaya, dan fokus" width="24%">
  <img src="docs/images/layar-video.webp" alt="Mode video dengan tema Sinematik" width="24%">
  <img src="docs/images/layar-susunan.webp" alt="Dua foto di kertas putih dengan tulisan sendiri dan keterangan alatnya" width="24%">
</p>

## Fitur Utama

| Fitur | Keterangan |
|---|---|
| **173 kamera, 32 lensa, 48 film** | Dari kamera kotak tahun 1950-an, Super 8, dan perekam kaset sampai kamera HP pertama. Bebas dikombinasikan, dengan pencarian, kelompok, dan favorit |
| **131 paket dengan petunjuk** | Kamera, lensa, dan film yang sudah dipasangkan: cocok untuk apa, seperti apa hasilnya, cara memotretnya, dan setelan yang bisa dipasang dengan satu sentuhan ([daftarnya](docs/catalog/paket.md)) |
| **Paket milik sendiri** | Simpan alat, kekuatan efek, dan racikan warna dengan nama sendiri |
| **Pengenalan gambar** | Menyebut 942 benda, tempat, dan suasana dalam bahasa Indonesia, lengkap dengan persentasenya. Bisa ditanya dengan sentuhan dan diajari nama baru. Berjalan luring dan bisa keliru |
| **Asisten AI** | Mencoba paket yang cocok dengan isi dan cahaya foto, lalu memberi saran beserta alasannya |
| **Kekuatan efek** | Atur seberapa kuat gaya dipakai, dari 0 sampai 150 persen, bersama-sama atau per kamera, lensa, dan film |
| **Efek langsung di layar** | Warna, butiran, pendaran, distorsi, dan cap tanggal terlihat sebelum memotret |
| **Mode Pro** | ISO, kecepatan rana sampai 30 detik, warna cahaya dalam Kelvin, fokus, dan meter cahaya, sesuai kemampuan HP |
| **Video** | Merekam dengan kamera, lensa, dan film pilihan, sama dengan yang terlihat di layar; jeda dan foto selama merekam |
| **32 tema video** | Sinematik, Momen, serta Gerak & waktu; satu tema memasang gaya, FPS, bentuk layar, dan warnanya, lengkap dengan cara merekamnya |
| **Video Pro** | 720p sampai 4K dan 24 sampai 240 FPS sesuai kemampuan HP, tujuh bentuk layar, gerak lambat dan selang waktu, ISO, rana dalam derajat, fokus, dan suara |
| **Edit video** | Potong dan beri gaya pada video dari HP; video asli tidak diubah |
| **Penyesuaian warna** | Cahaya, warna, campuran per warna, roda warna, kurva, detail, dan tabel `.cube`; 20 racikan siap pakai dan racikan sendiri |
| **Alat bantu** | Histogram, zebra, penanda fokus, kaca pembesar, zona terang, garis datar, dan garis bantu |
| **Pilihan hasil foto** | Detail kamera, persis seperti layar, atau bandingkan setelah memotret |
| **138 susunan foto** | Dari dua foto di kertas putih sampai sampul majalah, strip bilik foto, dan buku tempel; diisi dari kamera atau dari foto di HP |
| **Tulisan dan keterangan** | Tulisan sendiri dalam 16 bentuk huruf, lalu nama kamera, lensa, dan film di bawahnya dalam 11 gaya |
| **Susunan milik sendiri** | Ubah sebuah susunan, simpan dengan nama sendiri, lalu isi lagi dengan foto lain |
| **Edit foto lama** | Potong, luruskan, putar, lalu beri gaya dan racikan warna pada foto dari HP; foto asli tidak diubah |
| **Paparan ganda** | Dua sampai empat foto di satu film, dengan foto sebelumnya terlihat di layar saat membidik |
| **Foto beruntun** | Memotret sendiri 3 sampai 50 kali, atau mengisi semua kotak sebuah susunan seperti di bilik foto |
| **Kontrol kamera** | Satu cincin besar untuk zoom, kecerahan, dan semua pengaturan lain, dengan takik, getaran, dan suara; fokus sentuh, lampu kilat, timer, garis bantu, dan tombol volume |
| **Lima warna badan** | Hitam, Perak, Titanium, Zaitun, dan Biru malam |
| **Rasio bebas** | 1:1, 5:4, 4:3, 3:2, 16:9, 21:9, atau atur sendiri |
| **Galeri yang bisa dicari** | Tulis `langit biru`, `kucing di sofa`, atau `kopi minggu lalu`, atau minta foto yang mirip. Isi foto dibaca di HP |
| **Galeri** | Lihat, putar, bagikan, edit, hapus, atau pakai lagi gaya sebuah foto atau video |

## Unduh Aplikasi

| Platform | Berkas | Cara mendapatkan |
|---|---|---|
| Android 8.0 ke atas | `RetroCam.apk` | [Unduh versi terbaru](https://github.com/Vollzanbel/APP_CAM/releases/latest/download/RetroCam.apk), langsung dari HP dan tanpa akun GitHub |

> Semua versi beserta catatan perubahannya ada di [halaman rilis](https://github.com/Vollzanbel/APP_CAM/releases). Aplikasi ini tidak ada di Play Store, jadi Android akan meminta izin saat memasangnya.

1. Buka tautan di atas dari HP, lalu ketuk `RetroCam.apk` yang sudah terunduh.
2. Izinkan pemasangan dari browser bila diminta.
3. Buka RetroCam dan izinkan akses kamera. Izin mikrofon baru diminta saat pertama kali merekam video.

Versi baru dapat dipasang di atas versi lama tanpa menghapus aplikasi.

## Tech Stack

- **Bahasa:** Kotlin 2.0
- **Tampilan:** Jetpack Compose dengan komponen buatan sendiri; huruf Barlow, Routed Gothic, DSEG7, dan 13 huruf untuk tulisan (OFL dan Apache 2.0)
- **Kamera:** CameraX 1.5 dengan Camera2 interop, dan Camera2 langsung untuk bukaan rana yang panjang
- **Video:** MediaCodec dan MediaMuxer langsung dari mesin efek, AudioRecord untuk suara
- **Efek gambar:** OpenGL ES 3.0 (GLSL), satu mesin efek untuk layar, foto, dan video
- **Pengenalan gambar:** Perception Encoder B/16 dengan lapisan jawaban yang dilatih sendiri, dijalankan LiteRT di dalam aplikasi ([cara kerjanya](docs/AI.md))
- **Data:** JSON di `assets/`, dibaca dengan kotlinx.serialization
- **Penyimpanan:** MediaStore; gaya, racikan warna, dan paparan dicatat di dalam foto dan videonya
- **Build:** Gradle 8.9, GitHub Actions

## Struktur Proyek

```
app/src/main/
├── assets/          Data kamera, lensa, film, paket, susunan, tema video, daftar kata AI, dan shader
└── java/com/retrocam/app/
    ├── assistant/   Pengenalan gambar dan asisten pemilih gaya
    ├── camera/      CameraX, zoom, mode Pro, timer, rencana pengambilan foto
    ├── edit/        Perhitungan potong, putar, dan luruskan
    ├── effects/     Mesin efek OpenGL untuk layar, foto, dan video
    ├── recipe/      Pembacaan dan penggabungan kamera + lensa + film
    ├── search/      Pencarian foto menurut isi, waktu, dan gayanya
    ├── storage/     Penyimpanan, galeri, dan impor foto
    ├── settings/    Pengaturan yang tersimpan
    ├── template/    Susunan foto: tempat, tulisan, dan perhitungannya
    ├── touch/       Getaran dan suara
    ├── ui/          Layar dan komponen Compose
    └── video/       Perekam, tema, dan pengolah video
app/src/test/        Unit test
app/src/androidTest/ Pemeriksaan aplikasi di emulator
tools/ai/            Daftar kata dan pelatihan model pengenalan gambar
docs/                Arsitektur, cara kerja AI, backlog, catatan build, dan sumber katalog
```

Rancangan lengkap ada di [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), dan rencana berikutnya di [docs/BACKLOG.md](docs/BACKLOG.md).

## Menjalankan Secara Lokal

Yang dibutuhkan: JDK 17, Android SDK 35, dan Gradle 8.9 (atau Android Studio versi terbaru).

```bash
git clone https://github.com/Vollzanbel/APP_CAM.git
cd APP_CAM
gradle testReleaseUnitTest  # unit test
gradle assembleRelease      # app/build/outputs/apk/release/app-release.apk
```

Repo ini tidak menyertakan Gradle Wrapper, jadi Gradle harus sudah terpasang. Build pertama mengunduh model pengenalan gambar, sekitar 96 MB. Setiap push ke `main` juga diuji dan dibuatkan APK oleh [GitHub Actions](.github/workflows/build.yml). Uji manual di HP mengikuti [TEST_CHECKLIST.md](TEST_CHECKLIST.md).

## Catatan Merek

Nama kamera dan film dipakai hanya untuk menjelaskan gaya yang disimulasikan. RetroCam tidak berafiliasi dengan pemilik merek mana pun.

Foto contoh di daftar susunan dan di gambar layar di atas adalah milik umum, dari koleksi FSA/OWI di Library of Congress. Daftar pemotretnya ada di [SamplePhotos.txt](app/src/main/assets/licenses/SamplePhotos.txt).

---

<div align="center">

Dibuat oleh **Vollzanbel**

</div>
