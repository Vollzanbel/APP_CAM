package com.retrocam.app.camera

import java.util.Locale
import kotlin.math.log2
import kotlin.math.pow

/**
 * Flash behaviour selectable from the viewfinder. TORCH keeps the light on continuously so its
 * effect is also visible in the live preview; ON and AUTO only fire while taking the photo.
 */
enum class FlashSetting(val label: String) {
    OFF("Flash mati"),
    AUTO("Flash otomatis"),
    ON("Flash nyala"),
    TORCH("Senter"),
    ;

    /** Fires during the photo, for which the camera has to measure the light itself. */
    val needsAutoExposure: Boolean get() = this == AUTO || this == ON

    fun next(): FlashSetting = entries[(ordinal + 1) % entries.size]
}

/** Zoom range reported by the active camera. */
data class ZoomBounds(val minRatio: Float, val maxRatio: Float) {
    val supported: Boolean get() = maxRatio > minRatio + 0.01f

    companion object {
        val UNSUPPORTED = ZoomBounds(1f, 1f)
    }
}

/**
 * Pure-Kotlin math for zoom and tap-to-focus so both are unit-testable without CameraX.
 */
object CameraControlsMath {

    /** Digital zoom beyond this only magnifies noise, so the UI never requests more. */
    const val UI_MAX_ZOOM = 10f

    fun computeZoomBounds(hardwareMin: Float, hardwareMax: Float): ZoomBounds {
        if (!hardwareMin.isFinite() || !hardwareMax.isFinite() || hardwareMin <= 0f || hardwareMax < hardwareMin) {
            return ZoomBounds.UNSUPPORTED
        }
        return ZoomBounds(minRatio = hardwareMin, maxRatio = hardwareMax.coerceIn(hardwareMin, maxOf(hardwareMin, UI_MAX_ZOOM)))
    }

    fun clampZoom(ratio: Float, bounds: ZoomBounds): Float {
        val safe = if (ratio.isFinite()) ratio else 1f
        return safe.coerceIn(bounds.minRatio, bounds.maxRatio)
    }

    fun applyPinch(currentRatio: Float, gestureScale: Float, bounds: ZoomBounds): Float {
        if (!gestureScale.isFinite() || gestureScale <= 0f) return clampZoom(currentRatio, bounds)
        return clampZoom(currentRatio * gestureScale, bounds)
    }

    /** Ruler length for one doubling of the zoom. Long on purpose: small finger moves give small steps. */
    const val DIAL_DP_PER_DOUBLING = 110f

    /** One tick on the zoom ruler; only round values carry a [label]. */
    data class ZoomTick(val ratio: Float, val label: String?)

    /**
     * Zoom factor for sliding the ruler by [dragDp]. The scale is logarithmic, so the same slide feels
     * the same at 1x and at 8x; dragging left zooms in.
     */
    fun dialZoomFactor(dragDp: Float): Float =
        if (dragDp.isFinite()) 2f.pow(-dragDp / DIAL_DP_PER_DOUBLING) else 1f

    /** Where a tick sits relative to the fixed marker while the zoom is [current]. */
    fun dialOffsetDp(tick: Float, current: Float): Float = log2(tick / current) * DIAL_DP_PER_DOUBLING

    /** Ticks get coarser as the zoom grows, which keeps them evenly readable on the logarithmic ruler. */
    fun zoomTicks(bounds: ZoomBounds): List<ZoomTick> {
        val tenths = (1..19) + (20..48 step 2) + (50..100 step 5)
        val ratios = tenths.map { it / 10f }.filter { it > bounds.minRatio && it < bounds.maxRatio }
        return (listOf(bounds.minRatio) + ratios + bounds.maxRatio).map { ratio ->
            val isEnd = ratio == bounds.minRatio || ratio == bounds.maxRatio
            ZoomTick(ratio, if (isEnd || ratio in LABELLED_ZOOMS) formatTick(ratio) else null)
        }
    }

    private val LABELLED_ZOOMS = listOf(1f, 2f, 5f)

    private fun formatTick(ratio: Float): String =
        String.format(Locale.US, "%.1f", ratio).removeSuffix(".0")

    fun formatZoom(ratio: Float): String = String.format(Locale.US, "%.1fx", ratio)

    /**
     * Maps a tap on the viewfinder ((0,0) = top-left, (1,1) = bottom-right) to normalized raw camera
     * buffer coordinates, reusing the exact crop/rotation/mirror transform of preview and photo.
     */
    fun viewfinderToBuffer(
        u: Float,
        v: Float,
        orientation: FrameTransform.CameraOrientation,
        bufferWidth: Int,
        bufferHeight: Int,
        viewportWidth: Int,
        viewportHeight: Int,
    ): Pair<Float, Float> {
        val matrix = FrameTransform.buildPhotoTexMatrix(
            sourceWidth = bufferWidth,
            sourceHeight = bufferHeight,
            rotationDegrees = orientation.rotationDegrees,
            mirrorHorizontal = orientation.mirrorHorizontal,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        )
        val (x, y) = FrameTransform.mapUv(matrix, u.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
        return x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
    }
}
