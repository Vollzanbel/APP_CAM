<div align="center">

<img src="docs/images/icon.png" alt="Ikon RetroCam" width="128">

# RetroCam

**Kamera Android bergaya retro: pilih kamera, lensa, dan film, lalu lihat hasilnya langsung di layar.**

![Versi](https://img.shields.io/badge/versi-0.9.0-E8A838)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Tanpa internet](https://img.shields.io/badge/internet-tidak%20perlu-2F4858)
[![Build](https://github.com/Vollzanbel/APP_CAM/actions/workflows/build.yml/badge.svg)](https://github.com/Vollzanbel/APP_CAM/actions/workflows/build.yml)

[Fitur](#fitur-utama) • [Unduh APK](#unduh-aplikasi) • [Tech Stack](#tech-stack) • [Instalasi Dev](#menjalankan-secara-lokal) • [Changelog](CHANGELOG.md)

</div>

---

## Ringkasan

RetroCam menggabungkan tiga bagian yang bisa ditukar bebas: **kamera**, **lensa**, dan **film**. Gambar di layar dan foto yang disimpan diolah oleh efek yang sama. Semua proses berjalan di HP, tanpa akun dan tanpa internet.

Hasilnya adalah simulasi dan bisa berbeda dari kamera atau film aslinya.

## Fitur Utama

| Fitur | Keterangan |
|---|---|
| **100 kamera, 12 lensa, 21 film** | Bebas dikombinasikan, dengan pencarian, kelompok, dan favorit |
| **16 paket siap pakai** | Kombinasi yang sudah dipasangkan, lengkap dengan kegunaannya |
| **Asisten AI** | Menyebut benda yang dilihat kamera, mencoba paket yang cocok, lalu memberi saran beserta alasannya. Berjalan luring dan bisa keliru |
| **Efek langsung di layar** | Warna, butiran, pendaran, distorsi, dan cap tanggal terlihat sebelum memotret |
| **Mode Pro** | ISO, kecepatan rana, warna cahaya, dan fokus, sesuai kemampuan HP |
| **Pilihan hasil foto** | Detail kamera, persis seperti layar, atau bandingkan setelah memotret |
| **20 susunan foto** | Isi kotaknya dari kamera, lalu geser, perbesar, putar, atau tukar fotonya; dua foto bisa menyatu tanpa garis |
| **Edit foto lama** | Beri gaya RetroCam pada foto dari HP; foto asli tidak diubah |
| **Kontrol kamera** | Penggaris zoom, fokus sentuh, kecerahan, lampu kilat, timer, garis bantu, dan tombol volume |
| **Rasio bebas** | 1:1, 5:4, 4:3, 3:2, 16:9, 21:9, atau atur sendiri |
| **Galeri** | Lihat, bagikan, edit, hapus, atau pakai lagi gaya sebuah foto |

## Unduh Aplikasi

| Platform | Berkas | Cara mendapatkan |
|---|---|---|
| Android 8.0 ke atas | `app-debug.apk` | [Buka daftar build](https://github.com/Vollzanbel/APP_CAM/actions/workflows/build.yml?query=branch%3Amain+is%3Asuccess), pilih yang teratas, lalu unduh **retrocam-debug-apk** di bagian *Artifacts* |

> **Versi 0.9.0.** Mengunduh dari GitHub Actions memerlukan akun GitHub, dan berkasnya berupa `.zip` berisi APK. APK ini adalah versi uji (*debug*), jadi Android akan meminta izin untuk memasang aplikasi dari luar Play Store.

1. Ekstrak berkas `.zip`, lalu pindahkan `app-debug.apk` ke HP.
2. Ketuk APK dan izinkan pemasangan bila diminta.
3. Buka RetroCam dan izinkan akses kamera.

Versi baru dapat dipasang di atas versi lama tanpa menghapus aplikasi.

## Tech Stack

- **Bahasa:** Kotlin 2.0
- **Tampilan:** Jetpack Compose, Material 3
- **Kamera:** CameraX 1.4 dengan Camera2 interop
- **Efek gambar:** OpenGL ES 3.0 (GLSL), satu shader untuk layar dan foto
- **Pengenalan gambar:** Google ML Kit Image Labeling, model di dalam aplikasi
- **Data:** JSON di `assets/`, dibaca dengan kotlinx.serialization
- **Penyimpanan:** MediaStore; gaya yang dipakai dicatat di EXIF foto
- **Build:** Gradle 8.9, GitHub Actions

## Struktur Proyek

```
app/src/main/
├── assets/          Data kamera, lensa, film, paket, susunan, dan shader
└── java/com/retrocam/app/
    ├── assistant/   Asisten AI pemilih gaya
    ├── camera/      CameraX, zoom, mode Pro, rencana pengambilan foto
    ├── sound/       Suara rana dan tombol
    ├── effects/     Mesin efek OpenGL untuk preview dan foto
    ├── recipe/      Pembacaan dan penggabungan kamera + lensa + film
    ├── storage/     Penyimpanan, galeri, dan impor foto
    ├── template/    Susunan foto
    └── ui/          Layar dan komponen Compose
app/src/test/        Unit test
docs/                Arsitektur, backlog, dan sumber katalog
```

Rancangan lengkap ada di [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), dan rencana berikutnya di [docs/BACKLOG.md](docs/BACKLOG.md).

## Menjalankan Secara Lokal

Yang dibutuhkan: JDK 17, Android SDK 35, dan Gradle 8.9 (atau Android Studio versi terbaru).

```bash
git clone https://github.com/Vollzanbel/APP_CAM.git
cd APP_CAM
gradle testDebugUnitTest    # unit test
gradle assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

Repo ini tidak menyertakan Gradle Wrapper, jadi Gradle harus sudah terpasang. Setiap push ke `main` juga diuji dan dibuatkan APK oleh [GitHub Actions](.github/workflows/build.yml). Uji manual di HP mengikuti [TEST_CHECKLIST.md](TEST_CHECKLIST.md).

## Catatan Merek

Nama kamera dan film dipakai hanya untuk menjelaskan gaya yang disimulasikan. RetroCam tidak berafiliasi dengan pemilik merek mana pun.

---

<div align="center">

Dibuat oleh **Vollzanbel**

</div>
