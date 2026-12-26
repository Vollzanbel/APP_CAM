package com.retrocam.app.recipe

/** Plain Indonesian description of a camera, put together from its kind and its look tags. */
object CameraNotes {

    private val byArchetype = mapOf(
        "ccd_dreamy_pastel" to "Kamera saku digital dengan warna lembut dan cahaya yang menyebar halus.",
        "premium_point_shoot_35mm" to "Kamera saku film kelas atas: tajam di tengah, kontras rapi, cocok untuk sehari-hari.",
        "ccd_compact_2000s" to "Kamera saku digital era 2000-an: warna segar, kontras tegas, langit mudah putih.",
        "classic_35mm_slr" to "Kamera film dengan lensa lepas-pasang: warna alami dan butiran halus.",
        "pro_ccd_filmic" to "Kamera digital profesional generasi awal: warna kaya dengan peralihan cahaya halus.",
        "early_camera_phone" to "Kamera ponsel generasi awal: detail sederhana dengan warna khas masanya.",
        "toy_lomo_vignette" to "Kamera plastik: sudut gelap, tepi lembut, dan warna yang berani.",
        "half_frame_35mm" to "Kamera film setengah bingkai: foto tegak dengan butiran lebih terasa.",
        "disposable_point_shoot" to "Kamera film sekali pakai: suasana acara dengan kilat yang terasa.",
        "instant_integral_vintage" to "Kamera foto instan lawas: warna pudar hangat dan kontras lembut.",
        "instant_modern_instax" to "Kamera foto instan masa kini: terang, bersih, dan cerah.",
        "medium_format_tlr_slr" to "Kamera film ukuran besar: gradasi kaya dan objek terasa menonjol dari latar.",
        "camcorder_mini_dv_vhs" to "Perekam video rumahan: gambar lembut dengan nuansa rekaman kaset.",
        "early_cmos_gritty" to "Kamera digital berwatak kasar: kontras kuat dan butiran terlihat.",
        "filmic_digital_mirrorless" to "Kamera digital masa kini dengan warna yang meniru film: bersih dan detail.",
        "cine_film_small_gauge" to "Kamera film 8 dan 16 mm: butiran besar, warna hangat, dan bingkai yang sedikit bergoyang.",
        "cinema_film_35mm" to "Kamera film layar lebar: sorotan melandai halus dan gambar yang tenang.",
        "digital_cinema" to "Kamera sinema digital: gambar bersih dengan warna tertahan, siap untuk suasana film.",
        "dslr_digital" to "SLR digital: detail bersih, warna alami, dan peralihan yang rapi.",
        "low_pixel_digital" to "Kamera digital bertitik gambar sedikit: detail sederhana dan tepi yang melembut.",
        "camcorder_tape_analog" to "Perekam kaset analog: garis gambar sedikit, warna meleber, dan barisnya sedikit bergetar.",
        "action_cam_wide" to "Kamera aksi: tajam dan cerah, dengan garis yang melengkung di tepi.",
        "panoramic_35mm" to "Kamera panorama film 35 mm: bingkai sangat lebar dengan detail tajam.",
        "large_format_press" to "Kamera film lembaran besar: butiran nyaris tak terlihat dan gradasi panjang.",
        "box_rollfilm" to "Kamera keluarga berlensa sederhana: tengah cukup tajam, tepi melembut, cahaya sedikit berpendar.",
        "instant_peel_apart" to "Kamera instan dengan film kupas: lebih tajam dan lebih kontras daripada instan biasa.",
    )

    /** Checked from top to bottom, so the rarer and more telling traits come first. */
    private val traits = listOf(
        "gambar kotak-kotak" to listOf("pixelated"),
        "panorama lebar" to listOf("panoramic"),
        "lingkaran mata ikan" to listOf("fisheye-circle"),
        "garis cahaya mendatar" to listOf("anamorphic"),
        "latar berputar" to listOf("swirl"),
        "gambar kaset" to listOf("-tape"),
        "goyangan rol film" to listOf("reel-", "hand-cranked"),
        "hitam putih" to listOf("monochrom", "-bw", "-mono"),
        "bocoran cahaya" to listOf("light-leak"),
        "garis melengkung" to listOf("fisheye-wide", "barrel-distortion", "swing-lens"),
        "titik gambar sedikit" to listOf("few-pixels"),
        "bingkai tegak" to listOf("vertical-"),
        "foto persegi" to listOf("square"),
        "foto lebar" to listOf("wide-instant", "wide-instax", "multi-aspect"),
        "sudut pandang lebar" to listOf("ultra-wide", "ultrawide", "28mm"),
        "latar mudah buram" to listOf("bokeh", "shallow-dof", "separation"),
        "cahaya berpendar" to listOf("bloom", "glow", "halation", "dreamy"),
        "sudut gelap" to listOf("heavy-vignette", "corner-vignette", "soft-vignette"),
        "kilat kuat" to listOf("harsh-flash", "direct-flash", "xenon-flash", "vivid-flash", "strong-flash", "closeup-flash"),
        "warna hangat" to listOf("warm", "golden", "ochre"),
        "warna sejuk" to listOf("cool"),
        "warna pastel" to listOf("pastel"),
        "warna cerah" to listOf("vivid", "vibrant", "punchy", "saturat"),
        "butiran terlihat" to listOf("grain", "gritty", "noisy", "noise"),
        "gradasi halus" to listOf("smooth-tonality", "smooth-midtones", "smooth-highlight", "smooth-rolloff", "graceful-highlight"),
        "detail lembut" to listOf("soft", "smoothed", "smoothing"),
        "detail tajam" to listOf("sharp", "crisp", "micro-contrast", "detailed"),
        "rentang cahaya luas" to listOf("latitude", "wide-dr", "open-shadows"),
        "warna kulit alami" to listOf("natural-skin"),
        "bayangan pekat" to listOf("deep-shadow", "deep-blacks"),
        "kontras kuat" to listOf("high-contrast", "rich-contrast", "strong-contrast"),
        "warna tertahan" to listOf("muted"),
    )

    /** Null for a kind of camera without a description; a test keeps the catalog free of those. */
    fun kind(camera: CameraSpec): String? = byArchetype[camera.archetype]

    fun traits(camera: CameraSpec, limit: Int = 2): List<String> = traits
        .filter { (_, words) -> camera.lookTags.any { tag -> words.any { it in tag } } }
        .map { it.first }
        .take(limit)

    /** The kind of camera, then what sets this one apart from the others of its kind. */
    fun describe(camera: CameraSpec): String {
        val special = traits(camera)
        val extra = if (special.isEmpty()) "" else "Ciri: ${special.joinToString(", ")}."
        return listOf(kind(camera).orEmpty(), extra).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** "1980s-present" -> "1980-an"; null when the catalog does not know the time. */
    fun decade(camera: CameraSpec): String? =
        Regex("""\d{4}(?=s)""").find(camera.era)?.value?.let { "$it-an" }
}
