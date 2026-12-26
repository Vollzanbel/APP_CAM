package com.retrocam.app.effects

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Surface
import androidx.camera.core.SurfaceRequest
import com.retrocam.app.camera.FrameTransform
import com.retrocam.app.recipe.FinalRecipe
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Single OpenGL ES 3.0 live effect engine.
 * Knows only about FinalRecipe, FrameRenderParams, and output Surfaces — never JSON,
 * camera names, or Compose UI. Renders a single input texture frame into the screen and, while
 * a video is recorded, into its [FilmGate] as well.
 */
class EffectEngine(context: Context, private val colourTables: (String) -> CubeLut? = { null }) {

    /** A look somebody asked for; a higher [number] is newer. */
    private class Wish(val number: Int, val recipe: FinalRecipe)

    private data class OutputSurfaceTarget(
        val id: String,
        val eglSurface: EGLSurface,
        var width: Int,
        var height: Int,
        val quality: RenderQuality,
        val gate: FilmGate? = null,
    )

    /** GL side of one [PreviewStream]. [closed] once the camera has let go of its surface. */
    private class CameraTexture(val textureId: Int, val texture: SurfaceTexture, var closed: Boolean = false)

    private val assets = context.applicationContext.assets
    private val powerManager = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val glThread = HandlerThread("EffectEngineGL").apply { start() }
    private val glHandler = Handler(glThread.looper)

    private val perfController = PreviewPerformanceController()
    private var cachedThermalLevel: ThermalLevel = ThermalLevel.NORMAL

    @Volatile
    private var latestPerfSnapshot: PreviewPerfSnapshot = PreviewPerfSnapshot()

    @Volatile
    private var released = false

    /** The camera may let go of its surface after [release]; the GL thread is gone then, so that runs directly. */
    private val glExecutor = Executor { command -> if (released) command.run() else glHandler.post(command) }

    /** The look asked for last. */
    @Volatile
    private var newest = Wish(0, FinalRecipe())
    private val wishes = AtomicInteger()

    /** The look on screen, only touched by the GL thread. Follows [newest] as soon as its colours are worked out. */
    private var shownWish = newest
    private val currentRecipe: FinalRecipe get() = shownWish.recipe
    private val baker = Executors.newSingleThreadExecutor { work -> Thread(work, "GradeBaker") }
    private val screenTable = GradeTexture()
    private val copyTable = GradeTexture()

    @Volatile
    private var assist = PreviewAssist.OFF

    @Volatile
    private var grainSeedOverride: Float? = null

    /** What the date stamp shows, for pictures that were taken before; null stands for this moment. */
    @Volatile
    var stamped: StampTime? = null

    @Volatile
    private var viewportWidth: Int = 1080

    @Volatile
    private var viewportHeight: Int = 1440

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private val outputTargets = linkedMapOf<String, OutputSurfaceTarget>()

    /** Null until the graphics chip is ready. */
    private var painter: LookPainter? = null

    /** What the film has seen before, for photos of several exposures. */
    private var earlier: List<Pair<Bitmap, LoadedTexture>> = emptyList()
    private var mix = ExposureMix.EVEN
    private val layers = Canvases()
    private var exposures: ExposurePainter? = null

    /** Draws looks for pictures that do not come from the camera directly. */
    private var picturePainter: LookPainter? = null

    private val streams = PreviewStreams()
    private val cameraTextures = mutableMapOf<Int, CameraTexture>()

    /** The surfaces of [openSource]. */
    private val sources = HashMap<Surface, CameraTexture>()
    private val stMatrix = FrameTransform.identity()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Called on the main thread when the first frame of a newly opened camera is on screen. */
    @Volatile
    var onCameraShown: (() -> Unit)? = null

    /**
     * The screen shows no more pictures than this in a second, and 0 stands for all of them. A camera that takes hundreds
     * for a slow motion would otherwise keep the graphics chip busy with pictures nobody can tell apart.
     */
    @Volatile
    var mostOnScreen = 0
    private var lastDrawn = 0L

    private var frameCounter: Int = 0
    private var filmWatch: FrameWatch? = null
    private val startTimeNanos: Long = System.nanoTime()

    init {
        glHandler.post { initGl() }
    }

