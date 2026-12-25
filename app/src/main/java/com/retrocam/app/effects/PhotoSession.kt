package com.retrocam.app.effects

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.GLUtils
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.recipe.FinalRecipe
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * One photo that waits on the graphics chip and can be given one look after the other, without reading it
 * again every time. Any thread may use it, but only one at a time: the chip is claimed for a single call
 * and let go of at its end.
 */
class PhotoSession internal constructor(
    private val assets: AssetManager,
    private val colourTables: (String) -> CubeLut?,
    source: Bitmap,
    rotationDegrees: Int,
    mirrorHorizontal: Boolean,
    viewportWidth: Int,
    viewportHeight: Int,
) : AutoCloseable {

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var program = 0
    private var partLocation = -1
    private var matrixLocation = -1
    private var inputLocation = -1
    private lateinit var uniforms: EffectUniforms

    private val photo = IntArray(1)
    private val target = IntArray(1)
    private val framebuffer = IntArray(1)
    private val vertexArray = IntArray(1)
    private val vertexBuffer = IntArray(1)
    private val table = GradeTexture()
    private val softMap = SoftMap(assets, externalSource = false)

    private var largest = 0
    private var softMapReady = false
    private lateinit var texMatrix: FloatArray

    /** Size of every finished picture. */
    var width = 0
        private set
    var height = 0
        private set

    init {
        try {
            openChip()
            claimed {
                setUp(source, rotationDegrees, mirrorHorizontal, viewportWidth, viewportHeight)
                buildProgram()
                buildQuad()
            }
        } catch (t: Throwable) {
            close()
            throw t
        }
    }

    /**
     * The photo with the look of [recipe]. A [draft] uses the coarser colour table of the live preview, quick
     * enough to follow a finger. [dateYmd] is the date for the date stamp as yymmdd; null stamps today.
     */
    fun render(
        recipe: FinalRecipe,
        grainSeed: Float = FrameRenderParams.DEFAULT_PHOTO_GRAIN_SEED,
        dateYmd: Int? = null,
        draft: Boolean = false,
    ): Bitmap {
        val steps = if (draft) GradeColours.SCREEN_STEPS else GradeColours.PHOTO_STEPS
        val graded = !recipe.grade.isNeutral
        val colours = recipe.colours()
        // Worked out before the graphics chip is claimed.
        val values = if (!graded || table.holds(colours) && table.steps == steps) null else GradeColours(recipe, recipe.grade.lut?.let(colourTables)).bake(steps)
        return claimed {
            if (values != null) table.fill(colours, values, steps)
            if (graded) table.bind()
            if (recipe.clarity != 0f) {
                // The map belongs to the photo, not to the look.
                if (!softMapReady) softMap.update(photo[0], texMatrix, width.toFloat() / height, vertexArray[0])
                softMapReady = true
                softMap.bind()
            }
            draw(recipe, FrameRenderParams.forPhoto(grainSeed, dateYmd), if (graded) steps else 0)
        }
    }

    /** Small tiles keep each call to the chip short, and photos larger than its limit possible. */
    private fun draw(recipe: FinalRecipe, frame: FrameRenderParams, gradeSteps: Int): Bitmap {
        val most = minOf(largest, MAX_TILE)
        if (width <= most && height <= most) return tile(recipe, frame, gradeSteps, 0, 0, width, height)
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        for (top in 0 until height step most) {
            for (left in 0 until width step most) {
                val part = tile(recipe, frame, gradeSteps, left, top, minOf(most, width - left), minOf(most, height - top))
                canvas.drawBitmap(part, left.toFloat(), top.toFloat(), null)
                part.recycle()
            }
        }
        return picture
    }

    private fun tile(recipe: FinalRecipe, frame: FrameRenderParams, gradeSteps: Int, left: Int, top: Int, tileWidth: Int, tileHeight: Int): Bitmap {
        forgetErrors()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, target[0])
        smooth()
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, tileWidth, tileHeight, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null as Buffer?,
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffer[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, target[0], 0)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        check(status == GLES30.GL_FRAMEBUFFER_COMPLETE) { "Offscreen framebuffer incomplete: 0x${status.toString(16)}" }

        GLES30.glViewport(0, 0, tileWidth, tileHeight)
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(program)
        if (partLocation >= 0) {
            GLES30.glUniform4f(partLocation, left.toFloat() / width, top.toFloat() / height, tileWidth.toFloat() / width, tileHeight.toFloat() / height)
        }
        GLES30.glUniformMatrix4fv(matrixLocation, 1, false, texMatrix, 0)
        uniforms.apply(recipe, frame, width.toFloat() / height, gradeSteps)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photo[0])
        GLES30.glUniform1i(inputLocation, 0)
        GLES30.glBindVertexArray(vertexArray[0])
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
        GLES30.glFinish()

        val pixels = ByteBuffer.allocateDirect(tileWidth * tileHeight * 4).order(ByteOrder.nativeOrder())
        GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
        GLES30.glReadPixels(0, 0, tileWidth, tileHeight, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
        pixels.rewind()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        expectNoError()
        return Bitmap.createBitmap(tileWidth, tileHeight, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }
    }

    private fun setUp(source: Bitmap, rotationDegrees: Int, mirrorHorizontal: Boolean, viewportWidth: Int, viewportHeight: Int) {
        val limit = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_MAX_TEXTURE_SIZE, limit, 0)
        largest = limit[0].coerceAtLeast(2048)

        var safe = source
        if (safe.config != Bitmap.Config.ARGB_8888) {
            safe = checkNotNull(source.copy(Bitmap.Config.ARGB_8888, false)) { "Copying the photo to ARGB_8888 failed" }
        }
        // Some sensors make photos larger than a texture may be.
        val scale = largest.toFloat() / maxOf(safe.width, safe.height)
        if (scale < 1f) {
            val smaller = Bitmap.createScaledBitmap(safe, (safe.width * scale).toInt().coerceAtLeast(1), (safe.height * scale).toInt().coerceAtLeast(1), true)
            if (safe !== source) safe.recycle()
            safe = smaller
        }
        val upright = FrameTransform.uprightDimensions(safe.width, safe.height, rotationDegrees)
        val output = FrameTransform.computeCroppedOutputDimensions(
            uprightWidth = upright.width,
            uprightHeight = upright.height,
            targetWidth = viewportWidth,
            targetHeight = viewportHeight,
        )
        width = output.width
        height = output.height
        texMatrix = FrameTransform.buildPhotoTexMatrix(
            sourceWidth = safe.width,
            sourceHeight = safe.height,
            rotationDegrees = rotationDegrees,
            mirrorHorizontal = mirrorHorizontal,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        )

        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glGenTextures(1, photo, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photo[0])
        smooth()
        forgetErrors()
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, safe, 0)
        if (safe !== source) safe.recycle()
        // Otherwise a photo that did not arrive on the chip would be saved as a black picture.
        expectNoError()
        GLES30.glGenTextures(1, target, 0)
        GLES30.glGenFramebuffers(1, framebuffer, 0)
    }

    /** The chip keeps old complaints until somebody asks; a lost chip complains forever. */
    private fun forgetErrors() = repeat(8) { if (GLES30.glGetError() == GLES30.GL_NO_ERROR) return }

    private fun expectNoError() {
        val problem = GLES30.glGetError()
        check(problem == GLES30.GL_NO_ERROR) { "Chip grafis HP gagal mengolah foto (0x${problem.toString(16)})" }
    }

    private fun smooth() {
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    private fun buildProgram() {
        val vertex = ShaderLoader.loadAssetText(assets, "shaders/retro_pipeline.vert")
        val fragment = ShaderLoader.buildFragmentSource(ShaderLoader.loadAssetText(assets, "shaders/retro_pipeline.frag"), useExternalOes = false)
        program = ShaderLoader.compileProgram(vertex, fragment)
        partLocation = GLES30.glGetUniformLocation(program, "uImageUvRect")
        matrixLocation = GLES30.glGetUniformLocation(program, "uTexMatrix")
        inputLocation = GLES30.glGetUniformLocation(program, "uInputTexture")
        uniforms = EffectUniforms.lookup(program)
    }

    private fun buildQuad() {
        // The first row of the framebuffer (y = -1) becomes the first row of the bitmap, so v runs from top to bottom.
        val vertices = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f,
        )
        val buffer = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(vertices)
            position(0)
        }
        GLES30.glGenVertexArrays(1, vertexArray, 0)
        GLES30.glGenBuffers(1, vertexBuffer, 0)
        GLES30.glBindVertexArray(vertexArray[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vertexBuffer[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindVertexArray(0)
    }

    // ---- The graphics chip

    private fun openChip() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "eglGetDisplay failed" }
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
            display = EGL14.EGL_NO_DISPLAY
            error("eglInitialize failed")
        }
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        check(EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, IntArray(1), 0)) { "eglChooseConfig failed" }
        val config = configs[0] ?: error("No matching EGLConfig for offscreen GLES 3.0")
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        check(context != EGL14.EGL_NO_CONTEXT) { "eglCreateContext failed" }
        surface = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        check(surface != EGL14.EGL_NO_SURFACE) { "eglCreatePbufferSurface failed" }
    }

    private inline fun <T> claimed(work: () -> T): T {
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent failed" }
        try {
            return work()
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        }
    }

    override fun close() {
        if (display == EGL14.EGL_NO_DISPLAY) return
        if (surface != EGL14.EGL_NO_SURFACE && context != EGL14.EGL_NO_CONTEXT && EGL14.eglMakeCurrent(display, surface, surface, context)) {
            GLES30.glDeleteFramebuffers(1, framebuffer, 0)
            GLES30.glDeleteTextures(1, target, 0)
            GLES30.glDeleteTextures(1, photo, 0)
            GLES30.glDeleteBuffers(1, vertexBuffer, 0)
            GLES30.glDeleteVertexArrays(1, vertexArray, 0)
            table.release()
            softMap.release()
            if (program != 0) GLES30.glDeleteProgram(program)
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        }
        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        EGL14.eglTerminate(display)
        display = EGL14.EGL_NO_DISPLAY
        context = EGL14.EGL_NO_CONTEXT
        surface = EGL14.EGL_NO_SURFACE
    }

    private companion object {
        const val MAX_TILE = 2048
    }
}
