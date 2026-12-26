package com.retrocam.app.camera

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.ColorSpaceTransform
import android.hardware.camera2.params.RggbChannelVector
import android.util.Log
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import com.retrocam.app.video.ShutterAngle
import com.retrocam.app.video.VideoOrder
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow

/** Keeps the newest reports of the camera about its moving picture. Written by the camera's own thread. */
internal class FrameReader : CameraCaptureSession.CaptureCallback() {

    @Volatile
    var newest: CaptureResult? = null
        private set

    /** The last frame whose ISO and time the camera chose by itself. */
    @Volatile
    var metered: CaptureResult? = null
        private set

    /** The last frame whose colours the camera balanced by itself. */
    @Volatile
    var balanced: CaptureResult? = null
        private set

    override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
        if (result.get(CaptureResult.CONTROL_AE_MODE) != CameraMetadata.CONTROL_AE_MODE_OFF) metered = result
        if (result.get(CaptureResult.CONTROL_AWB_MODE) == CameraMetadata.CONTROL_AWB_MODE_AUTO) balanced = result
        newest = result
    }
}

/** The pace of a video. With [ownLight] the camera cannot hold it while it measures the light, so the app does both. */
internal data class FilmPace(val rate: Int, val ownLight: Boolean) {
    val frameNs: Long get() = 1_000_000_000L / rate

    /** In a fast session the camera sets light, colour, and focus by itself; Android allows nothing else. */
    val isFast: Boolean get() = rate > VideoOrder.MOST_LIVE_RATE
}

/**
 * The manual side of one open camera: what it allows, what it chose by itself a moment ago, and the values
 * set by hand. Everything else stays with CameraX. Used on the main thread only.
 */
@OptIn(ExperimentalCamera2Interop::class)
internal class ManualCamera(private val camera: Camera, private val reader: FrameReader, known: ProLimits?, private val pace: FilmPace? = null) {

    /** What the camera can do at any pace. Shrinks when it turns out that it ignores a request. */
    var abilities: ProLimits = known ?: readLimits(camera)
        private set

    /** What can be set by hand right now. */
    var limits: ProLimits = atPace(abilities)
        private set

    private var settings = ProSettings()
    private val meter = ProMeter()

    /** What the light meter found out since the camera stopped measuring by itself. */
    private var corrected: ProExposure? = null

    private var asked = Request()
    private var frames: ProFrames? = null
    private var polls = 0
    private var steady = 0
    private var refusals = 0
    private var stops: Float? = null

    /** Everything that is asked of the camera; what stays the same is not sent twice. */
    private data class Request(
        val exposure: ProExposure? = null,
        val gains: LightGains? = null,
        val whiteBalance: ProWhiteBalance = ProWhiteBalance.AUTO,
        val focus: Float? = null,
    )

    /** Set when the shutter has to stay open for longer than the moving picture can show. */
    val longExposure: ProExposure? get() = frames?.takeIf { it.photo != it.preview }?.photo

    /** The time a video would like to have for every picture; null leaves it to the camera. */
    private val wished: Long?
        get() = when {
            pace == null || limits.iso == null || limits.shutterNs == null -> null
            else -> (settings.angle ?: ShutterAngle.USUAL.takeIf { pace.ownLight })?.let { ShutterAngle.time(it, pace.rate) }
        }

    private fun atPace(whole: ProLimits): ProLimits = when {
        pace == null -> whole
        pace.isFast -> ProLimits()
        else -> whole.atPace(pace.rate)
    }

    fun set(wanted: ProSettings) {
        val next = wanted.atPace(pace?.rate)
        settings = next
        if (!next.manualExposure && wished == null) corrected = null
        if (!next.fullyManual) stops = null
        apply()
    }

    /** What the camera chose for everything that is not set by hand. */
    fun reading() = ProReading(
        exposure = frames?.photo?.takeIf { wished != null && !settings.manualExposure } ?: measured(),
        kelvin = reader.balanced?.gains()?.let { limits.whitePoint?.kelvin(it) },
        focus = reader.newest?.get(CaptureResult.LENS_FOCUS_DISTANCE)?.let { ProMath.focusPlace(it, limits) },
    )

