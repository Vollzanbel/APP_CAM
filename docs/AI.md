# Pengenalan gambar

Bagaimana RetroCam mengenali isi gambar, dari mana kemampuannya, seberapa sering jawabannya benar, dan cara menambah
benda baru. Semuanya berjalan di HP tanpa internet.

## Yang dikenali

- **942 kata** dalam 23 kelompok, dari yang umum (hewan, makanan, kendaraan, bangunan) sampai yang sempit (kucing persia,
  nasi goreng, angkot, tembok bata, bima sakti). Daftar lengkapnya ada di [`tools/ai/things.txt`](../tools/ai/things.txt).
- **23 jenis bagian gambar** (langit, air, tembok, jalan, orang, dan lainnya) beserta besarnya di dalam gambar.
  Daftarnya di [`tools/ai/areas.txt`](../tools/ai/areas.txt).
- **Nama yang diajarkan pengguna**, misalnya nama kucingnya sendiri.

Bila tidak ada kata yang cukup yakin, aplikasi menyebut yang paling dekat: dulu kelompoknya ("Makanan & minuman"), lalu
bagian terbesar gambarnya ("Benda", "Tembok"), dan terakhir "Tidak dikenal" beserta tebakannya.

## Dari gambar menjadi kata

1. **Gambar dikecilkan** menjadi 224 x 224 piksel (`PictureSqueeze`).
2. **Model melihatnya** (`PictureRecognizer`). Setiap gambar diubah menjadi 1.024 angka yang bekerja seperti alamat: gambar
   yang isinya mirip punya alamat yang berdekatan. Dari alamat itu dihitung seberapa yakin model untuk setiap kata.
   Model juga membagi gambar menjadi 14 x 14 kotak dan menebak isi setiap kotak.
3. **Benda utama dilihat sekali lagi dari dekat.** `AreaMap` mencari kumpulan kotak yang paling mungkin menjadi pokok foto,
   misalnya kucing di atas sofa. Bagian itu dipotong dan dibaca tersendiri, karena benda kecil sulit dikenali dari jauh.
   Bagian yang disentuh pengguna dibaca dengan cara yang sama.
4. **Angka menjadi kata** (`PictureReader`). Kata disebut mulai 50 persen; 15 sampai 50 persen ditulis sebagai "Mungkin".
   Kucing persia juga kucing dan juga hewan, jadi yang disebut hanya kata tersempit yang masih hampir sama yakinnya.
   Kata yang jarang didahulukan, karena lebih banyak bercerita: "Makam" sebelum "Pohon", "Mercusuar" sebelum "Langit".
   Sebuah kata juga tidak boleh jauh lebih yakin daripada kelompoknya. "Bangau" di foto yang tidak ada hewannya biasanya
   derek pelabuhan, karena keduanya *crane* dalam bahasa Inggris. Kata seperti itu turun menjadi "Mungkin" atau hilang.
5. **Beberapa gambar kamera diratakan** (`SteadyReading`), supaya namanya tidak berkedip.
6. **Ajaran pengguna** (`OwnThings`) didahulukan. Contoh yang disimpan hanya alamat fotonya; gambar baru yang alamatnya
   hampir searah mendapat nama yang sama. Modelnya sendiri tidak berubah, jadi ajaran bisa dihapus kapan saja.

## Cara model belajar

Semua langkah ada di `tools/ai/` dan dijalankan GitHub Actions (`recognition.yml`). Tidak ada foto pengguna yang dipakai.

1. **Modal awal.** Bagian yang melihat gambar adalah Perception Encoder B/16 buatan Meta. Ia sudah belajar dari sangat
   banyak gambar beserta keterangannya, dan tidak diubah lagi. Yang dilatih sendiri hanya lapisan jawabannya. Cara ini
   disebut *transfer learning*: hasilnya bagus walau fotonya tidak banyak dan komputernya biasa saja.
2. **Kata dimulai dari kalimat.** Perception Encoder memberi alamat untuk gambar dan untuk kalimat bahasa Inggris di ruang
   yang sama. Karena itu setiap kata punya kalimat, misalnya "a brick wall" untuk Tembok bata, dan sudah dikenali sebelum
   model melihat satu foto pun (*zero-shot*). Kata yang tidak punya foto berlabel, seperti Tumpeng atau Keris, tetap
   memakai kalimatnya saja.
3. **Kata digeser oleh foto.** Open Images V7 berisi jawaban manusia atas pertanyaan seperti "apakah ada kucing di foto
   ini?". Alamat setiap kata digeser dari kalimatnya ke arah foto yang dibenarkan. Makin banyak fotonya, makin jauh
   ia boleh bergeser. Untuk 590 benda yang jarang, 93.190 foto dicari khusus supaya setiap kata punya cukup contoh.
