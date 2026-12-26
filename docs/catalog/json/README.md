# Indeks Katalog JSON 173 Kamera (`docs/catalog/json/`)

Folder ini menyimpan representasi data terstruktur dari **173 kamera hasil riset katalog**, kembaran tanpa angka dari `app/src/main/assets/cameras/catalog_cameras.json`.

> **Penting:** Berkas di `docs/catalog/json/` adalah **indeks riset & perencanaan**, **bukan** aset runtime aplikasi. Berkas ini sengaja **tidak memuat angka parameter shader/efek**.

---

## 1. Berkas di Folder Ini

- [`catalog_index.json`](catalog_index.json): Indeks 173 kamera hasil riset [batch_01.md](../batch_01.md)–[batch_06.md](../batch_06.md), pendalaman visual [looks_batch_01.md](../looks/looks_batch_01.md)–[looks_batch_05.md](../looks/looks_batch_05.md), dan audit ketat [AUDIT.md](../looks/AUDIT.md).

---

## 2. Skema `catalog_index.json`

### Struktur Tingkat Atas

| Field | Tipe | Wajib | Keterangan |
|---|---|---|---|
| `schemaVersion` | integer | Ya | Versi skema indeks katalog (saat ini `1`). |
| `status` | string | Ya | Status dokumen (`"research_index_draft"`). |
| `description` | string | Ya | Ringkasan tujuan berkas. |
| `archetypesRef` | string | Ya | Rujukan dokumen 26 arketipe (`docs/catalog/archetypes.md`). |
| `auditRef` | string | Ya | Rujukan audit konsistensi (`docs/catalog/looks/AUDIT.md`). |
| `totalCameras` | integer | Ya | Harus sama dengan panjang array `cameras` (`173`). |
| `allowedArchetypes` | string[] | Ya | Daftar 26 ID arketipe sah. |
| `allowedIconTypes` | string[] | Ya | Daftar 16 jenis siluet ikon sah. |
| `cameras` | object[] | Ya | Array berisi tepat 173 objek kamera. |

### Struktur Per Kamera (`cameras[]`)

| Field | Tipe | Wajib | Aturan / Nilai Sah |
|---|---|---|---|
| `id` | string | Ya | Unik (`brand_model`, huruf kecil + garis bawah, mis. `canon_powershot_sd1000`). |
| `brand` | string | Ya | Merek persis mengikuti `batch_01.md`–`batch_06.md`. |
| `model` | string | Ya | Nama tipe kanonik (satu nama kanonik walau punya banyak alias). |
| `aliases` | string[] | Ya | Daftar nama lain di wilayah berbeda (mis. IXUS, IXY, Stylus Epic) atau `[]` bila tidak ada. |
| `displayName` | string | Ya | Nama tampilan (saat ini sama persis dengan nama asli di `batch_01`–`batch_06`). |
| `era` | string | Ya | Dekade rilis terverifikasi (`1960s`..`2020s`), `1980s-present` (QuickSnap), atau `unspecified` bila tahun rilis persis varian saat ini tidak ditemukan di sumber resmi. |
| `category` | string | Ya | Kategori teknis kamera (`digital_compact`, `digital_rangefinder`, `digital_mirrorless`, `film_slr_35mm`, `film_rangefinder_35mm`, `film_compact_35mm`, `half_frame_35mm`, `disposable_35mm`, `instant_film`, `medium_format_120`, `toy_camera_35mm`, `toy_camera_120`, `toy_camera_digital`, `camcorder`, `camera_phone`; sejak batch 06 juga `digital_slr`, `cine_camera_super8`, `cine_camera_16mm`, `cine_camera_35mm`, `cinema_camera_digital`, `action_camera`, `webcam`, `handheld_console`, `panoramic_35mm`, `film_compact_110`, `film_compact_126`, `box_camera_620`, `large_format_4x5`). |
| `archetype` | string | Ya | Salah satu dari **26 ID arketipe sah** di [`docs/catalog/archetypes.md`](../archetypes.md). |
| `lookTags` | string[] | Ya | 3 sampai 6 kata kunci pendek karakter visual kualitatif. |
| `confidenceSpecs` | string | Ya | `"high"` \| `"medium"` \| `"low"` (seluruh batch: 121 / 51 / 1). |
| `confidenceLook` | string | Ya | `"high"` \| `"medium"` \| `"low"` \| `"tidak ditemukan"` (batch 01–05 menurut audit ketat [`AUDIT.md`](../looks/AUDIT.md): 46 / 49 / 5 / 0; seluruh 73 kamera batch 06 `low`). |
| `sources` | string[] | Ya | Daftar URL sumber kanonis terverifikasi (minimal 1 URL, tanpa tautan redirect). |
| `calibrationStatus` | string | Ya | Seluruh entri saat ini `"draft"`. Hanya berubah menjadi `"calibrated"` setelah penyetelan visual terhadap foto referensi nyata. |
| `iconType` | string | Ya | Salah satu dari **16 siluet ikon** di bagian 3. |
| `tuning_notes` | string | Ya | Catatan kualitatif dengan kata-kata saja (0 angka parameter efek) mengenai pembeda kamera ini terhadap arketipe induknya dan catatan audit saat kalibrasi. |

---

## 3. Taksonomi `iconType` (16 Jenis Siluet)

