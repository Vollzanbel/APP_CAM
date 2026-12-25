# BACKLOG.md — Ide Fitur Lanjutan RetroCam

Dokumen ini mencatat ide fitur yang **belum dikerjakan** dan dijadwalkan di luar cakupan tahap inti (M0–M5 / M6), agar ruang lingkup tiap tahap tetap terfokus dan tidak membengkak.

---

## 1. Pengambilan Gambar & Kontrol Kamera

- **Perekaman Video dengan Efek Live** *(dikerjakan paling akhir, keputusan pemilik proyek)*
  - Memanfaatkan fondasi *video-ready* yang sudah disiapkan sejak M2 (`EffectEngine` multi-surface, `FrameRenderParams` dengan `uTimeSec` / `uFrameIndex` / `uGrainSeed` per frame, dan `RenderQuality.VIDEO`), dibungkus ke `CameraEffect` + `SurfaceProcessor` CameraX 1.4.0 (`PREVIEW or VIDEO_CAPTURE`) sesuai `docs/ARCHITECTURE.md` bagian 16.
- **Mode Pro**
  - Pengaturan manual ISO, kecepatan rana, white balance, dan fokus lewat Camera2 interop, hanya ditampilkan bila perangkat mendukung.
- **Ganti Lensa Fisik Perangkat**
  - Opsi memilih sensor ultra-wide / wide / tele fisik perangkat bila tersedia (pinch-to-zoom sudah ada).
- **Tombol Volume sebagai Rana**
  - Sensasi rana fisik. Timer 3/10 detik sudah ada.
- **Histogram Live & Indikator Clipping Highlight**
  - Opsional untuk membantu kontrol eksposur saat memotret di kondisi kontras tinggi.

---

## 2. Pengalaman Pengguna (UI/UX)

- **Teks Susunan Foto yang Bisa Diubah**
  - Tulisan pada susunan (`assets/templates.json`) masih tetap. Pengguna bisa diberi kolom untuk mengganti judul atau keterangan sebelum menyimpan.
- **Foto Susunan Bertahan Saat Aplikasi Ditutup Sistem**
  - Foto yang belum lengkap hanya ada di memori; hilang bila Android menutup aplikasi.
- **Mengisi Susunan dari Foto Lama**
  - Kotak susunan diisi foto dari galeri HP, bukan hanya dari kamera.
- **Pemberitahuan Versi Baru**
  - Butuh izin internet; aplikasi saat ini sepenuhnya luring.
- **Opsi Kualitas & Format Penyimpanan di `SettingsScreen`**
  - Pengaturan kualitas kompresi JPEG, opsi menyimpan salinan asli tanpa efek, atau dukungan RAW/DNG bila perangkat mendukung.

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
