package com.retrocam.app.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.Rational
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.EarlierPhoto
import com.retrocam.app.effects.EffectEngine
import com.retrocam.app.effects.ExposureMix
import com.retrocam.app.video.VideoAbilities
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Manages CameraX lifecycle binding, Preview SurfaceProvider wiring to EffectEngine,
 * and ImageCapture routing to CaptureProcessor.
 * Never applies image effects directly.
 */
class CameraController(context: Context) {

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var boundPreview: Preview? = null

    private var boundLifecycleOwner: LifecycleOwner? = null
    private var boundEffectEngine: EffectEngine? = null

    /** Null while the camera is set up for photos. */
    private var boundFilm: FilmOrder? = null
    private var boundTargetRotation: Int = 0
    private var boundSensorOrientationDegrees: Int? = null
    private var boundViewportWidth: Int = 3
    private var boundViewportHeight: Int = 4
    private var exposureBounds: ExposureCompensationMath.ExposureBounds =
        ExposureCompensationMath.ExposureBounds.UNSUPPORTED
    private var requestedExposureEv: Float = 0f
    private var appliedExposureEv: Float = 0f
    private var exposureStateListener: ((ExposureCompensationMath.ExposureBounds, Float) -> Unit)? = null

    /** Live controls available on the currently bound camera. */
    data class ControlsState(
        val hasFlash: Boolean = false,
        val flash: FlashSetting = FlashSetting.OFF,
        val zoomBounds: ZoomBounds = ZoomBounds.UNSUPPORTED,
        val zoomRatio: Float = 1f,
        val proLimits: ProLimits = ProLimits(),
        /** What the camera can film; null until one was set up for a video. */
        val film: VideoAbilities? = null,
        /** What the camera had promised for a video and then did not do. */
        val refused: FilmOrder? = null,
    )

    /** Pictures made by one press of the shutter, keyed by where they came from. */
    data class Captured<T>(val pictures: Map<PhotoSource, T>, val originalFailed: Boolean)

    /** A long exposure was ended before its time, so there is no photo. */
    class ExposureStopped : IllegalStateException("Bukaan rana dihentikan")

    private var controlsState = ControlsState()
    private var requestedFlash: FlashSetting = FlashSetting.OFF

    /** A video knows no flash, only a light that stays on. */
    private var requestedTorch = false
    private var requestedZoom: Float = 1f
    private var controlsStateListener: ((ControlsState) -> Unit)? = null

    private var proSettings = ProSettings()
    private var manual: ManualCamera? = null

    /** What the cameras on both sides of the phone allow; reading it once is enough. */
    private val knownLimits = HashMap<Int, ProLimits>()
    private val knownFilms = HashMap<Int, VideoAbilities>()

    /** Records the videos of a fast session, see [FastSession]; null in every other. */
    var fastCapture: VideoCapture<Recorder>? = null
        private set
    private var refused: FilmOrder? = null
    private var fastWatch: Job? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val longShutter = LongShutter(appContext)
    private var longShot: Job? = null
    private var errorListener: (Throwable) -> Unit = {}

    var lensFacing: Int = CameraSelector.LENS_FACING_BACK
        private set

    fun isFrontCamera(): Boolean = lensFacing == CameraSelector.LENS_FACING_FRONT

    fun bindToEffectEngine(
        lifecycleOwner: LifecycleOwner,
        effectEngine: EffectEngine,
        targetRotation: Int,
        viewportWidth: Int,
        viewportHeight: Int,
        film: FilmOrder? = null,
        onExposureStateChanged: (ExposureCompensationMath.ExposureBounds, Float) -> Unit = { _, _ -> },
        onControlsStateChanged: (ControlsState) -> Unit = {},
        onError: (Throwable) -> Unit = {},
    ) {
        boundLifecycleOwner = lifecycleOwner
        boundEffectEngine = effectEngine
        boundTargetRotation = targetRotation
        boundViewportWidth = viewportWidth.coerceAtLeast(1)
        boundViewportHeight = viewportHeight.coerceAtLeast(1)
        boundFilm = film
        exposureStateListener = onExposureStateChanged
        controlsStateListener = onControlsStateChanged
        errorListener = onError
        // A long exposure has the camera for itself; right after it everything is bound with these values.
        if (longShot != null) return

        val existing = cameraProvider
        if (existing != null) {
            bindUseCases(existing, onError)
            return
        }

        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener(
            {
                try {
                    cameraProvider = future.get()
                    bindUseCases(cameraProvider ?: return@addListener, onError)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to obtain ProcessCameraProvider", t)
                    onError(t)
                }
            },
            mainExecutor,
        )
    }

