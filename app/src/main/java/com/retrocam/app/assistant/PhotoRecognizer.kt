package com.retrocam.app.assistant

import android.graphics.Bitmap
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import java.io.Closeable
import java.util.concurrent.TimeUnit

/**
 * Names what is in a picture with the model of Google ML Kit that is part of the app. It runs on the
 * phone; the manifest takes away the internet permission and the reporting parts the library brings along.
 * Loading the model takes longer than using it, so keep one instance for several pictures in a row.
 */
class PhotoRecognizer : Closeable {

    private val opened = lazy {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(MIN_CONFIDENCE).build())
    }

    /** Null when the recognition does not work on this phone. Slow; call it off the main thread. */
    fun labels(picture: Bitmap): List<PhotoLabel>? = runCatching {
        Tasks.await(opened.value.process(InputImage.fromBitmap(picture, 0)), TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .map { PhotoLabel(it.text, it.confidence) }
    }.onFailure { Log.w(TAG, "The picture could not be recognised", it) }.getOrNull()

    override fun close() {
        if (opened.isInitialized()) runCatching { opened.value.close() }
    }

    companion object {
        private const val TAG = "PhotoRecognizer"
        private const val MIN_CONFIDENCE = 0.3f
        private const val TIMEOUT_SECONDS = 30L

        /** For a single picture. */
        fun labels(picture: Bitmap): List<PhotoLabel>? = PhotoRecognizer().use { it.labels(picture) }
    }
}
