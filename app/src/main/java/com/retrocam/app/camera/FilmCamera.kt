package com.retrocam.app.camera

import android.annotation.SuppressLint
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.StreamConfigurationMap
import android.util.Log
import android.util.Range
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import com.retrocam.app.video.VideoAbilities
import com.retrocam.app.video.VideoOrder
import com.retrocam.app.video.VideoSize
import kotlin.math.abs

/** What the session of a video is set up for. Everything that is not in here can change while it runs. */
data class FilmOrder(val size: VideoSize, val rate: Int, val steady: Boolean) {

    constructor(order: VideoOrder) : this(order.size, order.rate, order.steady)

    /** The closest thing this camera can do. */
    internal fun within(abilities: VideoAbilities): FilmOrder =
        FilmOrder(abilities.allowed(VideoOrder(size = size, rate = rate, steady = steady && abilities.steady)))
}

/** What this camera can film, read without opening it. */
@OptIn(ExperimentalCamera2Interop::class)
internal fun CameraInfo.videoAbilities(): VideoAbilities = try {
    val about = Camera2CameraInfo.from(this)
    val abilities = about.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
    val streams = about.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
    val paces = about.getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
    val steadying = about.getCameraCharacteristic(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES) ?: IntArray(0)
    VideoAbilities(
        fastest = VideoSize.entries.mapNotNull { size -> streams?.fastest(size)?.let { size to it } }.toMap(),
        held = paces.filter { it.lower == it.upper }.map { it.upper }.toSet(),
        ownPace = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in abilities,
        fast = if (streams == null || CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO !in abilities) emptyMap() else streams.fastPaces(runCatching { fastSizes() }.getOrDefault(emptySet())),
        steady = steadying.any { it != CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF },
    )
} catch (t: Throwable) {
    Log.w("FilmCamera", "Failed to read what the camera can film", t)
    VideoAbilities()
}

/** Pictures per second at this size, or null when the camera has nothing that is large enough. */
private fun StreamConfigurationMap.fastest(size: VideoSize): Int? {
    val source = getOutputSizes(SurfaceTexture::class.java).orEmpty()
        .filter { it.height >= size.shortSide && abs(it.width / it.height.toFloat() - 16f / 9f) < 0.02f }
        .minByOrNull { it.width * it.height } ?: return null
    val gap = getOutputMinFrameDuration(SurfaceTexture::class.java, source)
    // Some cameras round their times a little too long.
    return if (gap > 0L) (1.02e9 / gap).toInt() else 30
}

private fun StreamConfigurationMap.fastPaces(sizes: Set<VideoSize>): Map<VideoSize, Set<Int>> =
    sizes.associateWith { size ->
        val exact = Size(size.longSide, size.shortSide)
        if (exact in highSpeedVideoSizes) getHighSpeedVideoFpsRangesFor(exact).filter { it.lower == it.upper }.map { it.upper }.toSet() else emptySet()
    }.filterValues { it.isNotEmpty() }

/** The moving picture for a video: as large as the video, at its pace, and with the settings of a phone that films. */
@SuppressLint("RestrictedApi")
@OptIn(ExperimentalCamera2Interop::class)
internal fun filmPreview(order: FilmOrder, abilities: VideoAbilities, info: CameraInfo, reader: FrameReader, rotation: Int): Preview {
    val size = Size(order.size.longSide, order.size.shortSide)
    val builder = Preview.Builder()
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy(size, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build(),
        )
        // Otherwise a moving picture never gets larger than the screen.
        .setMaxResolution(LARGEST)
        .setTargetRotation(rotation)
    val camera = Camera2Interop.Extender(builder)
    camera.setSessionCaptureCallback(reader)
    // Focuses as calmly as a film needs it.
    camera.setCaptureRequestTemplate(CameraDevice.TEMPLATE_RECORD)
    if (order.rate in abilities.held) builder.setTargetFrameRate(Range(order.rate, order.rate))
    if (order.steady && Preview.getPreviewCapabilities(info).isStabilizationSupported) {
        builder.setPreviewStabilizationEnabled(true)
    } else {
        camera.setCaptureRequestOption(
            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
            if (order.steady) CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON else CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF,
        )
    }
    return builder.build()
}

private val LARGEST = Size(7680, 4320)
