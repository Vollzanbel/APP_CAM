# Catatan Build

Setiap build yang merah di GitHub Actions dicatat di sini: apa masalahnya, sebabnya, dan perbaikannya. Yang terbaru
berada di atas.

Ada dua pemeriksaan yang berjalan pada setiap push ke `main`:

- **Build APK**: menguji kode, membuat APK, memeriksa kunci dan izin aplikasi, lalu menerbitkan versi baru.
- **Device check**: menjalankan aplikasi di HP tiruan (emulator). Hasilnya tidak menahan APK, karena emulator kadang
  lambat atau gambar ujinya gagal diunduh.

| Tanggal | Build | Masalah | Sebab | Perbaikan |
|---|---|---|---|---|
| 27-12-2026 | Device check, `79a9a2d` di cabang `check/poles` (versi 0.16.0) | Tombol "Pengaturan" tidak ditemukan di langkah terakhir. Semua fitur baru di langkah sebelumnya lulus | Roda ikon kini berisi delapan ikon, sedangkan layar menampilkan tujuh. "Atur" berada tepat di belakang roda, dan pembaca layar yang dipakai pemeriksaan tidak bisa memutar rodanya | "Atur" bertukar tempat dengan "Garis" sehingga selalu terlihat, dan pembaca layar kini bisa memutar roda itu. Pemeriksaan ikut mencobanya |
| 26-12-2026 | Device check, `97532db` di cabang `check/ai13` dan `aa2e4c5` di cabang `check/video` | "The live reading does not work" empat kali, sedangkan semua bagian lain lulus | Kekeliruan pemeriksaannya sendiri: foto yang sama dipakai dua kali, padahal asisten sudah melepasnya dari memori setelah selesai. Aplikasinya tidak salah | Pemeriksaan memakai salinan fotonya sendiri untuk pembacaan langsung |
| 26-12-2026 | Device check, `36b0b58` di cabang `check/video` | Setelah merekam sambil memotret, video baru tidak ditemukan di galeri | Galeri diurutkan menurut waktu mulai. Foto yang diambil selama merekam jadi berada di depan videonya, dan video yang selesai dikembangkan bisa tidak muncul di galeri yang sedang terbuka | Galeri kini diurutkan menurut waktu selesai, dan pemeriksaan membandingkan panjang video dengan jam HP |
| 26-12-2026 | Device check, `7bc13ae` di cabang `check/ai13` | Dua laporan: tulisan "Dicatat: Layar emulator" tidak ditemukan, dan nama yang diajarkan dianggap tidak dipakai | Nama itu sebenarnya sudah dikenali, tetapi daftar yang bertambah panjang mendorong tulisannya ke luar layar. Pemeriksaan bagian kedua juga tidak memperhitungkan nama yang masih tersimpan dari bagian pertama | Aplikasi kini menggulir sampai tulisan "Dicatat" terlihat, dan pemeriksaan mencari namanya sendiri di antara semua nama yang tersimpan |
| 26-12-2026 | Device check, `abc3922` dan `efd2cd0` di cabang `check/device` | Semua foto yang tersimpan di emulator hitam, padahal gambar di layarnya benar | Pengolah grafis emulator mencari kata `samplerExternalOES` di seluruh teks program gambar, juga di bagian yang dimatikan dengan `#ifdef`. Foto lalu dibaca dari tempat gambar kamera, yang saat itu kosong. HP asli tidak terkena | Baris itu kini diganti di teksnya sebelum program dibuat, jadi tidak ada lagi bagian yang dimatikan (`e2cfbdc`). Foto yang gagal diolah dilaporkan, tidak lagi disimpan hitam, dan pemeriksaan membandingkan setiap hasil dengan aslinya (`efd2cd0`) |
| 26-12-2026 | Device check, `799d755` di cabang `check/device` | Pemeriksaan menunggu tulisan "Foto tersimpan", padahal tidak pernah muncul | Emulator membuka kamera sangat lambat. Tombol foto ditekan terlalu cepat, dan catatan kecil di layar hanya tampil beberapa detik sehingga terlewat | Pemeriksaan menunggu kamera siap, menekan lagi bila perlu, lalu mencari fotonya sendiri di galeri (`abc3922`) |
| 26-12-2026 | Device check, `1c8f087` di cabang `check/device` | Cincin "Kekuatan efek" tidak ditemukan | Cincin itu memang hanya tampil 3,4 detik setelah gaya diganti, lebih singkat daripada satu langkah emulator | Pemeriksaan membuka cincinnya sendiri (`799d755`) |
| 26-12-2026 | Device check, lima kali di cabang `check/device` dan `check/emulator-try` | Emulator mati di tengah jalan, dan tombol "Kamera" tidak bisa ditekan oleh pemeriksaan | Penggambar bawaan emulator (`swiftshader`) mati saat menggambar gradasi beberapa warna. Android juga menyembunyikan tombol yang sedang terpilih dari pembaca layar | Emulator memakai penggambar lain (`swangle`), dan tombol terpilih kini tetap bisa ditekan, juga untuk pembaca layar (`73fe5b7`) |
| 26-12-2026 | Device check, `d5f55b7` (versi 0.10.0) | Pemeriksaan dibatalkan GitHub setelah 30 menit; APK dan rilisnya tetap terbit | Emulator macet di tengah jalan, dan beberapa perintah ke emulator tidak punya batas waktu sehingga menunggu terus | Setiap perintah kini punya batas waktu, emulator baru dinyalakan setelah build selesai, dan pemeriksaan yang macet diulang sekali di emulator baru |
| 25-12-2026 | Device check, `1200da5` | Gambar uji tidak terunduh | Server gambar sedang sibuk dan menolak satu permintaan | Unduhan diulang sampai tiga kali; satu gambar yang gagal tidak lagi menghentikan pemeriksaan (`1e513eb`) |
| 25-12-2026 | Device check, lima kali di cabang `check/ai-mode` | Pemeriksaan tidak menemukan tombol dan tulisan yang dicari | Kamera emulator terbuka sangat lambat, daftar hanya membuat baris yang terlihat, dan Android memberi salinan layar yang sudah lama | Menunggu sampai kamera siap, menggulir sebelum mencari, dan membaca ulang layar setiap kali (`476d6b3`) |
| 25-12-2026 | Device check, `c4e18e4` di cabang `check/assistant` | Aplikasi tertutup saat pengenal gambar dipakai | Pustaka pengenal mencoba mengirim statistik, padahal aplikasi sengaja tidak punya izin internet | Bagian pengirim statistiknya dilepas dari aplikasi (`5fa21ea`) |
| 26-11-2026 | Build APK, `42852d6` | Kode tidak bisa dikompilasi dan dua uji gagal | Pemanggilan OpenGL yang bermakna ganda, pembaca JSON tanpa tipe yang jelas, dan angka acuan uji yang salah | Diperbaiki satu per satu (`e080467`, `a832f17`, `ad961ed`, `e15cdcc`) |

## Bila build merah

1. Buka tab **Actions** di GitHub, pilih build yang merah, lalu baca kotak **Annotations** di bagian bawah halaman.
2. Merah pada **Device check** saja: APK tetap terbit dan aman dipasang. Biasanya cukup dijalankan ulang.
3. Merah pada **Build APK**: versi baru belum terbit. Versi sebelumnya tetap bisa diunduh.
