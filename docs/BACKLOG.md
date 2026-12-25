# BACKLOG.md — Ide Fitur Lanjutan RetroCam

Dokumen ini mencatat ide fitur yang **belum dikerjakan** dan dijadwalkan di luar cakupan tahap inti (M0–M5 / M6), agar ruang lingkup tiap tahap tetap terfokus dan tidak membengkak.

---

## 1. Pengambilan Gambar & Kontrol Kamera

- **Perekaman Video dengan Efek Live** *(dikerjakan paling akhir, keputusan pemilik proyek)*
  - Memanfaatkan fondasi *video-ready* yang sudah disiapkan sejak M2 (`EffectEngine` multi-surface, `FrameRenderParams` dengan `uTimeSec` / `uFrameIndex` / `uGrainSeed` per frame, dan `RenderQuality.VIDEO`), dibungkus ke `CameraEffect` + `SurfaceProcessor` CameraX 1.4.0 (`PREVIEW or VIDEO_CAPTURE`) sesuai `docs/ARCHITECTURE.md` bagian 16.
- **Foto Resolusi Penuh dengan Olahan HP Lebih Ringan**
  - Meminta kamera mengurangi penajaman dan penghalusan (`EDGE_MODE`, `NOISE_REDUCTION_MODE`) agar foto resolusi penuh lebih mirip preview. Tidak semua HP mematuhinya, jadi perlu dicoba di perangkat.
- **Ganti Lensa Fisik Perangkat**
  - Opsi memilih sensor ultra-wide / wide / tele fisik perangkat bila tersedia (pinch-to-zoom sudah ada).
- **Mode Pro yang Lebih Lengkap** *(diminta pemilik proyek, berikutnya)*
  - Penyesuaian warna seperti *grading* (suhu, tint, kontras, bayangan, sorotan, kejenuhan), histogram, penanda bagian yang memutih, dan tampilan panel yang lebih profesional.

---

## 2. Pengalaman Pengguna (UI/UX)

- **Tulisan di Susunan Foto** *(diminta pemilik proyek)*
  - Keterangan yang diisi sendiri, baris detail (kamera, lensa, film, tanggal) yang bisa diatur, dan tata letak baru mengikuti gaya yang sedang ramai.
- **Pengenal Benda yang Lebih Rinci** *(menunggu keputusan pemilik proyek)*
  - Model bawaan ML Kit mengenal sekitar 430 nama; lampu, figur aksi, dan merek atau jenis mobil tidak termasuk. Pilihannya model tambahan yang siap pakai, atau model buatan sendiri dengan sekitar 100 foto per jenis.
- **Asisten yang Mengenal Selera Pengguna**
  - Asisten memakai aturan tetap. Lanjutannya: mencatat di HP paket mana yang dipilih atau ditolak, lalu menyesuaikan urutan saran. Perlu tombol untuk menghapus catatan itu.
- **Foto Susunan Bertahan Saat Aplikasi Ditutup Sistem**
  - Foto yang belum lengkap hanya ada di memori; hilang bila Android menutup aplikasi.
- **Mengisi Susunan dari Foto Lama**
  - Kotak susunan diisi foto dari galeri HP, bukan hanya dari kamera.
- **Pemberitahuan Versi Baru**
  - Butuh izin internet; aplikasi saat ini sepenuhnya luring.
- **Opsi Kualitas & Format Penyimpanan di `SettingsScreen`**
  - Pengaturan kualitas kompresi JPEG atau dukungan RAW/DNG bila perangkat mendukung.

---

## 3. Mesin Efek, Kalibrasi & Katalog

- **Dukungan 3D LUT `.cube` Kustom**
  - Memuat file LUT dari `assets/luts/` maupun impor LUT pribadi untuk profil emulsi film yang lebih kompleks, termasuk film inframerah dan film yang menukar warna.
- **Efek *Lens Flare* Optik Lanjutan & Bingkai Film Orisinal**
  - Menambahkan *veil flare* berbasis arah cahaya (ghosting dasar sudah ada) serta opsi bingkai foto instan/film orisinal di tahap Overlay.
- **Efek Piksel & Dithering untuk Kamera Digital Awal**
  - `Game Boy Camera` saat ini hanya hitam putih; belum ada efek resolusi rendah / 4 tingkat abu-abu.
- **Ekspor Kalibrasi "Resep Aktif" yang Terpisah per Bagian**
  - Ekspor saat ini menulis hasil gabungan Camera + Lens + Film ke satu JSON kamera, sehingga efek lensa dan film terhitung dua kali bila file itu dipakai lagi sebagai kamera. Kalibrasi per arketipe tidak terpengaruh.
- **Kalibrasi Camcorder & Film**
  - `camcorder_mini_dv_vhs` butuh cuplikan foto/video asli; 21 film butuh foto referensi tanpa kompresi agar bisa naik dari `draft`.
- **Perluasan Katalog Lensa & Film**
  - Menambah lagi di luar 12 lensa dan 21 film yang ada, termasuk film eksperimental dengan bocoran cahaya kuat.

---

## 4. Pengujian & Persiapan Publikasi

- **Automated Golden-Image Instrumented Tests (`androidTest`)**
  - Menjalankan pengujian render OpenGL ES nyata pada emulator/perangkat fisik untuk mencegah regresi visual shader.
- **Mode Nama Generik & Ikon Orisinal Penuh untuk Publikasi**
  - Sesuai `docs/ARCHITECTURE.md` bagian 14, bila aplikasi suatu saat dipublikasikan: mengganti `displayName` menjadi nama generik dan menggunakan aset ikon buatan sendiri tanpa mengubah mesin efek.
