package com.retrocam.app.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class BitmapScalerMathTest {

    @Test
    fun centerCrop_keepsTheShapeAndStaysInside() {
        assertEquals(CropBox(500, 0, 3000, 3000), centerCrop(4000, 3000, 970, 970))
        assertEquals(CropBox(0, 1000, 3000, 2000), centerCrop(3000, 4000, 300, 200))
        assertEquals(CropBox(0, 0, 3000, 4000), centerCrop(3000, 4000, 3, 4))
        for ((w, h) in listOf(1 to 1, 970 to 1280, 2160 to 1264)) {
            val box = centerCrop(4032, 3024, w, h)
            assertEquals(w.toFloat() / h, box.width.toFloat() / box.height, 0.002f)
            assert(box.left >= 0 && box.top >= 0 && box.left + box.width <= 4032 && box.top + box.height <= 3024)
        }
    }

    @Test
    fun exifOrientation_mapsAllValuesAndFallsBackToUpright() {
        assertEquals(ExifOrientation.NORMAL, ExifOrientation.of(1))
        assertEquals(ExifOrientation.TURNED_180, ExifOrientation.of(3))
        assertEquals(ExifOrientation.TURNED_90, ExifOrientation.of(6))
        assertEquals(ExifOrientation.TURNED_270, ExifOrientation.of(8))
        assertEquals(ExifOrientation.NORMAL, ExifOrientation.of(0))
        assertEquals(ExifOrientation.NORMAL, ExifOrientation.of(99))
        assertEquals(listOf(false, true, false, true, true, false, true, false), ExifOrientation.entries.map { it.mirrored })
    }
}
