package com.retrocam.app.camera

import android.media.ExifInterface
import java.io.ByteArrayInputStream
import kotlin.math.roundToLong

/** How the photo was taken, as far as the file tells. */
fun ExifInterface.shotInfo(): ShotInfo = ShotInfo(
    iso = getAttributeInt(ExifInterface.TAG_ISO_SPEED_RATINGS, 0).takeIf { it > 0 },
    shutterNs = getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0).takeIf { it > 0.0 }?.let { (it * 1e9).roundToLong() },
    aperture = getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0).takeIf { it > 0.0 }?.toFloat(),
    focalLength = getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0).takeIf { it > 0.0 }?.toFloat(),
    focalLength35 = getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0).takeIf { it > 0 },
)

/** The same for a JPEG that is still in memory; empty when it carries no notes. */
fun shotInfoOf(jpeg: ByteArray): ShotInfo =
    runCatching { ByteArrayInputStream(jpeg).use { ExifInterface(it).shotInfo() } }.getOrDefault(ShotInfo())
