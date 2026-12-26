package com.retrocam.app.recipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PictureShapeTest {

    @Test
    fun readsWidthBeforeHeight() {
        assertEquals(1.5f, PictureShape.parse("3:2")!!, 1e-6f)
        assertEquals(0.75f, PictureShape.parse(" 3 : 4 ")!!, 1e-6f)
        assertEquals(19f / 7f, PictureShape.parse("19:7")!!, 1e-6f)
    }

    @Test
    fun refusesWhatIsNoPicture() {
        for (text in listOf("", "4", "a:b", "4:a:3", "4:3:2", "0:3", "-4:3", "9:1", "22:20")) assertNull(text, PictureShape.parse(text))
        assertEquals("7:6", PictureShape.orUsual("7:6"))
        assertEquals("4:3", PictureShape.orUsual("9:1"))
    }
}
