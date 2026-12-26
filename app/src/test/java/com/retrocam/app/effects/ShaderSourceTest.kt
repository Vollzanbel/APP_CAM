package com.retrocam.app.effects

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShaderSourceTest {

    /** These read the camera itself; signal.frag only ever gets a picture that was drawn before. */
    private val bodies = listOf("retro_pipeline.frag", "soft_map.frag", "glow.frag").map(::shader)

    @Test
    fun `the version for photos never mentions the sampler of the camera`() {
        for (body in bodies + shader("signal.frag")) {
            val source = ShaderLoader.buildFragmentSource(body, useExternalOes = false)
            assertTrue(source.startsWith("#version 300 es\n"))
            assertFalse("samplerExternalOES" in source)
            assertEquals(1, Regex("uniform (highp )?sampler2D uInputTexture;").findAll(source).count())
        }
    }

    @Test
    fun `the version for the live camera reads the camera and nothing else`() {
        for (body in bodies) {
            val source = ShaderLoader.buildFragmentSource(body, useExternalOes = true)
            assertTrue(source.startsWith("#version 300 es\n#extension GL_OES_EGL_image_external_essl3 : require\n"))
            assertEquals(2, source.split("uniform samplerExternalOES uInputTexture;").size)
            assertFalse("uniform sampler2D uInputTexture;" in source)
        }
    }

    private fun shader(name: String) = File("src/main/assets/shaders/$name").readText()
}
