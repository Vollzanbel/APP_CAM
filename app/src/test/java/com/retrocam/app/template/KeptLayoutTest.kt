package com.retrocam.app.template

import com.retrocam.app.camera.ShotInfo
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.GradeSlider
import com.retrocam.app.recipe.OwnCombo
import com.retrocam.app.recipe.appCatalog
import com.retrocam.app.recipe.look
import com.retrocam.app.storage.RecipeExifMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class KeptLayoutTest {

    private val combo = appCatalog.combos.first()
    private fun look() = RecipeExifMetadata.fromSpecs(
        appCatalog.cameras.first { it.id == combo.cameraId },
        appCatalog.lenses.first { it.id == combo.lensId },
        appCatalog.films.first { it.id == combo.filmId },
    )!!

    @Test
    fun anUnfinishedLayoutComesBackAsItWas() {
        val kept = KeptLayout(
            template = "sedang_bersantai",
            photos = mapOf(
                0 to PhotoFacts("file:///a.jpg", look(), shot = ShotInfo(iso = 100, shutterNs = 5L), takenAt = 1_798_000_000_000L),
                3 to PhotoFacts("content://media/7", device = "Canon EOS 600D"),
            ),
            edits = TemplateEdits(
                slots = mapOf(1 to SlotEdit(zoom = 1.5f, shiftX = 0.1f, move = PageMove(1f, 2f, 1.1f, -4f), tone = SlotTone.SEPIA, light = 0.8f)),
                background = "#111111",
                paper = PaperKind.LINEN,
                backdrop = true,
                texts = mapOf(0 to TextEdit("sedang bersantai\nberdua", TextFont.PEN, "#C8321F", TextSide.RIGHT, PageMove(x = 4f))),
                added = listOf(TemplateText(1, 2, 3, 40, "tambahan", size = 30)),
                waiting = listOf("menunggu"),
                info = InfoEdit(shown = true, style = InfoStyle.TAPE, fields = setOf(InfoField.CAMERA, InfoField.DATE), color = "#FFFFFF"),
                format = PageFormat.SQUARE,
                lifted = listOf(1, 0),
                seam = SeamStyle.LINE,
                seamShift = 12.5f,
            ),
        )
        assertEquals(kept, KeptLayout.decode(kept.encode()))
    }

    @Test
    fun aLayoutOfTheUserIsKeptAsAWhole() {
        val own = OwnLayouts.from(Layouts.all.first(), TemplateEdits(background = "#1C2A44", format = PageFormat.STORY), "Malam", "own_1").template
        val kept = KeptLayout(own.id, own = own)
        assertEquals(own, KeptLayout.decode(kept.encode())?.own)
        assertNull("one of the app is found by its id", KeptLayout.decode("{\"template\":\"a\"}")!!.own)
    }

    @Test
    fun whatCannotBeReadStartsANewLayout() {
        for (text in listOf(null, "", "{", "[]", "{\"template\":5,\"edits\":7}")) assertNull(KeptLayout.decode(text))
        assertNull("written by a newer version", KeptLayout.decode("{\"template\":\"a\",\"version\":99}"))
        assertNotNull("something new in it does no harm", KeptLayout.decode("{\"template\":\"a\",\"later\":true}"))
    }

    @Test
    fun aPhotoOfTheAppNamesItsEquipment() {
        val credit = PhotoFacts("a", look()).credit(appCatalog)
        assertEquals(combo.displayName, credit.combo)
        assertNotNull(credit.camera)
        val graded = PhotoFacts("a", look().copy(grade = GradeSlider.entries.first().write(ColorGrade.NEUTRAL, 0.5f))).credit(appCatalog)
        assertNull("with own colours it is no longer the package", graded.combo)
        assertEquals(credit.camera, graded.camera)
    }

    @Test
    fun aPackageOfTheUserIsNamedToo() {
        val own = listOf(OwnCombo("Sore di teras", combo.look), OwnCombo("Lain", appCatalog.combos.last().look))
        assertEquals("Sore di teras", PhotoFacts("a", look()).credit(appCatalog, own).combo)
        assertEquals(combo.displayName, PhotoFacts("a", look()).credit(appCatalog, own.drop(1)).combo)
    }

    @Test
    fun aPhotoMadeElsewhereNamesTheCameraOfItsFile() {
        val credit = PhotoFacts("a", device = "Canon EOS 600D", shot = ShotInfo(iso = 400), takenAt = 9L).credit(appCatalog)
        assertEquals(PhotoCredit(camera = "Canon EOS 600D", exposure = "ISO 400", takenAt = 9L), credit)
    }
}
