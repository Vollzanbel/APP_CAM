package com.retrocam.app.storage

import com.retrocam.app.storage.SampledDecoder.PictureSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SampledDecoderTest {

    @Test
    fun readablePhoto_isDecodedAtTheFittingScale() {
        assertEquals("1/2", SampledDecoder.decode(1600, { PictureSize(4080, 3060) }) { "1/$it" })
        assertEquals("1/1", SampledDecoder.decode(4000, { PictureSize(4080, 3060) }) { "1/$it" })
        assertEquals("1/4", SampledDecoder.decode(600, { PictureSize(3000, 4000) }) { "1/$it" })
        assertEquals("a small one stays as it is", "1/1", SampledDecoder.decode(360, { PictureSize(300, 200) }) { "1/$it" })
    }

    @Test
    fun unreadablePhoto_isNeverDecoded() {
        var decoded = false
        assertNull(SampledDecoder.decode(1600, { null }) { decoded = true; it })
        assertNull(SampledDecoder.decode(1600, { PictureSize(-1, -1) }) { decoded = true; it })
        assertFalse(decoded)
    }

    /** A size-only decode returns null for every photo; treating that as failure made all photos unopenable. */
    @Test
    fun sizeOnlyDecode_isNeverUsedAsASuccessCheck() {
        val main = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val sources = main.walkTopDown().filter { it.extension == "kt" }.map { it.name to it.readText() }.toList()
        assertTrue(sources.any { (_, code) -> "inJustDecodeBounds" in code })
        val misuse = Regex("""decodeStream\([^)]*bounds\)\s*\}\s*\?:""")
        assertEquals(emptyList<String>(), sources.filter { (_, code) -> misuse.containsMatchIn(code) }.map { it.first })
    }
}
