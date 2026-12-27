package com.retrocam.app.recipe

/** One released version, described for the person using the app, not for developers. */
data class AppUpdate(
    val version: String,
    val date: String,
    val added: List<String> = emptyList(),
    val changed: List<String> = emptyList(),
    val fixed: List<String> = emptyList(),
)

/**
 * In-app update history, newest first. Every release adds an entry here together with the
 * `versionName` in app/build.gradle.kts; AppUpdateLogTest fails when the two differ.
 */
object AppUpdateLog {

    val entries: List<AppUpdate> = listOf(
        AppUpdate(
            version = "1.0.0",
            date = "27 Desember 2026",
            added = listOf(
                "Cari di galeri: tulis langit biru, kucing di sofa, atau kopi minggu lalu. Yang dicari adalah isi fotonya, warnanya, waktunya, dan juga kamera, lensa, film, serta paketnya.",
                "Daftar isi galeri: ketuk kaca pembesar untuk melihat semua yang bisa dicari beserta jumlah fotonya.",
                "Mirip: dari satu foto, RetroCam mencarikan foto lain yang isinya serupa.",
                "Tanya AI dari galeri: minta saran gaya untuk foto yang sedang Anda buka.",
                "Susunan milik Anda: susunan yang sudah Anda ubah bisa disimpan dengan nama sendiri, lalu dipakai lagi untuk foto lain.",
            ),
            changed = listOf(
                "Ikon baru: kamera bergaris putih di atas hitam dengan satu titik merah.",
                "Warna penanda dan tombol utama kini merah, sama dengan titik di ikonnya.",
                "Tulisan di atas gambar kini putih dengan penanda merah, jadi tetap terbaca di foto yang terang.",
                "Tombol di bawah foto kini bernama. Sentuh fotonya sekali untuk menyembunyikan semuanya, dan sekali lagi untuk mengembalikannya.",
                "Saat HP mendatar, keterangan foto berada di sampingnya sehingga fotonya lebih besar.",
                "Setelah mengedit atau menyusun, galeri terbuka lagi di foto yang sama.",
                "Isi foto hanya dibaca di HP dan hanya selama pencarian terbuka. Pertama kali bisa beberapa menit bila fotonya banyak; setelah itu hanya foto baru yang dibaca.",
            ),
            fixed = listOf(
                "AI lebih jarang salah sebut karena kata yang mirip, misalnya menyebut bangau untuk derek pelabuhan atau kamar hotel untuk orang berjas.",
            ),
        ),
        AppUpdate(
            version = "0.16.0",
            date = "27 Desember 2026",
            added = listOf(
                "Paparan ganda: dua sampai empat foto di satu film. Foto sebelumnya terlihat samar di layar saat Anda membidik yang berikutnya, dan ada empat cara mencampurnya.",
                "Foto beruntun: RetroCam memotret sendiri 3 sampai 50 kali, dengan jeda 3 detik sampai 1 menit.",
                "Bilik foto: di mode Susunan, semua kotaknya bisa terisi sendiri satu demi satu.",
                "Potong dan putar di Edit foto: tarik bingkainya, pilih bentuknya, luruskan kemiringannya, putar 90 derajat, atau cerminkan.",
                "Luruskan otomatis: RetroCam mencari tembok atau cakrawala yang miring. Bila tidak ada garis yang jelas, ia mengatakannya dan tidak menebak.",
                "Simpan potongannya saja: foto yang sudah jadi bisa dipotong tanpa mengubah warnanya. Foto aslinya tetap ada.",
            ),
            changed = listOf(
                "Timer punya panel sendiri, dengan pilihan 3, 5, atau 10 detik.",
            ),
        ),
        AppUpdate(
            version = "0.15.0",
            date = "26 Desember 2026",
            added = listOf(
                "131 paket dalam 15 kelompok, misalnya Potret, Hewan, Makanan, Jalanan, Malam, dan Sinema. Setiap paket menjelaskan cocok untuk apa, seperti apa hasilnya, cara memotretnya, dan yang sebaiknya dihindari.",
                "Tombol Pasang di dalam paket mengatur flash, zoom, cahaya, timer, dan cap tanggal sekaligus.",
                "Paket milik Anda: simpan kamera, lensa, film, kekuatan efek, dan racikan warna dengan nama sendiri. Nama itu juga bisa tercetak di bawah foto pada susunan.",
                "Cari paket dengan kata apa saja, misalnya kucing, kopi, atau malam. Paket yang diberi bintang naik ke atas.",
                "73 kamera baru, jadi 173 kamera dari 51 merek: kamera film Super 8 dan 16 mm, perekam kaset, kamera bioskop, digicam 2000-an, kamera wartawan, kamera panorama, dan kamera HP pertama.",
                "Gambar kaset kini bergaris dan warnanya meleber, kamera digital awal tersusun dari sedikit titik, dan film gulung bergoyang serta berkedip di layar dan video.",
                "20 lensa dan filter baru, jadi 32: bintang di sekitar lampu, kabut halus, garis cahaya bioskop, mata ikan bundar, prisma, kaca beralur, kesan miniatur, dan tepi yang berputar.",
                "27 film baru, jadi 48: film bioskop, film slide yang pekat, film malam, cetakan cokelat dan biru, dan film yang mengubah hijau daun menjadi ungu atau merah muda.",
                "8 tema video baru, jadi 32: Malam Anamorfik, Bioskop 1950-an, Film 16 mm, Dunia Lain, Liputan, HP Lipat, Papan Luncur, dan Kota Mini.",
            ),
            changed = listOf(
                "Asisten AI memperhatikan benda di gambar, misalnya memilih paket yang dibuat untuk kucing atau untuk pantai. Enam belas paket dicoba lebih dulu, lalu delapan lagi setiap kali Anda minta.",
                "Pakai gaya ini di galeri juga mengembalikan kekuatan efek foto itu.",
                "Tema video Film Keluarga kini memakai kamera Super 8, dan Film Bisu memakai kamera 16 mm, sehingga gambarnya ikut bergoyang.",
                "Lima kamera lama kini tersusun dari sedikit titik seperti aslinya: Game Boy Camera, Mavica MVC-FD7, Handycam DCR-TRV900, Handycam DCR-VX1000, dan AG-DVX100. Warna kamera, lensa, dan film lama lainnya tetap sama.",
            ),
        ),
        AppUpdate(
            version = "0.14.0",
            date = "26 Desember 2026",
            added = listOf(
                "Mode Video: merekam dengan kamera, lensa, dan film pilihan Anda. Videonya sama dengan yang terlihat di layar.",
                "24 tema video, misalnya Sinematik, Hitam Putih, Vlog Harian, Wawancara, Makanan, Film Keluarga, dan Gerak Lambat. Satu tema memasang gaya, FPS, bentuk layar, dan warnanya sekaligus, lengkap dengan cara merekamnya.",
                "Mode Video Pro: ukuran sampai 4K, 24 sampai 240 FPS sesuai kemampuan HP, terang gambar, ISO, kecepatan, bukaan rana dalam derajat, warna cahaya, dan fokus.",
                "Tujuh bentuk layar, dari 9:16 sampai bioskop 2.39:1, gerak lambat sampai sepersepuluh, dan selang waktu sampai 60 kali lebih cepat.",
                "Suara: kekuatan mikrofon, peredam angin, dan batang suara di gambar.",
                "Selama merekam, video bisa dijeda dan foto tetap bisa diambil.",
                "Edit video dari HP: potong, lalu ganti tema, warna, bentuk, kecepatan, atau suaranya. Video aslinya tidak berubah.",
                "Galeri memutar video, lalu membagikan, mengedit, menghapus, atau memakai lagi gayanya.",
            ),
            changed = listOf(
                "Cincin mode berisi AI, Susunan, Foto, Pro, Video, dan Video Pro.",
                "RetroCam meminta izin mikrofon saat Anda pertama kali merekam. Tanpa izin itu, videonya tersimpan tanpa suara.",
            ),
        ),
        AppUpdate(
            version = "0.13.0",
            date = "26 Desember 2026",
            added = listOf(
                "AI mengenali 942 benda, tempat, dan suasana, misalnya nasi goreng, kucing persia, motor, sawah, tembok bata, dan jalan raya.",
                "Isi gambar dalam persen: seberapa besar bagian langit, air, tembok, jalan, atau orang.",
                "Benda utama diberi bingkai, beserta namanya dan seberapa yakin AI.",
                "Sentuh satu benda di gambar untuk menanyakan bagian itu saja.",
                "Ajari AI: beri nama sendiri, misalnya nama kucing Anda. Foto yang mirip akan dikenali dengan nama itu. Contohnya hanya disimpan di HP dan bisa dihapus.",
            ),
            changed = listOf(
                "Yang tidak dikenal kini disebut Benda atau Tidak dikenal, beserta tebakan terdekatnya.",
                "Tebakan tujuan foto lebih tepat, karena AI menghitung seberapa besar setiap benda di gambar. Figur dan boneka tidak lagi dikira potret orang.",
                "Hitungan Benar dan Salah dimulai dari nol. Hitungan yang lama tetap terlihat sebagai pembanding.",
                "Ukuran aplikasi bertambah menjadi sekitar 110 MB karena pengenalnya ikut di dalam. Semuanya tetap berjalan tanpa internet.",
            ),
        ),
        AppUpdate(
            version = "0.12.0",
            date = "26 Desember 2026",
            added = listOf(
                "138 bentuk susunan foto dalam 11 kelompok, misalnya Rapi, Menyatu, Instan, Film, Bilik foto, Majalah, Buku tempel, dan Layar. Satu susunan berisi 1 sampai 9 foto.",
                "Tulisan sendiri di atas susunan, misalnya \"sedang bersantai\". Ada 16 bentuk huruf, dan ukuran, warna, letak, serta kemiringannya bisa diatur.",
                "Nama kamera, lensa, dan film di bawah foto. Paket, paparan, dan tanggal bisa ikut ditulis, dalam 11 gaya: satu baris, bergambar, stempel, label museum, struk, dan lainnya.",
                "Susunan bisa diisi dengan foto dari HP: tekan Isi di layar kamera, atau Susun foto dari HP di galeri.",
                "Meja susunan: ketuk foto, tulisan, atau nama alatnya di gambar, lalu atur dengan satu cincin. Panah mengurungkan perubahan.",
                "Warna dan jenis kertas, foto buram sebagai latar, cetakan hitam putih atau cokelat untuk tiap foto, dan bentuk gambar 1:1, 3:4, 4:5, atau 9:16.",
                "Foto yang dipotret untuk susunan juga bisa disimpan satu per satu.",
            ),
            changed = listOf(
                "Bentuk susunan bisa diganti kapan saja. Foto dan tulisannya ikut pindah.",
                "Susunan yang belum selesai tetap ada setelah aplikasi ditutup.",
                "Daftar susunan memakai foto contoh, lalu foto Anda sendiri setelah ada yang diambil.",
                "Hasil susunan lebih tajam, mengikuti ukuran foto aslinya.",
            ),
        ),
        AppUpdate(
            version = "0.11.0",
            date = "26 Desember 2026",
            added = listOf(
                "Penyesuaian warna di mode Pro: cahaya, warna, campuran per warna, roda warna, kurva, dan detail. Semuanya diatur dengan satu cincin dan langsung terlihat di layar.",
                "20 racikan warna siap pakai di halaman Simpanan, misalnya Teal & Jingga, Senja Emas, dan Malam Kota. Racikan sendiri bisa disimpan dengan nama.",
                "Tabel warna dari berkas .cube bisa dipasang di halaman LUT.",
                "Rana sampai 30 detik bila HP mengizinkan, untuk lampu malam dan air yang halus. Letakkan HP di tempat yang diam.",
                "Meter cahaya: saat ISO dan kecepatan diatur sendiri, terlihat apakah foto akan terlalu terang atau terlalu gelap. Sentuh kolom Meter untuk membuatnya pas.",
                "Alat bantu di halaman Alat: histogram, zebra, penanda fokus, kaca pembesar, zona terang, dan garis datar.",
                "Penyesuaian warna juga ada di layar edit, jadi foto lama bisa diatur dengan cara yang sama.",
            ),
            changed = listOf(
                "Cincin ISO, kecepatan, warna cahaya, dan fokus berdiri di nilai yang dipilih kamera. Putar untuk mengatur sendiri, sentuh kolomnya sekali lagi untuk kembali otomatis.",
                "Warna cahaya kini diatur dalam angka Kelvin.",
                "Galeri menampilkan kecepatan, bukaan, ISO, dan panjang lensa setiap foto baru.",
                "Racikan warna ikut tersimpan di foto, jadi \"Pakai gaya ini\" mengembalikannya juga.",
            ),
            fixed = listOf(
                "Nama lensa dan film di layar utama tidak lagi terpotong.",
                "Foto yang gagal diolah kini diberitahukan, tidak lagi tersimpan hitam.",
                "Kolom yang sedang dipilih kini bisa ditekan lagi lewat pembaca layar.",
            ),
        ),
        AppUpdate(
            version = "0.10.0",
            date = "26 Desember 2026",
            added = listOf(
                "Tampilan baru di seluruh aplikasi, dirancang seperti badan kamera. Pilih yang ingin diatur di bawah gambar, lalu putar satu cincin besar.",
                "Kekuatan efek: setelah memilih gaya, cincin di tengah gambar mengatur seberapa kuat efeknya, dari mati sampai kuat. Kamera, lensa, dan film juga bisa diatur sendiri-sendiri.",
                "Bobot: cincin, tombol, dan panel terasa punya berat, tertahan di tiap takik, dan disertai getaran halus.",
                "Lima warna badan kamera di Pengaturan.",
                "Galeri tampil seperti lembar kontak film, dengan nomor dan nama filmnya.",
            ),
            changed = listOf(
                "AI, Susunan, Foto, dan Pro kini dipilih lewat cincin kecil di atas tombol rana.",
                "Data kekuatan efek ikut tersimpan di foto, jadi \"Pakai gaya ini\" mengembalikan hasil yang sama.",
                "Panduan awal mengikuti tampilan baru.",
            ),
        ),
        AppUpdate(
            version = "0.9.0",
            date = "25 Desember 2026",
            added = listOf(
                "Mode AI di layar kamera: nama benda yang terbaca muncul dulu di atas gambar. Tekan tombol AI di tengah untuk meminta saran.",
                "Tombol tengah bertuliskan AI atau PRO sesuai mode yang aktif.",
                "Asisten menyebut bendanya, misalnya kucing, motor, kopi, atau sepatu, bukan hanya jenis fotonya.",
                "Tombol Benar dan Salah di hasil asisten, untuk menghitung seberapa sering AI tepat di foto Anda.",
                "Suara rana, zoom, dan pergantian mode. Bisa dimatikan di Pengaturan.",
                "Gerakan halus pada tombol, panel, dan perpindahan layar.",
            ),
            fixed = listOf(
                "Tujuan yang dipilih untuk satu foto tidak lagi terbawa ke foto berikutnya.",
                "Memilih tujuan lain kini menjelaskan apakah sarannya berubah, dan paket yang khusus untuk tujuan itu didahulukan.",
                "Kembali ke kamera saat asisten masih bekerja kini menghentikan asisten, supaya baterai dan memori tidak terpakai percuma.",
            ),
        ),
        AppUpdate(
            version = "0.8.0",
            date = "25 Desember 2026",
            added = listOf(
                "Asisten AI mengenali isi foto, misalnya mainan, makanan, ruangan, hewan, dan pantai. Tetap berjalan di HP tanpa internet.",
                "Kartu \"Yang terbaca\" menampilkan isi foto dan tebakan AI, jadi Anda bisa membetulkannya.",
                "Tujuan foto baru: Benda & mainan, serta Ruangan.",
            ),
            changed = listOf(
                "Asisten mencoba 3 paket yang paling menjanjikan dulu, lalu paket lainnya dengan perkiraan waktu.",
                "Di HP yang lambat, paket lainnya baru dicoba setelah Anda memintanya.",
                "Ukuran aplikasi bertambah karena memuat model pengenal gambar.",
            ),
        ),
        AppUpdate(
            version = "0.7.1",
            date = "25 Desember 2026",
            added = listOf(
                "Susunan Atas Bawah, Kiri Kanan, dan Belah Miring bisa menyatu tanpa garis. Pilihannya: Menyatu, Rapat, atau Garis.",
                "Geser batas: beri ruang lebih pada salah satu dari dua foto yang menyatu.",
                "Posisi pas: foto menempel sendiri di tengah, di tepi, atau sejajar dengan foto lain. Bisa dimatikan lewat tombol Pas.",
            ),
        ),
        AppUpdate(
            version = "0.7.0",
            date = "25 Desember 2026",
            added = listOf(
                "Asisten AI: membaca foto atau gambar kamera, mencoba 16 paket, lalu menyarankan yang cocok beserta alasannya. Berjalan tanpa internet dan bisa keliru.",
                "Halaman perkenalan saat aplikasi pertama kali dibuka. Bisa dilihat lagi dari Pengaturan.",
                "Pada foto pertama, dua hasil foto ditampilkan bersama penjelasannya supaya mudah memilih.",
                "20 susunan foto, termasuk atas bawah, foto miring, kertas sobek, dan bentuk bebas.",
                "Editor susunan: geser, perbesar, putar, tukar, atau ambil ulang foto, dan ganti warna latar.",
            ),
            changed = listOf(
                "Menu di layar kamera menjadi roda yang bisa diputar, dengan nama di bawah setiap ikon.",
                "Kamera, lensa, film, dan paket ditampilkan sebagai daftar ke bawah dengan keterangan masing-masing.",
                "Lima film disetel ulang supaya bagian gelap lebih terlihat dan warnanya lebih tenang.",
                "Tulisan pada susunan foto dihapus.",
            ),
        ),
        AppUpdate(
            version = "0.6.0",
            date = "25 Desember 2026",
            added = listOf(
                "Mode Pro: atur sendiri ISO, kecepatan rana, warna cahaya, dan fokus. Bisa dipakai bersama semua gaya.",
                "Hasil foto bisa dipilih di Pengaturan: detail kamera, persis seperti layar, atau bandingkan setelah memotret.",
                "Tombol volume bisa dipakai untuk memotret, dan bisa dimatikan di Pengaturan.",
                "Simpan juga foto asli tanpa gaya, di album RetroCam Asli.",
                "Hapus foto langsung dari galeri aplikasi.",
                "Tulisan pada susunan foto bisa diganti sebelum disimpan.",
            ),
            changed = listOf("Keterangan proses tampil saat memotret, mengganti gaya, dan mengganti kamera."),
            fixed = listOf(
                "Ikon aplikasi tampil sebagai robot Android.",
                "Gambar terbalik sekejap saat mengganti kamera depan dan belakang.",
            ),
        ),
        AppUpdate(
            version = "0.5.0",
            date = "25 Desember 2026",
            added = listOf(
                "Edit foto dari HP: beri gaya kamera, lensa, dan film pada foto lama. Hasilnya disimpan sebagai foto baru.",
                "10 susunan foto: isi kotaknya satu per satu langsung di layar kamera, lalu lihat hasil akhirnya.",
                "16 paket siap pakai berisi kamera, lensa, dan film, lengkap dengan keterangan cocok untuk apa.",
                "Penggaris zoom di bawah gambar: geser perlahan untuk mendekat atau menjauh.",
            ),
            changed = listOf("Pengatur kecerahan pindah ke bawah gambar, jadi tidak lagi menutupi foto."),
            fixed = listOf("Cap tanggal di layar kamera bisa berbeda dengan cap tanggal di foto."),
        ),
        AppUpdate(
            version = "0.4.0",
            date = "25 Desember 2026",
            added = listOf(
                "Pilihan rasio foto: 1:1, 5:4, 4:3, 3:2, 16:9, dan 21:9.",
                "Rasio bebas: atur sendiri lebar dan tingginya, lalu putar tegak atau mendatar.",
            ),
            changed = listOf(
                "Ikon aplikasi baru bergaya piksel.",
                "Keterangan di pemilih kamera diganti catatan singkat tentang hasil simulasi.",
                "Hitungan timer bisa dibatalkan dengan mengetuk gambar.",
            ),
        ),
        AppUpdate(
            version = "0.3.0",
            date = "25 Desember 2026",
            added = listOf(
                "9 film baru, termasuk Zamrud 50 (warna pekat), Bara 100 (serba jingga), dan Kabut 3200 (hitam putih berbutir).",
                "6 lensa baru, termasuk Mata Ikan, 50mm Lawas, dan 60mm Plastik.",
                "Timer 3 dan 10 detik.",
                "Tombol \"Pakai gaya ini\" di galeri untuk memotret lagi dengan kamera, lensa, dan film yang sama.",
                "Kelompok film: hangat, potret, cerah, malam, hitam putih, dan eksperimen.",
                "Riwayat pembaruan di halaman ini.",
            ),
            changed = listOf("Gambar kamera, lensa, dan film sekarang berwarna."),
            fixed = listOf("Foto di galeri aplikasi tidak bisa dibuka."),
        ),
        AppUpdate(
            version = "0.2.0",
            date = "25 Desember 2026",
            added = listOf("Geser dan perbesar foto di galeri.", "Halaman Pengaturan."),
            changed = listOf("Tampilan baru yang gelap dan sederhana."),
            fixed = listOf("Kamera terbuka ulang setiap selesai memotret."),
        ),
        AppUpdate(
            version = "0.1.0",
            date = "Versi awal",
            added = listOf("100 kamera, 6 lensa, dan 12 film dengan efek langsung di layar.", "Flash, zoom, fokus sentuh, dan cap tanggal."),
        ),
    )
}