    fun setExposureCompensationEv(targetEv: Float): Float {
        requestedExposureEv = targetEv.coerceIn(
            ExposureCompensationMath.UI_MIN_EV,
            ExposureCompensationMath.UI_MAX_EV,
        )
        val bounds = exposureBounds
        val camera = boundCamera ?: return 0f
        if (!bounds.supported) return 0f

        val index = ExposureCompensationMath.evToIndex(requestedExposureEv, bounds)
        val appliedEv = ExposureCompensationMath.indexToEv(index, bounds)
        try {
            camera.cameraControl.setExposureCompensationIndex(index)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to set exposure compensation index=$index", t)
        }
        appliedExposureEv = appliedEv
        return appliedEv
    }

    fun cycleFlash() {
        if (!controlsState.hasFlash) return
        val next = if (boundFilm == null) controlsState.flash.next() else controlsState.flash.nextLight()
        if (boundFilm == null) requestedFlash = next else requestedTorch = next == FlashSetting.TORCH
        applyFlash(next)
        publishControls(controlsState.copy(flash = next))
    }

    /** Multiplies the current zoom by a pinch gesture factor, clamped to the camera's range. */
    fun zoomBy(gestureScale: Float) {
        setZoomRatio(CameraControlsMath.applyPinch(controlsState.zoomRatio, gestureScale, controlsState.zoomBounds))
    }

    fun setZoomRatio(ratio: Float) {
        val camera = boundCamera ?: return
        if (!controlsState.zoomBounds.supported) return
        val target = CameraControlsMath.clampZoom(ratio, controlsState.zoomBounds)
        requestedZoom = target
        try {
            camera.cameraControl.setZoomRatio(target)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to set zoom ratio=$target", t)
            return
        }
        publishControls(controlsState.copy(zoomRatio = target))
    }

    /** Sets what a package suggests. A camera that is still being opened takes it over as soon as it is there. */
    fun setUp(flash: FlashSetting, zoom: Float) {
        // A video has no moment to flash at, only a light that stays on.
        if (boundFilm == null) requestedFlash = flash else requestedTorch = flash == FlashSetting.ON
        requestedZoom = zoom
        if (boundCamera == null) return
        if (controlsState.hasFlash) {
            val now = if (boundFilm == null) flash else if (requestedTorch) FlashSetting.TORCH else FlashSetting.OFF
            applyFlash(now)
            publishControls(controlsState.copy(flash = now))
        }
        setZoomRatio(zoom)
    }

