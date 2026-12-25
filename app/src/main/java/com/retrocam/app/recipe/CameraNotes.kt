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
    )

    /** Checked from top to bottom, so the rarer and more telling traits come first. */
    private val traits = listOf(
        "gambar kotak-kotak" to listOf("pixelated"),
        "hitam putih" to listOf("monochrom", "-bw", "-mono"),
        "bocoran cahaya" to listOf("light-leak"),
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
        "detail lembut" to listOf("soft", "smooth"),
        "detail tajam" to listOf("sharp", "crisp", "micro-contrast", "detailed"),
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
