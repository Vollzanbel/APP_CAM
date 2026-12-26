package com.retrocam.app.effects

import android.content.res.AssetManager
import android.opengl.GLES30
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.HexColorParser
import com.retrocam.app.recipe.RgbColor
import com.retrocam.app.recipe.SignalSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Draws a look, in the same way for the live picture, a video and a photo. Most looks are one step. Some need a soft
 * copy of the picture first, the light around its lamps, or a canvas of few points that is enlarged in the end.
 * Belongs to one GL context; [camera] tells whether the pictures come from the camera or are ordinary ones.
 */
internal class LookPainter(private val assets: AssetManager, private val camera: Boolean) {

    /** A picture and what is to become of it. */
    class Job(
        val picture: Int,
        /** Leads from the upright, cropped picture to the texture. */
        val matrix: FloatArray,
        /** Points the picture itself has along its short side. */
        val finest: Int,
        /** Size of the finished picture as a whole, also when it is drawn in parts. */
        val width: Int,
        val height: Int,
        val recipe: FinalRecipe,
        val frame: FrameRenderParams,
        /** The colours of [recipe], for looks that need a table. */
        val table: GradeTexture? = null,
        val help: PreviewAssist = PreviewAssist.OFF,
    ) {
        val aspect: Float get() = width.toFloat() / height

        /** Whoever wants to judge focus and light needs every point, so the help lines go without the canvas. */
        val signal: SignalSpec? get() = recipe.signal?.takeIf { help == PreviewAssist.OFF }
    }

    private val main = ShaderProgram(assets, MAIN, camera)
    private var softReader: ShaderProgram? = null
    private var softBlur: ShaderProgram? = null
    private var lampReader: ShaderProgram? = null
    private var lampLight: ShaderProgram? = null
    private var signalSteps: ShaderProgram? = null
    private val canvases = Canvases()

    private val vertexArray = IntArray(1)
    private val vertexBuffer = IntArray(1)

    private var soft: DrawnTexture? = null
    private var glow: DrawnTexture? = null
    private var points: DrawnTexture? = null
    private var plan: CanvasPlan? = null

