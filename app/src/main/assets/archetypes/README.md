# Katalog Arketipe Kamera & Film (`assets/archetypes/`)

Folder ini berisi **26 arketipe kamera** (sesuai `docs/catalog/archetypes.md` dan `docs/catalog/json/catalog_index.json`) serta **9 arketipe film** (`neutral_digital`, `warm_golden_film`, `soft_portrait_pastel`, `vivid_daylight_coastal`, `night_tungsten_cinema`, `cinema_film`, `monochrome_bw`, `historic_print`, `experimental_altered`) dengan `schemaVersion: 2`.

- Arketipe kamera berstatus `draft` harus persis sama dengan turunan [`assets/look_tag_map.json`](../look_tag_map.json) dari `lookTags`-nya (dijaga oleh `LookTagMapperTest`).
- **Status `calibrated`** (14 arketipe kamera): angkanya disetel terhadap foto referensi dengan metode di `docs/ARCHITECTURE.md` bagian 15. Artinya mendekati kesan foto referensi, bukan pengukuran laboratorium.
- **Masih `draft`**: `camcorder_mini_dv_vhs` (referensi belum memadai), 11 arketipe dari versi 0.15.0 (`cine_film_small_gauge`, `cinema_film_35mm`, `digital_cinema`, `dslr_digital`, `low_pixel_digital`, `camcorder_tape_analog`, `action_cam_wide`, `panoramic_35mm`, `large_format_press`, `box_rollfilm`, `instant_peel_apart`, disusun dari uraian tertulis di `docs/catalog/batch_06.md`), dan seluruh arketipe film (contohnya hanya gambar terkompresi).
- Setiap kamera di `assets/cameras/` mewarisi `cameraDefaults` dari arketipenya melalui `RecipeCompositor` dan cukup menuliskan *override* pada field yang berbeda saja.