    /**
     * Focuses and meters at a viewfinder position ((0,0) = top-left, (1,1) = bottom-right).
     * With [lock] the result is held until the next tap; otherwise it resets after a few seconds.
     * Returns false when the active camera supports neither focus nor exposure metering.
     */
    fun focusAt(u: Float, v: Float, lock: Boolean): Boolean {
        val camera = boundCamera ?: return false
        val preview = boundPreview ?: return false
        val engine = boundEffectEngine ?: return false
        val sensorOrientation = boundSensorOrientationDegrees ?: return false
        val buffer = preview.resolutionInfo?.resolution ?: return false
        val viewport = engine.getPreviewViewportSize()
        return try {
            val (x, y) = CameraControlsMath.viewfinderToBuffer(
                u = u,
                v = v,
                orientation = FrameTransform.computeCameraOrientation(
                    sensorOrientationDegrees = sensorOrientation,
                    displayRotationDegrees = FrameTransform.surfaceRotationToDegrees(boundTargetRotation),
                    isFrontCamera = isFrontCamera(),
                ),
                bufferWidth = buffer.width,
                bufferHeight = buffer.height,
                viewportWidth = viewport.width,
                viewportHeight = viewport.height,
            )
            val point = SurfaceOrientedMeteringPointFactory(1f, 1f, preview).createPoint(x, y)
            val action = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
            ).apply {
                if (lock) disableAutoCancel() else setAutoCancelDuration(FOCUS_RESET_SECONDS, TimeUnit.SECONDS)
            }.build()
            if (!camera.cameraInfo.isFocusMeteringSupported(action)) return false
            camera.cameraControl.startFocusAndMetering(action)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to start focus and metering", t)
            false
        }
    }

    private fun applyFlash(setting: FlashSetting) {
        imageCapture?.flashMode = when {
            // The flash needs the camera's own light measurement.
            proSettings.manualExposure -> ImageCapture.FLASH_MODE_OFF
            setting == FlashSetting.AUTO -> ImageCapture.FLASH_MODE_AUTO
            setting == FlashSetting.ON -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        }
        try {
            boundCamera?.cameraControl?.enableTorch(setting == FlashSetting.TORCH)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to switch torch", t)
        }
    }

    /** Takes over the values set by hand; everything else stays automatic. */
    fun setProSettings(settings: ProSettings) {
        val flashChanges = settings.manualExposure != proSettings.manualExposure
        proSettings = settings
        manual?.set(settings)
        if (flashChanges && controlsState.hasFlash) applyFlash(controlsState.flash)
    }

    /** What the camera chose for everything that is not set by hand. */
    fun proReading(): ProReading = manual?.reading() ?: ProReading()

    /** How long the shutter stays open for the next photo, when that is longer than the moving picture can show. */
    val longExposureNs: Long? get() = manual?.longExposure?.shutterNs

    /**
     * Tells the light meter how bright the moving picture is. While ISO and time are both set by hand the
     * answer is by how many stops the photo will be too bright.
     */
    fun followLight(brightness: Float): Float? {
        val camera = manual ?: return null
        val stops = camera.follow(brightness, appliedExposureEv)
        if (camera.limits != controlsState.proLimits) {
            knownLimits[lensFacing] = camera.abilities
            publishControls(controlsState.copy(proLimits = camera.limits))
        }
        return stops
    }

    private fun publishControls(state: ControlsState) {
        controlsState = state
        controlsStateListener?.invoke(state)
    }

    /** Reads flash/zoom support of a freshly bound camera and restores the user's settings on it. */
    private fun restoreControls(camera: Camera, reader: FrameReader, pace: FilmPace?) {
        val manualCamera = ManualCamera(camera, reader, knownLimits[lensFacing], pace)
        manual = manualCamera
        knownLimits[lensFacing] = manualCamera.abilities
        val hasFlash = camera.cameraInfo.hasFlashUnit()
        val zoomState = camera.cameraInfo.zoomState.value
        val bounds = if (zoomState != null) {
            CameraControlsMath.computeZoomBounds(zoomState.minZoomRatio, zoomState.maxZoomRatio)
        } else {
            ZoomBounds.UNSUPPORTED
        }
        // A camera without flash shows no flash control but keeps the choice for switching back.
        val flash = when {
            !hasFlash -> FlashSetting.OFF
            pace == null -> requestedFlash
            else -> if (requestedTorch) FlashSetting.TORCH else FlashSetting.OFF
        }
        if (hasFlash) applyFlash(flash)
        controlsState = ControlsState(
            hasFlash = hasFlash,
            flash = flash,
            zoomBounds = bounds,
            zoomRatio = 1f,
            proLimits = manualCamera.limits,
            film = knownFilms[lensFacing],
            refused = refused,
        )
        manualCamera.set(proSettings)
        if (bounds.supported) {
            setZoomRatio(requestedZoom)
        } else {
            publishControls(controlsState)
        }
    }

    fun toggleLensFacing(onError: (Throwable) -> Unit = {}): Boolean {
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        requestedZoom = 1f
        // Another sensor has other limits.
        proSettings = ProSettings()
        val provider = cameraProvider ?: return false
        bindUseCases(provider, onError)
        return true
    }

    /**
     * Makes the pictures of [plan] with the active look. Each one is handed to [finish] on a background
     * thread and recycled right after, so [finish] must not keep it. [saveOriginal] gets the untouched
     * camera JPEG and the clockwise rotation that turns it upright. The film may have seen [earlier] exposures.
     */
    fun <T> capture(
        effectEngine: EffectEngine,
        captureProcessor: CaptureProcessor,
        plan: PhotoPlan,
        finish: (Bitmap, PhotoSource, ShotInfo) -> T,
        saveOriginal: (ByteArray, Int) -> Unit = { _, _ -> },
        earlier: List<EarlierPhoto> = emptyList(),
        mix: ExposureMix = ExposureMix.EVEN,
        onStage: (CaptureStage) -> Unit = {},
        onComplete: (Result<Captured<T>>) -> Unit,
    ) {
        val still = imageCapture
        if (still == null && plan.needsStill || boundCamera == null) {
            mainExecutor.execute { onComplete(Result.failure(notReady())) }
            return
        }

        val mirrorHorizontal = isFrontCamera()
        val recipe = effectEngine.getRecipe()
        val viewport = effectEngine.getPreviewViewportSize()
        val onScreen = manual?.shot() ?: ShotInfo()

        // Everything below runs on the single capture thread, so plain variables are enough.
        val pictures = mutableMapOf<PhotoSource, T>()
        var failure: Throwable? = null
        var originalFailed = false
        var waitingFor = (if (PhotoSource.SCREEN in plan.sources) 1 else 0) + (if (plan.needsStill) 1 else 0)

        fun stage(stage: CaptureStage) = mainExecutor.execute { onStage(stage) }

        fun partDone(error: Throwable? = null) {
            if (error != null) {
                Log.e(TAG, "Photo capture failed", error)
                failure = failure ?: error
            }
            waitingFor--
            if (waitingFor > 0) return
            // One good picture is worth keeping even when the other one failed.
            val result = if (pictures.isNotEmpty()) {
                Result.success(Captured(pictures.toMap(), originalFailed))
            } else {
                Result.failure(failure ?: IllegalStateException("Foto kosong"))
            }
            mainExecutor.execute { onComplete(result) }
        }

        fun develop(jpeg: ByteArray, rotationDegrees: Int) {
            var rawBitmap: Bitmap? = null
            var processedBitmap: Bitmap? = null
            var error: Throwable? = null
            try {
                stage(CaptureStage.DEVELOPING)
                val rotation = FrameTransform.normalizeRotation(rotationDegrees)
                if (plan.keepOriginal) {
                    runCatching { saveOriginal(jpeg, rotation) }.onFailure {
                        Log.e(TAG, "Saving the original failed", it)
                        originalFailed = true
                    }
                }
                if (PhotoSource.CAMERA in plan.sources) {
                    rawBitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
                        ?: throw IllegalStateException("Gagal decode hasil JPEG kamera")
                    processedBitmap = captureProcessor.process(
                        sourceBitmap = rawBitmap,
                        rotationDegrees = rotation,
                        mirrorHorizontal = mirrorHorizontal,
                        viewportWidth = viewport.width,
                        viewportHeight = viewport.height,
                        recipe = recipe,
                        earlier = earlier,
                        mix = mix,
                    )
                    stage(CaptureStage.SAVING)
                    pictures[PhotoSource.CAMERA] = finish(processedBitmap, PhotoSource.CAMERA, shotInfoOf(jpeg).takeIf { !it.isEmpty } ?: onScreen)
                }
            } catch (t: Throwable) {
                error = t
            } finally {
                processedBitmap?.recycle()
                rawBitmap?.recycle()
            }
            partDone(error)
        }

        fun lost(error: Throwable) {
            if (plan.keepOriginal) originalFailed = true
            partDone(error)
        }

        stage(CaptureStage.TAKING)
        if (PhotoSource.SCREEN in plan.sources) {
            effectEngine.copyScreenPicture(recipe) { picture ->
                captureExecutor.execute {
                    val error = runCatching {
                        checkNotNull(picture) { "Gambar layar belum siap" }
                        if (!plan.needsStill) stage(CaptureStage.SAVING)
                        pictures[PhotoSource.SCREEN] = finish(picture, PhotoSource.SCREEN, onScreen)
                    }.exceptionOrNull()
                    picture?.recycle()
                    partDone(error)
                }
            }
        }
        if (!plan.needsStill || still == null) return
        takeStill(still, onOpen = { stage(CaptureStage.EXPOSING) }, onPicture = ::develop, onLost = ::lost)
    }

    /**
     * Takes one of several exposures on the same film. Nothing is developed yet, see the last ones of [capture]. Also
     * here [saveOriginal] gets the untouched photo when the [plan] wants that.
     */
    fun expose(
        effectEngine: EffectEngine,
        plan: PhotoPlan,
        saveOriginal: (ByteArray, Int) -> Unit,
        onStage: (CaptureStage) -> Unit,
        onComplete: (Result<Exposure>) -> Unit,
    ) {
        val still = imageCapture
        if (still == null && plan.needsStill || boundCamera == null) {
            mainExecutor.execute { onComplete(Result.failure(notReady())) }
            return
        }
        val mirrorHorizontal = isFrontCamera()
        fun done(result: Result<Exposure>) = mainExecutor.execute { onComplete(result.onFailure { Log.e(TAG, "An exposure failed", it) }) }

        onStage(CaptureStage.TAKING)
        if (!plan.needsStill || still == null) {
            effectEngine.copyCameraPicture { picture -> done(runCatching { Exposure.of(checkNotNull(picture) { "Gambar layar belum siap" }) }) }
            return
        }
        takeStill(
            still = still,
            onOpen = { mainExecutor.execute { onStage(CaptureStage.EXPOSING) } },
            onPicture = { jpeg, rotationDegrees ->
                val rotation = FrameTransform.normalizeRotation(rotationDegrees)
                val kept = !plan.keepOriginal || runCatching { saveOriginal(jpeg, rotation) }.onFailure { Log.e(TAG, "Saving the original failed", it) }.isSuccess
                done(runCatching { Exposure.of(jpeg, rotation, mirrorHorizontal, originalFailed = !kept) })
            },
            onLost = { done(Result.failure(it)) },
        )
    }

    private fun notReady() = IllegalStateException("Kamera belum siap")

    /** Lets the camera take a photo in full size. [onPicture] gets the JPEG and the clockwise rotation that turns it upright. */
    private fun takeStill(still: ImageCapture, onOpen: () -> Unit, onPicture: (ByteArray, Int) -> Unit, onLost: (Throwable) -> Unit) {
        val long = manual?.longExposure
        if (long != null) {
            takeLong(long, still, onOpen, onPicture, onLost)
            return
        }
        still.takePicture(
            captureExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val jpeg = runCatching {
                        val buffer = image.planes[0].buffer
                        ByteArray(buffer.remaining()).also { buffer.get(it) }
                    }
                    val rotation = image.imageInfo.rotationDegrees
                    image.close()
                    jpeg.fold({ onPicture(it, rotation) }, onLost)
                }

                override fun onError(exception: ImageCaptureException) = onLost(exception)
            },
        )
    }

    /**
     * Takes the photo with the camera alone, see [LongShutter]. The moving picture stands still meanwhile
     * and returns before the photo is worked on.
     */
    private fun takeLong(
        exposure: ProExposure,
        still: ImageCapture,
        onOpen: () -> Unit,
        onPicture: (ByteArray, Int) -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        val provider = cameraProvider
        val camera = boundCamera
        val order = still.resolutionInfo?.resolution?.let { manual?.longOrder(exposure, it) }
        if (provider == null || camera == null || order == null) {
            captureExecutor.execute { onError(notReady()) }
            return
        }
        val rotation = camera.cameraInfo.getSensorRotationDegrees(boundTargetRotation)
        longShot = scope.launch {
            val picture = runCatching {
                provider.unbindAll()
                awaitClosed(camera.cameraInfo)
                longShutter.take(order, onOpen)
            }
            longShot = null
            if (boundLifecycleOwner != null) bindUseCases(provider, errorListener)
            captureExecutor.execute {
                picture.fold({ onPicture(it, rotation) }, { onError(if (it is CancellationException) ExposureStopped() else it) })
            }
        }
    }

    /** Closes the shutter of a long exposure before its time; the photo is lost. */
    fun stopExposure() {
        longShot?.cancel()
    }

    /** CameraX closes a camera in its own time; nobody else can open it before. */
    private suspend fun awaitClosed(info: CameraInfo) {
        val state = info.cameraState
        withTimeoutOrNull(CLOSING_LIMIT_MS) {
            suspendCancellableCoroutine { waiting ->
                val observer = object : Observer<CameraState> {
                    override fun onChanged(value: CameraState) {
                        if (value.type != CameraState.Type.CLOSED) return
                        state.removeObserver(this)
                        if (waiting.isActive) waiting.resume(Unit)
                    }
                }
                waiting.invokeOnCancellation { mainExecutor.execute { state.removeObserver(observer) } }
                state.observeForever(observer)
            }
        }
    }

    fun unbind() {
        // Without an owner a running exposure ends without opening the camera again.
        boundLifecycleOwner = null
        longShot?.cancel()
        cameraProvider?.unbindAll()
        fastWatch?.cancel()
        boundCamera = null
        manual = null
        boundPreview = null
        imageCapture = null
        fastCapture = null
    }

    fun release() {
        unbind()
    }

    /** The two outputs of a photo: the moving picture for the screen, and the still in full size. */
    @OptIn(ExperimentalCamera2Interop::class)
    private fun photoUseCases(reader: FrameReader): Pair<Preview, ImageCapture> {
        val previewBuilder = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(Size(1440, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build(),
            )
            .setTargetRotation(boundTargetRotation)
        Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(reader)
        val capture = ImageCapture.Builder()
            // Detail over shutter speed: full-quality HAL processing and the finest camera JPEG.
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                    .build(),
            )
            .setTargetRotation(boundTargetRotation)
            .build()
        return previewBuilder.build() to capture
    }

    private fun bindUseCases(
        provider: ProcessCameraProvider,
        onError: (Throwable) -> Unit,
    ) {
        val lifecycleOwner = boundLifecycleOwner ?: return
        val effectEngine = boundEffectEngine ?: return
        fastWatch?.cancel()
        var pace: FilmPace? = null
        var film: FilmOrder? = null

        try {
            val selector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            // Late frames of the camera before must not mix with those of this one.
            val reader = FrameReader()
            val useCases = UseCaseGroup.Builder()
            val preview: Preview
            var capture: ImageCapture? = null
            var fast: FastSession? = null
            val wanted = boundFilm
            if (wanted == null) {
                val (moving, still) = photoUseCases(reader)
                preview = moving
                capture = still
                useCases.addUseCase(moving).addUseCase(still)
                    .setViewPort(ViewPort.Builder(Rational(boundViewportWidth, boundViewportHeight), boundTargetRotation).build())
            } else {
                val info = provider.getCameraInfo(selector)
                val abilities = knownFilms.getOrPut(lensFacing) { info.videoAbilities() }
                val order = wanted.within(abilities).also { film = it }
                pace = FilmPace(order.rate, ownLight = abilities.needsOwnLight(order.rate))
                if (pace.isFast) fast = FastSession.of(order, info, reader, boundTargetRotation)
                preview = fast?.preview ?: filmPreview(order, abilities, info, reader, boundTargetRotation)
                useCases.addUseCase(preview)
            }
            preview.setSurfaceProvider { request -> effectEngine.onSurfaceRequest(request, isFrontCamera()) }

            provider.unbindAll()
            val camera = fast?.bind(provider, lifecycleOwner, selector) ?: provider.bindToLifecycle(lifecycleOwner, selector, useCases.build())
            boundCamera = camera
            fastCapture = fast?.capture
            effectEngine.mostOnScreen = if (fast == null) 0 else SCREEN_RATE
            if (fast != null) film?.let { watchFast(it, reader, lifecycleOwner) }
            val sensorOrientation = camera.cameraInfo.sensorRotationDegrees
            boundSensorOrientationDegrees = sensorOrientation
            val displayDegrees = FrameTransform.surfaceRotationToDegrees(boundTargetRotation)
            effectEngine.setTargetOrientation(
                FrameTransform.computeCameraOrientation(
                    sensorOrientationDegrees = sensorOrientation,
                    displayRotationDegrees = displayDegrees,
                    isFrontCamera = isFrontCamera(),
                ),
                isFrontCamera = isFrontCamera(),
            )
            imageCapture = capture
            boundPreview = preview
            restoreControls(camera, reader, pace)

            val expState = camera.cameraInfo.exposureState
            val range = expState.exposureCompensationRange
            val bounds = ExposureCompensationMath.computeBounds(
                isExposureCompensationSupported = expState.isExposureCompensationSupported,
                hardwareMinIndex = range.lower,
                hardwareMaxIndex = range.upper,
                stepEv = expState.exposureCompensationStep.toFloat(),
            )
            exposureBounds = bounds
            val appliedEv = if (bounds.supported) {
                val index = ExposureCompensationMath.evToIndex(requestedExposureEv, bounds)
                try {
                    camera.cameraControl.setExposureCompensationIndex(index)
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to apply initial exposure compensation index=$index", t)
                }
                ExposureCompensationMath.indexToEv(index, bounds)
            } else {
                0f
            }
            requestedExposureEv = appliedEv
            appliedExposureEv = appliedEv
            exposureStateListener?.let { listener ->
                mainExecutor.execute { listener(bounds, appliedEv) }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to bind CameraX use cases", t)
            val order = film
            if (order != null && pace?.isFast == true) withoutFast(order) else onError(t)
        }
    }

    /** Some phones open a fast session for an app and then never send a picture. */
    private fun watchFast(order: FilmOrder, reader: FrameReader, owner: LifecycleOwner) {
        fastWatch = scope.launch {
            var waited = 0L
            while (waited < FAST_PATIENCE_MS) {
                delay(FAST_LOOK_MS)
                if (reader.newest != null) return@launch
                // While the app is in the background no camera is open.
                if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) waited += FAST_LOOK_MS
            }
            Log.w(TAG, "No picture came for $order")
            withoutFast(order)
        }
    }

    /** The video goes on at the closest pace that the camera has not refused yet. */
    private fun withoutFast(order: FilmOrder) {
        knownFilms[lensFacing] = knownFilms[lensFacing]?.without(order.size, order.rate) ?: return
        refused = order
        cameraProvider?.let { bindUseCases(it, errorListener) }
    }

    companion object {
        private const val TAG = "CameraController"

        /**
         * Shared by the whole process and never shut down: CameraX still delivers the result (or the
         * abort error) of a running capture here after the camera screen is gone.
         */
        private val captureExecutor = Executors.newSingleThreadExecutor()

        private const val FOCUS_RESET_SECONDS = 4L
        private const val CLOSING_LIMIT_MS = 2_000L

        /** Enough for a screen while a fast session records on its own. */
        private const val SCREEN_RATE = 60
        private const val FAST_PATIENCE_MS = 4_000L
        private const val FAST_LOOK_MS = 250L
    }
}