| No | `iconType` | Jumlah | Perwakilan Kamera |
|---:|---|---:|---|
| 1 | `compact_digital` | 53 | Kompak digital, pro-compact, rangefinder digital, dan mirrorless |
| 2 | `compact_film` | 25 | Point-and-shoot 35 mm, rangefinder, kamera 126 dan 110 |
| 3 | `instant` | 12 | Polaroid dan Fujifilm Instax |
| 4 | `camera_phone` | 11 | Ponsel berkamera (J-SH04 sampai Galaxy S II) |
| 5 | `slr_film` | 9 | SLR 35 mm dan Leica M6 |
| 6 | `toy_lens` | 9 | Kamera plastik dan digital sederhana |
| 7 | `medium_format` | 9 | Format medium 120 dan 620 |
| 8 | `camcorder` | 9 | Perekam kaset, MiniDV, dan video kecil |
| 9 | `cine_film` | 8 | Kamera film 8, 16, dan 35 mm |
| 10 | `slr_digital` | 7 | SLR digital |
| 11 | `half_frame` | 6 | Setengah bingkai 35 mm |
| 12 | `cinema_digital` | 6 | Kamera sinema digital |
| 13 | `disposable` | 5 | Kamera sekali pakai |
| 14 | `panoramic` | 2 | Panorama 35 mm |
| 15 | `action_cam` | 1 | Kamera aksi |
| 16 | `large_format` | 1 | Format besar 4x5 |
| | **Total** | **173** | |

---

## 4. Aturan Pewarisan dari Arketipe (*Archetype Inheritance*)

Sesuai prinsip data-driven dan pemisahan **Camera + Lens + Film** pada [`docs/ARCHITECTURE.md`](../../ARCHITECTURE.md):

1. **Tidak ada angka parameter di `catalog_index.json`:** Seluruh 173 kamera mulai dalam status `calibrationStatus: "draft"` dan **mewarisi resep dasar** dari berkas arketipe induknya (`assets/archetypes/<archetype>.json`) yang dipetakan dari 26 arketipe di [`docs/catalog/archetypes.md`](../archetypes.md).
2. **Alur penggabungan saat masuk ke aplikasi nanti:**
   ```text
   archetype baseline (assets/archetypes/<archetype>.json)
     + override kamera spesifik (opsional, hanya field yang berbeda setelah kalibrasi visual)
     + lapisan Lens (optik: softness, vignette, CA, distortion, bloom)
     + lapisan Film (emulsi: color grade/LUT, fade, grain, halation)
     = FinalRecipe -> EffectEngine (preview & photo)
   ```
3. **Peran `tuning_notes`:** Field `tuning_notes` menjadi panduan kualitatif manusia saat menyetel slider di layar kalibrasi (`CalibrationDebugScreen`) berdampingan dengan foto referensi nyata di `docs/references/` (tidak ikut repo). Hanya perbedaan nyata yang terverifikasi secara visual yang ditulis sebagai *override* numerik di berkas resep kamera aplikasi nanti.
4. **Aturan khusus kamera film vs digital saat kalibrasi:**
   - **Kamera film isi ulang (`confidenceLook: "medium"` karena contoh campur):** Override kamera hanya menyetel aspek **bodi/format/optik tetap** (mis. rasio 3:4 untuk half-frame, rasio 1:1 untuk 6×6, vignette sudut Lomo LC-A/Holga, kelembutan tepi lensa plastik, atau karakter *flash*), **bukan** warna emulsi film; warna tetap dikendalikan lapisan **Film**.
   - **Kamera digital dengan mode warna/simulasi film (mis. Ricoh GR III, Fujifilm X100V/X-Pro1, Olympus XZ-1):** Kalibrasi dasar mengikuti profil *default* SOOC, sementara varian mode populernya (*Positive Film*, *Classic Chrome*, *Hi-Contrast B&W*) dapat dipasangkan lewat lapisan **Film**.
   - **Kamera berstatus `low` (5 entri di `AUDIT.md` dan 73 entri batch 06):** Tidak boleh dinaikkan ke `calibrationStatus: "calibrated"` sebelum ditambah foto contoh nyata yang memadai.

---

## 5. Validasi Otomatis

Sebelum dipakai atau diperbarui, pastikan `catalog_index.json` lolos seluruh pemeriksaan berikut:
- Format JSON valid dan `len(cameras) == totalCameras == 173`.
- Seluruh 173 `id` unik dan berformat `snake_case`.
- Seluruh `archetype` termasuk dalam 26 ID sah di `docs/catalog/archetypes.md`.
- Seluruh `iconType` termasuk dalam 16 ID siluet sah.
- Tidak ada field wajib yang kosong atau `null` (`id`, `brand`, `model`, `displayName`, `era`, `category`, `archetype`, `lookTags`, `confidenceSpecs`, `confidenceLook`, `sources`, `calibrationStatus`, `iconType`, `tuning_notes`; `aliases` bertipe array string).
- `lookTags` berisi 3–6 tag per kamera; `sources` minimal 1 URL kanonis tanpa tautan redirect `vertexaisearch.cloud.google.com`.
- `calibrationStatus == "draft"` untuk semua entri dan **0 nilai parameter shader numerik** di dalam JSON.
- `confidenceLook` cocok 1:1 dengan `docs/catalog/looks/AUDIT.md` untuk batch 01–05 (`46 high`, `49 medium`, `5 low`, `0 tidak ditemukan`).
