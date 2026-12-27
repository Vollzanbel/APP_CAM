package com.retrocam.app.assistant

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.channels.FileChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter

/** The colours of a picture, row by row, so that several parts of it can be looked at. */
class Pixels(val argb: IntArray, val width: Int, val height: Int) {
    companion object {
        fun of(picture: Bitmap): Pixels {
            val argb = IntArray(picture.width * picture.height)
            picture.getPixels(argb, 0, picture.width, 0, 0, picture.width, picture.height)
            return Pixels(argb, picture.width, picture.height)
        }
    }
}

/**
 * Looks at pictures with the model that is part of the app. Everything happens on the phone. Not for several
 * threads at once; [SharedRecognizer] takes care of that.
 */
class PictureRecognizer private constructor(val vocabulary: Vocabulary, private val interpreter: Interpreter) : Closeable {

    val reader = PictureReader(vocabulary)

    private val model = vocabulary.model
    private val picture = ByteBuffer.allocateDirect(model.size * model.size * 3 * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()

    // The four answers have no lasting order, but each has a size of its own.
    private val answers: Map<Int, FloatBuffer> = (0 until interpreter.outputTensorCount).associateWith { FloatBuffer.allocate(interpreter.getOutputTensor(it).numElements()) }

    private fun answer(size: Int): FloatArray = answers.values.first { it.capacity() == size }.array().copyOf()

    /** What is in the [part] of a picture. Slow; call it off the main thread. */
    fun look(pixels: Pixels, part: PicturePart = PicturePart.WHOLE): RawReading {
        picture.rewind()
        picture.put(PictureSqueeze.squeeze(pixels.argb, pixels.width, pixels.height, model.size, part))
        picture.rewind()
        for (answer in answers.values) answer.rewind()
        interpreter.runForMultipleInputsOutputs(arrayOf(picture), answers)
        return RawReading(
            things = answer(vocabulary.things.size),
            groups = answer(vocabulary.groups.size),
            areas = answer(model.grid * model.grid * vocabulary.areas.size),
            direction = answer(model.embedding),
        )
    }

    /** The whole picture, and its main thing once more from closer when that can say more. */
    fun lookTwice(pixels: Pixels): Pair<RawReading, RawReading?> {
        val whole = look(pixels)
        return whole to reader.map(whole).main?.part?.takeIf { it.isWorthACloserLook }?.let { look(pixels, it) }
    }

    override fun close() = interpreter.close()

    companion object {
        private const val THREADS = 4

        /** Takes a moment: the file has the size of a hundred photos. Throws when it is missing or this phone cannot use it. */
        fun open(context: Context): PictureRecognizer {
            val vocabulary = Vocabulary.parse(context.assets.open(Vocabulary.PATH).bufferedReader().use { it.readText() })
            // The file is stored without compression, so the phone reads it straight from the app.
            val content = context.assets.openFd(vocabulary.model.file).use { file ->
                require(file.length == vocabulary.model.bytes) { "the model does not belong to the words" }
                FileInputStream(file.fileDescriptor).channel.use { it.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.declaredLength) }
            }
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, THREADS)
            return PictureRecognizer(vocabulary, Interpreter(content, Interpreter.Options().setNumThreads(threads)))
        }
    }
}

/**
 * The one open model of the app. Opening it takes far longer than using it, and it fills as much memory as a few
 * photos, so it stays open while it is needed and closes by itself a while later.
 */
object SharedRecognizer {

    private const val TAG = "SharedRecognizer"
    private const val IDLE_MILLIS = 40_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private var opened: Result<PictureRecognizer>? = null
    private var closing: Job? = null

    /** Null when the recognition does not work on this phone. */
    suspend fun <T> use(context: Context, work: (PictureRecognizer) -> T): T? = lock.withLock {
        closing?.cancel()
        try {
            withContext(Dispatchers.Default) {
                val recognizer = (opened ?: runCatching { PictureRecognizer.open(context.applicationContext) }.also { opened = it })
                    .onFailure { Log.w(TAG, "The recognition cannot be opened", it) }
                    .getOrNull()
                recognizer?.let { runCatching { work(it) }.onFailure { problem -> Log.w(TAG, "The picture cannot be recognised", problem) }.getOrNull() }
            }
        } finally {
            closing = scope.launch {
                delay(IDLE_MILLIS)
                lock.withLock {
                    opened?.getOrNull()?.close()
                    opened = null
                }
            }
        }
    }
}
