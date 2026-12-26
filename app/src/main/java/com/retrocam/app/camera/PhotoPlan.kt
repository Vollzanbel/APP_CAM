package com.retrocam.app.camera

/** Where the pixels of a saved photo come from. */
enum class PhotoSource(val label: String) {
    CAMERA("Detail kamera"),
    SCREEN("Seperti layar"),
}

/** What the user wants to keep after pressing the shutter. */
enum class PhotoResult(val label: String, val detail: String) {
    CAMERA("Detail kamera", "Resolusi penuh. HP ikut menajamkan dan menghaluskan foto."),
    SCREEN("Seperti layar", "Persis gambar di layar, termasuk bintiknya. Resolusi sekitar 3 MP."),
    ASK("Pilih setelah memotret", "Bandingkan kedua hasil, lalu simpan yang Anda suka."),
    ;

    companion object {
        fun decode(name: String?): PhotoResult = entries.firstOrNull { it.name == name } ?: CAMERA
    }
}

/** Steps shown while a photo is being made. */
enum class CaptureStage(val label: String) {
    TAKING("Mengambil foto, tahan HP"),

    /** The shutter stays open for so long that the phone has to stand on something. */
    EXPOSING("Rana terbuka, jangan goyang"),
    DEVELOPING("Menerapkan gaya"),
    SAVING("Menyimpan foto"),
}

/** Pictures to make for one press of the shutter. */
data class PhotoPlan(val sources: Set<PhotoSource>, val keepOriginal: Boolean = false) {

    /** The camera has to take a real photo, not only a copy of the screen. */
    val needsStill: Boolean get() = PhotoSource.CAMERA in sources || keepOriginal

    companion object {
        /**
         * The flash only fires for a real photo, so a screen copy would stay dark; then the camera photo
         * is used. The same goes for a [longExposure], which the screen cannot show. Photos of a template
         * are not compared one by one, and neither are others that belong together, which are [single] as well.
         */
        fun of(
            result: PhotoResult,
            flash: FlashSetting,
            keepOriginal: Boolean,
            inTemplate: Boolean,
            longExposure: Boolean = false,
            single: Boolean = inTemplate,
        ): PhotoPlan {
            val sources = when {
                flash.needsAutoExposure || longExposure || result == PhotoResult.CAMERA -> setOf(PhotoSource.CAMERA)
                result == PhotoResult.SCREEN -> setOf(PhotoSource.SCREEN)
                single -> setOf(PhotoSource.CAMERA)
                else -> setOf(PhotoSource.CAMERA, PhotoSource.SCREEN)
            }
            return PhotoPlan(sources, keepOriginal = keepOriginal && !inTemplate)
        }
    }
}
