package com.retrocam.app.template

import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.recipe.CameraNames
import com.retrocam.app.recipe.LookIds
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.comboOf
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** What is known about one photo on a layout. Null for what is not known. */
data class PhotoCredit(
    val camera: String? = null,
    val lens: String? = null,
    val film: String? = null,
    val combo: String? = null,
    /** Such as "1/125, f/1.8, ISO 200, 24 mm". */
    val exposure: String? = null,
    /** Milliseconds since 1970; 0 when nobody knows. */
    val takenAt: Long = 0L,
    /** The equipment itself, for its pictures. */
    val look: LookIds? = null,
) {
    companion object {
        // The lens a camera comes with and no film at all are nothing to write about.
        private const val OWN_LENS = "lens_bawaan"
        private const val NO_FILM = "film_netral"

        fun of(
            catalog: RecipeCatalog,
            look: LookIds,
            shot: ShotInfo = ShotInfo(),
            takenAt: Long = 0L,
            combo: String? = catalog.comboOf(look)?.displayName,
        ) = PhotoCredit(
            camera = catalog.cameras.firstOrNull { it.id == look.camera }?.let(CameraNames::short),
            lens = catalog.lenses.firstOrNull { it.id == look.lens && it.id != OWN_LENS }?.displayName,
            film = catalog.films.firstOrNull { it.id == look.film && it.id != NO_FILM }?.displayName,
            combo = combo,
            exposure = shot.describe().ifEmpty { null },
            takenAt = takenAt,
            look = look,
        )
    }
}

/** What the photos of a layout tell together, and the words that are made of it. [now] is the date for a layout without photos. */
class LayoutCredit(
    val photos: List<PhotoCredit>,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> LocalDateTime = { LocalDateTime.now(zone) },
) {

    private val times: List<LocalDateTime> = photos.filter { it.takenAt > 0L }.map { LocalDateTime.ofInstant(Instant.ofEpochMilli(it.takenAt), zone) }.sorted()

    fun of(field: InfoField): String? = when (field) {
        InfoField.CAMERA -> together("kamera") { it.camera }
        InfoField.LENS -> together("lensa") { it.lens }
        InfoField.FILM -> together("film") { it.film }
        InfoField.COMBO -> together("paket") { it.combo }
        // The numbers of several photos would only confuse.
        InfoField.EXPOSURE -> photos.map { it.exposure }.distinct().singleOrNull()
        InfoField.DATE -> days()
    }

    private fun together(kind: String, name: (PhotoCredit) -> String?): String? {
        val names = photos.mapNotNull(name).distinct()
        return when (names.size) {
            0 -> null
            1 -> names.single()
            2 -> names.joinToString(" + ")
            else -> "${names.size} $kind"
        }
    }

    /** "26 Des 2026", or "24-26 Des 2026" for photos of several days. */
    private fun days(): String? {
        val first = times.firstOrNull() ?: return null
        val last = times.last()
        fun short(day: LocalDateTime) = "${day.dayOfMonth} ${MONTHS[day.monthValue - 1].take(3)}"
        val end = "${short(last)} ${last.year}"
        return when {
            first.toLocalDate() == last.toLocalDate() -> end
            first.year != last.year -> "${short(first)} ${first.year} - $end"
            first.month != last.month -> "${short(first)} - $end"
            else -> "${first.dayOfMonth}-$end"
        }
    }

    /**
     * Fills in everything in braces, such as "{kamera}" or "{tanggal}". What is not known falls away, or becomes
     * what stands behind the bar: "{film|Tanpa film}".
     */
    fun fill(text: String): String {
        if ('{' !in text) return text
        return PLACE.replace(text) { found -> word(found.groupValues[1]) ?: found.groupValues[2] }.replace(GAPS, " ").trim()
    }

    private fun word(name: String): String? {
        fun time() = times.lastOrNull() ?: now()
        return when (name) {
            "kamera" -> of(InfoField.CAMERA)
            "lensa" -> of(InfoField.LENS)
            "film" -> of(InfoField.FILM)
            "paket" -> of(InfoField.COMBO)
            "paparan" -> of(InfoField.EXPOSURE)
            "tanggal" -> time().let { "${it.dayOfMonth} ${MONTHS[it.monthValue - 1]} ${it.year}" }
            "angka" -> time().let { "%02d.%02d.%02d".format(it.dayOfMonth, it.monthValue, it.year % 100) }
            "hari" -> DAYS.getValue(time().dayOfWeek)
            "tgl" -> time().dayOfMonth.toString()
            "bulan" -> MONTHS[time().monthValue - 1]
            "tahun" -> time().year.toString()
            "jam" -> time().let { "%02d.%02d".format(it.hour, it.minute) }
            else -> null
        }
    }

    companion object {
        private val PLACE = Regex("\\{([a-z]+)(?:\\|([^}]*))?\\}")
        private val GAPS = Regex(" {2,}")

        private val MONTHS = listOf("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember")
        private val DAYS = mapOf(
            DayOfWeek.MONDAY to "Senin",
            DayOfWeek.TUESDAY to "Selasa",
            DayOfWeek.WEDNESDAY to "Rabu",
            DayOfWeek.THURSDAY to "Kamis",
            DayOfWeek.FRIDAY to "Jumat",
            DayOfWeek.SATURDAY to "Sabtu",
            DayOfWeek.SUNDAY to "Minggu",
        )
    }
}