    /** The numbers of the frame that is on the screen right now. */
    fun shot(): ShotInfo {
        val frame = reader.newest ?: return ShotInfo()
        val exposure = frame.exposure()
        val length = frame.get(CaptureResult.LENS_FOCAL_LENGTH)
        val sensor = camera.about(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        return ShotInfo(
            iso = exposure?.iso,
            shutterNs = exposure?.shutterNs,
            aperture = frame.get(CaptureResult.LENS_APERTURE),
            focalLength = length,
            focalLength35 = if (length == null || sensor == null) null else ShotInfo.on35(length, sensor.width, sensor.height),
        )
    }

    /** A photo of its own for the values the moving picture cannot show. */
    fun longOrder(exposure: ProExposure, size: Size): LongShutter.Order = LongShutter.Order(
        cameraId = Camera2CameraInfo.from(camera.cameraInfo).cameraId,
        size = size,
        exposure = exposure,
        seen = reader.newest,
        focus = settings.focus?.let { ProMath.focusDioptres(it, limits) },
        whiteBalance = settings.whiteBalance,
    )

    /**
     * Gets the [brightness] of the moving picture a few times a second. While the camera measures by itself
     * the light meter learns from it. With one value set by hand the other one follows the light, [ev] stops
     * brighter than usual. With both set by hand the answer is by how many stops the photo gets too bright.
     */
    fun follow(brightness: Float, ev: Float): Float? {
        followColour()
        val wanted = frames
        val frame = reader.newest
        val now = frame?.exposure()
        if (wanted == null) {
            if (frame != null && frame === reader.metered && frame.isMeasured()) {
                meter.learn(brightness, ev)
                // The app takes over from here, at the brightness the camera has found.
                if (wished != null) apply()
            }
            return null
        }
        if (now == null) return null
        if (pace != null && !settings.fullyManual) {
            followSmoothly(now, wanted.photo, brightness, ev)
            return null
        }
        polls++
        steady = if (abs(now.stopsAbove(wanted.preview)) < SAME_LIGHT) steady + 1 else 0
        // Until the new values have arrived the picture says nothing about them. Some cameras round them so
        // much that they never seem to arrive.
        if (steady < STEADY_POLLS && polls < PATIENT_POLLS) return stops
        if (settings.fullyManual) {
            stops = meter.stops(brightness) + wanted.photo.stopsAbove(now)
            return stops
        }
        var light = meter.correct(now.light, brightness, ev) ?: return null
        // Where the moving picture can get no brighter or darker, small steps would never arrive.
        if (ProMath.frames(settings, lightOf(light), limits)?.preview == wanted.preview) light = meter.wanted(now.light, brightness, ev)
        corrected = lightOf(light)
        apply()
        return null
    }

    /** Nobody may see the light of a video change in steps, so it moves often and only a little at a time. */
    private fun followSmoothly(now: ProExposure, asked: ProExposure, brightness: Float, ev: Float) {
        val away = log2(meter.wanted(now.light, brightness, ev) / asked.light).toFloat()
        if (abs(away) < SAME_LIGHT) return
        corrected = lightOf(asked.light * 2.0.pow((away * GENTLY).coerceIn(-LONGEST_STEP, LONGEST_STEP).toDouble()))
        apply()
    }

    private fun measured(): ProExposure? = corrected ?: reader.metered?.exposure()

    /** Any pair of ISO and time that gives this much light. */
    private fun lightOf(light: Double): ProExposure {
        val iso = (measured() ?: ProMath.TYPICAL).iso
        return ProExposure(iso, (light / iso).coerceIn(1.0, 1e13).toLong())
    }

    /** Looks whether the camera really takes the colour it was asked for. */
    private fun followColour() {
        if (settings.kelvin == null || limits.whitePoint == null) return
        val wanted = asked.gains
        if (wanted == null) {
            // Before its first balanced frame the camera could not be asked yet.
            apply()
            return
        }
        val got = reader.newest?.gains() ?: return
        refusals = if (got.near(wanted, tolerance = 0.12f)) 0 else refusals + 1
        if (refusals < PATIENT_POLLS) return
        Log.w(TAG, "The camera keeps its own colour balance: asked $wanted, got $got")
        abilities = abilities.copy(whitePoint = null)
        limits = atPace(abilities)
        set(settings.copy(kelvin = null))
    }

    private fun apply() {
        // Before the camera has measured once, nobody knows where to start from.
        val next = if (measured() == null && !settings.manualExposure) null else ProMath.frames(settings, measured(), limits, wished)
        val transform = reader.balanced?.get(CaptureResult.COLOR_CORRECTION_TRANSFORM)
        val request = Request(
            exposure = next?.preview,
            gains = settings.kelvin?.takeIf { transform != null }?.let { limits.whitePoint?.gains(it) },
            whiteBalance = settings.whiteBalance.takeIf { it in limits.whiteBalances } ?: ProWhiteBalance.AUTO,
            focus = settings.focus?.takeIf { limits.supports(ProDial.FOCUS) }?.let { ProMath.focusDioptres(it, limits) },
        )
        frames = next
        if (request == asked) return
        if (request.exposure != asked.exposure) {
            polls = 0
            steady = 0
        }
        if (request.gains != asked.gains) refusals = 0
        asked = request
        try {
            Camera2CameraControl.from(camera.cameraControl).setCaptureRequestOptions(request.options(transform))
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to apply manual settings", t)
        }
    }

    private fun Request.options(transform: ColorSpaceTransform?): CaptureRequestOptions {
        val options = CaptureRequestOptions.Builder()
        if (exposure != null) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
            options.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, exposure.iso)
            options.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposure.shutterNs)
            // A frame lasts at least as long as its exposure, and the frames of a video all last equally long.
            if (pace != null) {
                options.setCaptureRequestOption(CaptureRequest.SENSOR_FRAME_DURATION, pace.frameNs)
            } else if (exposure.shutterNs > USUAL_FRAME_NS) {
                options.setCaptureRequestOption(CaptureRequest.SENSOR_FRAME_DURATION, exposure.shutterNs)
            }
        }
        if (gains != null && transform != null) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CameraMetadata.CONTROL_AWB_MODE_OFF)
            options.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE, CameraMetadata.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX)
            options.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_GAINS, RggbChannelVector(gains.red, gains.green, gains.green, gains.blue))
            options.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_TRANSFORM, transform)
        } else if (whiteBalance != ProWhiteBalance.AUTO) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, whiteBalance.awbMode)
        }
        if (focus != null) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
            options.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focus)
        }
        return options.build()
    }

    companion object {
        private const val TAG = "ManualCamera"
        private const val USUAL_FRAME_NS = 33_333_333L

        /** Two exposures closer than this, in stops, are the same one, rounded by the camera. */
        private const val SAME_LIGHT = 0.15f

        /** For a video: which part of the way is gone at once, and by how many stops at most. */
        private const val GENTLY = 0.4f
        private const val LONGEST_STEP = 0.3f
        private const val STEADY_POLLS = 2
        private const val PATIENT_POLLS = 8

        private fun <T> Camera.about(key: CameraCharacteristics.Key<T>): T? = Camera2CameraInfo.from(cameraInfo).getCameraCharacteristic(key)

        private fun readLimits(camera: Camera): ProLimits = try {
            val abilities = camera.about(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
            val manualSensor = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in abilities
            val manualColour = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING in abilities
            val awbModes = camera.about(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES) ?: IntArray(0)
            val afModes = camera.about(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
            val distances = camera.about(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)
            ProLimits(
                iso = camera.about(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)?.takeIf { manualSensor }?.let { it.lower..it.upper },
                shutterNs = camera.about(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)?.takeIf { manualSensor }?.let { it.lower..it.upper },
                nearestFocus = if (manualSensor && CameraMetadata.CONTROL_AF_MODE_OFF in afModes) camera.about(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f else 0f,
                focusInMetres = distances != null && distances != CameraMetadata.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED,
                whiteBalances = ProWhiteBalance.entries.filter { it.awbMode in awbModes },
                whitePoint = if (manualColour) readWhitePoint(camera) else null,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to read manual limits", t)
            ProLimits()
        }

        private fun readWhitePoint(camera: Camera): WhitePoint? {
            fun calibration(light: Int?, colour: ColorSpaceTransform?, own: ColorSpaceTransform?): WhitePoint.Calibration? {
                val kelvin = light?.let(WhitePoint::kelvinOfLight) ?: return null
                val matrix = colour?.numbers() ?: return null
                // The second matrix corrects the usual sensor of this type to the one in this phone.
                return WhitePoint.Calibration(kelvin, own?.numbers()?.let { WhitePoint.product(it, matrix) } ?: matrix)
            }
            val first = calibration(
                camera.about(CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT1),
                camera.about(CameraCharacteristics.SENSOR_COLOR_TRANSFORM1),
                camera.about(CameraCharacteristics.SENSOR_CALIBRATION_TRANSFORM1),
            )
            val second = calibration(
                camera.about(CameraCharacteristics.SENSOR_REFERENCE_ILLUMINANT2)?.toInt(),
                camera.about(CameraCharacteristics.SENSOR_COLOR_TRANSFORM2),
                camera.about(CameraCharacteristics.SENSOR_CALIBRATION_TRANSFORM2),
            )
            return WhitePoint(first ?: second ?: return null, second.takeIf { first != null }).takeIf { it.isPlausible }
        }

        private fun ColorSpaceTransform.numbers() = FloatArray(9) { getElement(it % 3, it / 3).toFloat() }
    }
}

/** ISO and time of a frame, together with what the phone brightens afterwards. */
internal fun CaptureResult.exposure(): ProExposure? {
    val iso = get(CaptureResult.SENSOR_SENSITIVITY) ?: return null
    val time = get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: return null
    val boost = get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST) ?: 100
    return if (iso > 0 && time > 0L && boost > 0) ProExposure(iso * boost / 100, time) else null
}

internal fun CaptureResult.gains(): LightGains? {
    val gains = get(CaptureResult.COLOR_CORRECTION_GAINS) ?: return null
    val green = (gains.greenEven + gains.greenOdd) / 2f
    return if (gains.red > 0f && green > 0f && gains.blue > 0f) LightGains(gains.red, green, gains.blue) else null
}

/** False while the automatic exposure is still looking for the right brightness. */
private fun CaptureResult.isMeasured(): Boolean = when (get(CaptureResult.CONTROL_AE_STATE)) {
    CameraMetadata.CONTROL_AE_STATE_SEARCHING, CameraMetadata.CONTROL_AE_STATE_PRECAPTURE, CameraMetadata.CONTROL_AE_STATE_INACTIVE -> false
    else -> true
}
