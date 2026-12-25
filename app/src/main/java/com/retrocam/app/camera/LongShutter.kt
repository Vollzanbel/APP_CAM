package com.retrocam.app.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureFailure
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Size
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Takes one photo with the shutter open for longer than a moving picture can show. CameraX would use such a
 * time for the moving picture as well, and the photo would have to wait behind several of those frames. So
 * CameraX lets go of the camera, and it is opened once more for this photo alone.
 */
internal class LongShutter(context: Context) {

    private val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    /** Zoom, focus, and colours stay as they were in the frame [seen] on the screen last. */
    class Order(
        val cameraId: String,
        val size: Size,
        val exposure: ProExposure,
        val seen: CaptureResult?,
        /** Set by hand, in dioptres; null keeps the distance of [seen]. */
        val focus: Float?,
        val whiteBalance: ProWhiteBalance,
    )

    /**
     * Gives the JPEG of the camera, not turned. [onOpen] is called when the shutter really opens. Cancelling
     * closes the camera at once and loses the photo.
     */
    suspend fun take(order: Order, onOpen: () -> Unit): ByteArray {
        val thread = HandlerThread("LongShutter").apply { start() }
        val handler = Handler(thread.looper)
        val reader = ImageReader.newInstance(order.size.width, order.size.height, ImageFormat.JPEG, 2)
        var device: CameraDevice? = null
        try {
            device = open(order.cameraId, handler)
            val session = session(device, reader, handler)
            val picture = CompletableDeferred<ByteArray>()
            reader.setOnImageAvailableListener({ source ->
                runCatching {
                    source.acquireNextImage().use { image ->
                        val buffer = image.planes[0].buffer
                        ByteArray(buffer.remaining()).also { buffer.get(it) }
                    }
                }.fold({ picture.complete(it) }, { picture.completeExceptionally(it) })
            }, handler)
            session.capture(
                request(device, reader, order),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureStarted(session: CameraCaptureSession, request: CaptureRequest, timestamp: Long, frameNumber: Long) = onOpen()

                    override fun onCaptureFailed(session: CameraCaptureSession, request: CaptureRequest, failure: CaptureFailure) {
                        picture.completeExceptionally(IllegalStateException("Kamera gagal mengambil foto"))
                    }
                },
                handler,
            )
            return withTimeoutOrNull(order.exposure.shutterNs / 1_000_000L + PATIENCE_MS) { picture.await() }
                ?: throw IllegalStateException("Kamera tidak memberi foto")
        } finally {
            // Closing the camera also ends an exposure that is still running.
            device?.close()
            reader.close()
            thread.quitSafely()
        }
    }

    /** The camera may need a moment until the part of the app that used it before has let go. */
    private suspend fun open(id: String, handler: Handler): CameraDevice {
        repeat(OPEN_TRIES - 1) {
            try {
                return openOnce(id, handler)
            } catch (t: CameraBusy) {
                Log.w(TAG, "The camera is not free yet", t)
            } catch (t: CameraAccessException) {
                Log.w(TAG, "The camera cannot be opened yet", t)
            }
            delay(OPEN_PAUSE_MS)
        }
        return openOnce(id, handler)
    }

    private class CameraBusy(message: String) : IllegalStateException(message)

    // The camera screen only exists with this permission.
    @SuppressLint("MissingPermission")
    private suspend fun openOnce(id: String, handler: Handler): CameraDevice = suspendCancellableCoroutine { waiting ->
        manager.openCamera(
            id,
            object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (waiting.isActive) waiting.resume(camera) else camera.close()
                }

                override fun onDisconnected(camera: CameraDevice) = lost(camera, "Kamera sedang dipakai aplikasi lain")

                override fun onError(camera: CameraDevice, error: Int) = lost(camera, "Kamera tidak bisa dibuka ($error)")

                private fun lost(camera: CameraDevice, message: String) {
                    camera.close()
                    if (waiting.isActive) waiting.resumeWithException(CameraBusy(message))
                }
            },
            handler,
        )
    }

    @Suppress("DEPRECATION") // The newer call needs Android 9 and does the same.
    private suspend fun session(device: CameraDevice, reader: ImageReader, handler: Handler): CameraCaptureSession = suspendCancellableCoroutine { waiting ->
        device.createCaptureSession(
            listOf(reader.surface),
            object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (waiting.isActive) waiting.resume(session)
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    if (waiting.isActive) waiting.resumeWithException(IllegalStateException("Kamera menolak ukuran foto ini"))
                }
            },
            handler,
        )
    }

    private fun request(device: CameraDevice, reader: ImageReader, order: Order): CaptureRequest {
        val about = manager.getCameraCharacteristics(order.cameraId)
        val abilities = about.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
        val seen = order.seen
        return device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
            addTarget(reader.surface)
            set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
            set(CaptureRequest.SENSOR_SENSITIVITY, order.exposure.iso)
            set(CaptureRequest.SENSOR_EXPOSURE_TIME, order.exposure.shutterNs)
            set(CaptureRequest.SENSOR_FRAME_DURATION, order.exposure.shutterNs)
            set(CaptureRequest.JPEG_QUALITY, 100.toByte())
            set(CaptureRequest.JPEG_ORIENTATION, 0)

            seen?.get(CaptureResult.SCALER_CROP_REGION)?.let { set(CaptureRequest.SCALER_CROP_REGION, it) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                seen?.get(CaptureResult.CONTROL_ZOOM_RATIO)?.let { set(CaptureRequest.CONTROL_ZOOM_RATIO, it) }
            }

            val focus = order.focus ?: seen?.get(CaptureResult.LENS_FOCUS_DISTANCE)
            val holdsFocus = about.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.contains(CameraMetadata.CONTROL_AF_MODE_OFF) == true
            if (focus != null && holdsFocus) {
                set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                set(CaptureRequest.LENS_FOCUS_DISTANCE, focus)
            }

            // One frame alone gives an automatic white balance no time, so the last one is kept.
            val gains = seen?.get(CaptureResult.COLOR_CORRECTION_GAINS)
            val transform = seen?.get(CaptureResult.COLOR_CORRECTION_TRANSFORM)
            if (gains != null && transform != null && CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING in abilities) {
                set(CaptureRequest.CONTROL_AWB_MODE, CameraMetadata.CONTROL_AWB_MODE_OFF)
                set(CaptureRequest.COLOR_CORRECTION_MODE, CameraMetadata.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX)
                set(CaptureRequest.COLOR_CORRECTION_GAINS, gains)
                set(CaptureRequest.COLOR_CORRECTION_TRANSFORM, transform)
            } else {
                set(CaptureRequest.CONTROL_AWB_MODE, order.whiteBalance.awbMode)
            }

            // On something solid a moving lens would only blur the picture.
            val canRest = about.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)?.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF) == true
            if (canRest && order.exposure.shutterNs >= RESTING_NS) set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF)
        }.build()
    }

    private companion object {
        const val TAG = "LongShutter"
        const val OPEN_TRIES = 6
        const val OPEN_PAUSE_MS = 300L

        /** How long the phone may work on the picture after the shutter has closed. */
        const val PATIENCE_MS = 20_000L
        const val RESTING_NS = 1_000_000_000L
    }
}
