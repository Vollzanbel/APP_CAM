package com.retrocam.app.assistant

import android.graphics.Bitmap
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import java.util.concurrent.TimeUnit

/**
 * Names what is in a picture with the model of Google ML Kit that is part of the app. It runs on the
 * phone; the manifest takes away the internet permission and the reporting parts the library brings along.
 */
object PhotoRecognizer {

    private const val TAG = "PhotoRecognizer"
    private const val MIN_CONFIDENCE = 0.3f
    private const val TIMEOUT_SECONDS = 30L

    /** Null when the recognition does not work on this phone. Slow; call it off the main thread. */
    fun labels(picture: Bitmap): List<PhotoLabel>? = runCatching {
        val options = ImageLabelerOptions.Builder().setConfidenceThreshold(MIN_CONFIDENCE).build()
        ImageLabeling.getClient(options).use { labeler ->
            Tasks.await(labeler.process(InputImage.fromBitmap(picture, 0)), TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .map { PhotoLabel(it.text, it.confidence) }
        }
    }.onFailure { Log.w(TAG, "The picture could not be recognised", it) }.getOrNull()
}
