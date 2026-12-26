package com.retrocam.app.template

import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.appCatalog
import com.retrocam.app.recipe.look
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutCreditTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 5) = LocalDateTime.of(year, month, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun credit(vararg photos: PhotoCredit) = LayoutCredit(photos.toList(), ZoneOffset.UTC) { LocalDateTime.of(2030, 1, 2, 3, 4) }

    @Test
    fun equipmentIsNamedLikeInTheApp() {
        val combo = appCatalog.combos.first()
        val shot = ShotInfo(iso = 200, shutterNs = 8_000_000L, aperture = 1.8f, focalLength35 = 24)
        val credit = PhotoCredit.of(appCatalog, combo.look, shot, takenAt = 5L)
        assertEquals(CameraNames.short(appCatalog.cameras.first { it.id == combo.cameraId }), credit.camera)
        assertEquals(combo.displayName, credit.combo)
        assertEquals("1/125, f/1.8, ISO 200, 24 mm", credit.exposure)
        assertEquals(combo.look, credit.look)
    }

    @Test
    fun theOwnLensAndNoFilmAreNothingToWriteAbout() {
        val credit = PhotoCredit.of(appCatalog, appCatalog.combos.first().look.copy(lens = "lens_bawaan", film = "film_netral"))
        assertNull(credit.lens)
        assertNull(credit.film)
        assertNull(credit.combo)
        assertNull(credit.exposure)
        assertTrue("both ids still exist", appCatalog.lenses.any { it.id == "lens_bawaan" } && appCatalog.films.any { it.id == "film_netral" })
    }

    @Test
    fun severalPhotosTellWhatTheyShare() {
        val a = PhotoCredit(camera = "Leica M3", film = "Portra 400", exposure = "1/125")
        val b = PhotoCredit(camera = "Holga 120N", film = "Portra 400", exposure = "1/60")
        assertEquals("Leica M3 + Holga 120N", credit(a, b, a).of(InfoField.CAMERA))
        assertEquals("Portra 400", credit(a, b).of(InfoField.FILM))
        assertNull("nobody knows a lens", credit(a, b).of(InfoField.LENS))
        assertNull("numbers of different photos only confuse", credit(a, b).of(InfoField.EXPOSURE))
        assertEquals("1/125", credit(a, a).of(InfoField.EXPOSURE))
        assertEquals("3 kamera", credit(a, b, a.copy(camera = "Nikon F")).of(InfoField.CAMERA))
        assertEquals("a photo without a film is left out", "Portra 400", credit(a, PhotoCredit()).of(InfoField.FILM))
    }

    @Test
    fun daysAreWrittenAsShortAsPossible() {
        fun days(vararg times: Long) = credit(*times.map { PhotoCredit(takenAt = it) }.toTypedArray()).of(InfoField.DATE)
        assertNull(days())
        assertNull("nobody knows when", days(0L))
        assertEquals("26 Des 2026", days(at(2026, 12, 26), at(2026, 12, 26, 20)))
        assertEquals("24-26 Des 2026", days(at(2026, 12, 26), at(2026, 12, 24)))
        assertEquals("30 Nov - 2 Des 2026", days(at(2026, 11, 30), at(2026, 12, 2)))
        assertEquals("31 Des 2025 - 1 Jan 2026", days(at(2025, 12, 31), at(2026, 1, 1)))
    }

    @Test
    fun bracesAreFilledIn() {
        val photo = PhotoCredit(camera = "Leica M3", film = "Portra 400", takenAt = at(2026, 12, 26))
        val credit = credit(photo)
        assertEquals("Leica M3 dengan Portra 400", credit.fill("{kamera} dengan {film}"))
        assertEquals("26 Desember 2026", credit.fill("{tanggal}"))
        assertEquals("26.12.26 09.05", credit.fill("{angka} {jam}"))
        assertEquals("Sabtu, 26 Desember 2026", credit.fill("{hari}, {tgl} {bulan} {tahun}"))
        assertEquals("gaps close", "Leica M3 Portra 400", credit.fill("{kamera} {lensa} {film}"))
        assertEquals("Tanpa lensa lain", credit.fill("{lensa|Tanpa lensa lain}"))
        assertEquals("", credit.fill("{ngawur}"))
        assertEquals("nothing to fill in", "  apa adanya ", credit.fill("  apa adanya "))
    }

    @Test
    fun withoutAPhotoItIsToday() {
        assertEquals("2 Januari 2030", credit().fill("{tanggal}"))
        assertEquals("2 Januari 2030", credit(PhotoCredit()).fill("{tanggal}"))
        assertNull(credit().of(InfoField.CAMERA))
    }
}