4. **"Tidak disebut" bukan "tidak ada".** Kebanyakan benda di sebuah foto tidak pernah ditanyakan. Karena itu hanya jawaban
   "tidak" yang dihitung penuh. Yang tidak disebut dihitung sedikit, dan sama sekali tidak bila model sendiri mengira
   bendanya ada.
5. **Persentase dibuat jujur** (*kalibrasi*). Setelah belajar, angka setiap kata diluruskan supaya "80 persen" memang benar
   pada sekitar 80 dari 100 foto.
6. **Bagian gambar** dipelajari dari COCO-Stuff, yaitu foto yang setiap pikselnya sudah diberi nama oleh manusia.
7. **Dikecilkan untuk HP** (*kuantisasi*). Angka 32 bit disimpan sebagai 8 bit, sehingga berkasnya seperempat dari semula.
   Setelah itu hasilnya dibandingkan lagi dengan model aslinya.

Sekitar 15 persen foto disisihkan dan tidak pernah dipakai untuk belajar. Semua angka di bawah diukur pada foto itu.

## Hasil ukur

Latihan `ai-1` (26 Desember 2026): 213.488 foto dengan 5,4 juta jawaban manusia, 32.073 di antaranya hanya untuk menguji.

| Yang diukur | Hasil |
|---|---|
| Kata pertama yang disebut benar | 98,2% |
| Tiga kata pertama yang disebut benar | 96,8% |
| Semua kata yang disebut benar | 94,0% (84,0% bila hanya memakai kalimatnya) |
| Kelompok yang disebut benar, misalnya "Hewan" | 98,9% |
| Foto yang mendapat minimal satu kata | 99,9% |
| Bagian terbesar gambar memang ada di foto | 98,0% |
| Kotak 14 x 14 yang isinya benar | 76,3%; besar satu bagian meleset rata-rata 9 poin |
| Nama yang diajarkan, bila kemiripannya 0,5 atau lebih | 96% memang benda yang sama |
| Berkas untuk HP dibandingkan model aslinya | 96 MB dari 377 MB, sama seringnya benar |

Persentasenya sengaja sedikit merendah: yang ditulis 50% benar pada 86 dari 100 foto, 70% pada 93, dan 90% pada 99.

Cara membaca angka ini:

- Yang dihitung hanya kata yang pernah ditanyakan kepada manusia untuk foto itu. Bila semua kata yang tidak pernah
  ditanyakan dianggap salah, "semua kata yang disebut benar" menjadi 81,2%. Yang sebenarnya ada di antara keduanya.
- 39 kata, misalnya Tumpeng, Batik, Bajaj, dan Keris, tidak punya cukup foto berlabel. Kata itu hanya dikenali lewat
  kalimatnya, dan ketepatannya belum terukur.
- Yang paling sering tertukar: Lift, Plastik, Parkiran, Bayangan, Jembatan penyeberangan, dan Nasi campur.
- Aturan "tidak jauh lebih yakin daripada kelompoknya" dibuat setelah pengukuran ini, jadi belum ikut di dalam tabel. Pada
  1.000 foto yang tidak pernah dipakai belajar, aturan itu menurunkan 60 dari 6.180 kata. Dilihat satu per satu, sekitar
  dua dari tiga memang salah. Latihan berikutnya mengukurnya sendiri (`kept` di `train.py`).
- Foto uji berasal dari Open Images, bukan dari HP. Ketepatan di foto sendiri terlihat dari tombol Benar dan Salah.

## Dari kata menjadi tujuan foto

Saran gaya membutuhkan tujuan: potret, pemandangan, benda, makanan, ruangan, jalan, malam, atau acara. Kata saja tidak
cukup. Di foto motor yang sedang melaju, jalan, motor, dan pengendaranya sama-sama 99 persen, dan figur di rak juga punya
wajah dan pakaian. Karena itu `PurposeGuess` menimbang tiga hal:

1. **Seberapa besar bagiannya di gambar.** Orang yang hanya setitik di pantai tidak mengubah pemandangan menjadi potret.
2. **Apa yang hanya mengelilingi.** Langit, tembok, perabot, dan pepohonan mundur bila ada benda, hewan, atau orang di
   depannya. Gedung yang dilihat dari dalam adalah ruangan.
3. **Tiruan.** Bila katanya figur, boneka, atau patung dan bagian "Orang" di gambar kecil, wajahnya milik figur itu.

Aturannya disetel dengan 296 foto Open Images yang tujuannya ditentukan dengan mata. Setelah itu diuji pada 130 foto lain
yang belum pernah dipakai:

| Pada 130 foto yang belum pernah dipakai | Aturan lama | Aturan baru |
|---|---|---|
| Tujuannya masuk akal | 106 (82%) | 123 (95%) |
| Tepat tujuan yang paling pas | 74 (57%) | 102 (78%) |

Banyak foto punya lebih dari satu tujuan yang masuk akal, misalnya pengantin bisa potret atau acara. Pencarian wajah
Android tidak ikut diukur di sini. Uji `PurposeGuessTest` menyimpan bacaan 16 foto itu, supaya perubahan aturan tidak
merusak yang sudah benar.