    /**
     * Shows [recipe]. Colours worked on by hand need a table first; it is made beside the drawing, so the
     * picture keeps running with the previous look and always jumps to the newest one. With [atOnce] the drawing
     * waits for the table, so that every picture from now on has this look.
     */
    fun setRecipe(recipe: FinalRecipe, atOnce: Boolean = false) {
        if (released) return
        val wish = Wish(wishes.incrementAndGet(), recipe)
        newest = wish
        if (!recipe.needsTable || atOnce) {
            glHandler.post { show(wish, if (recipe.needsTable) bake(recipe) else null) }
        } else {
            baker.execute {
                if (newest !== wish || released) return@execute
                val values = runCatching { bake(recipe) }.onFailure { Log.e(TAG, "Working out the colours failed", it) }.getOrNull()
                if (values != null) glHandler.post { show(wish, values) }
            }
        }
    }

    private fun show(wish: Wish, table: FloatArray?) {
        if (released || wish.number < shownWish.number) return
        if (table != null) {
            makeCurrent(pbufferSurface)
            screenTable.fill(wish.recipe.colours(), table, GradeColours.SCREEN_STEPS)
        }
        shownWish = wish
        if (outputTargets.isNotEmpty()) drawCurrentFrame()
    }

    private fun bake(recipe: FinalRecipe): FloatArray =
        GradeColours(recipe, recipe.grade.lut?.let(colourTables)).bake(GradeColours.SCREEN_STEPS)

    /** The colour table for [recipe], or null when the look needs none. Runs on the GL thread. */
    private fun tableFor(recipe: FinalRecipe): GradeTexture? {
        if (!recipe.needsTable) return null
        val colours = recipe.colours()
        if (screenTable.holds(colours)) return screenTable
        if (!copyTable.holds(colours)) copyTable.fill(colours, bake(recipe), GradeColours.SCREEN_STEPS)
        return copyTable
    }

    fun setAssist(next: PreviewAssist) {
        if (assist == next) return
        assist = next
        glHandler.post { if (!released && outputTargets.isNotEmpty()) drawCurrentFrame() }
    }

    fun getRecipe(): FinalRecipe = newest.recipe

    fun getPreviewPerfSnapshot(): PreviewPerfSnapshot = latestPerfSnapshot

    fun setGrainSeedOverride(seed: Float?) {
        grainSeedOverride = seed
    }

    /**
     * Lays whatever the camera shows over [pictures], like a film that is exposed again. They have to be upright and
     * whole, and nobody may recycle them as long as they are in use. Without any the camera is alone again.
     */
    fun setEarlier(pictures: List<Bitmap>, mix: ExposureMix) {
        glHandler.post {
            if (released || painter == null || !makeCurrent(pbufferSurface)) return@post
            this.mix = mix
            val known = earlier.associate { it.first to it.second }
            val next = pictures.map { it to (known[it] ?: LoadedTexture(it)) }
            known.filterKeys { it !in pictures }.values.forEach(LoadedTexture::delete)
            earlier = next
            if (next.isEmpty()) layers.release()
            drawCurrentFrame()
        }
    }

    fun setTargetOrientation(orientation: FrameTransform.CameraOrientation, isFrontCamera: Boolean) {
        glHandler.post {
            if (released) return@post
            streams.orient(isFrontCamera, orientation)
            drawCurrentFrame()
        }
    }

    /**
     * Copies the picture that is on screen right now, with the same look and the same sampling as the
     * preview; [recipe] replaces the look for this copy only and [shortSide] its size. With [alone] it shows only what the
     * camera sees now, without earlier exposures. [onResult] runs on the GL thread and gets null when there is no picture yet.
     */
    fun copyScreenPicture(
        recipe: FinalRecipe? = null,
        shortSide: Int = FrameTransform.SCREEN_COPY_SHORT_SIDE,
        alone: Boolean = false,
        onResult: (Bitmap?) -> Unit,
    ) {
        val size = FrameTransform.screenCopySize(getPreviewViewportSize(), shortSide)
        copy(onResult) { renderToBitmap(size.width, size.height, recipe ?: currentRecipe, alone) }
    }

