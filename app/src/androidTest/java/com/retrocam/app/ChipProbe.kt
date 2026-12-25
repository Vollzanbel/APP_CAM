package com.retrocam.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.GLUtils
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.EffectUniforms
import com.retrocam.app.effects.FrameRenderParams
import com.retrocam.app.effects.ShaderLoader
import com.retrocam.app.recipe.FinalRecipe
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Finds the step at which a photo gets lost on this graphics chip. */
class ChipProbe(private val context: Context, private val say: (String) -> Unit) {

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var chip: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var quad = 0
    private val w = 640
    private val h = 480
    private val identity = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

    fun run() {
        open()
        claimed {
            say("chip ${GLES30.glGetString(GLES30.GL_RENDERER)} | ${GLES30.glGetString(GLES30.GL_VERSION)}")
            quad = quad()
        }
        val painted = painted()

        val uploads = listOf<Pair<String, () -> Int>>(
            "GLUtils" to { texture().also { GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, painted, 0) } },
            "GLUtils RGBA8" to { texture().also { GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, painted, 0) } },
            "buffer" to { texture().also { GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bytes(painted)) } },
            "storage + GLUtils" to {
                texture().also {
                    GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_RGBA8, w, h)
                    GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, painted)
                }
            },
            "GLUtils with align 1" to {
                GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
                texture().also { GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, painted, 0) }
            },
        )
        for ((name, upload) in uploads) {
            attempt("$name, read at once") { claimed { read(upload()) } }
            attempt("$name, read after letting go") {
                var id = 0
                claimed { id = upload() }
                claimed { read(id) }
            }
            attempt("$name, drawn plainly") { claimed { drawn(upload(), PLAIN) } }
            attempt("$name, drawn after letting go") {
                var id = 0
                claimed { id = upload() }
                claimed { drawn(id, PLAIN) }
            }
        }

        val upload = uploads.first().second
        val body = ShaderLoader.loadAssetText(context.assets, "shaders/retro_pipeline.frag")
        val last = "fragColor = vec4(color, sampleColor.a);"
        check(last in body)
        val ends = listOf(
            "whole" to last,
            "place" to "fragColor = vec4(vImageUv, 0.0, 1.0);",
            "mapped place" to "fragColor = vec4(mapImageUvToSource(vImageUv), 0.0, 1.0);",
            "bare photo" to "fragColor = vec4(texture(uInputTexture, vImageUv).rgb, 1.0);",
            "mapped photo" to "fragColor = vec4(texture(uInputTexture, mapImageUvToSource(vImageUv)).rgb, 1.0);",
            "softness" to "fragColor = sampleWithSoftness(vImageUv);",
            "quality" to "fragColor = vec4(float(uQualityLevel) * 0.25, uGradeCubeSize, uSoftness, 1.0);",
        )
        for ((name, end) in ends) {
            attempt("pipeline, $name") { claimed { drawn(upload(), body.replace(last, end), pipeline = true) } }
        }
        val noTables = body.replace("texture(uGradeCube, place).rgb", "place").replace("texture(uSoftMap, imgUv).r", "luma")
            .replace("uniform highp sampler3D uGradeCube;", "").replace("uniform highp sampler2D uSoftMap;", "")
        attempt("pipeline without tables") { claimed { drawn(upload(), noTables, pipeline = true) } }
        attempt("pipeline with tables bound") { claimed { val id = upload(); fillers(); drawn(id, body, pipeline = true) } }
        attempt("pipeline, let go in between") {
            var id = 0
            claimed { id = upload() }
            claimed { drawn(id, body, pipeline = true) }
        }
        attempt("PhotoSession") {
            CaptureProcessor(context).open(painted).use { it.render(FinalRecipe()) }.let { picture ->
                List(5) { Color.red(picture.getPixel((w - 1) * it / 4, h / 2)) }.toString()
            }
        }
        say("RESULT OK")
    }

    private fun attempt(name: String, what: () -> String) {
        val answer = runCatching(what).getOrElse { "${it.javaClass.simpleName}: ${it.message}" }
        say("$name: $answer")
    }

    private fun painted(): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
        val light = LinearGradient(0f, 0f, w.toFloat(), 0f, Color.BLACK, Color.WHITE, Shader.TileMode.CLAMP)
        Canvas(it).drawPaint(Paint().apply { shader = light })
    }

    private fun bytes(picture: Bitmap): Buffer = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder()).also {
        picture.copyPixelsToBuffer(it)
        it.rewind()
    }

    private fun texture(): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    /** Something in the units of the colour table and the soft map. */
    private fun fillers() {
        val ids = IntArray(2)
        GLES30.glGenTextures(2, ids, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, ids[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexImage3D(GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGBA8, 2, 2, 2, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(32))
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[1])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, 2, 2, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(16))
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    private fun frame(id: Int): Int {
        val ids = IntArray(1)
        GLES30.glGenFramebuffers(1, ids, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, ids[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, id, 0)
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "no framebuffer" }
        return ids[0]
    }

    /** Five places from left to right: red, green, and alpha of each. */
    private fun read(id: Int): String {
        frame(id)
        return pixels()
    }

    private fun pixels(): String {
        val row = ByteBuffer.allocateDirect(w * 4).order(ByteOrder.nativeOrder())
        GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
        GLES30.glReadPixels(0, h / 2, w, 1, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, row)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        val places = List(5) { (w - 1) * it / 4 * 4 }
        fun part(i: Int) = places.map { row.get(it + i).toInt() and 255 }
        return "red ${part(0)} green ${part(1)} alpha ${part(3)} error 0x${GLES30.glGetError().toString(16)}"
    }

    private fun drawn(photo: Int, body: String, pipeline: Boolean = false): String {
        val vertex = ShaderLoader.loadAssetText(context.assets, "shaders/retro_pipeline.vert")
        val program = ShaderLoader.compileProgram(vertex, ShaderLoader.buildFragmentSource(body, useExternalOes = false))
        val target = texture()
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null as Buffer?)
        frame(target)
        GLES30.glViewport(0, 0, w, h)
        GLES30.glClearColor(0f, 1f, 0f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(program)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(program, "uImageUvRect"), 0f, 0f, 1f, 1f)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uTexMatrix"), 1, false, identity, 0)
        if (pipeline) EffectUniforms.lookup(program).apply(FinalRecipe(), FrameRenderParams.forPhoto(1f, null), w.toFloat() / h, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photo)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uInputTexture"), 0)
        GLES30.glBindVertexArray(quad)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
        GLES30.glFinish()
        return pixels().also { GLES30.glDeleteProgram(program) }
    }

    private fun quad(): Int {
        val corners = floatArrayOf(-1f, -1f, 0f, 0f, 1f, -1f, 1f, 0f, -1f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
        val buffer = ByteBuffer.allocateDirect(corners.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(corners); position(0) }
        val array = IntArray(1)
        val ids = IntArray(1)
        GLES30.glGenVertexArrays(1, array, 0)
        GLES30.glGenBuffers(1, ids, 0)
        GLES30.glBindVertexArray(array[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, corners.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindVertexArray(0)
        return array[0]
    }

    private fun open() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize" }
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        check(EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, IntArray(1), 0)) { "eglChooseConfig" }
        chip = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        surface = EGL14.eglCreatePbufferSurface(display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
    }

    private fun <T> claimed(work: () -> T): T {
        check(EGL14.eglMakeCurrent(display, surface, surface, chip)) { "eglMakeCurrent" }
        try {
            return work()
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        }
    }

    private companion object {
        const val PLAIN = "precision highp float;\nin vec2 vImageUv;\nout vec4 fragColor;\nuniform sampler2D uInputTexture;\nvoid main() { fragColor = texture(uInputTexture, vImageUv); }\n"
    }
}