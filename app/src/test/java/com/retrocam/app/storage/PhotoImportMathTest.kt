package com.retrocam.app.storage

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoImportMathTest {

    @Test
    fun sampleSize_keepsOrdinaryPhotosCompleteAndLimitsHugeOnes() {
        assertEquals(1, PhotoImportMath.sampleSize(4000, 3000, PhotoImporter.FULL_PIXELS))
        assertEquals(2, PhotoImportMath.sampleSize(8160, 6144, PhotoImporter.FULL_PIXELS))
        assertEquals(4, PhotoImportMath.sampleSize(16320, 12240, PhotoImporter.FULL_PIXELS))
        for ((w, h) in listOf(4000 to 3000, 12000 to 9000, 20000 to 900)) {
            for (limit in listOf(PhotoImporter.FULL_PIXELS, PhotoImporter.PREVIEW_PIXELS)) {
                val n = PhotoImportMath.sampleSize(w, h, limit)
                assertTrue((w / n).toLong() * (h / n) <= limit)
            }
        }
    }

    @Test
    fun exifDate_becomesTheStampDateOfTheOldPhoto() {
        assertEquals(190704, PhotoImportMath.parseExifDate("2019:07:04 18:22:10"))
        assertEquals(30109, PhotoImportMath.parseExifDate("2003:01:09 00:00:00"))
        for (bad in listOf(null, "", "0000:00:00 00:00:00", "2019-07-04", "2019:13:04 10:00:00")) {
            assertNull(PhotoImportMath.parseExifDate(bad))
        }
    }

    @Test
    fun galleryTime_becomesTheLocalDay() {
        val day = Calendar.getInstance().apply { set(2024, Calendar.FEBRUARY, 29, 12, 0, 0) }
        assertEquals(240229, PhotoImportMath.dateYmd(day.timeInMillis))
    }
}