    /** Copies everything the camera sees right now, upright and without any look. [onResult] works as in [copyScreenPicture]. */
    fun copyCameraPicture(onResult: (Bitmap?) -> Unit) = copy(onResult) {
        val stream = streams.shown ?: return@copy null
        val camera = cameraTextures[stream.id] ?: return@copy null
        if (!makeCurrent(pbufferSurface)) return@copy null
        val size = FrameTransform.uprightDimensions(stream.width, stream.height, stream.orientation.rotationDegrees)
        readBack(size.width, size.height) { exposing().lay(camera.textureId, previewTexMatrix(stream, size.width, size.height), into = it, camera = true) }
    }

    private fun copy(onResult: (Bitmap?) -> Unit, draw: () -> Bitmap?) {
        val posted = !released && glHandler.post { onResult(runCatching(draw).onFailure { Log.e(TAG, "Copying the picture failed", it) }.getOrNull()) }
        if (!posted) onResult(null)
    }

    fun getPreviewViewportSize(): FrameTransform.Dimensions {
        val w = viewportWidth.coerceAtLeast(1)
        val h = viewportHeight.coerceAtLeast(1)
        return FrameTransform.Dimensions(w, h)
    }

    fun attachPreviewSurface(surface: Surface, width: Int, height: Int) {
        attachOutputSurface(
            id = PREVIEW_TARGET_ID,
            surface = surface,
            width = width,
            height = height,
            quality = RenderQuality.PREVIEW,
        )
    }

    fun updatePreviewSize(width: Int, height: Int) {
        updateOutputSurfaceSize(PREVIEW_TARGET_ID, width, height)
    }

    fun detachPreviewSurface() {
        detachOutputSurface(PREVIEW_TARGET_ID)
    }

    fun attachOutputSurface(
        id: String,
        surface: Surface,
        width: Int,
        height: Int,
        quality: RenderQuality = RenderQuality.PREVIEW,
    ) {
        if (released) return
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        if (id == PREVIEW_TARGET_ID) {
            viewportWidth = safeW
            viewportHeight = safeH
        }
        glHandler.post {
            if (openTarget(id, surface, safeW, safeH, quality)) drawCurrentFrame()
        }
    }

