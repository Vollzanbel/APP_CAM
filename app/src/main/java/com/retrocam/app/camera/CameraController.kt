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
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.effects.EffectEngine
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
    )

    /** Pictures made by one press of the shutter, keyed by where they came from. */
    data class Captured<T>(val pictures: Map<PhotoSource, T>, val originalFailed: Boolean)

    /** A long exposure was ended before its time, so there is no photo. */
    class ExposureStopped : IllegalStateException("Bukaan rana dihentikan")

    private var controlsState = ControlsState()
    private var requestedFlash: FlashSetting = FlashSetting.OFF
    private var requestedZoom: Float = 1f
    private var controlsStateListener: ((ControlsState) -> Unit)? = null

    private var proSettings = ProSettings()
    private var manual: ManualCamera? = null

    /** What the cameras on both sides of the phone allow; reading it once is enough. */
    private val knownLimits = HashMap<Int, ProLimits>()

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
        onExposureStateChanged: (ExposureCompensationMath.ExposureBounds, Float) -> Unit = { _, _ -> },
        onControlsStateChanged: (ControlsState) -> Unit = {},
        onError: (Throwable) -> Unit = {},
    ) {
        boundLifecycleOwner = lifecycleOwner
        boundEffectEngine = effectEngine
        boundTargetRotation = targetRotation
        boundViewportWidth = viewportWidth.coerceAtLeast(1)
        boundViewportHeight = viewportHeight.coerceAtLeast(1)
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
        requestedFlash = controlsState.flash.next()
        applyFlash(requestedFlash)
        publishControls(controlsState.copy(flash = requestedFlash))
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
            knownLimits[lensFacing] = camera.limits
            publishControls(controlsState.copy(proLimits = camera.limits))
        }
        return stops
    }

    private fun publishControls(state: ControlsState) {
        controlsState = state
        controlsStateListener?.invoke(state)
    }

    /** Reads flash/zoom support of a freshly bound camera and restores the user's settings on it. */
    private fun restoreControls(camera: Camera, reader: FrameReader) {
        val manualCamera = ManualCamera(camera, reader, knownLimits[lensFacing])
        manual = manualCamera
        knownLimits[lensFacing] = manualCamera.limits
        val hasFlash = camera.cameraInfo.hasFlashUnit()
        val zoomState = camera.cameraInfo.zoomState.value
        val bounds = if (zoomState != null) {
            CameraControlsMath.computeZoomBounds(zoomState.minZoomRatio, zoomState.maxZoomRatio)
        } else {
            ZoomBounds.UNSUPPORTED
        }
        // A camera without flash shows no flash control but keeps the choice for switching back.
        val flash = if (hasFlash) requestedFlash else FlashSetting.OFF
        if (hasFlash) applyFlash(flash)
        controlsState = ControlsState(
            hasFlash = hasFlash,
            flash = flash,
            zoomBounds = bounds,
            zoomRatio = 1f,
            proLimits = manualCamera.limits,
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
     * camera JPEG and the clockwise rotation that turns it upright.
     */
    fun <T> capture(
        effectEngine: EffectEngine,
        captureProcessor: CaptureProcessor,
        plan: PhotoPlan,
        finish: (Bitmap, PhotoSource, ShotInfo) -> T,
        saveOriginal: (ByteArray, Int) -> Unit = { _, _ -> },
        onStage: (CaptureStage) -> Unit = {},
        onComplete: (Result<Captured<T>>) -> Unit,
    ) {
        val still = imageCapture
        if (still == null) {
            mainExecutor.execute {
                onComplete(Result.failure(IllegalStateException("Kamera belum siap")))
            }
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
        if (!plan.needsStill) return

        val long = manual?.longExposure
        if (long != null) {
            takeLong(long, still, onOpen = { stage(CaptureStage.EXPOSING) }, onPicture = ::develop, onError = ::lost)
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
                    jpeg.fold({ develop(it, rotation) }, ::lost)
                }

                override fun onError(exception: ImageCaptureException) = lost(exception)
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
            captureExecutor.execute { onError(IllegalStateException("Kamera belum siap")) }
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
        boundCamera = null
        manual = null
        boundPreview = null
        imageCapture = null
    }

    fun release() {
        unbind()
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun Preview.Builder.reportTo(reader: FrameReader) {
        Camera2Interop.Extender(this).setSessionCaptureCallback(reader)
    }

    private fun bindUseCases(
        provider: ProcessCameraProvider,
        onError: (Throwable) -> Unit,
    ) {
        val lifecycleOwner = boundLifecycleOwner ?: return
        val effectEngine = boundEffectEngine ?: return

        try {
            val selector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            val previewResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1440, 1080),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                    ),
                )
                .build()

            val previewBuilder = Preview.Builder()
                .setResolutionSelector(previewResolutionSelector)
                .setTargetRotation(boundTargetRotation)
            // Late frames of the camera before must not mix with those of this one.
            val reader = FrameReader()
            previewBuilder.reportTo(reader)
            val preview = previewBuilder
                .build()
                .apply {
                    setSurfaceProvider { request ->
                        effectEngine.onSurfaceRequest(request, isFrontCamera())
                    }
                }

            val captureResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                .build()

            val capture = ImageCapture.Builder()
                // Detail over shutter speed: full-quality HAL processing and the finest camera JPEG.
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setResolutionSelector(captureResolutionSelector)
                .setTargetRotation(boundTargetRotation)
                .build()

            val viewPort = ViewPort.Builder(
                Rational(boundViewportWidth, boundViewportHeight),
                boundTargetRotation,
            ).build()

            val useCaseGroup = UseCaseGroup.Builder()
                .addUseCase(preview)
                .addUseCase(capture)
                .setViewPort(viewPort)
                .build()

            provider.unbindAll()
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, useCaseGroup)
            boundCamera = camera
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
            restoreControls(camera, reader)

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
            onError(t)
        }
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
    }
}
