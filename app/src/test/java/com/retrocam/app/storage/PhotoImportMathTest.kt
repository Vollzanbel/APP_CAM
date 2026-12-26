package com.retrocam.app.storage

import java.time.ZoneOffset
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
    fun coverSample_reducesByHalvesAndNeverTooMuch() {
        assertEquals(1, PhotoImportMath.coverSample(4000, 3000, 3000, 2000))
        assertEquals(2, PhotoImportMath.coverSample(4000, 3000, 1000, 1000))
        assertEquals(8, PhotoImportMath.coverSample(4000, 3000, 300, 300))
        assertEquals("a small photo stays as it is", 1, PhotoImportMath.coverSample(200, 100, 1000, 1000))
        assertEquals("a huge one always fits into the memory", 4, PhotoImportMath.coverSample(16320, 12240, 16320, 12240))
        for (need in listOf(90, 333, 700, 1500, 2999)) {
            val n = PhotoImportMath.coverSample(4000, 3000, need, need)
            assertTrue("$need: $n", 3000 / n >= need && Integer.bitCount(n) == 1)
        }
    }

    @Test
    fun exifTime_isTheMomentOnTheClockOfTheCamera() {
        assertEquals(1_562_264_530_000L, PhotoImportMath.parseExifTime("2019:07:04 18:22:10", ZoneOffset.UTC))
        assertEquals("some cameras add more", 1_562_264_530_000L, PhotoImportMath.parseExifTime("2019:07:04 18:22:10.123", ZoneOffset.UTC))
        for (bad in listOf(null, "", "0000:00:00 00:00:00", "2019-07-04 18:22:10", "2019:07:04")) {
            assertNull(PhotoImportMath.parseExifTime(bad, ZoneOffset.UTC))
        }
    }

    @Test
    fun videoTime_countsFromGreenwich() {
        assertEquals(1_562_264_530_000L, PhotoImportMath.parseVideoTime("20190704T182210.000Z"))
        assertEquals("some recorders are brief", 1_562_264_530_000L, PhotoImportMath.parseVideoTime("20190704T182210Z"))
        // Recorders without a clock start counting at the beginning of their time.
        for (bad in listOf(null, "", "19040101T000000.000Z", "19700101T000000.000Z", "2019 07 04", "20190704")) {
            assertNull(PhotoImportMath.parseVideoTime(bad))
        }
    }

    @Test
    fun cameras_areNamedTheWayPeopleSayIt() {
        assertEquals("Nikon D750", PhotoImportMath.deviceName("NIKON CORPORATION", "D750"))
        assertEquals("NIKON D750", PhotoImportMath.deviceName("NIKON CORPORATION", "NIKON D750"))
        assertEquals("Canon EOS 600D", PhotoImportMath.deviceName("Canon", "Canon EOS 600D"))
        assertEquals("Xiaomi 24053PY09C", PhotoImportMath.deviceName("Xiaomi", "24053PY09C"))
        assertEquals("Samsung SM-S921B", PhotoImportMath.deviceName("samsung", "SM-S921B"))
        assertEquals("SONY is written out, HTC is not", "HTC One", PhotoImportMath.deviceName("HTC", "One"))
        assertEquals("X100", PhotoImportMath.deviceName(null, " X100 "))
        assertNull(PhotoImportMath.deviceName("Canon", " "))
    }

    @Test
    fun galleryTime_becomesTheLocalDay() {
        val day = Calendar.getInstance().apply { set(2024, Calendar.FEBRUARY, 29, 12, 0, 0) }
        assertEquals(240229, PhotoImportMath.dateYmd(day.timeInMillis))
    }
}
