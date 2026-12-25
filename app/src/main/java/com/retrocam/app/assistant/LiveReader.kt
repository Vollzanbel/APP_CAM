package com.retrocam.app.assistant

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import java.io.Closeable

/** Names what the camera sees while it moves. One instance per visit to the AI mode. */
class LiveReader(context: Context) : Closeable {

    private val subjects = loadSubjects(context)
    private val recognizer = PhotoRecognizer()
    private val steady = SteadyLabels()

    /** Null when the recognition does not work on this phone. Slow; call it off the main thread. */
    fun read(picture: Bitmap): LiveReading? {
        val names = steady.add(recognizer.labels(picture) ?: return null)
        val catalog = subjects ?: return null
        return LiveReading(catalog.things(names), catalog.find(names))
    }

    override fun close() = recognizer.close()

    companion object {
        /** Null when the file is broken; the assistant then works without names. */
        fun loadSubjects(context: Context): SubjectCatalog? = runCatching {
            SubjectCatalog.parse(context.assets.open(SubjectCatalog.PATH).bufferedReader().use { it.readText() })
        }.onFailure { Log.w("LiveReader", "Subjects cannot be read", it) }.getOrNull()
    }
}