    private fun openTarget(id: String, surface: Surface, width: Int, height: Int, quality: RenderQuality, gate: FilmGate? = null): Boolean {
        if (released || eglDisplay == EGL14.EGL_NO_DISPLAY) return false
        destroyOutputSurface(id)
        val config = eglConfig ?: return false
        val eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            Log.e(TAG, "eglCreateWindowSurface($id) failed: 0x${EGL14.eglGetError().toString(16)}")
            return false
        }
        outputTargets[id] = OutputSurfaceTarget(id, eglSurface, width, height, quality, gate)
        return true
    }

    /** From now on every new picture also goes to [gate]. [onStarted] runs on the drawing thread and tells whether that works. */
    fun startFilming(gate: FilmGate, onStarted: (Boolean) -> Unit = {}) {
        val posted = !released && glHandler.post {
            filmWatch = FrameWatch(gate.rate)
            onStarted(openTarget(FILM_TARGET_ID, gate.surface, gate.width, gate.height, RenderQuality.VIDEO, gate))
        }
        if (!posted) onStarted(false)
    }

    /** [onStopped] runs once nothing is drawn for the video any more, and gets how many pictures the phone was too slow for. */
    fun stopFilming(onStopped: (missed: Int) -> Unit) {
        val posted = !released && glHandler.post {
            destroyOutputSurface(FILM_TARGET_ID)
            onStopped(filmWatch?.missed ?: 0)
            filmWatch = null
        }
        if (!posted) onStopped(0)
    }

    fun updateOutputSurfaceSize(id: String, width: Int, height: Int) {
        if (released) return
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        if (id == PREVIEW_TARGET_ID) {
            viewportWidth = safeW
            viewportHeight = safeH
        }
        glHandler.post {
            val target = outputTargets[id] ?: return@post
            target.width = safeW
            target.height = safeH
            if (!released) {
                drawCurrentFrame()
            }
        }
    }

    fun detachOutputSurface(id: String) {
        glHandler.post {
            destroyOutputSurface(id)
            if (outputTargets.isEmpty() && pbufferSurface != EGL14.EGL_NO_SURFACE) {
                makeCurrent(pbufferSurface)
            }
        }
    }

    fun onSurfaceRequest(request: SurfaceRequest, isFrontCamera: Boolean) {
        if (released) {
            request.willNotProvideSurface()
            return
        }

        glHandler.post {
            if (released || painter == null) {
                request.willNotProvideSurface()
                return@post
            }

            // Every opened camera gets its own texture: late frames of the old one can then never be
            // mistaken for the new one.
            val stream = streams.open(isFrontCamera, request.resolution.width, request.resolution.height)
            val camera = createCameraTexture(stream.id)
            camera.texture.setDefaultBufferSize(stream.width, stream.height)
            val surface = Surface(camera.texture)

            request.setTransformationInfoListener(glExecutor) { info ->
                streams.orient(
                    isFrontCamera,
                    FrameTransform.CameraOrientation(
                        rotationDegrees = FrameTransform.normalizeRotation(info.rotationDegrees),
                        mirrorHorizontal = isFrontCamera,
                    ),
                )
            }

            request.provideSurface(surface, glExecutor) {
                surface.release()
                camera.closed = true
                releaseUnusedTextures()
            }
        }
    }

    /**
     * Opens a surface for moving pictures that do not come from the camera, such as a video that is played. They have to
     * be turned clockwise by [rotationDegrees] to be upright, and [mirror] swaps left and right afterwards. [onReady] runs
     * on the drawing thread; the surface belongs to the caller and lasts until [closeSource].
     */
    fun openSource(width: Int, height: Int, rotationDegrees: Int, mirror: Boolean = false, onReady: (Surface?) -> Unit) {
        val posted = !released && glHandler.post {
            if (painter == null) {
                onReady(null)
                return@post
            }
            streams.orient(false, FrameTransform.CameraOrientation(FrameTransform.normalizeRotation(rotationDegrees), mirrorHorizontal = mirror))
            val stream = streams.open(false, width, height)
            val source = createCameraTexture(stream.id)
            source.texture.setDefaultBufferSize(width, height)
            onReady(Surface(source.texture).also { sources[it] = source })
        }
        if (!posted) onReady(null)
    }

    /** Nothing more comes from the surface of [openSource]; its last picture stays until another source has one. */
    fun closeSource(surface: Surface) {
        glExecutor.execute {
            surface.release()
            sources.remove(surface)?.closed = true
            releaseUnusedTextures()
        }
    }

    fun release() {
        if (released) return
        released = true
        baker.shutdown()
        glHandler.post {
            releaseGl()
            glThread.quitSafely()
        }
    }

    private fun initGl() {
        if (released) return
        try {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "eglGetDisplay failed" }

            val version = IntArray(2)
            check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                "eglInitialize failed"
            }

            // A video encoder takes pictures only from a configuration that is made for it.
            val config = chooseConfig(recordable = true) ?: chooseConfig(recordable = false) ?: error("No matching EGLConfig for GLES 3.0")
            eglConfig = config

            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
                EGL14.EGL_NONE,
            )
            eglContext = EGL14.eglCreateContext(
                eglDisplay,
                config,
                EGL14.EGL_NO_CONTEXT,
                contextAttribs,
                0,
            )
            check(eglContext != EGL14.EGL_NO_CONTEXT) { "eglCreateContext failed" }

            val pbufferAttribs = intArrayOf(
                EGL14.EGL_WIDTH, 1,
                EGL14.EGL_HEIGHT, 1,
                EGL14.EGL_NONE,
            )
            pbufferSurface = EGL14.eglCreatePbufferSurface(eglDisplay, config, pbufferAttribs, 0)
            check(pbufferSurface != EGL14.EGL_NO_SURFACE) { "eglCreatePbufferSurface failed" }
            makeCurrent(pbufferSurface)

            painter = LookPainter(assets, camera = true)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize EffectEngine GL", t)
        }
    }

    private fun chooseConfig(recordable: Boolean): EGLConfig? {
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
        ) + (if (recordable) intArrayOf(EGLExt.EGL_RECORDABLE_ANDROID, 1) else IntArray(0)) + EGL14.EGL_NONE
        val configs = arrayOfNulls<EGLConfig>(1)
        val found = IntArray(1)
        return if (EGL14.eglChooseConfig(eglDisplay, wanted, 0, configs, 0, 1, found, 0) && found[0] > 0) configs[0] else null
    }

    private fun createCameraTexture(streamId: Int): CameraTexture {
        makeCurrent(pbufferSurface)
        val textures = IntArray(1)
        GLES30.glGenTextures(1, textures, 0)
        val target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES
        GLES30.glBindTexture(target, textures[0])
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        val texture = SurfaceTexture(textures[0]).apply {
            setOnFrameAvailableListener({ if (!released) onFrameAvailable(streamId) }, glHandler)
        }
        return CameraTexture(textures[0], texture).also { cameraTextures[streamId] = it }
    }

    /** Frees closed cameras, except the one whose last frame is still on screen. */
    private fun releaseUnusedTextures() {
        if (released) return
        val unused = cameraTextures.filter { (id, camera) -> camera.closed && id != streams.shown?.id }
        if (unused.isEmpty()) return
        makeCurrent(pbufferSurface)
        for ((id, camera) in unused) {
            camera.texture.release()
            GLES30.glDeleteTextures(1, intArrayOf(camera.textureId), 0)
            cameraTextures.remove(id)
        }
    }

    private fun onFrameAvailable(streamId: Int) {
        val camera = cameraTextures[streamId] ?: return
        if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
            makeCurrent(pbufferSurface)
        }
        try {
            camera.texture.updateTexImage()
        } catch (t: Throwable) {
            Log.w(TAG, "updateTexImage failed", t)
            return
        }
        val isNew = streams.frameArrived(streamId)
        // The old camera may still deliver a frame or two after the new one took over.
        if (streams.shown?.id != streamId) return
        val now = System.nanoTime()
        if (!isNew && mostOnScreen > 0 && now - lastDrawn < 800_000_000L / mostOnScreen) return
        lastDrawn = now
        camera.texture.getTransformMatrix(stMatrix)
        frameCounter += 1
        val stamp = camera.texture.timestamp
        filmWatch?.arrived(stamp)
        drawCurrentFrame(stamp)
        outputTargets[FILM_TARGET_ID]?.gate?.onPicture?.invoke()
        if (isNew) {
            releaseUnusedTextures()
            mainHandler.post { if (!released) onCameraShown?.invoke() }
        }
    }

    private fun previewTexMatrix(stream: PreviewStream, viewW: Int, viewH: Int, heldDegrees: Int = 0): FloatArray {
        val orientation = stream.orientation.heldAt(heldDegrees)
        return FrameTransform.buildUprightToPreviewTexMatrix(
            surfaceTextureMatrix = stMatrix,
            bufferWidth = stream.width.coerceAtLeast(1),
            bufferHeight = stream.height.coerceAtLeast(1),
            rotationDegrees = orientation.rotationDegrees,
            mirrorHorizontal = orientation.mirrorHorizontal,
            viewportWidth = viewW,
            viewportHeight = viewH,
        )
    }

    /** Draws the newest picture everywhere. [stamp] is the time stamp of one that has just come, and null when only its look has changed. */
    private fun drawCurrentFrame(stamp: Long? = null) {
        val stream = streams.shown ?: return
        val camera = cameraTextures[stream.id] ?: return
        if (outputTargets.isEmpty() || painter == null) return

        val elapsedSec = ((System.nanoTime() - startTimeNanos).coerceAtLeast(0L)) / 1_000_000_000f
        val recipe = currentRecipe
        val seedOverride = grainSeedOverride
        val heavyActive = PreviewPerformanceController.hasHeavyEffects(recipe)
        if (frameCounter == 1 || frameCounter % THERMAL_POLL_INTERVAL_FRAMES == 0) {
            cachedThermalLevel = readThermalLevel()
        }

        val screenRests = filmWatch?.isBehind == true && frameCounter % 2 == 0
        for (target in outputTargets.values) {
            val gate = target.gate
            // A video takes every picture once, whatever happens to the look in the meantime.
            val place = if (gate == null) null else (stamp?.let(gate.place) ?: continue)
            if (gate == null && screenRests && stamp != null) continue
            val viewW = (gate?.pictureWidth ?: target.width).coerceAtLeast(1)
            val viewH = (gate?.pictureHeight ?: target.height).coerceAtLeast(1)
            val effectiveQuality = perfController.effectiveQuality(target.quality)
            val frameParams = FrameRenderParams.forStreamFrame(
                frameIndex = frameCounter,
                // Film and tape move with the video, so developing it again gives the same pictures.
                timeSec = if (place != null) place / 1_000_000_000f else elapsedSec,
                quality = effectiveQuality,
                fixedSeedOverride = seedOverride,
            ).copy(taken = stamped)
            val frameStartNs = if (target.id == PREVIEW_TARGET_ID) System.nanoTime() else 0L
            val help = if (target.id == PREVIEW_TARGET_ID) assist else PreviewAssist.OFF
            drawInto(target, work(stream, camera, viewW, viewH, recipe, frameParams, help, gate?.heldDegrees ?: 0) ?: return, place)
            if (target.id == PREVIEW_TARGET_ID && frameStartNs > 0L) {
                val durationMs = ((System.nanoTime() - frameStartNs).coerceAtLeast(0L)) / 1_000_000f
                val snap = perfController.recordFrame(
                    frameDurationMs = durationMs,
                    thermalLevel = cachedThermalLevel,
                    heavyEffectsActive = heavyActive,
                )
                latestPerfSnapshot = snap
                if (snap.sampleCount % PERF_LOG_INTERVAL_FRAMES == 0) {
                    Log.d(TAG, "PreviewPerf ${PreviewPerformanceController.formatMetricsSummary(snap)}")
                }
            }
        }
    }

    private fun readThermalLevel(): ThermalLevel {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ThermalLevel.NORMAL
        val status = runCatching { powerManager?.currentThermalStatus }.getOrNull()
            ?: return ThermalLevel.NORMAL
        return when {
            status >= PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
            status == PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
            status == PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
            else -> ThermalLevel.NORMAL
        }
    }

    /** What is to be drawn, and who can do it. */
    private class Work(val painter: LookPainter, val job: LookPainter.Job)

    /** The picture of the camera, over what the film has seen before unless that is left out. Null while the chip is not ready. */
    private fun work(
        stream: PreviewStream,
        camera: CameraTexture,
        width: Int,
        height: Int,
        recipe: FinalRecipe,
        frame: FrameRenderParams,
        help: PreviewAssist = PreviewAssist.OFF,
        heldDegrees: Int = 0,
        alone: Boolean = false,
    ): Work? {
        val live = painter ?: return null
        val matrix = previewTexMatrix(stream, width, height, heldDegrees)
        val film = if (alone || earlier.isEmpty()) null else layered(camera, matrix, width, height)
        val job = LookPainter.Job(
            picture = film?.id ?: camera.textureId,
            matrix = if (film == null) matrix else FrameTransform.identity(),
            finest = minOf(stream.width, stream.height).coerceAtLeast(1),
            width = width,
            height = height,
            recipe = recipe,
            frame = frame,
            table = tableFor(recipe),
            help = help,
        )
        return Work(if (film == null) live else picturePainter ?: LookPainter(assets, camera = false).also { picturePainter = it }, job)
    }

    private fun exposing(): ExposurePainter = exposures ?: ExposurePainter(assets).also { exposures = it }

    /** All exposures of the film as one picture, the one of the camera on top. */
    private fun layered(camera: CameraTexture, matrix: FloatArray, width: Int, height: Int): DrawnTexture? {
        if (!makeCurrent(pbufferSurface)) return null
        val painter = exposing()
        var below: DrawnTexture? = null
        earlier.forEachIndexed { place, (_, picture) ->
            val into = layers.get("layer ${place % 2}", width, height)
            painter.lay(picture.id, FrameTransform.buildPhotoTexMatrix(picture.width, picture.height, 0, false, width, height), into, below, place, mix)
            below = into
        }
        val into = layers.get("layer ${earlier.size % 2}", width, height)
        painter.lay(camera.textureId, matrix, into, below, earlier.size, mix, camera = true)
        return into
    }

    /** Shows a picture in the middle of a surface; what is left around it stays black. */
    private fun drawInto(target: OutputSurfaceTarget, work: Work, place: Long?) {
        val job = work.job
        if (target.eglSurface == EGL14.EGL_NO_SURFACE) return
        if (!makeCurrent(target.eglSurface)) return
        work.painter.prepare(job)
        GLES30.glViewport((target.width - job.width) / 2, (target.height - job.height) / 2, job.width, job.height)
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        work.painter.draw(job, job.help.part(), bottomUp = true)
        if (place != null) EGLExt.eglPresentationTimeANDROID(eglDisplay, target.eglSurface, place)
        EGL14.eglSwapBuffers(eglDisplay, target.eglSurface)
    }

    private fun renderToBitmap(width: Int, height: Int, recipe: FinalRecipe, alone: Boolean): Bitmap? {
        val stream = streams.shown ?: return null
        val camera = cameraTextures[stream.id] ?: return null
        if (!makeCurrent(pbufferSurface)) return null

        val frame = FrameRenderParams.forStreamFrame(
            frameIndex = frameCounter,
            timeSec = (System.nanoTime() - startTimeNanos).coerceAtLeast(0L) / 1_000_000_000f,
            quality = RenderQuality.PREVIEW,
            fixedSeedOverride = grainSeedOverride,
        ).copy(taken = stamped)
        val work = work(stream, camera, width, height, recipe, frame, alone = alone) ?: return null
        work.painter.prepare(work.job)
        return readBack(width, height) {
            it.open()
            work.painter.draw(work.job)
        }
    }

    /** A new picture of what [draw] puts into it. */
    private fun readBack(width: Int, height: Int, draw: (DrawnTexture) -> Unit): Bitmap {
        val copy = DrawnTexture(width, height)
        try {
            draw(copy)
            return copy.read()
        } finally {
            copy.delete()
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }
    }

    private fun makeCurrent(surface: EGLSurface): Boolean {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT) return false
        return EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
    }

    private fun destroyOutputSurface(id: String) {
        val target = outputTargets.remove(id) ?: return
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && target.eglSurface != EGL14.EGL_NO_SURFACE) {
            if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                makeCurrent(pbufferSurface)
            }
            EGL14.eglDestroySurface(eglDisplay, target.eglSurface)
        }
    }

    private fun destroyAllOutputSurfaces() {
        val ids = outputTargets.keys.toList()
        for (id in ids) {
            destroyOutputSurface(id)
        }
    }

    private fun releaseGl() {
        cameraTextures.values.forEach { it.texture.release() }

        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                makeCurrent(pbufferSurface)
            }
            for (camera in cameraTextures.values) GLES30.glDeleteTextures(1, intArrayOf(camera.textureId), 0)
            cameraTextures.clear()
            screenTable.release()
            copyTable.release()
            painter?.release()
            painter = null
            picturePainter?.release()
            exposures?.release()
            layers.release()
            earlier.forEach { it.second.delete() }

            EGL14.eglMakeCurrent(
                eglDisplay,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_CONTEXT,
            )
            destroyAllOutputSurfaces()
            if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, pbufferSurface)
                pbufferSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            EGL14.eglTerminate(eglDisplay)
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }
    }

    companion object {
        private const val TAG = "EffectEngine"
        const val PREVIEW_TARGET_ID = "preview"
        private const val FILM_TARGET_ID = "film"
        private const val THERMAL_POLL_INTERVAL_FRAMES = 30
        private const val PERF_LOG_INTERVAL_FRAMES = 150
    }
}

