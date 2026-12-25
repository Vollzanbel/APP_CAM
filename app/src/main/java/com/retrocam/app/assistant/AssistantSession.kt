package com.retrocam.app.assistant

import android.app.Application
import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.RecipeCompositor
import com.retrocam.app.recipe.StyleGoal
import com.retrocam.app.storage.BitmapScaler
import com.retrocam.app.storage.PhotoImporter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Runs the assistant on one picture and keeps the outcome while the user looks around in the app. */
class AssistantSession(application: Application) : AndroidViewModel(application) {

    var state by mutableStateOf(AssistantState())
        private set

    /** Photo from the phone that is being judged; null for a picture of the camera. */
    var photo: Uri? = null
        private set

    private var job: Job? = null
    private var results: List<Pair<ComboSpec, PhotoStats>> = emptyList()

    /** Judges what the camera sees; null only shows the explanation. */
    fun startWithCamera(picture: Bitmap?, catalog: RecipeCatalog) {
        photo = null
        if (picture == null) {
            job?.cancel()
            results = emptyList()
            state = AssistantState(goal = state.goal)
        } else {
            start(catalog, fromPhone = false) { picture }
        }
    }

    fun startWithPhoto(uri: Uri, catalog: RecipeCatalog) {
        photo = uri
        start(catalog, fromPhone = true) { PhotoImporter(getApplication()).load(uri, SOURCE_PIXELS) }
    }

    /** The looks are already rendered, so another purpose only changes their order. */
    fun chooseGoal(goal: StyleGoal?) {
        state = state.copy(goal = goal)
        showRanking()
    }

    private fun start(catalog: RecipeCatalog, fromPhone: Boolean, load: () -> Bitmap?) {
        job?.cancel()
        results = emptyList()
        state = AssistantState(goal = state.goal, fromPhone = fromPhone, step = AssistantStep("Membaca kondisi foto", 0f))
        job = viewModelScope.launch {
            val outcome = runCatching { withContext(Dispatchers.Default) { examine(catalog, load) } }
            currentCoroutineContext().ensureActive()
            outcome.onFailure { Log.w(TAG, "Assistant failed", it) }
            state = if (outcome.isSuccess) {
                state.copy(step = null)
            } else {
                state.copy(step = null, error = "Foto ini tidak bisa dinilai. Coba foto lain.")
            }
            showRanking()
        }
    }

    private suspend fun examine(catalog: RecipeCatalog, load: () -> Bitmap?) {
        val source = shrink(load() ?: error("The picture cannot be read"))
        val faces = findFaces(source)
        val scene = SceneReading(source.measure(faces), faces)
        publish { copy(picture = source.asImageBitmap(), scene = scene) }

        val processor = CaptureProcessor(getApplication())
        val done = ArrayList<Pair<ComboSpec, PhotoStats>>()
        for ((index, combo) in catalog.combos.withIndex()) {
            currentCoroutineContext().ensureActive()
            publish {
                copy(
                    step = AssistantStep(
                        text = "Mencoba ${combo.displayName} (${index + 1} dari ${catalog.combos.size})",
                        progress = (index + 1f) / (catalog.combos.size + 1),
                    ),
                )
            }
            // One look that fails on this phone must not spoil the other suggestions.
            val picture = runCatching { render(processor, source, combo, catalog) }.getOrNull() ?: continue
            done += combo to picture.measure(faces)
            publish { copy(pictures = pictures + (combo.id to picture.asImageBitmap())) }
        }
        check(done.isNotEmpty()) { "No look could be rendered" }
        withContext(Dispatchers.Main) { results = done }
    }

    private suspend fun publish(change: AssistantState.() -> AssistantState) =
        withContext(Dispatchers.Main) { state = state.change() }

    private fun showRanking() {
        val scene = state.scene ?: return
        if (results.isEmpty()) return
        state = state.copy(
            suggestions = StyleAssistant.rank(scene, state.goal, results),
            advice = StyleAssistant.advise(scene, state.goal),
        )
    }

    private fun render(processor: CaptureProcessor, source: Bitmap, combo: ComboSpec, catalog: RecipeCatalog): Bitmap {
        val recipe = RecipeCompositor.compose(
            camera = catalog.cameras.first { it.id == combo.cameraId },
            lens = catalog.lenses.first { it.id == combo.lensId },
            film = catalog.films.first { it.id == combo.filmId },
            archetypes = catalog.archetypes,
            lookTagMap = catalog.lookTagMap,
        )
        return processor.process(
            sourceBitmap = source,
            rotationDegrees = 0,
            mirrorHorizontal = false,
            viewportWidth = source.width,
            viewportHeight = source.height,
            recipe = recipe.copy(dateStampEnabled = false),
        )
    }

    private fun shrink(picture: Bitmap): Bitmap {
        val scale = (WORK_EDGE.toFloat() / maxOf(picture.width, picture.height)).coerceAtMost(1f)
        // The face finder only accepts an even width.
        val width = ((picture.width * scale).roundToInt() / 2 * 2).coerceAtLeast(2)
        val height = (picture.height * scale).roundToInt().coerceAtLeast(2)
        val small = BitmapScaler.cropTo(picture, width, height)
        if (small !== picture) picture.recycle()
        return small
    }

    private fun findFaces(picture: Bitmap): List<FaceBox> = runCatching {
        val gray = picture.copy(Bitmap.Config.RGB_565, false)
        val found = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
        val count = FaceDetector(gray.width, gray.height, MAX_FACES).findFaces(gray, found)
        gray.recycle()
        found.take(count).filterNotNull().filter { it.confidence() > FaceDetector.Face.CONFIDENCE_THRESHOLD }.map { face ->
            val middle = PointF().also(face::getMidPoint)
            val eyes = face.eyesDistance()
            FaceBox(
                left = ((middle.x - eyes) / picture.width).coerceIn(0f, 1f),
                top = ((middle.y - eyes) / picture.height).coerceIn(0f, 1f),
                right = ((middle.x + eyes) / picture.width).coerceIn(0f, 1f),
                bottom = ((middle.y + eyes * 1.6f) / picture.height).coerceIn(0f, 1f),
            )
        }
    }.getOrDefault(emptyList())

    private fun Bitmap.measure(faces: List<FaceBox>): PhotoStats {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        return PhotoStats.of(pixels, width, height, faces)
    }

    private companion object {
        const val TAG = "AssistantSession"
        const val WORK_EDGE = 640
        const val SOURCE_PIXELS = 1_600_000L
        const val MAX_FACES = 6
    }
}
