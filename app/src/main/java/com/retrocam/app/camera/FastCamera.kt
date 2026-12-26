package com.retrocam.app.camera

import android.util.Range
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.ExperimentalSessionConfig
import androidx.camera.core.Preview
import androidx.camera.core.SessionConfig
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.ExperimentalHighSpeedVideo
import androidx.camera.video.HighSpeedVideoSessionConfig
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.video.VideoOrder
import com.retrocam.app.video.VideoQuality
import com.retrocam.app.video.VideoSize

/**
 * A session for 120 or 240 pictures per second. Nobody could draw a look into so many of them in time, so CameraX
 * records them as they come from the camera, and the look follows afterwards.
 */
@OptIn(ExperimentalSessionConfig::class)
internal class FastSession private constructor(val preview: Preview, val capture: VideoCapture<Recorder>, private val config: SessionConfig) {

    fun bind(provider: ProcessCameraProvider, owner: LifecycleOwner, selector: CameraSelector): Camera = provider.bindToLifecycle(owner, selector, config)

    companion object {

        /** Throws when the phone does not hold what its list of abilities promises. */
        @OptIn(ExperimentalHighSpeedVideo::class)
        @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
        fun of(order: FilmOrder, info: CameraInfo, reader: FrameReader, rotation: Int): FastSession {
            // Android wants both outputs in the same size and CameraX finds it, so nothing may be asked of the moving picture.
            val moving = Preview.Builder().setTargetRotation(rotation)
            Camera2Interop.Extender(moving).setSessionCaptureCallback(reader)
            val preview = moving.build()
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(checkNotNull(order.size.quality)))
                // The video is packed a second time later, so the first time must not cost any detail.
                .setTargetVideoEncodingBitRate(VideoOrder(size = order.size, rate = order.rate, quality = VideoQuality.HIGH).bitRate(heldUpright = false))
                .build()
            val capture = VideoCapture.Builder(recorder).setTargetRotation(rotation).build()
            val pace = Range(order.rate, order.rate)
            val config = HighSpeedVideoSessionConfig(capture, preview, pace)
            check(pace in info.getSupportedFrameRateRanges(config)) { "The camera does not do $pace at ${order.size}" }
            return FastSession(preview, capture, config)
        }
    }
}

/** The sizes in which CameraX can record a fast session of this camera. */
@OptIn(ExperimentalHighSpeedVideo::class)
internal fun CameraInfo.fastSizes(): Set<VideoSize> {
    val possible = Recorder.getHighSpeedVideoCapabilities(this)?.getSupportedQualities(DynamicRange.SDR).orEmpty()
    return VideoSize.entries.filter { it.quality in possible }.toSet()
}

/** CameraX has no name for 1440p. */
private val VideoSize.quality: Quality?
    get() = when (this) {
        VideoSize.HD -> Quality.HD
        VideoSize.FULL_HD -> Quality.FHD
        VideoSize.QUAD_HD -> null
        VideoSize.ULTRA_HD -> Quality.UHD
    }