/** [EffectEngine.copyScreenPicture] for coroutines. */
suspend fun EffectEngine.screenPicture(recipe: FinalRecipe? = null, shortSide: Int = FrameTransform.SCREEN_COPY_SHORT_SIDE, alone: Boolean = false): Bitmap? =
    suspendCancellableCoroutine { waiting -> copyScreenPicture(recipe, shortSide, alone) { if (waiting.isActive) waiting.resume(it) } }

/** [EffectEngine.startFilming] for coroutines. */
suspend fun EffectEngine.film(gate: FilmGate): Boolean = suspendCancellableCoroutine { waiting -> startFilming(gate) { if (waiting.isActive) waiting.resume(it) } }

/** [EffectEngine.stopFilming] for coroutines. */
suspend fun EffectEngine.endFilm(): Int = suspendCancellableCoroutine { waiting -> stopFilming { if (waiting.isActive) waiting.resume(it) } }

/** [EffectEngine.openSource] for coroutines. */
suspend fun EffectEngine.source(width: Int, height: Int, rotationDegrees: Int, mirror: Boolean = false): Surface? = suspendCancellableCoroutine { waiting ->
    openSource(width, height, rotationDegrees, mirror) { surface -> if (waiting.isActive) waiting.resume(surface) else surface?.let(::closeSource) }
}
