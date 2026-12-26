package com.retrocam.app.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GalleryAccessPolicyTest {

    @Test
    fun `each Android version asks only for the permissions it knows`() {
        assertEquals(listOf(GalleryAccessPolicy.READ_EXTERNAL_STORAGE), GalleryAccessPolicy.requiredPermissions(26))
        assertEquals(listOf(GalleryAccessPolicy.READ_EXTERNAL_STORAGE), GalleryAccessPolicy.requiredPermissions(32))
        assertEquals(listOf(GalleryAccessPolicy.READ_MEDIA_IMAGES, GalleryAccessPolicy.READ_MEDIA_VIDEO), GalleryAccessPolicy.requiredPermissions(33))
        assertEquals(
            listOf(GalleryAccessPolicy.READ_MEDIA_IMAGES, GalleryAccessPolicy.READ_MEDIA_VIDEO, GalleryAccessPolicy.READ_MEDIA_VISUAL_USER_SELECTED),
            GalleryAccessPolicy.requiredPermissions(35),
        )
    }

    @Test
    fun `access level follows the granted permissions`() {
        assertEquals(GalleryAccess.OWN_FILES_ONLY, GalleryAccessPolicy.resolve(35) { false })
        assertEquals(GalleryAccess.FULL, GalleryAccessPolicy.resolve(35) { true })
        assertEquals(
            GalleryAccess.SELECTED_ONLY,
            GalleryAccessPolicy.resolve(35) { it == GalleryAccessPolicy.READ_MEDIA_VISUAL_USER_SELECTED },
        )
        // Versions before 0.14 only asked for photos, so older videos are still missing.
        assertEquals(GalleryAccess.OWN_FILES_ONLY, GalleryAccessPolicy.resolve(33) { it == GalleryAccessPolicy.READ_MEDIA_IMAGES })
        // The legacy permission no longer grants anything from Android 13 on.
        assertEquals(
            GalleryAccess.OWN_FILES_ONLY,
            GalleryAccessPolicy.resolve(33) { it == GalleryAccessPolicy.READ_EXTERNAL_STORAGE },
        )
        assertEquals(
            GalleryAccess.FULL,
            GalleryAccessPolicy.resolve(30) { it == GalleryAccessPolicy.READ_EXTERNAL_STORAGE },
        )
    }

    @Test
    fun `every requested permission is declared in the manifest`() {
        val manifest = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml"))
            .first { it.isFile }
            .readText()
        for (sdk in 26..35) {
            for (permission in GalleryAccessPolicy.requiredPermissions(sdk)) {
                assertTrue("$permission missing for API $sdk", manifest.contains("\"$permission\""))
            }
        }
    }
}