## Menambah atau membetulkan kata

1. Tambahkan satu baris di `tools/ai/things.txt`. Bentuknya: kata di aplikasi, kata yang lebih luas, kalimat bahasa
   Inggris, dan nama kelas di Open Images. Bagian terakhir boleh kosong bila tidak ada fotonya.

   ```
   Kucing persia < Kucing | a fluffy persian cat | Persian
   Keris < Pedang | a kris dagger with a wavy blade |
   ```

2. Ganti nama di `tools/ai/release.txt` dengan nama yang belum pernah dipakai, misalnya `ai-2`. Model lama tidak ditimpa,
   karena versi aplikasi yang lama masih mengambilnya dari sana.
3. Push ke cabang yang namanya diawali `check/model`. GitHub memilih foto, belajar, mengukur, lalu menerbitkan hasilnya
   di halaman rilis bernama itu. Foto yang sudah pernah dilihat tidak dilihat lagi, jadi latihan berikutnya lebih cepat.
4. Baca `report.md` di halaman rilis itu. Kata yang nilainya rendah biasanya butuh kalimat yang lebih tepat atau nama kelas
   lain. `mistakes.txt` berisi foto yang salah dijawab dengan sangat yakin.
5. Salin `recognition.json` dari halaman rilis ke `app/src/main/assets/`, lalu push ke `main`. Build mengambil modelnya
   sendiri dan menolak berkas yang tidak cocok.

`VocabularyTest` gagal bila daftar kata dan model tidak berasal dari satu latihan yang sama.

### Kata bermakna ganda, untuk latihan berikutnya

Nama kelas di Open Images berbahasa Inggris, dan sebagian punya arti kedua. Fotonya lalu mengajarkan hal yang salah. Yang
sudah terlihat di foto uji:

| Kata di aplikasi | Nama kelas | Yang ikut dipelajari |
|---|---|---|
| Bangau | Crane (Bird) dan kawannya | derek pelabuhan |
| Kamar hotel | Suite | orang berjas (*suit*) |
| Tikus | Mouse | tetikus komputer |
| Kancing | Button | tombol di dasbor dan mesin permainan |
| Kuas | Brush | semak dan bukit kering |
| Kerupuk | Cracker | kembang api |
| Ilalang | Reed | alat musik tiup |
| Lari | Running | kereta yang sedang berjalan |
| Orang makan, Makan bersama | Eating, Lunch, Supper | hewan yang makan, sepiring makanan tanpa orang |
| Kacamata | Glasses | gelas anggur |
| Stopkontak | Switch | ruangan kosong, panel listrik |
| Candi, Reruntuhan | Archaeological site, Ancient history | guci dan batu di museum |
| Desa | Rural area | bukit dan ladang tanpa rumah |
| Perkemahan | Tent | tenda pameran mobil |
| Dasbor mobil | Gauge | alat ukur apa pun |

Cara membetulkannya: hapus nama kelas itu di `things.txt`, atau pasangkan dengan `&` seperti `Lunch & Person`, lalu latih
lagi. Cara mencari yang lain: bandingkan foto setiap nama kelas dengan kalimat semua kata. Bila fotonya lebih mirip kalimat
kata lain, nama kelasnya mungkin punya arti kedua.

## Batasan

- Nama tokoh, merek, tipe mobil, dan tulisan di gambar tidak dibaca.
- Foto di Open Images kebanyakan berasal dari Eropa dan Amerika. Benda khas Indonesia dikenali terutama lewat kalimatnya,
  jadi lebih sering tertukar.
- Foto gelap, buram, atau terlalu dekat menurunkan kepastiannya.
- Persentase adalah peluang, bukan jaminan. Tombol Benar dan Salah mencatat seberapa sering jawabannya benar di foto
  pengguna sendiri.

## Sumber

| Bagian | Sumber | Lisensi |
|---|---|---|
| Model gambar dan teks | [Perception Encoder](https://github.com/facebookresearch/perception_models), berkas dari [timm](https://huggingface.co/timm/vit_pe_core_base_patch16_224.fb) | Apache-2.0 |
| Foto dan jawaban untuk kata | [Open Images V7](https://storage.googleapis.com/openimages/web/index.html) | Label CC BY 4.0; foto berlisensi CC BY 2.0 |
| Foto dan bidang untuk bagian gambar | [COCO](https://cocodataset.org), [COCO-Stuff](https://github.com/nightrome/cocostuff) | Label CC BY 4.0 |
| Penjalan model di HP | [LiteRT](https://github.com/google-ai-edge/LiteRT) 1.4.2 | Apache-2.0 |

Fotonya sendiri tidak ikut ke dalam aplikasi atau repositori ini. Teks lisensinya ada di `app/src/main/assets/licenses/`.