    init {
        // Two triangles over everything: place, and part of the picture.
        val corners = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f,
        )
        val buffer = ByteBuffer.allocateDirect(corners.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(corners)
            position(0)
        }
        GLES30.glGenVertexArrays(1, vertexArray, 0)
        GLES30.glGenBuffers(1, vertexBuffer, 0)
        GLES30.glBindVertexArray(vertexArray[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vertexBuffer[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, corners.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindVertexArray(0)
    }

    /**
     * Everything that has to be there before [draw]. Afterwards the default framebuffer is bound. With [samePicture] the
     * picture is the one of the last time, and only its look has changed.
     */
    fun prepare(job: Job, samePicture: Boolean = false) {
        val trick = job.recipe.trick
        if (job.recipe.needsSoftCopy && !(samePicture && soft?.isGone == false)) soft = softCopy(job)
        glow = if (trick.glows) shine(job) else null
        val signal = job.signal
        plan = signal?.let { CanvasPlan.of(it, job.aspect, job.finest) }
        points = null
        if (signal != null) points = fewPoints(job, signal, plan!!)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    /** Draws [part] of the finished picture into what is bound: left, top, width and height from 0 to 1. A window counts its rows from the bottom. */
    fun draw(job: Job, part: FloatArray = ShaderProgram.WHOLE, bottomUp: Boolean = false) {
        val signal = job.signal
        val few = points
        val plan = plan
        if (signal == null || few == null || plan == null) {
            paint(job, null, part, bottomUp)
        } else {
            val program = signalProgram()
            program.use(few.id)
            program.part(part, bottomUp)
            program.signal(signal, plan, CanvasPlan.ENLARGE, job.frame, job.width, job.height)
            fill()
        }
    }

    fun release() {
        listOfNotNull(main, softReader, softBlur, lampReader, lampLight, signalSteps).distinct().forEach(ShaderProgram::delete)
        canvases.release()
        GLES30.glDeleteBuffers(1, vertexBuffer, 0)
        GLES30.glDeleteVertexArrays(1, vertexArray, 0)
    }

    private fun paint(job: Job, canvas: CanvasPlan?, part: FloatArray, bottomUp: Boolean) {
        main.use(job.picture)
        main.part(part, bottomUp)
        main.matrix(job.matrix)
        // Samplers of different kinds may never share a unit, also when nothing is read from them.
        main.whole("uGradeCube", GradeTexture.UNIT)
        main.whole("uSoftMap", SOFT)
        main.whole("uGlowMap", GLOW)
        main.look(job.recipe, job.frame, job.aspect, job.table?.steps ?: 0, job.help, canvas)
        job.table?.bind()
        if (job.recipe.needsSoftCopy) soft?.bind(SOFT)
        glow?.bind(GLOW)
        fill()
    }

    private fun fill() {
        GLES30.glBindVertexArray(vertexArray[0])
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
    }

    /** A tiny, very soft copy of the picture. */
    private fun softCopy(job: Job): DrawnTexture {
        val read = softReader ?: ShaderProgram(assets, SOFT_MAP, camera).also { softReader = it }
        val blur = softBlur ?: (if (camera) ShaderProgram(assets, SOFT_MAP, camera = false) else read).also { softBlur = it }
        val (width, height) = GlowPlan.size(SOFT_SIDE, job.aspect)
        val first = canvases.get("soft", width, height)
        val second = canvases.get("soft along", width, height)
        first.open()
        read.use(job.picture)
        read.matrix(job.matrix)
        read.pair("uCell", 1f / width, 1f / height)
        read.pair("uBlurStep", 0f, 0f)
        fill()
        second.open()
        blur.use(first.id)
        blur.pair("uBlurStep", 1f / width, 0f)
        fill()
        first.open()
        blur.use(second.id)
        blur.pair("uBlurStep", 0f, 1f / height)
        fill()
        return first
    }

    /** Stars and haze around the lamps of the picture. */
    private fun shine(job: Job): DrawnTexture {
        val read = lampReader ?: ShaderProgram(assets, LAMPS, camera).also { lampReader = it }
        val light = lampLight ?: (if (camera) ShaderProgram(assets, LAMPS, camera = false) else read).also { lampLight = it }
        val (width, height) = GlowPlan.size(GlowPlan.LAMPS, job.aspect)
        val (wideWidth, wideHeight) = GlowPlan.size(GlowPlan.WIDE, job.aspect)
        val lamps = canvases.get("lamps", width, height)
        val wide = canvases.get("lamps wide", wideWidth, wideHeight)
        val along = canvases.get("lamps along", wideWidth, wideHeight)
        val result = canvases.get("light", width, height)

        fun step(program: ShaderProgram, stage: Int, from: Int, into: DrawnTexture, x: Float = 0f, y: Float = 0f) {
            into.open()
            program.use(from)
            program.whole("uWideMap", WIDE)
            program.whole("uStage", stage)
            program.pair("uStep", x, y)
        }
        step(read, READ, job.picture, lamps)
        read.matrix(job.matrix)
        read.pair("uCell", 1f / width, 1f / height)
        fill()
        // A picture must not be in reach of the shader while it is drawn, and the last look left it there.
        lamps.bind(WIDE)
        step(light, BLUR, lamps.id, along, x = 1f / wideWidth)
        fill()
        step(light, BLUR, along.id, wide, y = 1f / wideHeight)
        fill()
        wide.bind(WIDE)
        step(light, SHINE, lamps.id, result)
        val trick = job.recipe.trick
        light.number("uImageAspect", job.aspect)
        light.whole("uRays", if (trick.rayStrength > 0f) trick.rays else 0)
        light.whole("uTaps", GlowPlan.taps(trick.rayLength))
        light.number("uRayStrength", trick.rayStrength)
        light.number("uRayLength", trick.rayLength)
        light.number("uRayAngle", GlowPlan.angle(trick.rayAngle))
        val colour = HexColorParser.parseOrDefault(trick.rayColor, RgbColor(1f, 1f, 1f))
        light.triple("uRayColor", colour.r, colour.g, colour.b)
        light.number("uMist", trick.mist)
        fill()
        return result
    }

    /** The look on its canvas, with everything that happens there. */
    private fun fewPoints(job: Job, signal: SignalSpec, plan: CanvasPlan): DrawnTexture {
        var from = canvases.get("points", plan.width, plan.height)
        from.open()
        paint(job, plan, ShaderProgram.WHOLE, bottomUp = false)
        if (plan.stages.isEmpty()) return from
        var into = canvases.get("points again", plan.width, plan.height)
        val program = signalProgram()
        for (stage in plan.stages) {
            into.open()
            program.use(from.id)
            program.signal(signal, plan, stage, job.frame, job.width, job.height)
            fill()
            from = into.also { into = from }
        }
        return from
    }

    private fun signalProgram() = signalSteps ?: ShaderProgram(assets, SIGNAL, camera = false).also { signalSteps = it }

    private companion object {
        const val MAIN = "retro_pipeline.frag"
        const val SOFT_MAP = "soft_map.frag"
        const val LAMPS = "glow.frag"
        const val SIGNAL = "signal.frag"

        /** Places on the graphics chip; 0 is the picture and [GradeTexture.UNIT] the colour table. */
        const val SOFT = 2
        const val GLOW = 3
        const val WIDE = 4
        const val SOFT_SIDE = 144

        const val READ = 0
        const val BLUR = 1
        const val SHINE = 2
    }
}
